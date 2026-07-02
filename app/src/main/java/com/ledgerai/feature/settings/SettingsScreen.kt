package com.ledgerai.feature.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import com.ledgerai.core.backup.BackupImportOptions
import com.ledgerai.core.backup.BackupSection
import com.ledgerai.core.backup.JIANGUOYUN_DAV_URL
import com.ledgerai.core.designsystem.Blush
import com.ledgerai.core.designsystem.IncomeColor
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.TransactionType
import com.ledgerai.core.model.isSystemUncategorized
import com.ledgerai.core.ui.DialogActionButton
import com.ledgerai.core.ui.GlassAlertDialog
import com.ledgerai.core.ui.GlassCard
import com.ledgerai.core.ui.LedgerMotion
import com.ledgerai.core.ui.LedgerFeedbackKind
import com.ledgerai.core.ui.LocalLedgerFeedback
import com.ledgerai.core.ui.LedgerTopBar
import com.ledgerai.core.ui.SectionTitle
import com.ledgerai.core.ui.SoftChoiceChip
import com.ledgerai.core.ui.SoftIconButton
import com.ledgerai.core.ui.SoftOutlinedTextField
import com.ledgerai.core.ui.formatMoney
import com.ledgerai.core.ui.softClickable
import com.ledgerai.feature.transaction.BackupPreview
import com.ledgerai.feature.transaction.LedgerViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class PendingCategorySave(
    val editingId: Long?,
    val name: String,
    val type: TransactionType,
    val keywords: List<String>,
    val priority: Int,
    val icon: String,
    val color: Long?,
)

private enum class PendingExport {
    BackupJson,
    TransactionsExcel,
}

private data class ProtectedAction(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val destructive: Boolean = true,
    val action: () -> Unit,
)

private val SettingsButtonHeight = 44.dp
private val SettingsCardPadding = 14.dp
private val SettingsCardGap = 10.dp

private val backupFileNameFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")
    .withZone(ZoneId.systemDefault())

