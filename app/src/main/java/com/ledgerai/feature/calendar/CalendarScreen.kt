package com.ledgerai.feature.calendar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ledgerai.core.designsystem.Blush
import com.ledgerai.core.designsystem.BalanceColor
import com.ledgerai.core.designsystem.Mint
import com.ledgerai.core.designsystem.MintLight
import com.ledgerai.core.designsystem.IncomeColor
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.isSystemUncategorized
import com.ledgerai.core.model.DailySummary
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.TransactionType
import com.ledgerai.core.ui.CategorySelectorGrid
import com.ledgerai.core.ui.DialogActionButton
import com.ledgerai.core.ui.EmptyState
import com.ledgerai.core.ui.GlassAlertDialog
import com.ledgerai.core.ui.GlassCard
import com.ledgerai.core.ui.LedgerFloatingButton
import com.ledgerai.core.ui.LedgerTopBar
import com.ledgerai.core.ui.MonthSummaryStatsCard
import com.ledgerai.core.ui.MonthMiniStat
import com.ledgerai.core.ui.SoftChoiceChip
import com.ledgerai.core.ui.SoftIconButton
import com.ledgerai.core.ui.SoftOutlinedTextField
import com.ledgerai.core.ui.SwipeableTransactionRow
import com.ledgerai.core.ui.TransactionEditorSheet
import com.ledgerai.core.ui.TransactionRow
import com.ledgerai.core.ui.TransactionCardSpacing
import com.ledgerai.core.ui.formatMoney
import com.ledgerai.core.ui.formatWholeMoney
import com.ledgerai.core.ui.softClickable
import com.ledgerai.feature.home.ActivityFilterState
import com.ledgerai.feature.home.ActivityDetailBottomSheet
import com.ledgerai.feature.home.FullActivityPage
import com.ledgerai.feature.transaction.LedgerViewModel
import com.ledgerai.feature.transaction.YearMonthSummary
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(viewModel: LedgerViewModel) {
    val state by viewModel.calendarUiState.collectAsState()
    val categories by viewModel.categoriesUiState.collectAsState()
    var editingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var addingDate by remember { mutableStateOf<LocalDate?>(null) }
    var deletingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var showMonthDetail by remember { mutableStateOf(false) }
    var selectedMonthDetail by remember { mutableStateOf<TransactionType?>(null) }
    var calendarSummaryFilter by remember { mutableStateOf(ActivityFilterState()) }
    val monthDetailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var showYearView by remember { mutableStateOf(false) }
    var calendarExpanded by remember { mutableStateOf(true) }
    var calendarDragTotal by remember { mutableStateOf(0f) }
    // 日历翻月：本地 month 状态驱动标题和数据；pager 只提供滑动视觉，不参与数据流。
    // 滑动到边缘页只调用 ViewModel 翻月，不手动重置 pager 位置——下一帧渲染自然会反映 state.month。
    val monthPagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    // 翻月后立即回中 page 1（内容已因 state.month 更新而刷新）
    LaunchedEffect(monthPagerState.settledPage) {
        when (monthPagerState.settledPage) {
            0 -> {
                viewModel.previousCalendarMonth()
                monthPagerState.scrollToPage(1)
            }
            2 -> {
                viewModel.nextCalendarMonth()
                monthPagerState.scrollToPage(1)
            }
        }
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
                title = if (showYearView) state.month.year.toString() else state.month.format(DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.ENGLISH)),
                navigationIcon = Icons.Outlined.ChevronLeft,
                navigationDescription = if (showYearView) "上一年" else "上一月",
                actionIcon = Icons.Outlined.ChevronRight,
                actionDescription = if (showYearView) "下一年" else "下一月",
                onNavigationClick = {
                    if (showYearView) viewModel.previousYear()
                    else { viewModel.previousCalendarMonth() }
                },
                onActionClick = {
                    if (showYearView) viewModel.nextYear()
                    else { viewModel.nextCalendarMonth() }
                },
                onTitleClick = { showYearView = !showYearView },
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 20.dp, top = 8.dp, end = 20.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
                contentPadding = PaddingValues(bottom = 112.dp),
            ) {
        item {
            Column(
                modifier = Modifier,
                verticalArrangement = Arrangement.spacedBy(if (showYearView) 10.dp else 0.dp),
            ) {
                if (showYearView) {
                    YearGrid(
                        items = state.yearSummaries,
                        onSelectMonth = {
                            viewModel.selectDate(it.atDay(1))
                            showYearView = false
                        },
                    )
                    YearSummaryCard(
                        items = state.yearSummaries,
                        onSelectMonth = {
                            viewModel.selectDate(it.atDay(1))
                            showYearView = false
                        },
                    )
                } else {
                    MonthSummaryStatsCard(
                        expense = formatWholeMoney(state.summary.expenseCents),
                        income = formatWholeMoney(state.summary.incomeCents),
                        balance = formatWholeMoney(state.summary.balanceCents),
                        balanceCents = state.summary.balanceCents,
                        onExpenseClick = {
                            calendarSummaryFilter = ActivityFilterState(types = setOf(TransactionType.EXPENSE))
                            selectedMonthDetail = TransactionType.EXPENSE
                            showMonthDetail = true
                        },
                        onIncomeClick = {
                            calendarSummaryFilter = ActivityFilterState(types = setOf(TransactionType.INCOME))
                            selectedMonthDetail = TransactionType.INCOME
                            showMonthDetail = true
                        },
                        onBalanceClick = {
                            calendarSummaryFilter = ActivityFilterState()
                            selectedMonthDetail = null
                            showMonthDetail = true
                        },
                    )
                    Box(Modifier.height(10.dp))
                    CalendarWeekHeader(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp),
                    )
                    Box(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier.pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { calendarDragTotal = 0f },
                                onVerticalDrag = { _, dragAmount -> calendarDragTotal += dragAmount },
                                onDragEnd = {
                                    when {
                                        calendarDragTotal < -48f -> calendarExpanded = false
                                        calendarDragTotal > 48f -> calendarExpanded = true
                                    }
                                    calendarDragTotal = 0f
                                },
                                onDragCancel = { calendarDragTotal = 0f },
                            )
                        }.clip(RoundedCornerShape(0.dp)),
                    ) {
                        HorizontalPager(
                            state = monthPagerState,
                            beyondViewportPageCount = 3,
                            modifier = Modifier.fillMaxWidth(),
                            // 平滑跟手翻页，无 pageSpacing 避免弹性感
                            userScrollEnabled = true,
                        ) { page ->
                            val pageOffset = (page - 1).toLong()
                            val pageMonth = state.month.plusMonths(pageOffset)
                            // 每页使用对应的月份数据，实现提前渲染
                            val pageMarkedDates = when (page) {
                                0 -> state.prevMonthDailySummaries.associateBy { it.date }
                                2 -> state.nextMonthDailySummaries.associateBy { it.date }
                                else -> state.dailySummaries.associateBy { it.date }
                            }
                            Box(
                                modifier = Modifier,
                            ) {
                                MonthGrid(
                                    month = pageMonth,
                                    selectedDate = state.selectedDate,
                                    markedDates = pageMarkedDates,
                                    zoom = 1f,
                                    expanded = calendarExpanded,
                                    today = LocalDate.now(),
                                    onSelect = viewModel::selectDate,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (!showYearView) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 0.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${state.selectedDate.format(DateTimeFormatter.ofPattern("M月d日"))} 记录",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    SoftIconButton(
                        Icons.Outlined.Add,
                        contentDescription = "新增${state.selectedDate}记录",
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    ) {
                        addingDate = state.selectedDate
                    }
                }
            }
            if (state.selectedTransactions.isEmpty()) {
                item {
                    EmptyState(
                        "这一天还没有记录，点右上角 + 新增",
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            } else {
                item(key = "selected-transactions") {
                    Column(verticalArrangement = Arrangement.spacedBy(TransactionCardSpacing)) {
                        state.selectedTransactions.forEach { transaction ->
                            Box(Modifier.animateItem()) {
                                CalendarEditableTransactionRow(
                                    transaction = transaction,
                                    onEdit = { editingTransaction = transaction },
                                    onDelete = { deletingTransaction = transaction },
                                )
                            }
                        }
                    }
                }
            }
        }
                item { Box(Modifier.height(12.dp)) }
            }
        }
        if (!showYearView && YearMonth.from(LocalDate.now()) != state.month) {
            TodayJumpButton(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = 106.dp),
            ) {
                val today = LocalDate.now()
                viewModel.selectDate(today)
                coroutineScope.launch { monthPagerState.animateScrollToPage(1) }
            }
        }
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

    addingDate?.let { date ->
        TransactionEditorSheet(
            categories = categories,
            onDismiss = { addingDate = null },
            onSave = { amount, note, type, category, _, dateTime ->
                viewModel.addQuickTransaction(amount, note, type, category, date, dateTime)
                addingDate = null
            },
            title = "记一笔",
            initialDate = date,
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

    if (showMonthDetail) {
        val baseFilter = when (selectedMonthDetail) {
            TransactionType.EXPENSE -> ActivityFilterState(types = setOf(TransactionType.EXPENSE))
            TransactionType.INCOME -> ActivityFilterState(types = setOf(TransactionType.INCOME))
            null -> ActivityFilterState()
        }
        val transactions = calendarSummaryFilter.apply(state.monthTransactions)
        val currentTitle = when (calendarSummaryFilter.types) {
            emptySet<TransactionType>() -> "本月全部"
            setOf(TransactionType.EXPENSE) -> "本月支出"
            setOf(TransactionType.INCOME) -> "本月收入"
            else -> "本月收支"
        }
        ActivityDetailBottomSheet(
            onDismissRequest = {
                showMonthDetail = false
                selectedMonthDetail = null
                calendarSummaryFilter = ActivityFilterState()
            },
            sheetState = monthDetailSheetState,
        ) { _ ->
            FullActivityPage(
                title = currentTitle,
                totalCount = baseFilter.apply(state.monthTransactions).size,
                transactions = transactions,
                selectedFilter = calendarSummaryFilter,
                defaultFilter = baseFilter,
                categories = categories,
                onFilterChange = { calendarSummaryFilter = it },
                onEdit = { editingTransaction = it },
                onDelete = { deletingTransaction = it },
            )
        }
    }
}

@Composable
private fun YearGrid(
    items: List<YearMonthSummary>,
    onSelectMonth: (YearMonth) -> Unit,
) {
    GlassCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(3).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { item ->
                        YearMonthCell(
                            item = item,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMonth(item.month) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YearMonthCell(
    item: YearMonthSummary,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val balance = item.summary.balanceCents
    val hasActivity = item.summary.incomeCents > 0L || item.summary.expenseCents > 0L
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(com.ledgerai.core.designsystem.FrostedSurface.copy(alpha = 0.70f))
            .softClickable(shape = MaterialTheme.shapes.large, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("${item.month.monthValue}月", fontWeight = FontWeight.Bold)
        if (hasActivity) {
            Text(
                "+${compactMoney(item.summary.incomeCents)}",
                color = IncomeColor,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
            Text(
                "-${compactMoney(item.summary.expenseCents)}",
                color = Blush,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
            Text(
                formatMoney(balance, withSign = true),
                color = balanceColor(balance),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        } else {
            Text(
                "无收支",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun YearSummaryCard(items: List<YearMonthSummary>, onSelectMonth: (YearMonth) -> Unit) {
    val income = items.sumOf { it.summary.incomeCents }
    val expense = items.sumOf { it.summary.expenseCents }
    val balance = income - expense
    val activeItems = items.filter { it.summary.incomeCents > 0L || it.summary.expenseCents > 0L }
    val bestMonth = activeItems.maxByOrNull { it.summary.balanceCents }
    val costlyMonth = activeItems.maxByOrNull { it.summary.expenseCents }
    GlassCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("全年汇总", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MonthMiniStat("收入", formatWholeMoney(income), IncomeColor, Modifier.weight(1f))
                MonthMiniStat("支出", formatWholeMoney(expense), Blush, Modifier.weight(1f))
                MonthMiniStat("结余", formatWholeMoney(balance), balanceColor(balance), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YearInsightCell(
                    title = "最好月份",
                    value = bestMonth?.let { "${it.month.monthValue}月 ${formatWholeMoney(it.summary.balanceCents)}" } ?: "暂无",
                    tint = Mint,
                    modifier = Modifier.weight(1f),
                    onClick = bestMonth?.let { { onSelectMonth(it.month) } },
                )
                YearInsightCell(
                    title = "最花钱",
                    value = costlyMonth?.let { "${it.month.monthValue}月 ${formatWholeMoney(it.summary.expenseCents)}" } ?: "暂无",
                    tint = Blush,
                    modifier = Modifier.weight(1f),
                    onClick = costlyMonth?.let { { onSelectMonth(it.month) } },
                )
            }
        }
    }
}

@Composable
private fun YearInsightCell(
    title: String,
    value: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: (() -> Unit)?,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(com.ledgerai.core.designsystem.FrostedSurface.copy(alpha = 0.66f))
            .then(if (onClick == null) Modifier else Modifier.softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text(value, color = tint, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun CalendarWeekHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf("日", "一", "二", "三", "四", "五", "六").forEachIndexed { index, label ->
            val isRest = index == 0 || index == 6
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isRest) Mint.copy(alpha = 0.11f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.18f))
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    textAlign = TextAlign.Center,
                    color = if (isRest) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun TodayJumpButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    LedgerFloatingButton(modifier = modifier, onClick = onClick) {
        Text(
            "今",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    markedDates: Map<LocalDate, com.ledgerai.core.model.DailySummary>,
    zoom: Float,
    expanded: Boolean,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val firstDayOfWeek = DayOfWeek.SUNDAY
    val selectedWeekStart = selectedDate.minusDays(((selectedDate.dayOfWeek.value % 7) - (firstDayOfWeek.value % 7) + 7L) % 7L)
    val selectedWeek = (0..6).map { selectedWeekStart.plusDays(it.toLong()) }
    val monthStart = month.atDay(1)
    val monthGridStart = monthStart.minusDays(((monthStart.dayOfWeek.value % 7) - (firstDayOfWeek.value % 7) + 7L) % 7L)
    val monthWeeks = (0 until 6).map { week ->
        (0..6).map { day -> monthGridStart.plusDays((week * 7 + day).toLong()) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 0.dp, end = 8.dp, bottom = 1.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        if (expanded) {
            monthWeeks.forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        val isMonthDate = YearMonth.from(date) == month
                        DayCell(
                            date = date.takeIf { isMonthDate },
                            selected = isMonthDate && date == selectedDate,
                            summary = if (isMonthDate) markedDates[date] else null,
                            zoom = zoom,
                            expanded = true,
                            today = today,
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                selectedWeek.forEach { date ->
                    val isMonthDate = YearMonth.from(date) == month
                        DayCell(
                            date = date.takeIf { isMonthDate },
                            selected = isMonthDate && date == selectedDate,
                            summary = if (isMonthDate) markedDates[date] else null,
                            zoom = 1f,
                            expanded = false,
                            today = today,
                            onSelect = onSelect,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate?,
    selected: Boolean,
    summary: DailySummary?,
    zoom: Float,
    expanded: Boolean,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    val compact = zoom < 0.86f
    val dayAspectRatio = if (expanded) {
        0.96f + ((1f - zoom).coerceIn(0f, 0.38f) * 0.03f)
    } else {
        0.96f
    }
    val corner = if (compact) 12.dp else 16.dp
    val marker = date?.let { dayMarker(it, today) }
    val showMarkerLabel = marker != null && marker != DayMarker.Weekend && !compact
    Box(
        modifier = modifier
            .aspectRatio(dayAspectRatio)
            .padding(horizontal = 2.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(corner))
            .background(
                if (selected) MintLight
                else if (marker == DayMarker.Holiday || marker == DayMarker.Weekend) Mint.copy(alpha = 0.08f)
                else if (marker == DayMarker.Workday) Blush.copy(alpha = 0.07f)
                else if (marker == DayMarker.Today) Mint.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.08f),
            )
            .softClickable(enabled = date != null, shape = RoundedCornerShape(corner)) { date?.let(onSelect) },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (showMarkerLabel) {
            Text(
                text = marker.label,
                color = marker.color(),
                fontSize = 8.sp,
                lineHeight = 8.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 6.dp),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
            modifier = Modifier.padding(top = 4.dp, start = 1.dp, end = 1.dp),
        ) {
            Text(
                date?.dayOfMonth?.toString().orEmpty(),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                fontSize = if (compact) 13.sp else 14.sp,
                lineHeight = if (compact) 14.sp else 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            if (summary != null) {
                if (compact) {
                    val net = summary.incomeCents - summary.expenseCents
                    Text(
                        text = if (net >= 0) "+${compactMoney(net)}" else "-${compactMoney(-net)}",
                        color = if (net >= 0) IncomeColor else Blush,
                        fontSize = 7.5.sp,
                        lineHeight = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                } else {
                    if (summary.incomeCents > 0) {
                        Text(
                            text = "+${compactMoney(summary.incomeCents)}",
                            color = IncomeColor,
                            fontSize = 8.sp,
                            lineHeight = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                    if (summary.expenseCents > 0) {
                        Text(
                            text = "-${compactMoney(summary.expenseCents)}",
                            color = Blush,
                            fontSize = 8.sp,
                            lineHeight = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }
    }
}

private enum class DayMarker(val label: String) {
    Today("今"),
    Holiday("休"),
    Weekend("休"),
    Workday("班"),
}

@Composable
private fun DayMarker.color(): androidx.compose.ui.graphics.Color =
    when (this) {
        DayMarker.Today -> Mint
        DayMarker.Holiday, DayMarker.Weekend -> Mint
        DayMarker.Workday -> Blush
    }

private fun dayMarker(date: LocalDate, today: LocalDate): DayMarker? {
    if (date == today) return DayMarker.Today
    if (date in chineseRestDays2026) return DayMarker.Holiday
    if (date in chineseWorkdays2026) return DayMarker.Workday
    return if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) DayMarker.Weekend else null
}

private val chineseRestDays2026: Set<LocalDate> = listOf(
    "2026-01-01", "2026-01-02", "2026-01-03",
    "2026-02-16", "2026-02-17", "2026-02-18", "2026-02-19", "2026-02-20", "2026-02-21", "2026-02-22",
    "2026-04-04", "2026-04-05", "2026-04-06",
    "2026-05-01", "2026-05-02", "2026-05-03", "2026-05-04", "2026-05-05",
    "2026-06-19", "2026-06-20", "2026-06-21",
    "2026-09-25", "2026-09-26", "2026-09-27",
    "2026-10-01", "2026-10-02", "2026-10-03", "2026-10-04", "2026-10-05", "2026-10-06", "2026-10-07",
).map(LocalDate::parse).toSet()

private val chineseWorkdays2026: Set<LocalDate> = listOf(
    "2026-02-14", "2026-02-15",
    "2026-05-09",
    "2026-09-20",
    "2026-10-10",
).map(LocalDate::parse).toSet()

@Composable
private fun CalendarEditableTransactionRow(
    transaction: LedgerTransaction,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    SwipeableTransactionRow(
        transaction = transaction,
        onEdit = onEdit,
        onDelete = onDelete,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CalendarAddSheet(
    date: LocalDate,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, TransactionType, String, LocalDateTime) -> Unit,
) {
    var amount by remember(date) { mutableStateOf("") }
    var note by remember(date) { mutableStateOf("") }
    var timeText by remember(date) { mutableStateOf(LocalTime.now().withSecond(0).withNano(0).format(DateTimeFormatter.ofPattern("HH:mm"))) }
    var type by remember(date) { mutableStateOf(TransactionType.EXPENSE) }
    var category by remember(date, categories) {
        mutableStateOf(categories.firstOrNull { it.type == TransactionType.EXPENSE && !it.isSystemUncategorized() }?.name ?: "餐饮")
    }
    val filteredCategories = categories
        .filter { it.type == type && !it.isSystemUncategorized() }
        .sortedWith(compareBy<Category> { it.sortOrder }.thenBy { it.name })
    val parsedTime = runCatching { LocalTime.parse(timeText.trim(), DateTimeFormatter.ofPattern("HH:mm")) }.getOrNull()
    val parsedDateTime = parsedTime?.let { LocalDateTime.of(date, it) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = com.ledgerai.core.designsystem.FrostedSurface.copy(alpha = 0.92f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, top = 14.dp, end = 22.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${date.format(DateTimeFormatter.ofPattern("M月d日"))} 新增记录",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                DialogActionButton(
                    text = "保存",
                    filled = true,
                    enabled = amount.isNotBlank() && parsedDateTime != null && category.isNotBlank(),
                    onClick = { parsedDateTime?.let { onSave(amount, note, type, category, it) } },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftChoiceChip(
                    text = "支出",
                    selected = type == TransactionType.EXPENSE,
                    onClick = {
                        type = TransactionType.EXPENSE
                        category = categories.firstOrNull { it.type == type && !it.isSystemUncategorized() }?.name ?: "餐饮"
                    },
                )
                SoftChoiceChip(
                    text = "收入",
                    selected = type == TransactionType.INCOME,
                    onClick = {
                        type = TransactionType.INCOME
                        category = categories.firstOrNull { it.type == type && !it.isSystemUncategorized() }?.name ?: "工资"
                    },
                )
            }
            SoftOutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = "金额",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            SoftOutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = "备注",
            )
            SoftOutlinedTextField(
                value = timeText,
                onValueChange = { timeText = it },
                label = "时间",
                isError = timeText.isNotBlank() && parsedTime == null,
            )
            Text("分类", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            CategorySelectorGrid(
                categories = filteredCategories.map { it.name },
                selectedCategory = category,
                onSelected = { category = it },
                icons = filteredCategories.associate { it.name to it.icon },
                colors = filteredCategories.associate { it.name to it.color },
                type = type,
            )
        }
    }
}

private fun compactMoney(cents: Long): String {
    val yuan = cents / 100.0
    return when {
        yuan >= 10_000 -> "${trimDecimal(yuan / 10_000)}万"
        yuan >= 1_000 -> "${trimDecimal(yuan / 1_000)}k"
        yuan % 1.0 == 0.0 -> yuan.toLong().toString()
        else -> trimDecimal(yuan)
    }
}

private fun trimDecimal(value: Double): String =
    String.format(java.util.Locale.US, "%.1f", value).removeSuffix(".0")

private fun balanceColor(cents: Long): androidx.compose.ui.graphics.Color =
    if (cents >= 0L) BalanceColor else Blush
