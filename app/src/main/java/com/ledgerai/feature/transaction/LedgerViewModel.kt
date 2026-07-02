package com.ledgerai.feature.transaction

import android.app.Activity
import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import com.ledgerai.core.backup.BackupFileStore
import com.ledgerai.core.backup.BackupImportOptions
import com.ledgerai.core.backup.BackupSection
import com.ledgerai.core.backup.BackupSummary
import com.ledgerai.core.backup.LedgerExcelExport
import com.ledgerai.core.backup.LedgerBackupJson
import com.ledgerai.core.backup.OneDriveBackupSync
import com.ledgerai.core.backup.OneDriveSyncState
import com.ledgerai.core.backup.WebDavBackupSync
import com.ledgerai.core.backup.WebDavConfig
import com.ledgerai.core.backup.WebDavSyncConflict
import com.ledgerai.core.backup.WebDavSyncState
import com.ledgerai.core.backup.filtered
import com.ledgerai.core.backup.summary
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ledgerai.core.data.BudgetPreferences
import com.ledgerai.core.data.LedgerRepository
import com.ledgerai.core.model.Budget
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.CategorySummary
import com.ledgerai.core.model.DailySummary
import com.ledgerai.core.model.DefaultCategories
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.MonthSummary
import com.ledgerai.core.model.StoredChatMessage
import com.ledgerai.core.model.TransactionType
import com.ledgerai.core.model.isSystemUncategorized
import com.ledgerai.core.model.withCurrentCategories
import com.ledgerai.core.model.withCurrentCategorySummaries
import com.ledgerai.core.parser.LedgerTextParser
import com.ledgerai.core.parser.ParseResult
import com.ledgerai.core.ui.formatMoney
import com.ledgerai.core.ui.yuanToCents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

data class HomeUiState(
    val month: YearMonth = YearMonth.now(),
    val recentTransactions: List<LedgerTransaction> = emptyList(),
    val monthTransactionCount: Int = 0,
    val summary: MonthSummary = MonthSummary(),
    val budget: Budget = Budget(YearMonth.now(), 500_000, 0.8f),
)

data class MonthActivityUiState(
    val transactions: List<LedgerTransaction> = emptyList(),
)

data class StatsUiState(
    val month: YearMonth = YearMonth.now(),
    val summary: MonthSummary = MonthSummary(),
    val categorySummaries: List<CategorySummary> = emptyList(),
    val dailySummaries: List<DailySummary> = emptyList(),
    val trendDailySummaries: List<DailySummary> = emptyList(),
    val transactions: List<LedgerTransaction> = emptyList(),
    val trendTransactions: List<LedgerTransaction> = emptyList(),
)

data class CalendarUiState(
    val month: YearMonth = YearMonth.now(),
    val summary: MonthSummary = MonthSummary(),
    val selectedDate: LocalDate = LocalDate.now(),
    val dailySummaries: List<DailySummary> = emptyList(),
    val prevMonthDailySummaries: List<DailySummary> = emptyList(),
    val nextMonthDailySummaries: List<DailySummary> = emptyList(),
    val selectedTransactions: List<LedgerTransaction> = emptyList(),
    val monthTransactions: List<LedgerTransaction> = emptyList(),
    val yearSummaries: List<YearMonthSummary> = emptyList(),
)

data class BackupPreview(
    val uri: Uri,
    val fileName: String,
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAtMillis: Long,
    val includedSections: Set<BackupSection>,
    val summary: BackupSummary,
    val rawJson: String? = null,
)

private data class CalendarMonthData(
    val dailySummaries: List<DailySummary>,
    val summary: MonthSummary,
    val monthTransactions: List<LedgerTransaction>,
    val month: YearMonth,
)

private data class StatsMonthData(
    val summary: MonthSummary,
    val categorySummaries: List<CategorySummary>,
    val dailySummaries: List<DailySummary>,
    val monthTransactions: List<LedgerTransaction>,
)

private data class HomeMonthMeta(
    val month: YearMonth,
    val summary: MonthSummary,
    val transactionCount: Int,
    val recentTransactions: List<LedgerTransaction>,
)

data class YearMonthSummary(
    val month: YearMonth,
    val summary: MonthSummary,
)

data class ChatMessage(
    val id: Long,
    val text: String,
    val fromUser: Boolean,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val transactionPreview: LedgerTransaction? = null,
    val transactionPreviews: List<LedgerTransaction> = emptyList(),
    val categoryPreviews: List<ChatCategoryPreview> = emptyList(),
    val kind: String? = null,
    val resolved: Boolean = false,
)

data class ChatCategoryPreview(
    val categoryName: String,
    val amountText: String,
    val transactions: List<LedgerTransaction>,
    val categoryIcon: String = "",
    val categoryColor: Long = 0xFF7C8A86,
)

private enum class ChatIntentType {
    RecordTransaction,
    RecentRecords,
    Insight,
    DeleteLast,
    Unknown,
}