@Composable
fun SettingsScreen(viewModel: LedgerViewModel) {
    val context = LocalContext.current
    val contentResolver = context.contentResolver
    val activity = context as? Activity
    val homeState by viewModel.homeUiState.collectAsState()
    val categories by viewModel.categoriesUiState.collectAsState()
    val oneDriveState by viewModel.oneDriveSyncState.collectAsState()
    val webDavState by viewModel.webDavSyncState.collectAsState()
    var budget by remember { mutableStateOf("") }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showCategoryEditor by remember { mutableStateOf(false) }
    var showDeveloperData by remember { mutableStateOf(false) }
    var pendingCategorySave by remember { mutableStateOf<PendingCategorySave?>(null) }
    var backupStatus by remember { mutableStateOf("选择要备份或恢复的数据块，再选择文件位置。") }
    var resultDialogMessage by remember { mutableStateOf<String?>(null) }
    var protectedAction by remember { mutableStateOf<ProtectedAction?>(null) }
    var changePasswordVisible by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var manualBackupExpanded by remember { mutableStateOf(false) }
    var backupRangeExpanded by remember { mutableStateOf(false) }
    var restoreRangeExpanded by remember { mutableStateOf(false) }
    var backupCategories by remember { mutableStateOf(true) }
    var backupBudget by remember { mutableStateOf(true) }
    var backupTransactions by remember { mutableStateOf(true) }
    var backupChat by remember { mutableStateOf(true) }
    var backupPreferences by remember { mutableStateOf(true) }
    var restoreCategories by remember { mutableStateOf(false) } // 默认不覆盖本地分类，防止丢失用户编辑
    var restoreBudget by remember { mutableStateOf(true) }
    var restoreTransactions by remember { mutableStateOf(true) }
    var restoreChat by remember { mutableStateOf(true) }
    var restorePreferences by remember { mutableStateOf(true) }
    var pendingExport by remember { mutableStateOf<PendingExport?>(null) }
    var webDavExpanded by remember { mutableStateOf(false) }
    var webDavBaseUrl by remember { mutableStateOf(JIANGUOYUN_DAV_URL) }
    var webDavUsername by remember { mutableStateOf("") }
    var webDavPassword by remember { mutableStateOf("") }
    var webDavRemoteDir by remember { mutableStateOf("/LedgerAI/") }
    var webDavAutoBackup by remember { mutableStateOf(true) }
    var webDavBusy by remember { mutableStateOf(false) }
    var categoryColorChoices by remember { mutableStateOf(categoryColorPresets) }
    var pendingConflictAction by remember { mutableStateOf<((keepLocal: Boolean) -> Unit)?>(null) }
    val selectedBackupSections = buildSet {
        if (backupCategories) add(BackupSection.Categories)
        if (backupBudget) add(BackupSection.Budget)
        if (backupTransactions) add(BackupSection.Transactions)
        if (backupChat) add(BackupSection.Chat)
        if (backupPreferences) add(BackupSection.Preferences)
    }
    val selectedRestoreSections = buildSet {
        if (restoreCategories) add(BackupSection.Categories)
        if (restoreBudget) add(BackupSection.Budget)
        if (restoreTransactions) add(BackupSection.Transactions)
        if (restoreChat) add(BackupSection.Chat)
        if (restorePreferences) add(BackupSection.Preferences)
    }
    fun protectRestore(preview: BackupPreview) {
        val options = BackupImportOptions(
            replaceSettings = restoreCategories || restorePreferences,
            replaceBudget = restoreBudget || restorePreferences,
            replaceTransactions = restoreTransactions,
            replaceChat = restoreChat,
        )
        val executeRestore: () -> Unit = {
            if (preview.rawJson != null) {
                viewModel.restoreBackupPreview(preview, options) { backupStatus = it }
            } else {
                viewModel.restoreBackupFromUri(
                    contentResolver = contentResolver,
                    uri = preview.uri,
                    options = options,
                ) { backupStatus = it }
            }
        }
        // 云端全量恢复时先检测冲突
        if (restoreTransactions && restoreChat && restoreCategories && restoreBudget && restorePreferences
            && preview.rawJson != null) {
            viewModel.detectWebDavConflict { conflict ->
                if (conflict != null && conflict.hasConflict) {
                    resultDialogMessage = "云端与本地数据存在冲突：\n${conflict.localSummary}\n${conflict.remoteSummary}"
                    pendingConflictAction = { keepLocal ->
                        if (keepLocal) {
                            backupStatus = "已取消云端恢复，本地数据不变。"
                        } else {
                            backupStatus = "正在用云端数据覆盖本地..."
                            executeRestore()
                        }
                        resultDialogMessage = null
                        pendingConflictAction = null
                    }
                } else {
                    protectedAction = ProtectedAction(
                        title = "输入二级密码",
                        message = restorePasswordMessage(preview, selectedRestoreSections),
                        confirmLabel = "恢复",
                        action = executeRestore,
                    )
                }
            }
        } else {
            protectedAction = ProtectedAction(
                title = "输入二级密码",
                message = restorePasswordMessage(preview, selectedRestoreSections),
                confirmLabel = "恢复",
                action = executeRestore,
            )
        }
    }
    LaunchedEffect(Unit) {
        viewModel.refreshSyncState()
    }
    LaunchedEffect(webDavState.baseUrl, webDavState.username, webDavState.remoteDir, webDavState.autoBackup) {
        if (webDavBaseUrl.isBlank()) webDavBaseUrl = webDavState.baseUrl
        if (webDavUsername.isBlank()) webDavUsername = webDavState.username
        if (webDavRemoteDir == "/LedgerAI/") webDavRemoteDir = webDavState.remoteDir
        webDavAutoBackup = webDavState.autoBackup
    }
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val export = pendingExport
        pendingExport = null
        if (uri == null) {
            backupStatus = "已取消导出。"
            return@rememberLauncherForActivityResult
        }
        when (export) {
            PendingExport.BackupJson -> viewModel.exportBackupToUri(contentResolver, uri, selectedBackupSections) { backupStatus = it }
            PendingExport.TransactionsExcel -> viewModel.exportTransactionsExcelToUri(contentResolver, uri) { backupStatus = it }
            null -> Unit
        }
    }
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) {
            backupStatus = "已取消恢复。"
            return@rememberLauncherForActivityResult
        }
        viewModel.previewBackupFromUri(contentResolver, uri) { preview, error ->
            if (preview != null) {
                protectRestore(preview)
                backupStatus = "已读取备份，请输入二级密码恢复。"
            } else {
                backupStatus = error ?: "备份读取失败。"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        LedgerTopBar(
            title = "设置",
            navigationIcon = null,
            navigationDescription = null,
            actionIcon = Icons.Outlined.Add,
            actionDescription = "新增分类",
            onNavigationClick = {},
            onActionClick = {
                editingCategory = null
                showCategoryEditor = true
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 20.dp, top = 8.dp, end = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        GlassCard {
            Column(Modifier.padding(SettingsCardPadding), verticalArrangement = Arrangement.spacedBy(SettingsCardGap)) {
                SectionTitle("月预算", formatMoney(homeState.budget.amountCents))
                SoftOutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it },
                    label = "新的月预算金额",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                DialogActionButton(
                    text = "保存预算",
                    filled = true,
                    onClick = {
                        viewModel.setMonthlyBudget(budget)
                        budget = ""
                    },
                    enabled = budget.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(SettingsButtonHeight),
                )
            }
        }
        GlassCard {
            Column(
                Modifier.padding(SettingsCardPadding),
                verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
            ) {
                SettingsExpandableHeader(
                    title = "分类管理",
                    subtitle = "${categories.size} 个",
                    expanded = categoryExpanded,
                    collapsedLabel = "展开",
                    onClick = { categoryExpanded = !categoryExpanded },
                )
                SettingsExpandableContent(visible = categoryExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        categories.groupBy { it.type }.forEach { (type, items) ->
                            val sortedItems = items.sortedWith(
                                compareBy<Category> { it.isSystemUncategorized() }
                                    .thenByDescending { it.priority }
                                    .thenBy { it.sortOrder }
                                    .thenBy { it.name },
                            )
                            SettingsGroupTitle(type)
                            sortedItems.forEach { category ->
                                CategoryRow(
                                    category = category,
                                    onEdit = {
                                        if (!category.isSystemUncategorized()) {
                                            editingCategory = category
                                            showCategoryEditor = true
                                        }
                                    },
                                    onDelete = {
                                        if (!category.isSystemUncategorized()) {
                                            protectedAction = ProtectedAction(
                                                title = "输入二级密码",
                                                message = "确认后会删除「${category.name}」并重新整理相关账单分类。",
                                                confirmLabel = "删除",
                                            ) {
                                                viewModel.deleteCategory(category)
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        DialogActionButton(
                            text = "新增分类",
                            filled = true,
                            onClick = {
                                editingCategory = null
                                showCategoryEditor = true
                            },
                            modifier = Modifier.fillMaxWidth().height(SettingsButtonHeight),
                        )
                    }
                }
            }
        }
        GlassCard {
            Column(Modifier.padding(SettingsCardPadding), verticalArrangement = Arrangement.spacedBy(SettingsCardGap)) {
                SectionTitle("数据同步")
                Text(
                    backupStatus,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                CloudSectionHeader(
                    title = "坚果云同步",
                    subtitle = if (webDavState.configured) webDavState.username else webDavState.message,
                    expanded = if (webDavState.configured) false else webDavExpanded,
                    collapsedLabel = if (webDavState.configured) "账号" else "配置",
                    onClick = { if (!webDavState.configured) webDavExpanded = !webDavExpanded },
                )
                if (webDavState.configured) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FixedSectionChip(
                                text = if (webDavState.autoBackup) "自动备份已开" else "自动备份已关",
                                selected = webDavState.autoBackup,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val next = !webDavState.autoBackup
                                    webDavBusy = true
                                    viewModel.setWebDavAutoBackup(next) { message ->
                                        webDavBusy = false
                                        backupStatus = if (next) "自动备份已开启。" else "自动备份已关闭。"
                                        resultDialogMessage = "$backupStatus\n$message"
                                    }
                                },
                            )
                            DialogActionButton(
                                text = "退出",
                                destructive = true,
                                modifier = Modifier.weight(1f).height(SettingsButtonHeight),
                                enabled = !webDavBusy,
                                onClick = {
                                    viewModel.clearWebDavConfig {
                                        backupStatus = it
                                        resultDialogMessage = it
                                        webDavBaseUrl = JIANGUOYUN_DAV_URL
                                        webDavUsername = ""
                                        webDavPassword = ""
                                        webDavRemoteDir = "/LedgerAI/"
                                        webDavAutoBackup = true
                                        webDavExpanded = false
                                    }
                                },
                            )
                        }
                    }
                }
                SettingsExpandableContent(visible = webDavExpanded && !webDavState.configured) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftOutlinedTextField(
                            value = webDavBaseUrl,
                            onValueChange = { webDavBaseUrl = it },
                            label = "坚果云 WebDAV 地址",
                            contentHorizontalPadding = 16.dp,
                        )
                        SoftOutlinedTextField(
                            value = webDavUsername,
                            onValueChange = { webDavUsername = it },
                            label = "用户名",
                            contentHorizontalPadding = 16.dp,
                        )
	                        SoftOutlinedTextField(
	                            value = webDavPassword,
	                            onValueChange = { webDavPassword = it },
	                            label = "应用密码",
	                            contentHorizontalPadding = 16.dp,
	                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
	                            visualTransformation = PasswordVisualTransformation(),
	                        )
                        SoftOutlinedTextField(
                            value = webDavRemoteDir,
                            onValueChange = { webDavRemoteDir = it },
                            label = "远程目录，默认 /LedgerAI/",
                            contentHorizontalPadding = 16.dp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FixedSectionChip(
                                text = "自动备份",
                                selected = webDavAutoBackup,
                                modifier = Modifier.weight(1f),
                                onClick = { webDavAutoBackup = !webDavAutoBackup },
                            )
                            DialogActionButton(
                                text = "保存并测试",
	                                filled = true,
	                                modifier = Modifier.weight(1f).height(SettingsButtonHeight),
	                                enabled = !webDavBusy,
	                                onClick = {
	                                    webDavBusy = true
	                                    viewModel.saveAndTestWebDavConfig(
	                                        baseUrl = webDavBaseUrl,
	                                        username = webDavUsername,
	                                        password = webDavPassword,
	                                        remoteDir = webDavRemoteDir,
	                                        autoBackup = webDavAutoBackup,
	                                    ) { message, success ->
	                                        backupStatus = message
                                            resultDialogMessage = message
	                                        webDavBusy = false
                                            if (success) {
                                                webDavPassword = ""
                                                webDavExpanded = false
                                            }
	                                    }
	                                },
	                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            DialogActionButton(
	                                text = "测试连接",
	                                modifier = Modifier.weight(1f).height(SettingsButtonHeight),
	                                enabled = !webDavBusy && webDavUsername.isNotBlank() && webDavPassword.isNotBlank(),
	                                onClick = {
	                                    webDavBusy = true
	                                    viewModel.saveAndTestWebDavConfig(
	                                        baseUrl = webDavBaseUrl,
	                                        username = webDavUsername,
	                                        password = webDavPassword,
	                                        remoteDir = webDavRemoteDir,
	                                        autoBackup = webDavAutoBackup,
	                                    ) { message, success ->
	                                        backupStatus = message
                                            resultDialogMessage = message
	                                        webDavBusy = false
                                            if (success) {
                                                webDavPassword = ""
                                                webDavExpanded = false
                                            }
	                                    }
	                                },
	                            )
                            DialogActionButton(
                                text = "清空配置",
                                destructive = true,
                                modifier = Modifier.weight(1f).height(SettingsButtonHeight),
                                enabled = webDavState.configured,
                                onClick = {
                                    viewModel.clearWebDavConfig {
                                        backupStatus = it
                                        resultDialogMessage = it
                                        webDavBaseUrl = JIANGUOYUN_DAV_URL
                                        webDavUsername = ""
                                        webDavPassword = ""
                                        webDavRemoteDir = "/LedgerAI/"
                                        webDavAutoBackup = true
                                    }
                                },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DialogActionButton(
                        text = "上传",
                        filled = true,
                        modifier = Modifier.weight(1f).height(SettingsButtonHeight),
                        enabled = webDavState.canUpload && selectedBackupSections.isNotEmpty(),
                        onClick = {
                            viewModel.uploadWebDavBackup(selectedBackupSections) {
                                backupStatus = it
                                resultDialogMessage = it
                            }
                        },
                    )
                    DialogActionButton(
                        text = "恢复",
                        destructive = true,
                        modifier = Modifier.weight(1f).height(SettingsButtonHeight),
	                        enabled = webDavState.canDownload && selectedRestoreSections.isNotEmpty(),
	                        onClick = {
	                            viewModel.previewWebDavBackup { preview, error ->
                                    if (preview != null) {
                                        protectRestore(preview)
                                        backupStatus = "已读取坚果云备份，请输入二级密码恢复。"
                                    } else {
                                        val message = error ?: "读取坚果云备份失败。"
                                        backupStatus = message
                                        resultDialogMessage = message
                                    }
                            }
                        },
                    )
                }
                SettingsExpandableHeader(
                    title = "手动备份与恢复",
                    subtitle = "导出 Excel、导出备份或从文件恢复",
                    expanded = manualBackupExpanded,
                    collapsedLabel = "展开",
                    onClick = { manualBackupExpanded = !manualBackupExpanded },
                )
                SettingsExpandableContent(visible = manualBackupExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(SettingsCardGap)) {
                        SectionSelectorHeader(
                            title = "备份范围",
                            subtitle = selectedBackupSections.sectionLabels(),
                            expanded = backupRangeExpanded,
                            allSelected = selectedBackupSections.size == BackupSection.entries.size,
                            onHeaderClick = { backupRangeExpanded = !backupRangeExpanded },
                            onToggleAll = {
                                val selectAll = selectedBackupSections.size != BackupSection.entries.size
                                backupCategories = selectAll
                                backupBudget = selectAll
                                backupTransactions = selectAll
                                backupChat = selectAll
                                backupPreferences = selectAll
                            },
                        )
                        SettingsExpandableContent(visible = backupRangeExpanded) {
                            BackupSectionChips(
                                categories = backupCategories,
                                budget = backupBudget,
                                transactions = backupTransactions,
                                chat = backupChat,
                                preferences = backupPreferences,
                                onCategories = { backupCategories = !backupCategories },
                                onBudget = { backupBudget = !backupBudget },
                                onTransactions = { backupTransactions = !backupTransactions },
                                onChat = { backupChat = !backupChat },
                                onPreferences = { backupPreferences = !backupPreferences },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            DialogActionButton(
                                text = "导出备份",
                                filled = true,
                                modifier = Modifier.weight(1f).height(SettingsButtonHeight),
                                enabled = selectedBackupSections.isNotEmpty(),
                                onClick = {
                                    pendingExport = PendingExport.BackupJson
                                    createDocumentLauncher.launch(defaultBackupFileName("ledgerai-full-backup", "json"))
                                },
                            )
                            DialogActionButton(
                                text = "导出 Excel",
                                modifier = Modifier.weight(1f).height(SettingsButtonHeight),
                                onClick = {
                                    pendingExport = PendingExport.TransactionsExcel
                                    createDocumentLauncher.launch(defaultBackupFileName("ledgerai-bills", "xlsx"))
                                },
                            )
                        }
                        SectionSelectorHeader(
                            title = "恢复范围",
                            subtitle = selectedRestoreSections.sectionLabels(),
                            expanded = restoreRangeExpanded,
                            allSelected = selectedRestoreSections.size == BackupSection.entries.size,
                            onHeaderClick = { restoreRangeExpanded = !restoreRangeExpanded },
                            onToggleAll = {
                                val selectAll = selectedRestoreSections.size != BackupSection.entries.size
                                restoreCategories = selectAll
                                restoreBudget = selectAll
                                restoreTransactions = selectAll
                                restoreChat = selectAll
                                restorePreferences = selectAll
                            },
                        )
                        SettingsExpandableContent(visible = restoreRangeExpanded) {
                            BackupSectionChips(
                                categories = restoreCategories,
                                budget = restoreBudget,
                                transactions = restoreTransactions,
                                chat = restoreChat,
                                preferences = restorePreferences,
                                onCategories = { restoreCategories = !restoreCategories },
                                onBudget = { restoreBudget = !restoreBudget },
                                onTransactions = { restoreTransactions = !restoreTransactions },
                                onChat = { restoreChat = !restoreChat },
                                onPreferences = { restorePreferences = !restorePreferences },
                            )
                        }
                        DialogActionButton(
                            text = "选择备份文件恢复",
                            destructive = true,
                            modifier = Modifier.fillMaxWidth().height(SettingsButtonHeight),
                            enabled = selectedRestoreSections.isNotEmpty(),
                            onClick = {
                                openDocumentLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/*"))
                            },
                        )
                    }
                }
                CloudSectionHeader(
	                    title = "OneDrive",
	                    subtitle = oneDriveState.accountName?.let { "已登录：$it" } ?: oneDriveState.message,
	                    expanded = false,
	                    onClick = {},
	                )
	                if (oneDriveState.signedIn) {
	                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
	                        DialogActionButton(
	                            text = "上传 OneDrive",
                            filled = true,
                            modifier = Modifier.weight(1f).height(SettingsButtonHeight),
                            enabled = selectedBackupSections.isNotEmpty(),
                            onClick = {
                                viewModel.uploadOneDriveBackup(selectedBackupSections) {
                                    backupStatus = it
                                    resultDialogMessage = it
                                }
                            },
                        )
                        DialogActionButton(
                            text = "OneDrive 恢复",
                            destructive = true,
                            modifier = Modifier.weight(1f).height(SettingsButtonHeight),
                            enabled = selectedRestoreSections.isNotEmpty(),
                            onClick = {
                                viewModel.previewOneDriveBackup { preview, error ->
                                    if (preview != null) {
                                        protectRestore(preview)
                                        backupStatus = "已读取 OneDrive 备份，请输入二级密码恢复。"
                                    } else {
                                        val message = error ?: "读取 OneDrive 备份失败。"
                                        backupStatus = message
                                        resultDialogMessage = message
                                    }
	                                }
	                            },
	                        )
	                        DialogActionButton(
	                            text = "退出",
	                            destructive = true,
	                            modifier = Modifier.weight(1f).height(SettingsButtonHeight),
	                            onClick = {
                                    viewModel.signOutOneDrive {
                                        backupStatus = it
                                        resultDialogMessage = it
                                    }
                                },
	                        )
	                    }
	                } else if (oneDriveState.configured) {
                    DialogActionButton(
                        text = "登录 OneDrive",
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        onClick = {
                            val currentActivity = activity
                            if (currentActivity == null) {
                                backupStatus = "无法打开 OneDrive 登录窗口。"
                                resultDialogMessage = backupStatus
                            } else {
                                viewModel.signInOneDrive(currentActivity) {
                                    backupStatus = it
                                    resultDialogMessage = it
                                }
                            }
                        },
                    )
                }
            }
        }
        GlassCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("本地数据")
                Text("开发工具只用于调试演示数据；真实备份请使用上方的数据备份与恢复。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                DialogActionButton(
                    text = "开发数据工具",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showDeveloperData = !showDeveloperData },
                )
                if (showDeveloperData) {
                    Text("仅用于本地调试和演示，不建议日常使用。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    DialogActionButton(
                        text = "重建演示账本",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            protectedAction = ProtectedAction(
                                title = "输入二级密码",
                                message = "确认后会先重置当前账单，再写入演示账本。",
                                confirmLabel = "重建",
                                destructive = false,
                            ) {
                                viewModel.seedDemoData()
                            }
                        },
                    )
                    DialogActionButton(
                        text = "重置本机账本",
                        destructive = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            protectedAction = ProtectedAction(
                                title = "输入二级密码",
                                message = "确认后会移除本机所有账单记录。",
                                confirmLabel = "重置",
                            ) {
                                viewModel.clearAll()
                            }
                        },
                    )
            }
        }
    }
        GlassCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("安全")
                Text("危险操作需要二级密码。默认密码为 0000，可在这里修改。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                DialogActionButton(
                    text = "修改二级密码",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { changePasswordVisible = true },
                )
            }
        }
        GlassCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("关于")
                Text("LedgerAI 0.1.0")
                Text("离线个人记账，参考柔和卡片与聊天式记账体验设计。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box(Modifier.height(92.dp))
        }
    }

    resultDialogMessage?.let { message ->
        GlassAlertDialog(
            onDismissRequest = { resultDialogMessage = null },
            title = { Text("操作结果") },
            text = { Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                DialogActionButton(text = "知道了", filled = true, onClick = { resultDialogMessage = null })
            },
        )
    }

    // 云端冲突处理对话框
    pendingConflictAction?.let { onChoice ->
        GlassAlertDialog(
            onDismissRequest = { pendingConflictAction = null; resultDialogMessage = null },
            title = { Text("同步冲突", fontWeight = FontWeight.Bold) },
            text = { Text("云端与本地数据存在冲突，请选择保留哪一边的数据：\n\n${resultDialogMessage ?: ""}") },
            confirmButton = {
                DialogActionButton(
                    text = "保留云端",
                    destructive = true,
                    filled = true,
                    onClick = { onChoice(false) },
                )
            },
            dismissButton = {
                DialogActionButton(
                    text = "保留本地",
                    onClick = { onChoice(true) },
                )
            },
        )
    }

    if (showCategoryEditor) {
        CategoryEditorDialog(
            category = editingCategory,
            colorPresets = categoryColorChoices,
            onColorPresetsChange = { categoryColorChoices = it },
            onDismiss = { showCategoryEditor = false },
            onSave = { name, type, keywords, priority, icon, color ->
                pendingCategorySave = PendingCategorySave(
                    editingId = editingCategory?.id,
                    name = name,
                    type = type,
                    keywords = keywords,
                    priority = priority,
                    icon = icon,
                    color = color,
                )
                showCategoryEditor = false
            },
        )
    }

    pendingCategorySave?.let { pending ->
        GlassAlertDialog(
            onDismissRequest = { pendingCategorySave = null },
            title = { Text(if (pending.editingId == null) "确认新增分类？" else "确认保存分类？") },
            text = {
                Text(
                    if (pending.editingId == null) {
                        "新增分类后，系统会按当前关键词和优先级重新整理账单分类。"
                    } else {
                        "保存后，所有账单都会按新的分类名称、关键词和优先级重新整理。"
                    },
                )
            },
            confirmButton = {
                DialogActionButton(
                    text = "确认保存",
                    filled = true,
                    onClick = {
                        viewModel.saveCategory(
                            pending.name,
                            pending.type,
                            pending.editingId,
                            pending.keywords,
                            pending.priority,
                            pending.icon,
                            pending.color,
                        )
                        pendingCategorySave = null
                    },
                )
            },
            dismissButton = {
                DialogActionButton(text = "取消", onClick = { pendingCategorySave = null })
            },
        )
    }

    protectedAction?.let { action ->
        SecondaryPasswordDialog(
            title = action.title,
            message = action.message,
            confirmLabel = action.confirmLabel,
            destructive = action.destructive,
            onDismiss = { protectedAction = null },
            onVerify = viewModel::verifySecondaryPassword,
            onConfirmed = {
                action.action()
                protectedAction = null
            },
        )
    }

    if (changePasswordVisible) {
        ChangeSecondaryPasswordDialog(
            onDismiss = { changePasswordVisible = false },
            onVerify = viewModel::verifySecondaryPassword,
            onSave = { newPassword, onResult ->
                viewModel.setSecondaryPassword(newPassword) { message ->
                    backupStatus = message
                    onResult(message)
                    if (!message.contains("至少")) changePasswordVisible = false
                }
            },
        )
    }
}

@Composable
private fun SettingsGroupTitle(type: TransactionType) {
    val tone = if (type == TransactionType.EXPENSE) Blush else IncomeColor
    Text(
        text = if (type == TransactionType.EXPENSE) "支出分类" else "收入分类",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = tone,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun BackupSectionChips(
    categories: Boolean,
    budget: Boolean,
    transactions: Boolean,
    chat: Boolean,
    preferences: Boolean,
    onCategories: () -> Unit,
    onBudget: () -> Unit,
    onTransactions: () -> Unit,
    onChat: () -> Unit,
    onPreferences: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FixedSectionChip("分类", categories, Modifier.weight(1f), onCategories)
            FixedSectionChip("预算", budget, Modifier.weight(1f), onBudget)
            FixedSectionChip("账单", transactions, Modifier.weight(1f), onTransactions)
            FixedSectionChip("聊天", chat, Modifier.weight(1f), onChat)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FixedSectionChip("偏好", preferences, Modifier.weight(1f), onPreferences)
            Box(Modifier.weight(1f))
            Box(Modifier.weight(1f))
            Box(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SectionSelectorHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    allSelected: Boolean,
    onHeaderClick: () -> Unit,
    onToggleAll: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onHeaderClick)
            .padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            modifier = Modifier
                .height(30.dp)
                .width(58.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    if (expanded) "收起" else "范围",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
        Surface(
            modifier = Modifier
                .height(30.dp)
                .width(58.dp)
                .softClickable(shape = MaterialTheme.shapes.medium, onClick = onToggleAll),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.20f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    if (allSelected) "清空" else "全选",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CloudSectionHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    collapsedLabel: String = "配置",
    onClick: () -> Unit,
) = SettingsExpandableHeader(
    title = title,
    subtitle = subtitle,
    expanded = expanded,
    collapsedLabel = collapsedLabel,
    onClick = onClick,
)

@Composable
private fun SettingsExpandableContent(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(120, easing = LedgerMotion.StandardEasing)),
        exit = fadeOut(animationSpec = tween(90, easing = LedgerMotion.StandardEasing)),
    ) {
        content()
    }
}

@Composable
private fun SettingsExpandableHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    collapsedLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(MaterialTheme.shapes.medium)
            .softClickable(shape = MaterialTheme.shapes.medium) { onClick() }
            .padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                title,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            modifier = Modifier
                .height(30.dp)
                .width(62.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 7.dp),
            ) {
                Text(
                    if (expanded) "收起" else collapsedLabel,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SecondaryPasswordDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean,
    onDismiss: () -> Unit,
    onVerify: (String, (Boolean) -> Unit) -> Unit,
    onConfirmed: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SoftOutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                    },
                    label = "二级密码",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    isError = error != null,
                    supportingText = error?.let { text -> { Text(text, color = Blush, style = MaterialTheme.typography.bodySmall) } },
                )
            }
        },
        confirmButton = {
            DialogActionButton(
                text = confirmLabel,
                destructive = destructive,
                filled = true,
                enabled = password.isNotBlank(),
                onClick = {
                    onVerify(password) { ok ->
                        if (ok) onConfirmed() else error = "二级密码不正确。"
                    }
                },
            )
        },
        dismissButton = {
            DialogActionButton(text = "取消", onClick = onDismiss)
        },
    )
}

@Composable
private fun ChangeSecondaryPasswordDialog(
    onDismiss: () -> Unit,
    onVerify: (String, (Boolean) -> Unit) -> Unit,
    onSave: (String, (String) -> Unit) -> Unit,
) {
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改二级密码") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftOutlinedTextField(
                    value = oldPassword,
                    onValueChange = {
                        oldPassword = it
                        message = null
                    },
                    label = "当前二级密码",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                )
                SoftOutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        message = null
                    },
                    label = "新二级密码",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                )
                SoftOutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        message = null
                    },
                    label = "再次输入新密码",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                )
                message?.let {
                    Text(it, color = if (it.contains("已更新")) MaterialTheme.colorScheme.primary else Blush, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            DialogActionButton(
                text = "保存",
                filled = true,
                enabled = oldPassword.isNotBlank() && newPassword.isNotBlank() && confirmPassword.isNotBlank(),
                onClick = {
                    if (newPassword != confirmPassword) {
                        message = "两次输入的新密码不一致。"
                        return@DialogActionButton
                    }
                    onVerify(oldPassword) { ok ->
                        if (!ok) {
                            message = "当前二级密码不正确。"
                        } else {
                            onSave(newPassword) { result -> message = result }
                        }
                    }
                },
            )
        },
        dismissButton = {
            DialogActionButton(text = "取消", onClick = onDismiss)
        },
    )
}

@Composable
private fun FixedSectionChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier
            .height(44.dp)
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.18f),
        contentColor = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, if (selected) accent.copy(alpha = 0.46f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
                Box(Modifier.width(4.dp))
            }
            Text(
                text = text,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun defaultBackupFileName(prefix: String, extension: String): String =
    "$prefix-${backupFileNameFormatter.format(Instant.now())}.$extension"

private fun restorePasswordMessage(preview: BackupPreview, selectedSections: Set<BackupSection>): String =
    buildString {
        append("文件：${preview.fileName}\n")
        append("包含：${preview.includedSections.sectionLabels()}\n")
        append("本次恢复：${selectedSections.sectionLabels()}\n")
        append("内容：分类 ${preview.summary.categoryCount} 个，账单 ${preview.summary.transactionCount} 条，聊天 ${preview.summary.chatMessageCount} 条。")
    }

private fun Set<BackupSection>.sectionLabels(): String =
    if (isEmpty()) {
        "未选择"
    } else {
        sortedBy { it.ordinal }.joinToString("、") { it.label }
    }

@Composable
private fun CategoryRow(
    category: Category,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val typeTone = if (category.type == TransactionType.EXPENSE) Blush else IncomeColor
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(category.color).copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(category.icon.ifBlank { category.name.take(1) })
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                category.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = typeTone,
            )
            Text(
                buildString {
                    append(if (category.isDefault) "默认分类" else "自定义分类")
                    append(" · 优先级 ${category.priority}")
                    if (category.keywords.isNotEmpty()) append(" · ${category.keywords.size} 个关键词")
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (!category.isSystemUncategorized()) {
            SoftIconButton(
                Icons.Outlined.Edit,
                contentDescription = "编辑分类",
                size = 42.dp,
                iconSize = 20.dp,
                containerColor = typeTone.copy(alpha = 0.08f),
                contentColor = typeTone.copy(alpha = 0.86f),
                onClick = onEdit,
            )
            SoftIconButton(
                Icons.Outlined.Delete,
                contentDescription = "删除分类",
                size = 42.dp,
                iconSize = 20.dp,
                containerColor = Blush.copy(alpha = 0.10f),
                contentColor = Blush,
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun CategoryEditorDialog(
    category: Category?,
    colorPresets: List<Long>,
    onColorPresetsChange: (List<Long>) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, TransactionType, List<String>, Int, String, Long?) -> Unit,
) {
    var name by remember(category) { mutableStateOf(category?.name.orEmpty()) }
    var type by remember(category) { mutableStateOf(category?.type ?: TransactionType.EXPENSE) }
    var iconText by remember(category) { mutableStateOf(category?.icon.orEmpty()) }
    var selectedColor by remember(category) { mutableStateOf(category?.color ?: categoryColorPresets.first()) }
    var colorStrength by remember(category) { mutableStateOf(0.55f) }
    var showCustomColor by remember(category) { mutableStateOf(false) }
    var showStyleEditor by remember(category) { mutableStateOf(false) }
    var colorText by remember(category) { mutableStateOf(category?.color?.let { "#%06X".format(it and 0xFFFFFF) }.orEmpty()) }
    var customColor by remember(category) { mutableStateOf(category?.color ?: categoryColorPresets.first()) }
    var editablePresets by remember(category, colorPresets) { mutableStateOf(colorPresets) }
    var styleEntryPresets by remember(category, colorPresets) { mutableStateOf(colorPresets) }
    var stagedCreatedPresets by remember(category) { mutableStateOf<List<Long>>(emptyList()) }
    var pendingPresetDelete by remember(category) { mutableStateOf<Long?>(null) }
    var keywordsText by remember(category) { mutableStateOf(category?.keywords.orEmpty().joinToString("，")) }
    var priorityText by remember(category) { mutableStateOf((category?.priority ?: 50).toString()) }
    val parsedColor = parseCategoryColor(colorText)
    val adjustedColor = adjustCategoryColor(selectedColor, colorStrength)
    val colorToSave = adjustedColor
    val typeTone by animateColorAsState(
        targetValue = categoryTone(type),
        animationSpec = tween(220, easing = LedgerMotion.StandardEasing),
        label = "categoryEditorTone",
    )
    val feedback = LocalLedgerFeedback.current
    val localView = LocalView.current

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (category == null) "新增分类" else "编辑分类") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftChoiceChip(
                        text = "支出",
                        selected = type == TransactionType.EXPENSE,
                        onClick = {
                            type = TransactionType.EXPENSE
                            feedback?.perform(localView, LedgerFeedbackKind.Select)
                        },
                    )
                    SoftChoiceChip(
                        text = "收入",
                        selected = type == TransactionType.INCOME,
                        onClick = {
                            type = TransactionType.INCOME
                            feedback?.perform(localView, LedgerFeedbackKind.Select)
                        },
                    )
                }
                SoftOutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "分类名称",
                )
                CategoryStylePreview(
                    name = name.ifBlank { "新分类" },
                    icon = iconText,
                    color = Color(colorToSave ?: adjustedColor),
                    tone = typeTone,
                    onClick = {
                        styleEntryPresets = editablePresets
                        stagedCreatedPresets = emptyList()
                        showStyleEditor = true
                    },
                )
                PriorityEditor(
                    priorityText = priorityText,
                    onPriorityChange = { priorityText = it },
                    tone = typeTone,
                )
                KeywordEditor(
                    keywords = parseKeywords(keywordsText),
                    onKeywordsChange = { keywordsText = it.joinToString("，") },
                )
            }
        },
        confirmButton = {
            DialogActionButton(
                text = "保存",
                filled = true,
                onClick = {
                    onSave(
                        name,
                        type,
                        parseKeywords(keywordsText),
                        (priorityText.toIntOrNull() ?: 50).coerceIn(0, 100),
                        iconText.trim(),
                        colorToSave,
                    )
                },
                enabled = name.isNotBlank() && (!showCustomColor || colorText.isBlank() || parsedColor != null),
            )
        },
        dismissButton = {
            DialogActionButton(text = "取消", onClick = onDismiss)
        },
    )

    if (showStyleEditor) {
        CategoryStyleDialog(
            iconText = iconText,
            selectedColor = selectedColor,
            colorStrength = colorStrength,
            showCustomColor = showCustomColor,
            colorText = colorText,
            parsedColor = parsedColor,
            tone = typeTone,
            onIconChange = { iconText = it.take(4) },
            onColorSelected = {
                selectedColor = it
                showCustomColor = false
            },
            onCustomColorSelected = {
                customColor = it
                colorText = "#%06X".format(it and 0xFFFFFF)
            },
            onColorStrengthChange = {
                colorStrength = it
                feedback?.perform(localView, LedgerFeedbackKind.Select)
            },
            onCustomClick = {
                val next = if (showCustomColor) customColor else selectedColor
                customColor = next
                showCustomColor = true
                colorText = "#%06X".format(next and 0xFFFFFF)
                feedback?.perform(localView, LedgerFeedbackKind.Select)
            },
            onPresetDelete = { color ->
                feedback?.perform(localView, LedgerFeedbackKind.Select)
                pendingPresetDelete = color
            },
            onCreatePreset = {
                val next = customColor
                stagedCreatedPresets = (stagedCreatedPresets + next).distinct()
                editablePresets = (colorPresets + stagedCreatedPresets + next).distinct()
                selectedColor = next
                customColor = next
                showCustomColor = false
                colorText = "#%06X".format(next and 0xFFFFFF)
                feedback?.perform(localView, LedgerFeedbackKind.Confirm)
            },
            onCustomColorChange = { colorText = it.take(7) },
            onDone = {
                val currentColor = adjustCategoryColor(parsedColor ?: selectedColor, colorStrength)
                val committed = (colorPresets + stagedCreatedPresets + currentColor).distinct()
                editablePresets = committed
                onColorPresetsChange(committed)
                stagedCreatedPresets = emptyList()
                showCustomColor = false
                colorText = "#%06X".format(selectedColor and 0xFFFFFF)
                showStyleEditor = false
            },
            onDismiss = {
                editablePresets = styleEntryPresets
                stagedCreatedPresets = emptyList()
                showCustomColor = false
                colorText = "#%06X".format(selectedColor and 0xFFFFFF)
                showStyleEditor = false
            },
            presets = editablePresets,
        )
    }

    pendingPresetDelete?.let { color ->
        GlassAlertDialog(
            onDismissRequest = { pendingPresetDelete = null },
            title = { Text("删除这个颜色？") },
            text = {
                Text(
                    "删除后只会从当前颜色预设里移除，不会影响已经保存的分类颜色。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                DialogActionButton(
                    text = "删除",
                    destructive = true,
                    filled = true,
                    onClick = {
                        editablePresets = editablePresets - color
                        if (selectedColor == color) selectedColor = editablePresets.firstOrNull { it != color } ?: categoryColorPresets.first()
                        pendingPresetDelete = null
                    },
                )
            },
            dismissButton = {
                DialogActionButton(text = "取消", onClick = { pendingPresetDelete = null })
            },
        )
    }
}

@Composable
private fun CategoryStylePreview(
    name: String,
    icon: String,
    color: Color,
    tone: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(color.copy(alpha = 0.12f))
            .border(BorderStroke(1.dp, tone.copy(alpha = 0.24f)), MaterialTheme.shapes.large)
            .softClickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(icon.ifBlank { name.take(1) }, fontSize = MaterialTheme.typography.titleLarge.fontSize, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text("样式", fontWeight = FontWeight.SemiBold)
            Text(name, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Text("修改", color = tone, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CategoryStyleDialog(
    iconText: String,
    selectedColor: Long,
    colorStrength: Float,
    showCustomColor: Boolean,
    colorText: String,
    parsedColor: Long?,
    tone: Color,
    presets: List<Long>,
    onIconChange: (String) -> Unit,
    onColorSelected: (Long) -> Unit,
    onCustomColorSelected: (Long) -> Unit,
    onColorStrengthChange: (Float) -> Unit,
    onCustomClick: () -> Unit,
    onPresetDelete: (Long) -> Unit,
    onCreatePreset: () -> Unit,
    onCustomColorChange: (String) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val effectiveColor = Color(
        if (showCustomColor) {
            adjustCategoryColor(parsedColor ?: selectedColor, colorStrength)
        } else {
            adjustCategoryColor(selectedColor, colorStrength)
        },
    )
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分类样式", color = tone) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(effectiveColor.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(iconText.ifBlank { "🙂" }, fontSize = MaterialTheme.typography.titleLarge.fontSize)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(effectiveColor.copy(alpha = 0.08f))
                            .border(
                                BorderStroke(1.dp, effectiveColor.copy(alpha = 0.26f)),
                                MaterialTheme.shapes.medium,
                            )
                            .padding(2.dp),
                    ) {
                        SoftOutlinedTextField(
                            value = iconText,
                            onValueChange = onIconChange,
                            label = "表情",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                ColorPresetPicker(
                    presets = presets,
                    selectedColor = selectedColor,
                    customColor = parsedColor ?: selectedColor,
                    colorStrength = colorStrength,
                    showCustomColor = showCustomColor,
                    onColorSelected = onColorSelected,
                    onColorStrengthChange = onColorStrengthChange,
                    onCustomClick = onCustomClick,
                    onPresetDelete = onPresetDelete,
                    onCreatePreset = onCreatePreset,
                )
                if (showCustomColor) {
                    ColorWheelPicker(
                        color = parsedColor ?: selectedColor,
                        colorStrength = colorStrength,
                        onColorChange = onCustomColorSelected,
                    )
                }
            }
        },
        confirmButton = {
            DialogActionButton(text = "完成", filled = true, enabled = !showCustomColor || colorText.isBlank() || parsedColor != null, onClick = onDone)
        },
    )
}

private val categoryColorPresets = listOf(
    0xFF4A2F24,
    0xFF6A432F,
    0xFF8A5A35,
    0xFF9A6A3A,
    0xFFC08A5A,
    0xFFE0A678,
    0xFFEAB58B,
    0xFFF3C49F,
    0xFFF4CFAA,
    0xFFA7AAA6,
    0xFFE63824,
    0xFFF58A00,
    0xFFFFB81C,
    0xFF57C11E,
    0xFF5394F5,
    0xFF8C6BE8,
    0xFFE8669D,
    0xFFE78FA1,
    0xFFD8A45F,
    0xFF8DCDBB,
    0xFF91A8D0,
    0xFFE0B36A,
    0xFFE9A7B6,
    0xFFC8B28A,
    0xFFA8DCCF,
    0xFFB9A7E8,
    0xFFB8C2C8,
)

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
private fun ColorPresetPicker(
    presets: List<Long>,
    selectedColor: Long,
    customColor: Long,
    colorStrength: Float,
    showCustomColor: Boolean,
    onColorSelected: (Long) -> Unit,
    onColorStrengthChange: (Float) -> Unit,
    onCustomClick: () -> Unit,
    onPresetDelete: (Long) -> Unit,
    onCreatePreset: () -> Unit,
) {
    val viewConfiguration = LocalViewConfiguration.current
    val slowerLongPressConfiguration = remember(viewConfiguration) {
        object : ViewConfiguration by viewConfiguration {
            override val longPressTimeoutMillis: Long =
                (viewConfiguration.longPressTimeoutMillis * LedgerMotion.LONG_PRESS_TIMEOUT_MULTIPLIER).toLong()
        }
    }
    val baseColor = if (showCustomColor) customColor else selectedColor
    val adjustedColor = adjustCategoryColor(baseColor, colorStrength)
    val strongColor = Color(adjustCategoryColor(baseColor, 1f))
    val softColor = Color(adjustCategoryColor(baseColor, 0f))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("颜色", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CompositionLocalProvider(LocalViewConfiguration provides slowerLongPressConfiguration) {
                presets.forEach { color ->
                    val selected = selectedColor == color && !showCustomColor
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(color))
                            .border(
                                BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.36f)
                                    },
                                ),
                                CircleShape,
                            )
                            .combinedClickable(
                                onClick = { onColorSelected(color) },
                                onLongClick = { onPresetDelete(color) },
                            ),
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .softClickable(shape = CircleShape, onClick = onCustomClick),
                shape = CircleShape,
                color = if (showCustomColor) Color(adjustCategoryColor(customColor, colorStrength)) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, if (showCustomColor) Color.White.copy(alpha = 0.84f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "创建颜色",
                        tint = if (showCustomColor) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (showCustomColor) {
                Surface(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .softClickable(shape = CircleShape, onClick = onCreatePreset),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.76f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = "保存颜色",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(softColor, strongColor))),
                )
                Slider(
                    value = colorStrength,
                    onValueChange = onColorStrengthChange,
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
                )
            }
        }
        Text(
            "色彩强度 ${((colorStrength * 100).toInt())}% · 当前 #${(adjustedColor and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ColorWheelPicker(
    color: Long,
    colorStrength: Float,
    onColorChange: (Long) -> Unit,
) {
    val feedback = LocalLedgerFeedback.current
    val localView = LocalView.current
    val hsv = remember(color) { hsvFromColor(color) }
    var hue by remember(color) { mutableStateOf(hsv[0]) }
    var saturation by remember(color) { mutableStateOf(hsv[1].coerceAtLeast(0.18f)) }
    var lastHapticHue by remember { mutableStateOf(hue.roundToInt()) }
    val preview = adjustCategoryColor(hsvColor(hue, saturation, 0.92f), colorStrength)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(178.dp)
                    .clip(CircleShape)
                    .pointerInput(Unit) {
                        fun updateFromPosition(x: Float, y: Float) {
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val dx = x - centerX
                            val dy = y - centerY
                            val radius = min(centerX, centerY)
                            val distance = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtMost(radius)
                            val nextHue = ((atan2(dy, dx) * 180f / PI.toFloat()) + 360f) % 360f
                            val nextSaturation = (distance / radius).coerceIn(0.08f, 1f)
                            hue = nextHue
                            saturation = nextSaturation
                            if (kotlin.math.abs(nextHue.roundToInt() - lastHapticHue) >= 8) {
                                feedback?.perform(localView, LedgerFeedbackKind.Select)
                                lastHapticHue = nextHue.roundToInt()
                            }
                            onColorChange(hsvColor(nextHue, nextSaturation, 0.92f))
                        }
                        detectDragGestures(
                            onDragStart = { updateFromPosition(it.x, it.y) },
                            onDrag = { change, _ -> updateFromPosition(change.position.x, change.position.y) },
                        )
                    },
            ) {
                val radius = size.minDimension / 2f
                val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                for (degree in 0 until 360 step 2) {
                    drawArc(
                        color = Color(hsvColor(degree.toFloat(), 0.86f, 0.92f)),
                        startAngle = degree.toFloat(),
                        sweepAngle = 3f,
                        useCenter = true,
                        topLeft = androidx.compose.ui.geometry.Offset(center.x - radius, center.y - radius),
                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color.White, Color.Transparent), center = center, radius = radius),
                    radius = radius,
                    center = center,
                )
                val angle = hue * PI.toFloat() / 180f
                val markerRadius = radius * saturation
                val marker = androidx.compose.ui.geometry.Offset(
                    x = center.x + cos(angle) * markerRadius,
                    y = center.y + sin(angle) * markerRadius,
                )
                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = marker)
                drawCircle(color = Color(preview), radius = 6.dp.toPx(), center = marker)
                drawCircle(color = Color.Black.copy(alpha = 0.18f), radius = radius, center = center, style = Stroke(width = 1.dp.toPx()))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordEditor(
    keywords: List<String>,
    onKeywordsChange: (List<String>) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val addDraft = {
        val merged = (keywords + parseKeywords(draft)).map { it.trim() }.filter { it.isNotBlank() }.distinct()
        onKeywordsChange(merged)
        draft = ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("关键词", style = MaterialTheme.typography.labelLarge)
        if (keywords.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                keywords.forEach { keyword ->
                    AssistChip(
                        onClick = { onKeywordsChange(keywords - keyword) },
                        label = { Text(keyword) },
                        trailingIcon = {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "移除关键词",
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SoftOutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = "新增关键词",
                modifier = Modifier.weight(1f),
            )
            SoftIconButton(Icons.Outlined.Add, contentDescription = "添加关键词", enabled = draft.isNotBlank(), onClick = addDraft)
        }
        Text("可一次输入多个，用空格、逗号或顿号分隔。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PriorityEditor(
    priorityText: String,
    onPriorityChange: (String) -> Unit,
    tone: Color,
) {
    val priority = priorityText.toIntOrNull() ?: 50
    val feedback = LocalLedgerFeedback.current
    val localView = LocalView.current
    var lastFeedbackValue by remember { mutableStateOf(priority.coerceIn(0, 100)) }
    val setPriority = { value: Int ->
        val next = value.coerceIn(0, 100)
        if (kotlin.math.abs(next - lastFeedbackValue) >= 5) {
            feedback?.perform(localView, LedgerFeedbackKind.Select)
            lastFeedbackValue = next
        }
        onPriorityChange(next.toString())
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("匹配优先级", style = MaterialTheme.typography.labelLarge)
            Text(priority.coerceIn(0, 100).toString(), color = tone, fontWeight = FontWeight.SemiBold)
        }
        Box(modifier = Modifier.fillMaxWidth().height(42.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(tone.copy(alpha = 0.18f), tone.copy(alpha = 0.72f)))),
            )
            Slider(
                value = priority.coerceIn(0, 100).toFloat(),
                onValueChange = { setPriority(it.toInt()) },
                valueRange = 0f..100f,
                steps = 99,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SoftIconButton(Icons.Outlined.Remove, contentDescription = "降低优先级", onClick = { setPriority(priority - 1) })
            SoftIconButton(Icons.Outlined.Add, contentDescription = "提高优先级", onClick = { setPriority(priority + 1) })
        }
        Text(
            "数字越大越优先。家庭、伴侣应高于人情往来。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun parseKeywords(text: String): List<String> =
    text.split(Regex("[,，、\\s]+"))
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()

private fun categoryTone(type: TransactionType): Color =
    if (type == TransactionType.INCOME) IncomeColor else Blush

private fun adjustCategoryColor(baseColor: Long, strength: Float): Long {
    val base = Color(baseColor)
    val target = lerp(Color.White, base, 0.35f + strength.coerceIn(0f, 1f) * 0.65f)
    return target.toArgb().toLong() and 0xFFFFFFFF
}

private fun parseCategoryColor(text: String): Long? {
    val value = text.trim().removePrefix("#")
    if (value.isBlank()) return null
    if (!value.matches(Regex("[0-9a-fA-F]{6}"))) return null
    return 0xFF000000 or value.toLong(16)
}

private fun hsvColor(hue: Float, saturation: Float, value: Float): Long =
    android.graphics.Color.HSVToColor(
        floatArrayOf(
            hue.coerceIn(0f, 360f),
            saturation.coerceIn(0f, 1f),
            value.coerceIn(0f, 1f),
        ),
    ).toLong() and 0xFFFFFFFF

private fun hsvFromColor(color: Long): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toInt(), hsv)
    return hsv
}
