package com.ledgerai.feature.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ledgerai.core.designsystem.Blush
import com.ledgerai.core.designsystem.FrostedStroke
import com.ledgerai.core.designsystem.FrostedSurface
import com.ledgerai.core.designsystem.IncomeColor
import com.ledgerai.core.designsystem.MintLight
import com.ledgerai.core.designsystem.Muted
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.TransactionType
import com.ledgerai.core.ui.BudgetProgress
import com.ledgerai.core.ui.CategorySelectorGrid
import com.ledgerai.core.ui.DialogActionButton
import com.ledgerai.core.ui.EmptyState
import com.ledgerai.core.ui.GlassCard
import com.ledgerai.core.ui.GlassAlertDialog
import com.ledgerai.core.ui.LedgerFloatingButton
import com.ledgerai.core.ui.LedgerTopBar
import com.ledgerai.core.ui.MultiCategorySelectorGrid
import com.ledgerai.core.ui.NavigationBarColorEffect
import com.ledgerai.core.ui.SoftChoiceChip
import com.ledgerai.core.ui.SoftIconButton
import com.ledgerai.core.ui.SoftOutlinedTextField
import com.ledgerai.core.ui.SwipeableTransactionRow
import com.ledgerai.core.ui.TransactionCardSpacing
import com.ledgerai.core.ui.TransactionEditorSheet
import com.ledgerai.core.ui.TransactionRow
import com.ledgerai.core.ui.budgetStatusColor
import com.ledgerai.core.ui.formatMoney
import com.ledgerai.core.ui.formatWholeMoney
import com.ledgerai.core.ui.softClickable
import com.ledgerai.feature.transaction.LedgerViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: LedgerViewModel) {
    val state by viewModel.homeUiState.collectAsState()
    val categories by viewModel.categoriesUiState.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var deletingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var selectedSummary by remember { mutableStateOf<TransactionType?>(null) }
    var showAllActivity by remember { mutableStateOf(false) }
    var showRecentFilter by remember { mutableStateOf(false) }
    var recentActivityFilter by remember { mutableStateOf(ActivityFilterState()) }
    var recentPreviewFilter by remember { mutableStateOf<ActivityFilterState?>(null) }
    var allActivityFilter by remember { mutableStateOf(ActivityFilterState()) }
    var summaryActivityFilter by remember { mutableStateOf(ActivityFilterState()) }
    var showBudgetDetail by remember { mutableStateOf(false) }
    val activitySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    NavigationBarColorEffect(
        active = showAllActivity || selectedSummary != null,
        color = FrostedSurface,
    )
    val effectiveRecentFilter = recentPreviewFilter ?: recentActivityFilter
    val recentTransactions = remember(state.recentTransactions, effectiveRecentFilter) {
        val startOfRecent = LocalDate.now().minusDays(2)
        val recentThreeDays = state.recentTransactions.filter { transaction ->
            Instant.ofEpochMilli(transaction.occurredAtMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate() >= startOfRecent
        }
        effectiveRecentFilter.apply(
            recentThreeDays,
        )
    }

    Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            LedgerTopBar(
                title = state.month.format(DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.ENGLISH)),
                navigationIcon = Icons.Outlined.ChevronLeft,
                navigationDescription = "上一月",
                actionIcon = Icons.Outlined.ChevronRight,
                actionDescription = "下一月",
                onNavigationClick = viewModel::previousHomeMonth,
                onActionClick = viewModel::nextHomeMonth,
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 20.dp, top = 8.dp, end = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "daily-line") {
                    HomePanelCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        dailyLedgerLine(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                }
                item(key = "budget-card") {
                    val usageRatio = if (state.budget.amountCents <= 0) 0f else
                        (state.summary.expenseCents.toFloat() / state.budget.amountCents)
                    val usagePercent = "${(usageRatio * 100).toInt()}%"
                    val remainingCents = state.budget.amountCents - state.summary.expenseCents
                    val overBudget = remainingCents < 0
                    val statusColor = budgetStatusColor(state.summary.expenseCents, state.budget.amountCents)
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showBudgetDetail = true },
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("本月预算", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = statusColor.copy(alpha = 0.12f),
                                ) {
                                    Text(
                                        usagePercent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        color = statusColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    formatMoney(remainingCents, withSign = remainingCents < 0),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                )
                                Text(
                                    "剩余",
                                    color = Muted,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                            }
                            Text(
                                budgetStatusText(state.summary.expenseCents, state.budget.amountCents, overBudget),
                                color = statusColor,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            BudgetProgress(state.summary.expenseCents, state.budget.amountCents)
                        }
                    }
                }

                item(key = "summary-row") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        SummaryChip(
                            title = "本月支出",
                            value = formatMoney(state.summary.expenseCents),
                            color = Blush,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedSummary = TransactionType.EXPENSE },
                        )
                        SummaryChip(
                            title = "本月收入",
                            value = formatMoney(state.summary.incomeCents),
                            color = IncomeColor,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedSummary = TransactionType.INCOME },
                        )
                    }
                }

                item(key = "recent-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("本月最近", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (effectiveRecentFilter.hasFilter) {
                                Text(
                                    "筛选：${effectiveRecentFilter.label}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            CompactSoftAction(
                                text = "筛选",
                                icon = Icons.Outlined.FilterList,
                                onClick = { showRecentFilter = true },
                            )
                            CompactSoftAction(
                                text = "全部 ${state.monthTransactionCount}",
                                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                                onClick = {
                                    allActivityFilter = ActivityFilterState()
                                    showAllActivity = true
                                },
                            )
                        }
                    }
                }

                if (recentTransactions.isEmpty()) {
                    item(key = "empty-recent") {
                        EmptyState("还没有账单，先记一笔吧")
                    }
                } else {
                    item(key = "recent-list") {
                        Column(verticalArrangement = Arrangement.spacedBy(TransactionCardSpacing)) {
                            recentTransactions.forEach { transaction ->
                                SwipeActivityRow(
                                    transaction = transaction,
                                    onEdit = { editingTransaction = transaction },
                                    onDelete = { deletingTransaction = transaction },
                                )
                            }
                        }
                    }
                }

                item(key = "bottom-space") {
                    Spacer(Modifier.height(96.dp))
                }
            }
        }

        LedgerFloatingButton(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = 106.dp),
            onClick = { showAddSheet = true },
        ) {
            Icon(
                Icons.Outlined.Add,
                contentDescription = "新增",
                modifier = Modifier.size(28.dp),
            )
        }

    }

    if (showRecentFilter) {
        ActivityFilterDialog(
            categories = categories,
            filter = recentActivityFilter,
            defaultFilter = ActivityFilterState(),
            onPreviewChange = { recentPreviewFilter = it },
            onConfirm = {
                recentActivityFilter = it
                recentPreviewFilter = null
                showRecentFilter = false
            },
            onDismiss = {
                recentPreviewFilter = null
                showRecentFilter = false
            },
        )
    }

    if (showAllActivity) {
        val monthActivity by viewModel.monthActivityUiState.collectAsState()
        val allTransactions = monthActivity.transactions
        val filtered = allActivityFilter.apply(allTransactions)
        ActivityDetailBottomSheet(
            onDismissRequest = { showAllActivity = false },
            sheetState = activitySheetState,
        ) { _ ->
            FullActivityPage(
                title = "本月全部",
                transactions = filtered,
                totalCount = allTransactions.size,
                selectedFilter = allActivityFilter,
                defaultFilter = ActivityFilterState(),
                categories = categories,
                onFilterChange = { allActivityFilter = it },
                onEdit = {
                    editingTransaction = it
                },
                onDelete = { deletingTransaction = it },
            )
        }
    }

    if (showAddSheet) {
        TransactionEditorSheet(
            categories = categories,
            onDismiss = { showAddSheet = false },
            onSave = { amount, note, type, category, date, dateTime ->
                viewModel.addQuickTransaction(amount, note, type, category, dateTime = dateTime)
                showAddSheet = false
            },
            title = "记一笔",
        )
    }

    editingTransaction?.let { transaction ->
        TransactionEditorSheet(
            transaction = transaction,
            categories = categories,
            onDismiss = { editingTransaction = null },
            onSave = { amount, note, type, category, date, dateTime ->
                viewModel.updateTransaction(transaction, amount, note, type, category, date, dateTime)
                editingTransaction = null
            },
            onDelete = {
                viewModel.deleteTransaction(transaction.id)
                editingTransaction = null
            },
        )
    }

    deletingTransaction?.let { transaction ->
        GlassAlertDialog(
            onDismissRequest = { deletingTransaction = null },
            title = { Text("删除这笔记录？") },
            text = { Text("${transaction.categoryName} · ${transaction.note} · ${formatMoney(transaction.amountCents)}") },
            confirmButton = {
                DialogActionButton(text = "确认删除", destructive = true, filled = true, onClick = {
                    viewModel.deleteTransaction(transaction.id)
                    deletingTransaction = null
                })
            },
            dismissButton = {
                DialogActionButton(text = "取消", onClick = { deletingTransaction = null })
            },
        )
    }

    selectedSummary?.let { type ->
        val monthActivity by viewModel.monthActivityUiState.collectAsState()
        val baseFilter = ActivityFilterState(types = setOf(type))
        val allTransactions = monthActivity.transactions
        val filter = summaryActivityFilter
        val transactions = filter.apply(allTransactions)
        val currentTitle = when (filter.types) {
            emptySet<TransactionType>() -> "本月全部"
            setOf(TransactionType.EXPENSE) -> "本月支出"
            setOf(TransactionType.INCOME) -> "本月收入"
            else -> "本月收支"
        }
        androidx.compose.runtime.LaunchedEffect(type) {
            summaryActivityFilter = baseFilter
        }
        ActivityDetailBottomSheet(
            onDismissRequest = { selectedSummary = null },
            sheetState = activitySheetState,
        ) { _ ->
            FullActivityPage(
                title = currentTitle,
                totalCount = baseFilter.apply(allTransactions).size,
                transactions = transactions,
                selectedFilter = summaryActivityFilter,
                defaultFilter = baseFilter,
                categories = categories,
                onFilterChange = { summaryActivityFilter = it },
                onEdit = { editingTransaction = it },
                onDelete = { deletingTransaction = it },
            )
        }
    }

    if (showBudgetDetail) {
        Dialog(onDismissRequest = { showBudgetDetail = false }) {
            BudgetDetailSheet(
                budgetCents = state.budget.amountCents,
                expenseCents = state.summary.expenseCents,
                onSaveBudget = {
                    viewModel.setMonthlyBudget(it)
                    showBudgetDetail = false
                },
            )
        }
    }
}