private data class ChatIntentCandidate(
    val type: ChatIntentType,
    val confidence: Float,
    val priority: Int,
    val json: JSONObject,
    val parseResult: ParseResult? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
class LedgerViewModel(
    private val repository: LedgerRepository,
    private val budgetPreferences: BudgetPreferences,
    private val backupFileStore: BackupFileStore,
    private val oneDriveBackupSyncProvider: () -> OneDriveBackupSync,
    private val webDavBackupSyncProvider: () -> WebDavBackupSync,
    private val parser: LedgerTextParser,
) : ViewModel() {
    private val currentDemoSeedVersion = 1
    private val seedMutex = Mutex()
    private val oneDriveBackupSync: OneDriveBackupSync by lazy(LazyThreadSafetyMode.NONE) { oneDriveBackupSyncProvider() }
    private val webDavBackupSync: WebDavBackupSync by lazy(LazyThreadSafetyMode.NONE) { webDavBackupSyncProvider() }
    private val _oneDriveSyncState = MutableStateFlow(
        OneDriveSyncState(
            configured = false,
            currentBackupPath = "",
            scopes = emptyList(),
            message = "OneDrive 状态未刷新。",
        ),
    )
    private val _webDavSyncState = MutableStateFlow(WebDavSyncState())
    // 延长超时时间：activeSharing 30 秒（原来 5 秒），warmSharing 保持 30 秒
    // 确保在页面切换或短暂离开时数据不会立刻断流，避免重新加载的闪烁
    private val activeSharing = SharingStarted.WhileSubscribed(stopTimeoutMillis = 30_000L, replayExpirationMillis = Long.MAX_VALUE)
    private val warmSharing = SharingStarted.WhileSubscribed(stopTimeoutMillis = 30_000L, replayExpirationMillis = Long.MAX_VALUE)
    private val homeMonth = MutableStateFlow(YearMonth.now())
    private val statsMonth = MutableStateFlow(YearMonth.now())
    private val calendarMonth = MutableStateFlow(YearMonth.now())
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private var pendingDeleteTransaction: LedgerTransaction? = null
    private var pendingDeleteMessageId: Long? = null
    private var autoSyncStarted = false

    companion object {
        private const val TAG = "LedgerViewModel"
    }

    val categoriesUiState: StateFlow<List<Category>> =
        repository.categories.stateIn(viewModelScope, activeSharing, DefaultCategories.all)

    val oneDriveSyncState: StateFlow<OneDriveSyncState> = _oneDriveSyncState
    val webDavSyncState: StateFlow<WebDavSyncState> = _webDavSyncState
    val secondaryPasswordState: StateFlow<String> =
        budgetPreferences.secondaryPassword.stateIn(
            viewModelScope,
            activeSharing,
            BudgetPreferences.DEFAULT_SECONDARY_PASSWORD,
        )

    private val homeMonthMeta = homeMonth.flatMapLatest { month ->
        combine(
            repository.observeMonthSummary(month),
            repository.observeMonthTransactionCount(month),
            repository.observeRecentMonthTransactions(month, limit = 20),
        ) { summary, count, recentTransactions ->
            HomeMonthMeta(month, summary, count, recentTransactions)
        }
    }

    val homeUiState: StateFlow<HomeUiState> = combine(
        homeMonthMeta,
        budgetPreferences.monthlyBudget,
        categoriesUiState,
    ) { monthMeta, budget, categories ->
        HomeUiState(
            month = monthMeta.month,
            recentTransactions = monthMeta.recentTransactions.withCurrentCategories(categories),
            monthTransactionCount = monthMeta.transactionCount,
            summary = monthMeta.summary,
            budget = budget,
        )
    }.stateIn(viewModelScope, activeSharing, HomeUiState())

    val monthActivityUiState: StateFlow<MonthActivityUiState> = combine(
        homeMonth.flatMapLatest { repository.observeMonthTransactions(it) },
        categoriesUiState,
    ) { monthTransactions, categories ->
        MonthActivityUiState(monthTransactions.withCurrentCategories(categories))
    }.stateIn(viewModelScope, warmSharing, MonthActivityUiState())

    val statsUiState: StateFlow<StatsUiState> = statsMonth.flatMapLatest { month ->
        val monthData = combine(
            repository.observeMonthSummary(month),
            repository.observeCategorySummary(month, TransactionType.EXPENSE),
            repository.observeDailySummary(month),
            repository.observeMonthTransactions(month),
        ) { summary, categories, daily, transactions ->
            StatsMonthData(summary, categories, daily, transactions)
        }
        combine(
            monthData,
            categoriesUiState,
        ) { data, categories ->
            StatsUiState(
                month = month,
                summary = data.summary,
                categorySummaries = data.categorySummaries.withCurrentCategorySummaries(categories),
                dailySummaries = data.dailySummaries,
                trendDailySummaries = data.dailySummaries,
                transactions = data.monthTransactions.withCurrentCategories(categories),
                trendTransactions = data.monthTransactions.withCurrentCategories(categories),
            )
        }
    }.stateIn(viewModelScope, warmSharing, StatsUiState())

    private val calendarMonthData = calendarMonth.flatMapLatest { month ->
        combine(
            repository.observeDailySummary(month),
            repository.observeMonthSummary(month),
            repository.observeMonthTransactions(month),
        ) { daily, summary, transactions ->
            CalendarMonthData(
                dailySummaries = daily,
                summary = summary,
                monthTransactions = transactions,
                month = month,
            )
        }
    }

    private val calendarYearData = calendarMonth.flatMapLatest { month ->
        val months = (1..12).map { YearMonth.of(month.year, it) }
        combine(months.map { repository.observeMonthSummary(it) }) { summaries ->
            months.zip(summaries).map { (yearMonth, summary) ->
                YearMonthSummary(yearMonth, summary)
            }
        }
    }

    // 预加载前后月份的天级汇总，用于日历翻页提前渲染
    private val calendarAdjacentData = calendarMonth.flatMapLatest { month ->
        combine(
            repository.observeDailySummary(month.minusMonths(1)),
            repository.observeDailySummary(month.plusMonths(1)),
        ) { prev, next -> prev to next }
    }

    val calendarUiState: StateFlow<CalendarUiState> = combine(
        listOf(
            calendarMonthData,
            calendarAdjacentData,
            calendarYearData,
            selectedDate.flatMapLatest { repository.observeDayTransactions(it) },
            categoriesUiState,
        ),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val monthData = values[0] as CalendarMonthData
        val (prevDaily, nextDaily) = values[1] as Pair<List<DailySummary>, List<DailySummary>>
        val yearSummaries = values[2] as List<YearMonthSummary>
        val transactions = values[3] as List<LedgerTransaction>
        val categories = values[4] as List<Category>
        val date = selectedDate.value
        CalendarUiState(
            month = monthData.month,
            summary = monthData.summary,
            selectedDate = date,
            dailySummaries = monthData.dailySummaries,
            prevMonthDailySummaries = prevDaily,
            nextMonthDailySummaries = nextDaily,
            selectedTransactions = transactions.withCurrentCategories(categories),
            monthTransactions = monthData.monthTransactions.withCurrentCategories(categories),
            yearSummaries = yearSummaries,
        )
    }.stateIn(viewModelScope, warmSharing, CalendarUiState())

    val chatUiState: StateFlow<List<ChatMessage>> = combine(
        repository.chatMessages,
        repository.transactions,
        categoriesUiState,
    ) { messages, transactions, categories ->
        val currentTransactions = transactions.withCurrentCategories(categories)
        val transactionById = currentTransactions.associateBy { it.id }
        messages.map { stored ->
            val preview = stored.transactionId?.let { transactionById[it] }
            val recentPreviews = if (stored.kind == "recent") {
                restoreRecentTransactionPreviews(stored.text, currentTransactions)
            } else if (stored.kind == "insight" && stored.text.hasRangeSummaryText()) {
                restoreRangeSummaryTransactionPreviews(stored.text, stored.createdAtMillis, currentTransactions)
            } else {
                emptyList()
            }
            val categoryPreviews = if (
                stored.kind == "insight" &&
                (stored.text.startsWith("分类占比") || stored.text.contains("花在哪") || stored.text.contains("分类") || stored.text.contains("排行"))
            ) {
                restoreCategoryPreviews(stored.createdAtMillis, currentTransactions)
            } else {
                emptyList()
            }
            ChatMessage(
                id = stored.id,
                text = stored.text,
                fromUser = stored.fromUser,
                createdAtMillis = stored.createdAtMillis,
                transactionPreview = preview,
                transactionPreviews = recentPreviews,
                categoryPreviews = categoryPreviews,
                kind = stored.kind,
                resolved = stored.kind?.endsWith("_resolved") == true,
            )
        }
    }.stateIn(viewModelScope, warmSharing, emptyList())

    init {
        viewModelScope.launch {
            delay(1_200)
            withContext(Dispatchers.IO) { repository.initializeDefaults() }
        }
        viewModelScope.launch {
            delay(4_000)
            if (repository.chatMessageCount() == 0) {
                repository.saveChatMessages(buildDemoChatMessages().map { it.toStored() })
            }
        }
        // ===== 预加载首页数据 =====
        // 在 ViewModel 初始化时主动触发 Room 查询，使数据在 UI 订阅前已缓存
        viewModelScope.launch(Dispatchers.IO) {
            // 先确保默认分类已初始化
            repository.initializeDefaults()
            // 触发当前月份的数据库查询，预热 Room 缓存
            repository.monthTransactionsOnce(YearMonth.now())
            repository.monthTransactionsOnce(YearMonth.now().minusMonths(1))
            repository.categoriesOnce()
        }
    }

    fun refreshSyncState() {
        refreshOneDriveState()
        refreshWebDavState()
        maybeStartAutoWebDavSync()
    }

    private fun maybeStartAutoWebDavSync() {
        viewModelScope.launch {
            val state = runCatching { webDavBackupSync.state() }.getOrNull()
            _webDavSyncState.value = state ?: _webDavSyncState.value
            if (state?.configured == true && state.autoBackup) {
                delay(2_000)
                startAutoWebDavSync()
            }
        }
    }

    private fun startAutoWebDavSync() {
        if (autoSyncStarted) return
        autoSyncStarted = true
        viewModelScope.launch {
            combine(
                repository.transactionChangeSignature,
                repository.categories,
                repository.chatMessageChangeSignature,
                budgetPreferences.monthlyBudget,
            ) { transactionSignature, categories, chatSignature, budget ->
                listOf(
                    transactionSignature,
                    categories.hashCode().toLong(),
                    chatSignature,
                    budget.amountCents,
                ).joinToString("|")
            }
                .drop(1)
                .debounce(5_000L)
                .collect { signature ->
                    if (signature.isBlank()) return@collect
                    val state = webDavBackupSync.state()
                    _webDavSyncState.value = state
                    if (!state.configured) return@collect
                    runCatching {
                        val backup = repository.exportBackup(homeUiState.value.budget.amountCents)
                        val json = withContext(Dispatchers.Default) { LedgerBackupJson.encode(backup) }
                        webDavBackupSync.uploadCurrentBackup(json)
                    }.onSuccess { synced ->
                        _webDavSyncState.value = synced.copy(message = "已自动备份到坚果云。")
                    }.onFailure { error ->
                        _webDavSyncState.value = state.copy(message = "自动备份失败：${error.message ?: "未知错误"}")
                    }
                }
        }
    }

    fun refreshOneDriveState() {
        viewModelScope.launch {
            _oneDriveSyncState.value = runCatching { oneDriveBackupSync.refreshState() }
                .getOrElse { _oneDriveSyncState.value.copy(message = "OneDrive 状态读取失败：${it.message ?: "未知错误"}") }
        }
    }

    fun refreshWebDavState() {
        viewModelScope.launch {
            _webDavSyncState.value = runCatching { webDavBackupSync.state() }
                .getOrElse { _webDavSyncState.value.copy(message = "WebDAV 状态读取失败：${it.message ?: "未知错误"}") }
        }
    }

    fun saveWebDavConfig(
        baseUrl: String,
        username: String,
        password: String,
        remoteDir: String,
        autoBackup: Boolean,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                webDavBackupSync.saveConfig(
                    WebDavConfig(
                        baseUrl = baseUrl,
                        username = username,
                        password = password,
                        remoteDir = remoteDir,
                        autoBackup = autoBackup,
                    ),
                )
            }.onSuccess { state ->
                _webDavSyncState.value = state
                if (state.configured && state.autoBackup) maybeStartAutoWebDavSync()
                onResult(state.message)
            }.onFailure { error ->
                onResult("WebDAV 保存失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun setWebDavAutoBackup(enabled: Boolean, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                webDavBackupSync.setAutoBackup(enabled)
            }.onSuccess { state ->
                _webDavSyncState.value = state
                if (state.configured && state.autoBackup) maybeStartAutoWebDavSync()
                onResult(state.message)
            }.onFailure { error ->
                onResult("自动备份设置失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun saveAndTestWebDavConfig(
        baseUrl: String,
        username: String,
        password: String,
        remoteDir: String,
        autoBackup: Boolean,
        onResult: (String, Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                val config = WebDavConfig(
                    baseUrl = baseUrl,
                    username = username,
                    password = password,
                    remoteDir = remoteDir,
                    autoBackup = autoBackup,
                )
                val tested = webDavBackupSync.testConnection(config)
                val synced = if (autoBackup) {
                    val backup = repository.exportBackup(homeUiState.value.budget.amountCents)
                    val json = withContext(Dispatchers.Default) { LedgerBackupJson.encode(backup) }
                    webDavBackupSync.uploadCurrentBackup(config, json).copy(message = "坚果云连接正常，已上传当前备份。")
                } else {
                    tested
                }
                webDavBackupSync.saveConfig(config).copy(
                    canUpload = synced.canUpload,
                    canDownload = synced.canDownload,
                    lastSyncedAtMillis = synced.lastSyncedAtMillis,
                    message = synced.message,
                )
            }.onSuccess { state ->
                _webDavSyncState.value = state
                if (state.configured && state.autoBackup) maybeStartAutoWebDavSync()
                Log.d("LedgerWebDav", "saveAndTest success: ${state.message}")
                onResult(state.message, true)
            }.onFailure { error ->
                val message = friendlyWebDavError(error)
                Log.e("LedgerWebDav", "saveAndTest failed: $message", error)
                onResult("WebDAV 连接失败：$message", false)
            }
        }
    }

    fun clearWebDavConfig(onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { webDavBackupSync.clearConfig() }
                .onSuccess { state ->
                    _webDavSyncState.value = state
                    onResult(state.message)
                }
                .onFailure { error -> onResult("清空失败：${error.message ?: "未知错误"}") }
        }
    }

    fun testWebDavConnection(onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { webDavBackupSync.testConnection() }
                .onSuccess { state ->
                    _webDavSyncState.value = state
                    onResult(state.message)
                }
                .onFailure { error -> onResult("WebDAV 连接失败：${error.message ?: "未知错误"}") }
        }
    }

    fun uploadWebDavBackup(sections: Set<BackupSection>, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val backup = repository.exportBackup(homeUiState.value.budget.amountCents).filtered(sections)
                val json = withContext(Dispatchers.Default) { LedgerBackupJson.encode(backup) }
                webDavBackupSync.uploadCurrentBackup(json)
            }.onSuccess { state ->
                _webDavSyncState.value = state
                onResult(state.message)
            }.onFailure { error ->
                onResult("WebDAV 上传失败：${error.message ?: "未知错误"}")
            }
        }
    }

    /**
     * 检测 WebDAV 同步冲突。返回 null 表示无冲突或有错误，返回 WebDavSyncConflict 表示需要用户选择。
     */
    fun detectWebDavConflict(onResult: (WebDavSyncConflict?) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val localBackup = repository.exportBackup(homeUiState.value.budget.amountCents)
                val localJson = withContext(Dispatchers.Default) { LedgerBackupJson.encode(localBackup) }
                webDavBackupSync.detectConflict(localJson)
            }.onSuccess { conflict ->
                onResult(if (conflict.hasConflict) conflict else null)
            }.onFailure {
                onResult(null)
            }
        }
    }

    fun resolveWebDavConflict(keepLocal: Boolean, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                if (keepLocal) {
                    val backup = repository.exportBackup(homeUiState.value.budget.amountCents)
                    val json = withContext(Dispatchers.Default) { LedgerBackupJson.encode(backup) }
                    webDavBackupSync.uploadCurrentBackup(json)
                    "已上传本地数据覆盖云端。"
                } else {
                    val json = webDavBackupSync.downloadCurrentBackup()
                    val backup = withContext(Dispatchers.Default) { LedgerBackupJson.decode(json) }
                    repository.importBackup(backup, BackupImportOptions())
                    "已下载云端数据覆盖本地。"
                }
            }.onSuccess { message ->
                onResult(message)
            }.onFailure { error ->
                onResult("冲突处理失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun previewWebDavBackup(onResult: (BackupPreview?, String?) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val json = webDavBackupSync.downloadCurrentBackup()
                val backup = withContext(Dispatchers.Default) { LedgerBackupJson.decode(json) }
                BackupPreview(
                    uri = Uri.EMPTY,
                    fileName = "WebDAV/${BackupFileStore.CURRENT_FILE_NAME}",
                    schemaVersion = backup.schemaVersion,
                    appVersion = backup.appVersion,
                    exportedAtMillis = backup.exportedAtMillis,
                    includedSections = backup.includedSections,
                    summary = backup.summary(),
                    rawJson = json,
                )
            }.onSuccess { preview ->
                _webDavSyncState.value = webDavBackupSync.state()
                onResult(preview, null)
            }.onFailure { error ->
                onResult(null, "读取 WebDAV 备份失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun signInOneDrive(activity: Activity, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                oneDriveBackupSync.signIn(activity)
            }.onSuccess { state ->
                _oneDriveSyncState.value = state
                onResult(state.message)
            }.onFailure { error ->
                _oneDriveSyncState.value = _oneDriveSyncState.value.copy(message = "OneDrive 登录失败：${error.message ?: "未知错误"}")
                onResult("OneDrive 登录失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun signOutOneDrive(onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                oneDriveBackupSync.signOut()
            }.onSuccess { state ->
                _oneDriveSyncState.value = state
                onResult("已退出 OneDrive")
            }.onFailure { error ->
                onResult("退出失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun uploadOneDriveBackup(sections: Set<BackupSection>, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val backup = repository.exportBackup(homeUiState.value.budget.amountCents).filtered(sections)
                val json = withContext(Dispatchers.Default) { LedgerBackupJson.encode(backup) }
                oneDriveBackupSync.uploadCurrentBackup(json)
            }.onSuccess { state ->
                _oneDriveSyncState.value = state
                onResult(state.message)
            }.onFailure { error ->
                onResult("OneDrive 上传失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun previewOneDriveBackup(onResult: (BackupPreview?, String?) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val json = oneDriveBackupSync.downloadCurrentBackup()
                val backup = withContext(Dispatchers.Default) { LedgerBackupJson.decode(json) }
                BackupPreview(
                    uri = Uri.EMPTY,
                    fileName = "OneDrive/${BackupFileStore.CURRENT_FILE_NAME}",
                    schemaVersion = backup.schemaVersion,
                    appVersion = backup.appVersion,
                    exportedAtMillis = backup.exportedAtMillis,
                    includedSections = backup.includedSections,
                    summary = backup.summary(),
                    rawJson = json,
                )
            }.onSuccess { preview ->
                _oneDriveSyncState.value = oneDriveBackupSync.state()
                onResult(preview, null)
            }.onFailure { error ->
                onResult(null, "读取 OneDrive 备份失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun restoreBackupPreview(
        preview: BackupPreview,
        options: BackupImportOptions,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                val json = preview.rawJson ?: error("没有可恢复的备份内容")
                val backup = withContext(Dispatchers.Default) { LedgerBackupJson.decode(json) }
                repository.importBackup(backup, options)
                if (options.replaceBudget && BackupSection.Budget in backup.includedSections) {
                    budgetPreferences.setMonthlyBudget(backup.budget.monthlyBudgetCents)
                }
                if (options.replaceTransactions || options.replaceSettings) {
                    recategorizeAllTransactions()
                }
                backup.summary()
            }.onSuccess { summary ->
                onResult("恢复完成：分类 ${summary.categoryCount} 个，账单 ${summary.transactionCount} 条，聊天 ${summary.chatMessageCount} 条。")
            }.onFailure { error ->
                onResult("恢复失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun previousMonth() {
        statsMonth.value = statsMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        statsMonth.value = statsMonth.value.plusMonths(1)
    }

    fun selectMonth(month: YearMonth) {
        statsMonth.value = month
    }

    fun previousHomeMonth() {
        homeMonth.value = homeMonth.value.minusMonths(1)
    }

    fun nextHomeMonth() {
        homeMonth.value = homeMonth.value.plusMonths(1)
    }

    fun previousYear() {
        calendarMonth.value = calendarMonth.value.minusYears(1)
    }

    fun nextYear() {
        calendarMonth.value = calendarMonth.value.plusYears(1)
    }

    fun previousCalendarMonth() {
        val target = calendarMonth.value.minusMonths(1)
        calendarMonth.value = target
        selectedDate.value = target.atDay(1)
    }

    fun nextCalendarMonth() {
        val target = calendarMonth.value.plusMonths(1)
        calendarMonth.value = target
        selectedDate.value = target.atDay(1)
    }

    fun selectCalendarMonth(month: YearMonth) {
        calendarMonth.value = month
        selectedDate.value = month.atDay(1)
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        // 不自动切换 calendarMonth——由滑动翻月或顶部箭头触发
        // 否则点击预渲染的相邻月份页面时会导致不受控制的月份跳转
    }

    fun addQuickTransaction(
        amountText: String,
        note: String,
        type: TransactionType,
        categoryName: String,
        date: LocalDate = LocalDate.now(),
        dateTime: LocalDateTime? = null,
    ) {
        val amountCents = yuanToCents(amountText)
        if (amountCents <= 0L) return
        val now = System.currentTimeMillis()
        val occurredAt = dateTime ?: date.atTime(LocalTime.now().withSecond(0).withNano(0))
        val occurred = occurredAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        viewModelScope.launch {
            repository.addValidatedTransaction(
                type = type,
                amountCents = amountCents,
                categoryName = categoryName,
                note = note,
                occurredAtMillis = occurred,
                createdAtMillis = now,
            )
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
        }
    }

    fun deleteChatMessage(id: Long) {
        viewModelScope.launch {
            repository.deleteChatMessage(id)
        }
    }

    fun updateTransaction(
        transaction: LedgerTransaction,
        amountText: String,
        note: String,
        type: TransactionType,
        categoryName: String,
        date: LocalDate,
        dateTime: LocalDateTime? = null,
    ) {
        val amountCents = yuanToCents(amountText)
        if (amountCents <= 0L) return
        val zone = ZoneId.systemDefault()
        val originalTime = Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(zone).toLocalTime()
        val occurredAt = (dateTime ?: date.atTime(originalTime)).atZone(zone).toInstant().toEpochMilli()
        viewModelScope.launch {
            repository.updateValidatedTransaction(
                original = transaction,
                type = type,
                amountCents = amountCents,
                categoryName = categoryName,
                note = note,
                occurredAtMillis = occurredAt,
            )
        }
    }

    fun togglePinned(transaction: LedgerTransaction) {
        viewModelScope.launch {
            repository.updateTransaction(
                transaction.copy(
                    isPinned = !transaction.isPinned,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun sendChat(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val baseId = System.currentTimeMillis()
        if (handlePendingDeleteReply(trimmed, baseId)) return
        saveChat(ChatMessage(baseId, trimmed, fromUser = true, createdAtMillis = baseId))

        val intent = resolveChatIntent(trimmed)
        when (intent.type) {
            ChatIntentType.RecordTransaction -> {
                val parsed = (intent.parseResult as? ParseResult.Success)?.input ?: return
                recordParsedTransaction(parsed, baseId)
            }
            ChatIntentType.RecentRecords -> handleRecentRecordsCommand(trimmed, baseId)
            ChatIntentType.Insight -> handleInsightCommand(trimmed, baseId)
            ChatIntentType.DeleteLast -> handleDeleteCommand(trimmed, baseId)
            ChatIntentType.Unknown -> {
                val message = (intent.parseResult as? ParseResult.Failure)?.message
                    ?: "没识别到要做什么。可以说：午饭 26、最近记录、本月收入。"
                saveChat(ChatMessage(
                    baseId + 1,
                    message,
                    fromUser = false,
                    createdAtMillis = baseId + 1,
                    kind = "notice",
                ))
            }
        }
    }

    private fun resolveChatIntent(text: String): ChatIntentCandidate {
        val parseResult = parser.parse(text, categoriesUiState.value)
        val candidates = mutableListOf<ChatIntentCandidate>()
        fun candidate(type: ChatIntentType, confidence: Float, priority: Int, reason: String, parse: ParseResult? = null) {
            candidates += ChatIntentCandidate(
                type = type,
                confidence = confidence,
                priority = priority,
                parseResult = parse,
                json = JSONObject()
                    .put("type", type.name)
                    .put("confidence", confidence.toDouble())
                    .put("priority", priority)
                    .put("reason", reason)
                    .put("text", text),
            )
        }

        if (parseResult is ParseResult.Success) {
            val parsed = parseResult.input
            candidate(
                type = ChatIntentType.RecordTransaction,
                confidence = 0.96f,
                priority = 100,
                reason = "parsed_amount_and_category",
                parse = parseResult,
            )
            candidates.last().json
                .put("amountCents", parsed.amountCents)
                .put("transactionType", parsed.type.name)
                .put("category", parsed.category.name)
                .put("note", parsed.note)
                .put("occurredAtMillis", parsed.occurredAtMillis)
        }

        if (isExplicitRecentRecordsIntent(text)) {
            candidate(ChatIntentType.RecentRecords, 0.88f, 70, "explicit_recent_records")
        }
        if (isExplicitDeleteIntent(text)) {
            candidate(ChatIntentType.DeleteLast, 0.90f, 80, "explicit_delete")
        }
        if (isExplicitInsightIntent(text)) {
            candidate(ChatIntentType.Insight, 0.82f, 60, "explicit_insight")
        }

        val failure = parseResult as? ParseResult.Failure
        if (candidates.isEmpty()) {
            candidate(ChatIntentType.Unknown, 0f, 0, "no_intent", parseResult)
        }
        val sorted = candidates.sortedWith(compareByDescending<ChatIntentCandidate> { it.confidence }.thenByDescending { it.priority })
        val debugJson = JSONArray().apply { sorted.forEach { put(it.json) } }
        Log.d("LedgerChatIntent", debugJson.toString())
        return sorted.first().let { if (it.type == ChatIntentType.Unknown && failure != null) it.copy(parseResult = failure) else it }
    }

    private fun recordParsedTransaction(parsed: com.ledgerai.core.parser.ParsedLedgerInput, baseId: Long) {
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            val insertedId = repository.addValidatedTransaction(
                type = parsed.type,
                amountCents = parsed.amountCents,
                categoryName = parsed.category.name,
                note = parsed.note,
                occurredAtMillis = parsed.occurredAtMillis,
                createdAtMillis = now,
            )
            val previewCategory = repository.findAssignableCategory(parsed.type, parsed.category.name)
            val transaction = LedgerTransaction(
                id = insertedId,
                type = parsed.type,
                amountCents = parsed.amountCents,
                categoryId = previewCategory?.id ?: parsed.category.id,
                categoryName = previewCategory?.name ?: parsed.category.name,
                categoryIcon = previewCategory?.icon ?: parsed.category.icon,
                categoryColor = previewCategory?.color ?: parsed.category.color,
                note = parsed.note,
                occurredAtMillis = parsed.occurredAtMillis,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            saveChat(ChatMessage(
                baseId + 2,
                "已记账成功",
                fromUser = false,
                createdAtMillis = baseId + 2,
                transactionPreview = transaction,
                kind = "recorded",
            ))
        }
    }

    private fun isExplicitRecentRecordsIntent(text: String): Boolean =
        listOf("最近记录", "最近账单", "最近几笔", "最近流水").any { text.contains(it) }

    private fun isExplicitDeleteIntent(text: String): Boolean =
        listOf("撤销上一笔", "删除上一笔", "删上一笔", "撤销刚才", "删掉上一笔").any { text.contains(it) }

    private fun isExplicitInsightIntent(text: String): Boolean {
        val hasRange = listOf("今天", "今日", "本周", "这周", "本月").any { text.contains(it) }
        val asksMetric = listOf("收支", "收入", "支出", "结余", "花了多少", "预算", "还剩").any { text.contains(it) }
        val asksAnalysis = listOf("统计", "复盘", "花在哪", "分类", "排行", "建议", "怎么省", "分析", "提醒").any { text.contains(it) }
        return asksAnalysis || (hasRange && asksMetric)
    }

    private fun saveChat(message: ChatMessage) {
        viewModelScope.launch {
            repository.saveChatMessage(message.toStored())
        }
    }

    private fun handleDeleteCommand(text: String, baseId: Long): Boolean {
        val deleteKeywords = listOf("删除", "删掉", "撤销", "丢弃", "退款", "退了", "退货")
        if (deleteKeywords.none { text.contains(it) }) return false

        viewModelScope.launch {
            val recent = repository.recentTransactions()
            val target = when {
                text.contains("上一笔") || text.contains("刚才") || text.contains("最后一笔") -> recent.firstOrNull()
                else -> {
                    val query = text
                        .replace(Regex(deleteKeywords.joinToString("|")), "")
                        .replace("这笔", "")
                        .replace("那个", "")
                        .trim()
                    recent.firstOrNull { transaction ->
                        query.isNotBlank() && (
                            transaction.note.contains(query) ||
                                transaction.categoryName.contains(query) ||
                                query.contains(transaction.categoryName)
                            )
                    }
                }
            }

            if (target == null) {
                pendingDeleteTransaction = null
                saveChat(ChatMessage(
                    baseId + 1,
                    "没找到要删除的账单。可以说“删除上一笔”，或带上备注关键词。",
                    fromUser = false,
                    createdAtMillis = baseId + 1,
                    kind = "notice",
                ))
            } else {
                pendingDeleteTransaction = target
                pendingDeleteMessageId = baseId + 1
                saveChat(ChatMessage(
                    baseId + 1,
                    "找到：${target.categoryName} ${target.note} ${formatMoney(target.amountCents)}。确认删除吗？",
                    fromUser = false,
                    createdAtMillis = baseId + 1,
                    transactionPreview = target,
                    kind = "delete_pending",
                ))
            }
        }
        return true
    }

    private fun handlePendingDeleteReply(text: String, baseId: Long): Boolean {
        val pending = pendingDeleteTransaction ?: return false
        val isConfirm = text in listOf("确认", "确认删除", "删除", "删掉", "是", "好的")
        val isCancel = text in listOf("取消", "不删", "算了", "不用", "否")
        if (!isConfirm && !isCancel) return false

        if (isCancel) {
            resolvePendingDelete(confirm = false)
            return true
        }

        resolvePendingDelete(confirm = true)
        return true
    }

    fun resolvePendingDelete(confirm: Boolean, transaction: LedgerTransaction? = null, messageId: Long? = null) {
        val pending = transaction ?: pendingDeleteTransaction ?: return
        val resolvedMessageId = messageId ?: pendingDeleteMessageId ?: System.currentTimeMillis()
        viewModelScope.launch {
            if (confirm) {
                repository.deleteTransaction(pending.id)
            }
            pendingDeleteTransaction = null
            pendingDeleteMessageId = null
            repository.saveChatMessage(ChatMessage(
                resolvedMessageId,
                if (confirm) "已删除：${pending.categoryName} ${pending.note} ${formatMoney(pending.amountCents)}" else "已取消删除，这笔账单会继续保留。",
                fromUser = false,
                createdAtMillis = resolvedMessageId,
                transactionPreview = if (confirm) null else pending,
                kind = "delete_pending_resolved",
                resolved = true,
            ).toStored())
        }
    }

    private fun handleRecentRecordsCommand(text: String, baseId: Long): Boolean {
        if (!isExplicitRecentRecordsIntent(text)) return false
        viewModelScope.launch {
            val recent = repository.recentTransactionsSince(LocalDate.now().minusDays(2), limit = 20)
            val response = if (recent.isEmpty()) {
                "近三天还没有记录。"
            } else {
                recent.joinToString("\n") { transaction ->
                    val sign = if (transaction.type == TransactionType.EXPENSE) -transaction.amountCents else transaction.amountCents
                    "${transaction.categoryName}｜${transaction.note}｜${formatMoney(sign, withSign = true)}"
                }
            }
            saveChat(ChatMessage(
                baseId + 1,
                response,
                fromUser = false,
                createdAtMillis = baseId + 1,
                transactionPreviews = recent,
                kind = "recent",
            ))
        }
        return true
    }

    private fun restoreRecentTransactionPreviews(
        text: String,
        transactions: List<LedgerTransaction>,
    ): List<LedgerTransaction> {
        if (!text.contains("｜")) return emptyList()
        val remaining = transactions.toMutableList()
        return text.lines().mapNotNull { line ->
            val parts = line.split("｜").map { it.trim() }
            if (parts.size < 3) return@mapNotNull null
            val category = parts[0]
            val note = parts[1]
            val amountText = parts[2].replace(",", "")
            val index = remaining.indexOfFirst { transaction ->
                val signed = if (transaction.type == TransactionType.EXPENSE) -transaction.amountCents else transaction.amountCents
                transaction.categoryName == category &&
                    transaction.note == note &&
                    formatMoney(signed, withSign = true).replace(",", "") == amountText
            }
            if (index >= 0) remaining.removeAt(index) else null
        }
    }

    private fun restoreRangeSummaryTransactionPreviews(
        text: String,
        createdAtMillis: Long,
        transactions: List<LedgerTransaction>,
    ): List<LedgerTransaction> {
        val anchorDate = Instant.ofEpochMilli(createdAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val weekStart = anchorDate.minusDays((anchorDate.dayOfWeek.value - 1).toLong())
        val month = YearMonth.from(anchorDate)
        return transactions.filter { transaction ->
            val date = Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
            when {
                text.contains("今天") || text.contains("今日") -> date == anchorDate
                text.contains("本周") || text.contains("这周") -> !date.isBefore(weekStart) && !date.isAfter(anchorDate)
                else -> YearMonth.from(date) == month
            }
        }.sortedByDescending { it.occurredAtMillis }
    }

    private fun restoreCategoryPreviews(
        createdAtMillis: Long,
        transactions: List<LedgerTransaction>,
    ): List<ChatCategoryPreview> {
        val month = Instant.ofEpochMilli(createdAtMillis)
            .atZone(ZoneId.systemDefault())
            .let { YearMonth.from(it) }
        return transactions
            .filter { transaction ->
                transaction.type == TransactionType.EXPENSE &&
                    YearMonth.from(Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(ZoneId.systemDefault())) == month
            }
            .groupBy { it.categoryName }
            .map { (category, items) ->
                val first = items.first()
                ChatCategoryPreview(
                    categoryName = category,
                    amountText = formatMoney(items.sumOf { it.amountCents }),
                    transactions = items.sortedByDescending { it.occurredAtMillis },
                    categoryIcon = first.categoryIcon,
                    categoryColor = first.categoryColor,
                )
            }
            .sortedByDescending { preview -> preview.transactions.sumOf { it.amountCents } }
            .take(3)
    }

    private fun handleInsightCommand(text: String, baseId: Long): Boolean {
        if (!isExplicitInsightIntent(text)) return false
        val isStats = true
        val isAdvice = listOf("建议", "怎么省", "分析", "提醒").any { text.contains(it) }

        viewModelScope.launch {
            val homeState = homeUiState.value
            val budget = homeState.budget
            val monthTransactions = repository.monthTransactionsOnce(homeMonth.value).withCurrentCategories(categoriesUiState.value)
            val rangeLabel = when {
                text.contains("今天") || text.contains("今日") -> "今天"
                text.contains("本周") || text.contains("这周") -> "本周"
                else -> "本月"
            }
            val today = LocalDate.now()
            val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
            val rangeTransactions = monthTransactions.filter { transaction ->
                val date = Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                when (rangeLabel) {
                    "今天" -> date == today
                    "本周" -> !date.isBefore(weekStart) && !date.isAfter(today)
                    else -> true
                }
            }
            val incomeCents = rangeTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents }
            val expenseCents = rangeTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }
            val balanceCents = incomeCents - expenseCents
            val topCategories = rangeTransactions
                .filter { it.type == TransactionType.EXPENSE }
                .groupBy { it.categoryName }
                .map { (_, items) ->
                    val first = items.first()
                    CategorySummary(
                        categoryId = first.categoryId,
                        categoryName = first.categoryName,
                        categoryIcon = first.categoryIcon,
                        categoryColor = first.categoryColor,
                        amountCents = items.sumOf { it.amountCents },
                    )
                }
                .sortedByDescending { it.amountCents }
                .take(3)
            val remaining = budget.amountCents - homeState.summary.expenseCents
            val categoryLine = if (topCategories.isEmpty()) {
                "${rangeLabel}还没有形成明显的支出分类。"
            } else {
                "分类占比\n" + topCategories.joinToString("\n") { "${it.categoryName}｜${formatMoney(it.amountCents)}" }
            }
            val budgetLine = when {
                budget.amountCents <= 0L -> "预算还没设置。"
                remaining >= 0L -> "预算还剩 ${formatMoney(remaining)}。"
                else -> "已经超预算 ${formatMoney(-remaining)}。"
            }
            val wantsCategoryRanking = text.contains("花在哪") || text.contains("分类") || text.contains("排行")
            val wantsBudget = text.contains("预算") || text.contains("还剩")
            val response = when {
                wantsCategoryRanking -> categoryLine
                isAdvice -> buildSpendingAdvice(homeState.summary.expenseCents, budget.amountCents, remaining, topCategories)
                wantsBudget -> budgetLine
                text.contains("收入") && !text.contains("支出") && !text.contains("收支") -> "${rangeLabel}收入 ${formatMoney(incomeCents)}。"
                text.contains("支出") || text.contains("花了多少") -> "${rangeLabel}支出 ${formatMoney(expenseCents)}。"
                else -> "${rangeLabel}收入 ${formatMoney(incomeCents)}\n${rangeLabel}支出 ${formatMoney(expenseCents)}\n${rangeLabel}结余 ${formatMoney(balanceCents, withSign = true)}\n$budgetLine"
            }
            val categoryPreviews = if (wantsCategoryRanking) {
                topCategories.map { summaryItem ->
                    ChatCategoryPreview(
                        categoryName = summaryItem.categoryName,
                        amountText = formatMoney(summaryItem.amountCents),
                        transactions = rangeTransactions
                            .filter { it.type == TransactionType.EXPENSE && it.categoryName == summaryItem.categoryName }
                            .sortedByDescending { it.occurredAtMillis },
                        categoryIcon = summaryItem.categoryIcon,
                        categoryColor = rangeTransactions
                            .firstOrNull { it.categoryId == summaryItem.categoryId }
                            ?.categoryColor ?: 0xFF7C8A86,
                    )
                }
            } else {
                emptyList()
            }
            saveChat(ChatMessage(
                baseId + 1,
                response,
                fromUser = false,
                createdAtMillis = baseId + 1,
                transactionPreviews = if (!wantsCategoryRanking && !isAdvice && rangeTransactions.isNotEmpty()) {
                    rangeTransactions.sortedByDescending { it.occurredAtMillis }
                } else {
                    emptyList()
                },
                categoryPreviews = categoryPreviews,
                kind = if (isAdvice) "advice" else if (wantsBudget) "budget" else "insight",
            ))
        }
        return true
    }

    private fun buildSpendingAdvice(
        expenseCents: Long,
        budgetCents: Long,
        remainingCents: Long,
        topCategories: List<CategorySummary>,
    ): String {
        if (expenseCents <= 0L) return "本月还没什么支出记录。先记几天，我再帮你看消费结构。"
        val top = topCategories.firstOrNull()
        val focus = top?.let { "最大支出是${it.categoryName}，已经 ${formatMoney(it.amountCents)}。" } ?: ""
        val budgetAdvice = when {
            budgetCents <= 0L -> "可以先设置一个月预算，后面我能按剩余额度提醒你。"
            remainingCents < 0L -> "已经超预算，接下来优先压缩可选消费，固定支出单独复盘。"
            remainingCents < budgetCents * 0.15 -> "预算余量不多，接下来几天建议把非必要支出控制在小额范围内。"
            else -> "目前预算还算稳，继续保持每天记账，周末再看分类是否偏离。"
        }
        return listOf(focus, budgetAdvice).filter { it.isNotBlank() }.joinToString("")
    }

    fun setMonthlyBudget(amountText: String) {
        viewModelScope.launch {
            budgetPreferences.setMonthlyBudget(yuanToCents(amountText))
        }
    }

    fun verifySecondaryPassword(input: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val current = withContext(Dispatchers.IO) { budgetPreferences.secondaryPasswordOnce() }
            onResult(input == current)
        }
    }

    fun setSecondaryPassword(newPassword: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val normalized = newPassword.trim()
            if (normalized.length < 4) {
                onResult("二级密码至少 4 位。")
                return@launch
            }
            budgetPreferences.setSecondaryPassword(normalized)
            onResult("二级密码已更新。")
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.clearTransactions()
        }
    }

    fun createLocalBackup(onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val backup = repository.exportBackup(homeUiState.value.budget.amountCents)
                val json = withContext(Dispatchers.Default) { LedgerBackupJson.encode(backup) }
                backupFileStore.saveCurrent(json)
                backup.summary()
            }.onSuccess { summary ->
                onResult("已生成备份：分类 ${summary.categoryCount} 个，账单 ${summary.transactionCount} 条，聊天 ${summary.chatMessageCount} 条。")
            }.onFailure { error ->
                onResult("备份失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun exportBackupToUri(
        contentResolver: ContentResolver,
        uri: Uri,
        sections: Set<BackupSection>,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                require(sections.isNotEmpty()) { "请至少选择一个备份内容" }
                val backup = repository.exportBackup(homeUiState.value.budget.amountCents).filtered(sections)
                val json = withContext(Dispatchers.Default) { LedgerBackupJson.encode(backup) }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("无法写入所选文件")
                }
                backup.summary()
            }.onSuccess { summary ->
                onResult("已导出备份：分类 ${summary.categoryCount} 个，账单 ${summary.transactionCount} 条，聊天 ${summary.chatMessageCount} 条。")
            }.onFailure { error ->
                onResult("导出失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun previewBackupFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        onResult: (BackupPreview?, String?) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    } ?: error("无法读取所选文件")
                }
                val backup = withContext(Dispatchers.Default) { LedgerBackupJson.decode(json) }
                BackupPreview(
                    uri = uri,
                    fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "已选择的备份文件",
                    schemaVersion = backup.schemaVersion,
                    appVersion = backup.appVersion,
                    exportedAtMillis = backup.exportedAtMillis,
                    includedSections = backup.includedSections,
                    summary = backup.summary(),
                )
            }.onSuccess { preview ->
                onResult(preview, null)
            }.onFailure { error ->
                onResult(null, "读取失败：${error.message ?: "文件格式不正确"}")
            }
        }
    }

    fun restoreBackupFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        options: BackupImportOptions,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    } ?: error("无法读取所选文件")
                }
                val backup = withContext(Dispatchers.Default) { LedgerBackupJson.decode(json) }
                repository.importBackup(backup, options)
                if (options.replaceBudget && BackupSection.Budget in backup.includedSections) {
                    budgetPreferences.setMonthlyBudget(backup.budget.monthlyBudgetCents)
                }
                if (options.replaceTransactions || options.replaceSettings) {
                    recategorizeAllTransactions()
                }
                backup.summary()
            }.onSuccess { summary ->
                onResult("恢复完成：分类 ${summary.categoryCount} 个，账单 ${summary.transactionCount} 条，聊天 ${summary.chatMessageCount} 条。")
            }.onFailure { error ->
                onResult("恢复失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun readLocalBackupSummary(onResult: (BackupSummary?, String?) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val json = backupFileStore.readCurrent() ?: return@launch onResult(null, "还没有本机备份。")
                withContext(Dispatchers.Default) { LedgerBackupJson.decode(json).summary() }
            }.onSuccess { summary ->
                onResult(summary, null)
            }.onFailure { error ->
                onResult(null, "读取备份失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun restoreLocalBackup(options: BackupImportOptions, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val json = backupFileStore.readCurrent() ?: error("还没有本机备份")
                val backup = withContext(Dispatchers.Default) { LedgerBackupJson.decode(json) }
                repository.importBackup(backup, options)
                if (options.replaceBudget) {
                    budgetPreferences.setMonthlyBudget(backup.budget.monthlyBudgetCents)
                }
                if (options.replaceTransactions || options.replaceSettings) {
                    recategorizeAllTransactions()
                }
                backup.summary()
            }.onSuccess { summary ->
                onResult("恢复完成：分类 ${summary.categoryCount} 个，账单 ${summary.transactionCount} 条，聊天 ${summary.chatMessageCount} 条。")
            }.onFailure { error ->
                onResult("恢复失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun exportTransactionsExcel(onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val transactions = repository.transactionsOnce()
                val bytes = withContext(Dispatchers.Default) {
                    LedgerExcelExport.encodeTransactions(transactions)
                }
                val file = backupFileStore.saveTransactionsExcel(bytes)
                file.name to transactions.size
            }.onSuccess { (fileName, count) ->
                onResult("已导出 Excel：$fileName，共 $count 条账单。")
            }.onFailure { error ->
                onResult("Excel 导出失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun exportTransactionsExcelToUri(
        contentResolver: ContentResolver,
        uri: Uri,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                val transactions = repository.transactionsOnce()
                val bytes = withContext(Dispatchers.Default) {
                    LedgerExcelExport.encodeTransactions(transactions)
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(bytes)
                    } ?: error("无法写入所选文件")
                }
                transactions.size
            }.onSuccess { count ->
                onResult("已导出账单 Excel，共 $count 条。")
            }.onFailure { error ->
                onResult("Excel 导出失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun saveCategory(
        name: String,
        type: TransactionType,
        editingId: Long? = null,
        keywords: List<String>? = null,
        priority: Int? = null,
        icon: String? = null,
        color: Long? = null,
    ) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val categories = categoriesUiState.value
        val existing = editingId?.let { id -> categories.firstOrNull { it.id == id } }
        if (existing?.isSystemUncategorized() == true) return
        if (trimmed == "无分类") return
        val maxSort = categories.filter { it.type == type }.maxOfOrNull { it.sortOrder } ?: 0
        val category = existing?.copy(
            name = trimmed,
            type = type,
            icon = icon?.takeIf { it.isNotBlank() } ?: existing.icon,
            color = color ?: existing.color,
            keywords = keywords ?: existing.keywords,
            priority = (priority ?: existing.priority).coerceIn(0, 100),
        )
            ?: Category(
                id = System.currentTimeMillis(),
                name = trimmed,
                type = type,
                icon = icon?.takeIf { it.isNotBlank() } ?: trimmed.take(1),
                color = color ?: 0xFFB8C2C8,
                sortOrder = maxSort + 1,
                isDefault = false,
                keywords = keywords.orEmpty(),
                priority = (priority ?: 50).coerceIn(0, 100),
            )
        viewModelScope.launch {
            repository.saveCategoryAndUpdateTransactions(category)
            recategorizeAllTransactions()
        }
    }

    fun updateCategoryKeywords(category: Category, keywords: List<String>, priority: Int) {
        viewModelScope.launch {
            repository.saveCategoryAndUpdateTransactions(
                category.copy(
                    keywords = keywords.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                    priority = priority.coerceIn(0, 100),
                ),
            )
            recategorizeAllTransactions()
        }
    }

    fun deleteCategory(category: Category) {
        if (category.isSystemUncategorized()) return
        viewModelScope.launch {
            repository.deleteCategoryOnly(category)
            recategorizeAllTransactions()
        }
    }

    private suspend fun recategorizeAllTransactions() {
        val expenseUncategorized = repository.ensureUncategorized(TransactionType.EXPENSE)
        val incomeUncategorized = repository.ensureUncategorized(TransactionType.INCOME)
        val categories = repository.categoriesOnce()
            .plus(listOf(expenseUncategorized, incomeUncategorized))
            .distinctBy { it.id }
        val transactions = repository.transactionsOnce()
        val updated = withContext(Dispatchers.Default) {
            transactions.mapNotNull { transaction ->
                if (transaction.amountCents <= 0L) return@mapNotNull null
                val target = matchCategoryForTransaction(transaction, categories)
                    ?: if (transaction.type == TransactionType.EXPENSE) expenseUncategorized else incomeUncategorized
                val normalized = transaction.copy(
                    categoryId = target.id,
                    categoryName = target.name,
                    categoryIcon = target.icon,
                    categoryColor = target.color,
                    updatedAtMillis = System.currentTimeMillis(),
                )
                if (normalized.categoryId != transaction.categoryId ||
                    normalized.categoryName != transaction.categoryName ||
                    normalized.categoryIcon != transaction.categoryIcon ||
                    normalized.categoryColor != transaction.categoryColor
                ) {
                    normalized
                } else {
                    null
                }
            }
        }
        repository.updateTransactions(updated)
    }

    private fun matchCategoryForTransaction(
        transaction: LedgerTransaction,
        categories: List<Category>,
    ): Category? {
        val text = "${transaction.note} ${transaction.categoryName}".trim()
        // 跳过"无分类"和"其他"类——它们只做兜底，不参与关键字匹配
        return categories
            .filter { it.type == transaction.type && it.name != "无分类" && it.name != "其他" && it.name != "其他收入" }
            .mapNotNull { category ->
                val matchedLength = (category.keywords + category.name)
                    .filter { it.isNotBlank() && text.contains(it) }
                    .maxOfOrNull { it.length }
                    ?: return@mapNotNull null
                category to matchedLength
            }
            .maxWithOrNull(
                compareBy<Pair<Category, Int>> { it.first.priority }
                    .thenBy { it.second }
                    .thenBy { -it.first.sortOrder },
            )
            ?.first
    }

    fun seedDemoData() {
        viewModelScope.launch {
            seedMutex.withLock {
                val demoTransactions = withContext(Dispatchers.Default) { buildDemoTransactions() }
                repository.replaceTransactions(demoTransactions)
                budgetPreferences.setDemoSeedVersion(currentDemoSeedVersion)
            }
        }
    }

    /**
     * 从 JSON 字符串导入 Excel 备份数据。
     * 仅在数据库没有任何交易时执行，避免覆盖已有数据。
     * 导入完成后自动触发云端同步（覆盖远程）。
     */
    fun seedFromExcelBackupJson(jsonString: String) {
        viewModelScope.launch {
            seedMutex.withLock {
                // 仅在无交易时导入
                if (repository.transactionCount() > 0) {
                    Log.d(TAG, "seedFromExcelBackupJson: 已有交易数据，跳过导入")
                    return@withLock
                }
                withContext(Dispatchers.IO) {
                    try {
                        val backup = LedgerBackupJson.decode(jsonString)
                        repository.importBackup(backup, BackupImportOptions())
                        Log.d(TAG, "seedFromExcelBackupJson: 成功导入 ${backup.transactions.size} 条交易")
                        // 导入完成后触发一次云端上传，覆盖远程数据
                        triggerFullCloudUpload()
                    } catch (e: Exception) {
                        Log.e(TAG, "seedFromExcelBackupJson: 导入失败", e)
                    }
                }
            }
        }
    }

    /**
     * 从 assets/seed_backup.json 导入备份数据。
     * 仅在数据库无交易时自动执行。
     */
    fun seedFromExcelBackupAsset(context: android.content.Context) {
        viewModelScope.launch {
            try {
                val jsonString = withContext(Dispatchers.IO) {
                    context.assets.open("seed_backup.json").bufferedReader().use { it.readText() }
                }
                seedFromExcelBackupJson(jsonString)
            } catch (e: java.io.FileNotFoundException) {
                Log.d(TAG, "seedFromExcelBackupAsset: 未找到 seed_backup.json，跳过")
            } catch (e: Exception) {
                Log.e(TAG, "seedFromExcelBackupAsset: 读取失败", e)
            }
        }
    }

    private fun triggerFullCloudUpload() {
        viewModelScope.launch {
            delay(2_000) // 等数据库事务稳定
            withContext(Dispatchers.IO) {
                try {
                    val syncState = runCatching { webDavBackupSync.state() }.getOrNull()
                    if (syncState?.configured == true) {
                        Log.d(TAG, "triggerFullCloudUpload: 开始自动上传（uploadCurrentBackup 内部会自动备份远程旧数据）")
                        val currentBudget = budgetPreferences.monthlyBudget.first()
                        val backup = repository.exportBackup(
                            monthlyBudgetCents = currentBudget.amountCents
                        )
                        val json = LedgerBackupJson.encode(backup)
                        webDavBackupSync.uploadCurrentBackup(json)
                        Log.d(TAG, "triggerFullCloudUpload: WebDAV 上传完成，本地数据已覆盖云端")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "triggerFullCloudUpload: 上传失败（可能未配置同步）", e)
                }
            }
        }
    }

    private fun buildDemoTransactions(): List<LedgerTransaction> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val startDate = YearMonth.from(today).minusMonths(5).atDay(1)
        val endDate = YearMonth.from(today).atEndOfMonth()
        val plans = listOf(
            DemoPlan("早餐", "餐饮", TransactionType.EXPENSE, listOf(1200L, 1500L, 1800L)),
            DemoPlan("午饭", "餐饮", TransactionType.EXPENSE, listOf(2200L, 2600L, 3200L, 3800L)),
            DemoPlan("咖啡", "餐饮", TransactionType.EXPENSE, listOf(1800L, 2200L, 2800L)),
            DemoPlan("地铁", "交通", TransactionType.EXPENSE, listOf(600L, 800L, 1000L)),
            DemoPlan("打车", "交通", TransactionType.EXPENSE, listOf(2800L, 3600L, 5200L)),
            DemoPlan("超市", "购物", TransactionType.EXPENSE, listOf(6800L, 9900L, 13200L)),
            DemoPlan("电影", "娱乐", TransactionType.EXPENSE, listOf(4500L, 6800L)),
            DemoPlan("挂号买药", "医疗", TransactionType.EXPENSE, listOf(3600L, 8900L)),
            DemoPlan("给女朋友转账", "伴侣", TransactionType.EXPENSE, listOf(52000L, 131400L, 88800L)),
            DemoPlan("房租", "居住", TransactionType.EXPENSE, listOf(280000L)),
            DemoPlan("工资", "工资", TransactionType.INCOME, listOf(1200000L)),
            DemoPlan("副业项目", "副业", TransactionType.INCOME, listOf(180000L, 260000L)),
            DemoPlan("报销到账", "报销", TransactionType.INCOME, listOf(8600L, 15600L)),
        )
        val categoryByName = DefaultCategories.all.associateBy { it.name }
        val transactions = mutableListOf<LedgerTransaction>()
        var createdAt = System.currentTimeMillis() - 1_000_000L

        val totalDays = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate).toInt()
        for (offset in 0..totalDays) {
            val date = startDate.plusDays(offset.toLong())
            val dayPlans = mutableListOf<DemoPlan>()
            dayPlans += plans[0]
            dayPlans += plans[1]
            if (offset % 2 == 0) dayPlans += plans[3]
            if (offset % 3 == 0) dayPlans += plans[2]
            if (offset % 5 == 0) dayPlans += plans[5]
            if (offset % 7 == 1) dayPlans += plans[4]
            if (offset % 9 == 2) dayPlans += plans[6]
            if (offset % 13 == 4) dayPlans += plans[7]
            if (offset % 10 == 3) dayPlans += plans[8]
            if (date.dayOfMonth == 1) dayPlans += plans[9]
            if (date.dayOfMonth == 10) dayPlans += plans[10]
            if (offset % 17 == 5) dayPlans += plans[11]
            if (offset % 19 == 8) dayPlans += plans[12]

            dayPlans.forEachIndexed { index, plan ->
                val category = categoryByName.getValue(plan.categoryName)
                val amount = plan.amounts[(offset + index) % plan.amounts.size]
                val occurredAt = LocalDateTime.of(date, LocalTime.of(8 + (index * 2 % 12), (offset * 7 + index * 11) % 60))
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
                transactions += LedgerTransaction(
                    type = plan.type,
                    amountCents = amount,
                    categoryId = category.id,
                    categoryName = category.name,
                    categoryIcon = category.icon,
                    categoryColor = category.color,
                    note = plan.note,
                    occurredAtMillis = occurredAt,
                    createdAtMillis = createdAt,
                    updatedAtMillis = createdAt,
                )
                createdAt += 1_000L
            }
        }
        return transactions
    }
}

private data class DemoPlan(
    val note: String,
    val categoryName: String,
    val type: TransactionType,
    val amounts: List<Long>,
)

private fun buildDemoChatMessages(): List<ChatMessage> {
    val dining = DefaultCategories.all.first { it.name == "餐饮" }
    val now = System.currentTimeMillis()
    val lunch = LedgerTransaction(
        id = -1,
        type = TransactionType.EXPENSE,
        amountCents = 2_600,
        categoryId = dining.id,
        categoryName = dining.name,
        categoryIcon = dining.icon,
        categoryColor = dining.color,
        note = "午饭",
        occurredAtMillis = now,
        createdAtMillis = now,
        updatedAtMillis = now,
    )
    return listOf(
        ChatMessage(1, "直接说一笔消费、查本月情况，或者撤销刚记错的账。", fromUser = false),
        ChatMessage(2, "午饭 26", fromUser = true),
        ChatMessage(3, "已记账成功", fromUser = false, transactionPreview = lunch),
    )
}

private fun ChatMessage.toStored(): StoredChatMessage =
    StoredChatMessage(
        id = id,
        text = text,
        fromUser = fromUser,
        createdAtMillis = createdAtMillis,
        transactionId = transactionPreview?.id?.takeIf { it > 0 },
        kind = kind,
    )

private fun friendlyWebDavError(error: Throwable): String {
    val message = error.message.orEmpty()
    return when {
        "HTTP 401" in message || "HTTP 403" in message -> "账号或应用密码不正确，请确认坚果云应用密码没有复制错。"
        "HTTP 404" in message -> "WebDAV 地址或远程目录不存在，请确认地址为 https://dav.jianguoyun.com/dav/。"
        "HTTP 405" in message -> "服务端不允许当前目录操作，请换一个远程目录后重试。"
        "timeout" in message.lowercase() || "timed out" in message.lowercase() -> "连接超时，请检查手机网络或稍后重试。"
        "Unable to resolve host" in message || "Failed to connect" in message -> "手机网络无法连接坚果云服务器，请检查网络、代理或 DNS。"
        message.isNotBlank() -> message
        else -> "未知错误，请稍后重试。"
    }
}

private fun String.hasRangeSummaryText(): Boolean {
    val hasMetric = contains("收入") || contains("支出") || contains("结余")
    val hasRange = contains("今天") || contains("今日") || contains("本周") || contains("这周") || contains("本月")
    val isCategoryOnly = startsWith("分类占比") || contains("花在哪") || contains("排行")
    return hasMetric && hasRange && !isCategoryOnly
}

class LedgerViewModelFactory(
    private val repository: LedgerRepository,
    private val budgetPreferences: BudgetPreferences,
    private val backupFileStore: BackupFileStore,
    private val oneDriveBackupSyncProvider: () -> OneDriveBackupSync,
    private val webDavBackupSyncProvider: () -> WebDavBackupSync,
    private val parser: LedgerTextParser,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return LedgerViewModel(
            repository,
            budgetPreferences,
            backupFileStore,
            oneDriveBackupSyncProvider,
            webDavBackupSyncProvider,
            parser,
        ) as T
    }
}