data class ActivityFilterState(
    val types: Set<TransactionType> = emptySet(),
    val categories: Set<String> = emptySet(),
) {
    val hasFilter: Boolean
        get() = types.isNotEmpty() || categories.isNotEmpty()

    val label: String
        get() = buildList {
            add(
                when (types) {
                    emptySet<TransactionType>() -> "全部"
                    setOf(TransactionType.EXPENSE) -> "支出"
                    setOf(TransactionType.INCOME) -> "收入"
                    else -> "收支"
                },
            )
            if (categories.isNotEmpty()) add(categories.joinToString("、"))
        }.joinToString(" · ")

    fun apply(items: List<LedgerTransaction>): List<LedgerTransaction> =
        items.filter { transaction ->
            (types.isEmpty() || transaction.type in types) &&
                (categories.isEmpty() || transaction.categoryName in categories)
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityDetailBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    content: @Composable (expanded: Boolean) -> Unit,
) {
    val expanded = sheetState.targetValue == SheetValue.Expanded || sheetState.currentValue == SheetValue.Expanded
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topSafePadding by animateDpAsState(
        targetValue = if (expanded) statusTop else 0.dp,
        animationSpec = spring(
            dampingRatio = 0.90f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "activitySheetTopSafePadding",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (expanded) 14.dp else 24.dp,
        animationSpec = spring(
            dampingRatio = 0.90f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "activitySheetCorner",
    )
    val handleAlpha = if (expanded) 0.52f else 0.62f
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = FrostedSurface.copy(alpha = 0.99f),
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.06f),
        shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topSafePadding + 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 46.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = handleAlpha)),
                )
            }
        },
    ) {
        NavigationBarColorEffect(active = true, color = FrostedSurface)
        content(expanded)
    }
}

@Composable
private fun CompactSoftAction(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .background(FrostedSurface.copy(alpha = 0.86f))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.035f))
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

private fun dailyLedgerLine(date: LocalDate = LocalDate.now()): String {
    val lines = listOf(
        "把钱花到哪里，说清楚就安心",
        "今天的账，留给明天一个清楚答案",
        "少一点糊涂账，多一点掌控感",
        "每一笔都算数，生活也会更有数",
        "先记下来，再慢慢看清花钱习惯",
        "收入和支出都摆在明面上",
        "今天只做一件小事：把账记清",
    )
    return lines[date.dayOfYear % lines.size]
}

@Composable
private fun SwipeActivityRow(
    transaction: LedgerTransaction,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    titleStyle: TextStyle? = null,
    titleFontWeight: FontWeight = FontWeight.SemiBold,
    amountStyle: TextStyle? = null,
    amountFontWeight: FontWeight = FontWeight.Bold,
) {
    SwipeableTransactionRow(
        transaction = transaction,
        onEdit = onEdit,
        onDelete = onDelete,
        titleStyle = titleStyle,
        titleFontWeight = titleFontWeight,
        amountStyle = amountStyle,
        amountFontWeight = amountFontWeight,
    )
}

@Composable
fun FullActivityPage(
    title: String,
    transactions: List<LedgerTransaction>,
    totalCount: Int,
    selectedFilter: ActivityFilterState,
    defaultFilter: ActivityFilterState,
    categories: List<Category>,
    onFilterChange: (ActivityFilterState) -> Unit,
    onEdit: (LedgerTransaction) -> Unit,
    onDelete: (LedgerTransaction) -> Unit,
    transactionTitleStyle: TextStyle? = null,
    transactionTitleFontWeight: FontWeight = FontWeight.SemiBold,
    transactionAmountStyle: TextStyle? = null,
    transactionAmountFontWeight: FontWeight = FontWeight.Bold,
    applyStatusBarPadding: Boolean = false,
) {
    var showFilters by remember { mutableStateOf(false) }
    var filterBeforeDialog by remember { mutableStateOf(selectedFilter) }
    val hasActiveFilter = selectedFilter != defaultFilter
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxSize()
            .background(FrostedSurface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "/ ${totalCount}条",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    if (hasActiveFilter) {
                        Text(
                            selectedFilter.label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompactSoftAction(
                        text = "筛选",
                        icon = Icons.Outlined.FilterList,
                        onClick = {
                            filterBeforeDialog = selectedFilter
                            showFilters = true
                        },
                    )
                }
            }
            if (transactions.isEmpty()) {
                EmptyState("没有符合筛选的记录")
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(TransactionCardSpacing),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        top = 4.dp,
                        bottom = navigationBottom + 24.dp,
                    ),
                ) {
                    items(transactions, key = { it.id }) { transaction ->
                        Box(Modifier.animateItem()) {
                            SwipeActivityRow(
                                transaction = transaction,
                                onEdit = { onEdit(transaction) },
                                onDelete = { onDelete(transaction) },
                                titleStyle = transactionTitleStyle,
                                titleFontWeight = transactionTitleFontWeight,
                                amountStyle = transactionAmountStyle,
                                amountFontWeight = transactionAmountFontWeight,
                            )
                        }
                    }
                }
            }
        }
        if (showFilters) {
            ActivityFilterDialog(
                categories = categories,
                filter = selectedFilter,
                defaultFilter = defaultFilter,
                onPreviewChange = onFilterChange,
                onConfirm = {
                    onFilterChange(it)
                    showFilters = false
                },
                onDismiss = {
                    onFilterChange(filterBeforeDialog)
                    showFilters = false
                },
            )
        }
    }
}

@Composable
private fun ActivityFilterDialog(
    categories: List<Category>,
    filter: ActivityFilterState,
    defaultFilter: ActivityFilterState,
    onPreviewChange: (ActivityFilterState) -> Unit,
    onConfirm: (ActivityFilterState) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftFilter by remember(filter) { mutableStateOf(filter) }
    fun updateDraft(next: ActivityFilterState) {
        draftFilter = next
        onPreviewChange(next)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.10f))
                    .softClickable(pressedScale = 1f, shape = MaterialTheme.shapes.extraSmall, onClick = onDismiss),
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 430.dp)
                    .softClickable(shape = MaterialTheme.shapes.large, onClick = {}),
                shape = MaterialTheme.shapes.large,
                color = FrostedSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, FrostedStroke.copy(alpha = 0.70f)),
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("筛选", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            if (draftFilter == defaultFilter) "当前默认" else draftFilter.label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.64f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    ActivityFilterBar(
                        categories = categories,
                        filter = draftFilter,
                        defaultFilter = defaultFilter,
                        onFilterChange = ::updateDraft,
                    )
                    DialogActionButton(
                        text = "确认",
                        filled = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onConfirm(draftFilter) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityFilterBar(
    categories: List<Category>,
    filter: ActivityFilterState,
    defaultFilter: ActivityFilterState,
    onFilterChange: (ActivityFilterState) -> Unit,
) {
    val visibleCategories = remember(categories, filter.types) {
        categories
            .filter { category -> filter.types.isEmpty() || category.type in filter.types }
            .sortedWith(compareBy<Category> { it.type.ordinal }.thenBy { it.sortOrder }.thenBy { it.name })
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterTypeButton(
                text = "全部",
                selected = filter.types.isEmpty(),
                onClick = { onFilterChange(filter.copy(types = emptySet(), categories = emptySet())) },
            )
            FilterTypeButton(
                text = "支出",
                selected = filter.types == setOf(TransactionType.EXPENSE),
                onClick = { onFilterChange(filter.copy(types = setOf(TransactionType.EXPENSE), categories = emptySet())) },
            )
            FilterTypeButton(
                text = "收入",
                selected = filter.types == setOf(TransactionType.INCOME),
                onClick = { onFilterChange(filter.copy(types = setOf(TransactionType.INCOME), categories = emptySet())) },
            )
            FilterTypeButton(
                text = "重置",
                selected = false,
                onClick = { onFilterChange(defaultFilter) },
            )
        }
        if (visibleCategories.isEmpty()) {
            EmptyState("暂无可筛选分类")
        } else {
            Text("分类", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 210.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MultiCategorySelectorGrid(
                    categories = visibleCategories.map { it.name },
                    selectedCategories = filter.categories,
                    onToggle = { name ->
                        onFilterChange(
                            filter.copy(
                                categories = if (name in filter.categories) filter.categories - name else filter.categories + name,
                            ),
                        )
                    },
                    compact = true,
                    icons = visibleCategories.associate { it.name to it.icon },
                    colors = visibleCategories.associate { it.name to it.color },
                    types = visibleCategories.associate { it.name to it.type },
                )
            }
        }
    }
}

@Composable
private fun FilterTypeButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tint = when (text) {
        "收入" -> IncomeColor
        "支出" -> Blush
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier
            .height(46.dp)
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = tint.copy(alpha = if (selected) 0.14f else 0.07f),
        border = BorderStroke(1.2.dp, tint.copy(alpha = if (selected) 0.52f else 0.20f)),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, color = tint, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun budgetStatusText(usedCents: Long, budgetCents: Long, overBudget: Boolean): String {
    if (overBudget) return "超出预算"
    if (budgetCents <= 0L) return "未设置预算"
    val ratio = usedCents.toFloat() / budgetCents
    return when {
        ratio >= 0.85f -> "接近预算"
        ratio >= 0.65f -> "需要留意"
        else -> "剩余额度充足"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetDetailSheet(
    budgetCents: Long,
    expenseCents: Long,
    onSaveBudget: (String) -> Unit,
) {
    var budgetText by remember(budgetCents) { mutableStateOf((budgetCents / 100.0).toString().trimEnd('0').trimEnd('.')) }
    val remainingCents = budgetCents - expenseCents
    val statusColor = budgetStatusColor(expenseCents, budgetCents)
    Surface(
        modifier = Modifier.widthIn(max = 430.dp),
        shape = MaterialTheme.shapes.large,
        color = FrostedSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, FrostedStroke.copy(alpha = 0.70f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 430.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Budget", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        budgetStatusText(expenseCents, budgetCents, remainingCents < 0),
                        color = statusColor,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                DialogActionButton(
                    text = "保存",
                    filled = true,
                    enabled = budgetText.isNotBlank(),
                    onClick = { onSaveBudget(budgetText) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BudgetMetric("预算", formatWholeMoney(budgetCents), IncomeColor, Modifier.weight(1f))
                BudgetMetric("已用", formatWholeMoney(expenseCents), Blush, Modifier.weight(1f))
                BudgetMetric("剩余", formatWholeMoney(remainingCents), statusColor, Modifier.weight(1f))
            }
            BudgetProgress(expenseCents, budgetCents)
            SoftOutlinedTextField(
                value = budgetText,
                onValueChange = { budgetText = it },
                label = "预算金额",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
    }
}

@Composable
private fun BudgetMetric(
    title: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Text(
                value,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
                fontSize = 17.sp,
            )
        }
    }
}

@Composable
private fun SummaryChip(
    title: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    HomePanelCard(
        modifier = modifier
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            Text(
                value,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
            )
        }
    }
}

@Composable
private fun HomePanelCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.large,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = FrostedSurface.copy(alpha = 1f),
        border = BorderStroke(1.dp, FrostedStroke.copy(alpha = 0.72f)),
        tonalElevation = 1.dp,
        shadowElevation = 0.dp,
        shape = shape,
    ) {
        content()
    }
}

@Composable
private fun SummaryDetailSheet(
    title: String,
    transactions: List<LedgerTransaction>,
    onTransactionClick: (LedgerTransaction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (transactions.isEmpty()) {
            EmptyState("暂无记录")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(TransactionCardSpacing)) {
                transactions.forEach { transaction ->
                    TransactionRow(transaction = transaction, onClick = { onTransactionClick(transaction) })
                }
            }
        }
    }
}
