package com.ledgerai.feature.statistics

import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.animation.OvershootInterpolator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.ledgerai.core.designsystem.Blush
import com.ledgerai.core.designsystem.FrostedStroke
import com.ledgerai.core.designsystem.FrostedSurface
import com.ledgerai.core.designsystem.IncomeColor
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.CategorySummary
import com.ledgerai.core.model.DailySummary
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.TransactionType
import com.ledgerai.core.ui.DialogActionButton
import com.ledgerai.core.ui.EmptyState
import com.ledgerai.core.ui.GlassAlertDialog
import com.ledgerai.core.ui.LedgerFeedbackKind
import com.ledgerai.core.ui.LedgerMotion
import com.ledgerai.core.ui.LedgerTopBar
import com.ledgerai.core.ui.LocalLedgerFeedback
import com.ledgerai.core.ui.MonthSummaryStatsCard
import com.ledgerai.core.ui.TransactionEditorSheet
import com.ledgerai.core.ui.formatMoney
import com.ledgerai.core.ui.formatWholeMoney
import com.ledgerai.core.ui.softClickable
import com.ledgerai.feature.home.ActivityFilterState
import com.ledgerai.feature.home.ActivityDetailBottomSheet
import com.ledgerai.feature.home.FullActivityPage
import com.ledgerai.feature.transaction.LedgerViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class DetailKind(val title: String) {
    Expense("支出明细"),
    Income("收入明细"),
    All("全部明细"),
}

private data class DetailRequest(
    val title: String,
    val kind: DetailKind,
    val category: CategorySummary? = null,
)

private data class RangeStats(
    val transactions: List<LedgerTransaction>,
    val expenseCents: Long,
    val incomeCents: Long,
) {
    val balanceCents: Long = incomeCents - expenseCents
}

private data class TrendAxisMarker(
    val xPx: Float,
    val yPx: Float,
    val date: LocalDate,
    val dayText: String,
    val amountText: String,
)

private data class AxisWindow(
    val range: ClosedRange<LocalDate>,
    val visibleCount: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: LedgerViewModel,
    onChartInteractionChange: (Boolean) -> Unit = {},
) {
    val state by viewModel.statsUiState.collectAsState()
    val categories by viewModel.categoriesUiState.collectAsState()
    val defaultAxisRange = remember(state.month) { defaultAxisRangeFor(state.month) }
    var range by remember(state.month) { mutableStateOf(defaultAxisRange.range) }
    var pendingAxisWindow by remember { mutableStateOf<AxisWindow?>(null) }
    var detailRequest by remember { mutableStateOf<DetailRequest?>(null) }
    var detailFilter by remember { mutableStateOf(ActivityFilterState()) }
    var editingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var deletingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var selectedTrendDay by remember(state.month) { mutableStateOf<LocalDate?>(null) }
    var selectedCategorySlice by remember(range) { mutableStateOf<CategorySlice?>(null) }
    var settledAxisRange by remember(state.month) { mutableStateOf(range) }
    var trendVisibleCount by remember(state.month) { mutableStateOf(defaultAxisRange.visibleCount) }
    val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    // 当月份切换时应用pending窗口，确保横坐标总长度（visibleCount）不会突变
    LaunchedEffect(state.month) {
        val pending = pendingAxisWindow
        if (pending != null && YearMonth.from(pending.range.start) == state.month) {
            // 保持 visibleCount 不变（横坐标总长度固定）
            range = pending.range
            trendVisibleCount = pending.visibleCount
            pendingAxisWindow = null
        } else if (pending == null) {
            // 直接切换月份：重新计算默认窗口
            val axis = defaultAxisRangeFor(state.month)
            range = axis.range
            trendVisibleCount = axis.visibleCount
        }
    }

    LaunchedEffect(range) {
        delay(120)
        settledAxisRange = range
    }

    val trendDays = remember(state.trendDailySummaries, state.month) {
        buildTrendDays(state.trendDailySummaries, state.month)
    }
    val rangeStats = remember(state.trendTransactions, range) {
        val transactions = state.trendTransactions.filter { transaction ->
            val date = Instant.ofEpochMilli(transaction.occurredAtMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            date in range
        }
        RangeStats(
            transactions = transactions,
            expenseCents = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents },
            incomeCents = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents },
        )
    }
    val rangeDailyStats = remember(trendDays, range, rangeStats.transactions) {
        val days = trendDays.filter { it.date in range }
        RangeStats(
            transactions = rangeStats.transactions,
            expenseCents = days.sumOf { it.expenseCents },
            incomeCents = days.sumOf { it.incomeCents },
        )
    }
    val displayStats = if (rangeDailyStats.expenseCents != 0L || rangeDailyStats.incomeCents != 0L) {
        rangeDailyStats
    } else {
        rangeStats
    }
    val axisMaxYuan = remember(trendDays, settledAxisRange) {
        calculateAxisMax(
            trendDays
                .filter { it.date in settledAxisRange }
                .maxOfOrNull { it.expenseCents / 100f }
                ?: 0f,
        )
    }
    val categorySummaries = remember(rangeStats.transactions, state.categorySummaries, range, state.month) {
        val fromTransactions = rangeStats.transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId }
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
        if (fromTransactions.isNotEmpty() || YearMonth.from(range.start) != state.month || YearMonth.from(range.endInclusive) != state.month) {
            fromTransactions
        } else {
            state.categorySummaries
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LedgerTopBar(
            title = formatRangeTitle(range),
            navigationIcon = Icons.Outlined.ChevronLeft,
            navigationDescription = "上一月",
            actionIcon = Icons.Outlined.ChevronRight,
            actionDescription = "下一月",
            onNavigationClick = {
                val nextWindow = shiftAxisWindow(range, trendVisibleCount, previous = true)
                if (YearMonth.from(nextWindow.range.start) != state.month) {
                    pendingAxisWindow = nextWindow
                    viewModel.selectMonth(YearMonth.from(nextWindow.range.start))
                } else {
                    range = nextWindow.range
                    trendVisibleCount = nextWindow.visibleCount
                }
            },
            onActionClick = {
                val nextWindow = shiftAxisWindow(range, trendVisibleCount, previous = false)
                if (YearMonth.from(nextWindow.range.start) != state.month) {
                    pendingAxisWindow = nextWindow
                    viewModel.selectMonth(YearMonth.from(nextWindow.range.start))
                } else {
                    range = nextWindow.range
                    trendVisibleCount = nextWindow.visibleCount
                }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 8.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MonthSummaryStatsCard(
                expense = formatWholeMoney(rangeStats.expenseCents),
                income = formatWholeMoney(rangeStats.incomeCents),
                balance = formatWholeMoney(rangeStats.balanceCents),
                balanceCents = rangeStats.balanceCents,
                onExpenseClick = {
                    val kind = DetailKind.Expense
                    detailFilter = filterFor(kind, null)
                    detailRequest = DetailRequest(kind.title, kind)
                },
                onIncomeClick = {
                    val kind = DetailKind.Income
                    detailFilter = filterFor(kind, null)
                    detailRequest = DetailRequest(kind.title, kind)
                },
                onBalanceClick = {
                    val kind = DetailKind.All
                    detailFilter = filterFor(kind, null)
                    detailRequest = DetailRequest(kind.title, kind)
                },
            )

            ChartCard("Daily Trend", meta = formatRangeLabel(range), active = true, placeholderHeight = 278.dp) {
                TrendChart(
                    days = trendDays,
                    selectedMonth = state.month,
                    axisMaxYuan = axisMaxYuan,
                    visibleCount = trendVisibleCount,
                    onInteractionChange = onChartInteractionChange,
                    onDaySelected = { selectedTrendDay = it },
                    onRangeChange = { nextRange ->
                        if (range.start != nextRange.start || range.endInclusive != nextRange.endInclusive) {
                            range = nextRange
                        }
                    },
                    onVisibleCountChange = { count ->
                        trendVisibleCount = count
                        range = axisWindowFor(range.start, count).range
                    },
                    externalRange = range,
                )
                TrendStatsRow(
                    range = range,
                    selectedDay = selectedTrendDay ?: range.endInclusive,
                    days = trendDays,
                )
            }

            ChartCard("Category Share", meta = formatRangeLabel(range), active = true, placeholderHeight = 360.dp) {
                CategoryShare(
                    categories = categorySummaries,
                    totalExpenseCents = displayStats.expenseCents,
                    selectedSlice = selectedCategorySlice,
                    onPreviewSlice = { selectedCategorySlice = it },
                    onClearPreview = { selectedCategorySlice = null },
                    onOpenCategory = { summary ->
                        detailFilter = filterFor(DetailKind.Expense, summary)
                        detailRequest = DetailRequest(summary.categoryName, DetailKind.Expense, summary)
                    },
                    onOpenAllExpense = {
                        detailFilter = filterFor(DetailKind.Expense, null)
                        detailRequest = DetailRequest(DetailKind.Expense.title, DetailKind.Expense)
                    },
                    onChartInteractionChange = onChartInteractionChange,
                )
            }
            Spacer(Modifier.height(132.dp))
        }
    }

    detailRequest?.let { request ->
        val baseFilter = filterFor(request.kind, request.category)
        val transactions = detailFilter.apply(rangeStats.transactions)
        ActivityDetailBottomSheet(
            onDismissRequest = { detailRequest = null },
            sheetState = detailSheetState,
        ) { _ ->
            FullActivityPage(
                title = request.title,
                totalCount = baseFilter.apply(rangeStats.transactions).size,
                transactions = transactions,
                selectedFilter = detailFilter,
                defaultFilter = baseFilter,
                categories = categories,
                onFilterChange = { detailFilter = it },
                onEdit = { editingTransaction = it },
                onDelete = { deletingTransaction = it },
                transactionTitleStyle = MaterialTheme.typography.bodyLarge,
                transactionTitleFontWeight = FontWeight.Normal,
                transactionAmountStyle = MaterialTheme.typography.bodyLarge,
                transactionAmountFontWeight = FontWeight.Normal,
            )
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
                detailRequest = null
            },
        )
    }

    deletingTransaction?.let { transaction ->
        GlassAlertDialog(
            onDismissRequest = { deletingTransaction = null },
            title = { Text("删除这笔账单？") },
            text = { Text("${transaction.categoryName} · ${transaction.note} · ${formatMoney(transaction.amountCents)}") },
            confirmButton = {
                DialogActionButton(
                    text = "确认删除",
                    destructive = true,
                    filled = true,
                    onClick = {
                        viewModel.deleteTransaction(transaction.id)
                        deletingTransaction = null
                    },
                )
            },
            dismissButton = {
                DialogActionButton(text = "取消", onClick = { deletingTransaction = null })
            },
        )
    }
}

@Composable
private fun ChartCard(
    title: String,
    meta: String,
    active: Boolean,
    placeholderHeight: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    Surface(
        color = FrostedSurface,
        border = BorderStroke(0.35.dp, FrostedStroke.copy(alpha = 0.22f)),
        shadowElevation = 0.dp,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(meta, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            AnimatedVisibility(
                visible = active,
                enter = fadeIn(animationSpec = LedgerMotion.mediumTween()),
                exit = fadeOut(animationSpec = LedgerMotion.fastTween()),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    content()
                }
            }
            AnimatedVisibility(
                visible = !active,
                enter = fadeIn(animationSpec = LedgerMotion.fastTween()),
                exit = fadeOut(animationSpec = LedgerMotion.fastTween()),
            ) {
                ChartPlaceholder(placeholderHeight)
            }
        }
    }
}

@Composable
private fun ChartPlaceholder(height: androidx.compose.ui.unit.Dp) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height * 0.56f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.26f)),
        )
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (index == 1) 0.72f else 0.90f)
                    .height(20.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.20f)),
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TrendChart(
    days: List<DailySummary>,
    selectedMonth: YearMonth,
    axisMaxYuan: Float,
    visibleCount: Int,
    externalRange: ClosedRange<LocalDate>,
    onInteractionChange: (Boolean) -> Unit,
    onDaySelected: (LocalDate) -> Unit,
    onRangeChange: (ClosedRange<LocalDate>) -> Unit,
    onVisibleCountChange: (Int) -> Unit,
) {
    val entries = remember(days) {
        days.mapIndexed { index, item -> Entry(index.toFloat(), item.expenseCents / 100f) }
    }
    val lineColor = Blush.copy(alpha = 0.98f).toArgb()
    val fillColor = Blush.copy(alpha = 0.14f).toArgb()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.26f).toArgb()
    val axisColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f).toArgb()
    val feedback = LocalLedgerFeedback.current
    val localView = LocalView.current
    val dayFormatter = remember(days, externalRange) {
        object : ValueFormatter() {
            override fun getFormattedValue(value: Float): String {
                val index = value.roundToInt()
                val item = days.getOrNull(index) ?: return ""
                if (item.date !in externalRange) return ""
                return formatAxisDayLabel(item.date, externalRange)
            }
        }
    }
    fun LineDataSet.applyTrendStyle() {
        color = lineColor
        setDrawCircles(false)
        lineWidth = 1.8f
        mode = LineDataSet.Mode.CUBIC_BEZIER
        cubicIntensity = 0.18f
        setDrawFilled(true)
        setFillColor(fillColor)
        fillAlpha = 66
        setDrawValues(false)
        highLightColor = Blush.copy(alpha = 0.56f).toArgb()
        highlightLineWidth = 1.05f
        setDrawHorizontalHighlightIndicator(true)
        setDrawVerticalHighlightIndicator(true)
        setDrawHighlightIndicators(true)
    }
    val lineData = remember(entries, lineColor, fillColor) {
        val dataSet = LineDataSet(entries, "").apply { applyTrendStyle() }
        LineData(dataSet)
    }
    val yHitSlopPx = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }
    val visibleDays = selectedMonth.lengthOfMonth()
    var appliedAxisMax by remember { mutableStateOf<Float?>(null) }
    var axisAnimator by remember { mutableStateOf<ValueAnimator?>(null) }
    var discreteVisibleCount by remember(selectedMonth, visibleCount) { mutableStateOf(visibleCount) }
    var lastFeedbackDayIndex by remember { mutableStateOf<Int?>(null) }
    var trackingTrendTouch by remember { mutableStateOf(false) }
    var axisMarker by remember(selectedMonth, days) { mutableStateOf<TrendAxisMarker?>(null) }
    var appliedExternalRange by remember(selectedMonth) { mutableStateOf<ClosedRange<LocalDate>?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            axisAnimator?.cancel()
        }
    }

    fun LineChart.updateAxisMarker(index: Int) {
        val item = days.getOrNull(index) ?: return
        if (item.date !in externalRange) {
            axisMarker = null
            return
        }
        val entry = data?.getDataSetByIndex(0)?.getEntryForXValue(index.toFloat(), Float.NaN) ?: return
        val pixel = getTransformer(com.github.mikephil.charting.components.YAxis.AxisDependency.LEFT)
            .getPixelForValues(entry.x, entry.y)
        axisMarker = TrendAxisMarker(
            xPx = pixel.x.toFloat(),
            yPx = pixel.y.toFloat(),
            date = item.date,
            dayText = item.date.dayOfMonth.toString(),
            amountText = compactMoney(item.expenseCents / 100f),
        )
    }

    fun LineChart.refreshAxisMarkerFromHighlight() {
        if (appliedExternalRange != externalRange) return
        val index = highlighted
            ?.firstOrNull()
            ?.x
            ?.roundToInt()
            ?: return
        val date = days.getOrNull(index)?.date ?: return
        if (date in externalRange) {
            updateAxisMarker(index)
        }
    }

    fun LineChart.selectTrendIndex(index: Int, fromUser: Boolean) {
        val item = days.getOrNull(index) ?: return
        if (item.date !in externalRange) return
        highlightValue(index.toFloat(), 0)
        updateAxisMarker(index)
        if (fromUser && lastFeedbackDayIndex != index) {
            feedback?.perform(localView, LedgerFeedbackKind.Select)
            lastFeedbackDayIndex = index
        }
        onDaySelected(item.date)
    }

    fun LineChart.syncTrendSelection(index: Int, fromUser: Boolean) {
        val item = days.getOrNull(index) ?: return
        if (item.date !in externalRange) {
            highlightValues(null)
            axisMarker = null
            return
        }
        updateAxisMarker(index)
        if (fromUser && lastFeedbackDayIndex != index) {
            feedback?.perform(localView, LedgerFeedbackKind.Select)
            lastFeedbackDayIndex = index
        }
        onDaySelected(item.date)
    }

    fun LineChart.previewAt(x: Float, y: Float, requireNearLine: Boolean): Boolean {
        val content = viewPortHandler.contentRect
        val clampedX = x.coerceIn(content.left, content.right)
        val highlight = getHighlightByTouchPoint(clampedX, y) ?: return false
        if (requireNearLine) {
            val entry = data?.getDataSetByIndex(0)?.getEntryForXValue(highlight.x, Float.NaN) ?: return false
            val pixel = getTransformer(com.github.mikephil.charting.components.YAxis.AxisDependency.LEFT)
                .getPixelForValues(entry.x, entry.y)
            val nearX = abs(pixel.x.toFloat() - clampedX) < 34f
            val insideFilledPeak = y >= pixel.y.toFloat() - yHitSlopPx && y <= content.bottom + yHitSlopPx
            if (!nearX || !insideFilledPeak) return false
        }
        val index = highlight.x.roundToInt()
        val date = days.getOrNull(index)?.date ?: return false
        if (date !in externalRange) return false
        selectTrendIndex(index, fromUser = true)
        return true
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                com.github.mikephil.charting.utils.Utils.init(context)
                LineChart(context).apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setNoDataText("")
                description.isEnabled = false
                legend.isEnabled = false
                isDragEnabled = false
                setScaleEnabled(false)
                setScaleYEnabled(false)
                isDoubleTapToZoomEnabled = false
                setPinchZoom(false)
                setDrawGridBackground(false)
                minOffset = 4f
                extraTopOffset = 2f
                extraBottomOffset = 10f
                axisRight.isEnabled = false
                axisLeft.axisMinimum = 0f
                axisLeft.spaceTop = 0f
                axisLeft.spaceBottom = 0f
                axisLeft.textColor = labelColor
                axisLeft.gridColor = gridColor
                axisLeft.axisLineColor = axisColor
                axisLeft.valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float): String = compactMoney(value)
                }
                axisLeft.setLabelCount(6, false)
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.textColor = labelColor
                xAxis.gridColor = gridColor
                xAxis.axisLineColor = axisColor
                xAxis.granularity = 1f
                xAxis.valueFormatter = dayFormatter
                data = lineData
                (data?.getDataSetByIndex(0) as? LineDataSet)?.applyTrendStyle()
                notifyDataSetChanged()
                post {
                    notifyDataSetChanged()
                    invalidate()
                }
                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            onInteractionChange(true)
                            lastFeedbackDayIndex = null
                            val handled = previewAt(event.x, event.y, requireNearLine = true)
                            trackingTrendTouch = handled
                            view.parent?.requestDisallowInterceptTouchEvent(trackingTrendTouch)
                            handled
                        }
                        MotionEvent.ACTION_MOVE -> {
                            onInteractionChange(true)
                            val handled = previewAt(event.x, event.y, requireNearLine = false)
                            if (trackingTrendTouch || handled) {
                                trackingTrendTouch = true
                                view.parent?.requestDisallowInterceptTouchEvent(true)
                                true
                            } else {
                                view.parent?.requestDisallowInterceptTouchEvent(false)
                                false
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            lastFeedbackDayIndex = null
                            trackingTrendTouch = false
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                            onInteractionChange(false)
                            true
                        }
                        else -> false
                    }
                }
                }
                },
                update = { chart ->
            if (chart.data !== lineData) {
                chart.data = lineData
            }
            (chart.data?.getDataSetByIndex(0) as? LineDataSet)?.applyTrendStyle()
            chart.xAxis.valueFormatter = dayFormatter
            if (appliedAxisMax != axisMaxYuan) {
                chart.axisLeft.setLabelCount(axisLabelCount(axisMaxYuan), false)
                chart.axisLeft.granularity = axisGranularity(axisMaxYuan)
                val fromAxisMax = appliedAxisMax ?: chart.axisLeft.axisMaximum.takeIf { it.isFinite() && it > 0f } ?: axisMaxYuan
                axisAnimator?.cancel()
                if (appliedAxisMax == null || abs(fromAxisMax - axisMaxYuan) < 0.5f) {
                    chart.axisLeft.axisMaximum = axisMaxYuan
                    chart.notifyDataSetChanged()
                    chart.invalidate()
                } else {
                    axisAnimator = ValueAnimator.ofFloat(fromAxisMax, axisMaxYuan).apply {
                        duration = 260L
                        interpolator = OvershootInterpolator(0.72f)
                        addUpdateListener { animator ->
                            chart.axisLeft.axisMaximum = animator.animatedValue as Float
                            chart.notifyDataSetChanged()
                            chart.invalidate()
                            chart.refreshAxisMarkerFromHighlight()
                        }
                        start()
                    }
                }
                appliedAxisMax = axisMaxYuan
            }
            chart.notifyDataSetChanged()
            chart.calculateOffsets()
            val span = (discreteVisibleCount.coerceIn(7, visibleDays) - 1).toFloat()
            chart.setVisibleXRange(span, span)
            val externalStartIndex = days.indexOfFirst { it.date == externalRange.start }
            val visibleEndIndex = if (externalStartIndex >= 0) {
                (externalStartIndex + discreteVisibleCount - 1).coerceAtMost(days.lastIndex)
            } else {
                -1
            }
            if (externalStartIndex >= 0 && visibleEndIndex >= externalStartIndex) {
                chart.xAxis.axisMinimum = externalStartIndex.toFloat()
                chart.xAxis.axisMaximum = visibleEndIndex.toFloat()
                chart.xAxis.setLabelCount(axisLabelCountForWindow(visibleEndIndex - externalStartIndex + 1), true)
                if (chart.lowestVisibleX < externalStartIndex - 0.02f || abs(chart.lowestVisibleX - externalStartIndex) > 0.5f) {
                    chart.moveViewToX(externalStartIndex.toFloat())
                }
                val highlightedIndex = chart.highlighted?.firstOrNull()?.x?.roundToInt()
                val rangeChanged = appliedExternalRange != externalRange
                if (rangeChanged || highlightedIndex == null || highlightedIndex !in externalStartIndex..visibleEndIndex) {
                    appliedExternalRange = externalRange
                    lastFeedbackDayIndex = null
                    trackingTrendTouch = false
                    chart.highlightValues(null)
                    axisMarker = null
                    chart.selectTrendIndex(externalStartIndex, fromUser = false)
                }
            }
            chart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                override fun onValueSelected(e: com.github.mikephil.charting.data.Entry?, h: Highlight?) {
                    val index = e?.x?.roundToInt() ?: h?.x?.roundToInt() ?: return
                    chart.syncTrendSelection(index, fromUser = true)
                }

                override fun onNothingSelected() = Unit
            })
            chart.invalidate()
            chart.post {
                if (externalStartIndex >= 0 && visibleEndIndex >= externalStartIndex) {
                    val chartRange = days[externalStartIndex].date..days[visibleEndIndex].date
                    if (chartRange != externalRange) onRangeChange(chartRange)
                    if (chart.highlighted.isNullOrEmpty()) chart.selectTrendIndex(externalStartIndex, fromUser = false)
                }
                chart.refreshAxisMarkerFromHighlight()
            }
                },
            )
            axisMarker?.takeIf { it.date in externalRange }?.let { marker ->
                TrendAxisOverlay(marker = marker)
            }
        }
        AxisRangeTabs(
            selectedCount = discreteVisibleCount,
            monthLength = visibleDays,
            onSelect = { count ->
                discreteVisibleCount = count.coerceIn(7, visibleDays)
                onVisibleCountChange(discreteVisibleCount)
                feedback?.perform(localView, LedgerFeedbackKind.Select)
            },
        )
    }
}

@Composable
private fun TrendAxisOverlay(marker: TrendAxisMarker) {
    val density = LocalDensity.current
    val amountYOffset = with(density) { (marker.yPx - 14.dp.toPx()).roundToInt() }
    val dayXOffset = with(density) { (marker.xPx - 14.dp.toPx()).roundToInt() }
    val dayYOffset = with(density) { 3.dp.toPx().roundToInt() }
    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(2, amountYOffset) },
            color = FrostedSurface.copy(alpha = 0.58f),
            border = BorderStroke(0.6.dp, Blush.copy(alpha = 0.16f)),
            shape = MaterialTheme.shapes.medium,
            shadowElevation = 0.dp,
        ) {
            Text(
                marker.amountText,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                color = Blush.copy(alpha = 0.70f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset { IntOffset(dayXOffset, dayYOffset) },
            color = FrostedSurface.copy(alpha = 0.58f),
            border = BorderStroke(0.6.dp, Blush.copy(alpha = 0.16f)),
            shape = MaterialTheme.shapes.medium,
            shadowElevation = 0.dp,
        ) {
            Text(
                marker.dayText,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                color = Blush.copy(alpha = 0.70f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AxisRangeTabs(
    selectedCount: Int,
    monthLength: Int,
    onSelect: (Int) -> Unit,
) {
    val options = remember(monthLength) {
        listOf(
            7 to "7",
            15 to "15",
            monthLength to "Month",
        ).distinctBy { it.first }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (count, label) ->
            val selected = selectedCount == count
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .softClickable(shape = MaterialTheme.shapes.medium) { onSelect(count) },
                shape = MaterialTheme.shapes.medium,
                color = if (selected) Color.White.copy(alpha = 0.70f) else FrostedSurface.copy(alpha = 0.34f),
                border = BorderStroke(1.dp, if (selected) Blush.copy(alpha = 0.48f) else FrostedStroke.copy(alpha = 0.42f)),
                shadowElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        label,
                        color = if (selected) Blush else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendStatsRow(
    range: ClosedRange<LocalDate>,
    selectedDay: LocalDate,
    days: List<DailySummary>,
) {
    val rangeDays = remember(days, range) { days.filter { it.date in range } }
    val highest = remember(rangeDays) { rangeDays.maxByOrNull { it.expenseCents } ?: rangeDays.firstOrNull() }
    val lowest = remember(rangeDays) {
        rangeDays
            .filter { it.expenseCents > 0L }
            .minByOrNull { it.expenseCents }
            ?: rangeDays.firstOrNull()
    }
    val selectedSummary = remember(days, selectedDay) {
        days.firstOrNull { it.date == selectedDay } ?: DailySummary(selectedDay, 0L, 0L)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 4.dp),
        ) {
            Fact("最高", formatWholeMoney(highest?.expenseCents ?: 0L), highest?.date?.dayLabel().orEmpty(), Blush, Modifier.weight(1f))
            Fact("最低", formatWholeMoney(lowest?.expenseCents ?: 0L), lowest?.date?.dayLabel().orEmpty(), IncomeColor, Modifier.weight(1f))
            Fact("支出", formatWholeMoney(selectedSummary.expenseCents), selectedDay.dayLabel(), Blush, Modifier.weight(1f))
            Fact("收入", formatWholeMoney(selectedSummary.incomeCents), selectedDay.dayLabel(), IncomeColor, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Fact(label: String, value: String, caption: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        Text(value, color = color, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Clip)
        Text(caption.ifBlank { "-" }, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun CategoryShare(
    categories: List<CategorySummary>,
    totalExpenseCents: Long,
    selectedSlice: CategorySlice?,
    onPreviewSlice: (CategorySlice) -> Unit,
    onClearPreview: () -> Unit,
    onOpenCategory: (CategorySummary) -> Unit,
    onOpenAllExpense: () -> Unit,
    onChartInteractionChange: (Boolean) -> Unit,
) {
    if (categories.isEmpty() || totalExpenseCents <= 0L) {
        EmptyState("记一笔支出后会生成占比")
        return
    }
    val slices = remember(categories) { buildSlices(categories) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CategoryPie(
            slices = slices,
            totalExpenseCents = totalExpenseCents,
            selectedSlice = selectedSlice,
            onPreviewSlice = onPreviewSlice,
            onClearPreview = onClearPreview,
            onOpenSlice = { slice -> slice.category?.let(onOpenCategory) ?: onOpenAllExpense() },
            onChartInteractionChange = onChartInteractionChange,
        )
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            slices.forEach { slice ->
                CategoryLegend(slice, totalExpenseCents, selected = selectedSlice?.name == slice.name) {
                    slice.category?.let(onOpenCategory) ?: onOpenAllExpense()
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CategoryPie(
    slices: List<CategorySlice>,
    totalExpenseCents: Long,
    selectedSlice: CategorySlice?,
    onPreviewSlice: (CategorySlice) -> Unit,
    onClearPreview: () -> Unit,
    onOpenSlice: (CategorySlice) -> Unit,
    onChartInteractionChange: (Boolean) -> Unit,
) {
    val colors = slices.map { it.color.toArgb() }
    val feedback = LocalLedgerFeedback.current
    val localView = LocalView.current
    var lastFeedbackSliceName by remember { mutableStateOf<String?>(null) }
    var pieChartRef by remember { mutableStateOf<PieChart?>(null) }
    var activePieShift by remember { mutableStateOf(0f) }
    var pieShiftAnimator by remember { mutableStateOf<ValueAnimator?>(null) }
    var pressingSlice by remember { mutableStateOf(false) }

    fun setPieShift(shift: Float) {
        activePieShift = shift
        (pieChartRef?.data?.getDataSetByIndex(0) as? PieDataSet)?.setSelectionShift(shift)
        pieChartRef?.invalidate()
    }

    fun animatePieShift(target: Float) {
        pieShiftAnimator?.cancel()
        pieShiftAnimator = ValueAnimator.ofFloat(activePieShift, target).apply {
            duration = if (target > activePieShift) 210L else 150L
            interpolator = if (target > activePieShift) OvershootInterpolator(1.65f) else null
            addUpdateListener { animator -> setPieShift(animator.animatedValue as Float) }
            start()
        }
    }

    fun clearPieShift() {
        pieShiftAnimator?.cancel()
        setPieShift(0f)
    }

    fun PieChart.sliceAt(x: Float, y: Float): CategorySlice? {
        val highlight = getHighlightByTouchPoint(x, y) ?: return null
        return slices.getOrNull(highlight.x.roundToInt())
    }
    fun PieChart.previewAt(x: Float, y: Float): CategorySlice? {
        val highlight = getHighlightByTouchPoint(x, y) ?: return null
        highlightValue(highlight, true)
        return slices.getOrNull(highlight.x.roundToInt())?.also { slice ->
            if (lastFeedbackSliceName != slice.name) {
                feedback?.perform(localView, LedgerFeedbackKind.Select)
                lastFeedbackSliceName = slice.name
                animatePieShift(8f)
            }
            onPreviewSlice(slice)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(228.dp),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
                .pointerInteropFilter { event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> onChartInteractionChange(false)
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onChartInteractionChange(false)
                    }
                    false
                },
            factory = { context ->
                com.github.mikephil.charting.utils.Utils.init(context)
                var activeSlice: CategorySlice? = null
                var downSlice: CategorySlice? = null
                var consumedPieGesture = false
                PieChart(context).apply {
                    pieChartRef = this
                    description.isEnabled = false
                    legend.isEnabled = false
                    setUsePercentValues(true)
                    setDrawEntryLabels(false)
                    isRotationEnabled = false
                    isHighlightPerTapEnabled = true
                    holeRadius = 55f
                    transparentCircleRadius = 59f
                    setDrawCenterText(false)
                    minOffset = 4f
                    setOnTouchListener { view, event ->
                        fun clearPreview() {
                            activeSlice = null
                            downSlice = null
                            consumedPieGesture = false
                            pressingSlice = false
                            lastFeedbackSliceName = null
                            onChartInteractionChange(false)
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                            onClearPreview()
                            highlightValues(null)
                            clearPieShift()
                            invalidate()
                        }
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                downSlice = previewAt(event.x, event.y)
                                activeSlice = downSlice
                                consumedPieGesture = downSlice != null
                                pressingSlice = consumedPieGesture
                                view.parent?.requestDisallowInterceptTouchEvent(consumedPieGesture)
                                onChartInteractionChange(consumedPieGesture)
                                consumedPieGesture
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if (!consumedPieGesture) return@setOnTouchListener false
                                previewAt(event.x, event.y)?.let { activeSlice = it }
                                view.parent?.requestDisallowInterceptTouchEvent(true)
                                onChartInteractionChange(true)
                                true
                            }
                            MotionEvent.ACTION_UP -> {
                                val upSlice = sliceAt(event.x, event.y)
                                val target = if (consumedPieGesture) upSlice else null
                                val handled = consumedPieGesture
                                if (target != null) {
                                    onOpenSlice(target)
                                    clearPreview()
                                } else {
                                    clearPreview()
                                }
                                handled
                            }
                            MotionEvent.ACTION_CANCEL -> {
                                val handled = consumedPieGesture
                                clearPreview()
                                handled
                            }
                            else -> false
                        }
                    }
                }
            },
            update = { chart ->
                pieChartRef = chart
                val entries = slices.mapIndexed { index, slice -> PieEntry(slice.amountCents.toFloat(), slice.name, index) }
                val dataSet = PieDataSet(entries, "").apply {
                    this.colors = colors
                    sliceSpace = 2.8f
                    setSelectionShift(activePieShift)
                    setDrawValues(true)
                    valueTextColor = android.graphics.Color.WHITE
                    valueTextSize = 13f
                    valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float): String =
                            if (value >= 8f) "${value.roundToInt()}%" else ""
                    }
                }
                chart.data = PieData(dataSet)
                chart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                    override fun onValueSelected(e: com.github.mikephil.charting.data.Entry?, h: Highlight?) {
                        val slice = slices.getOrNull(h?.x?.roundToInt() ?: -1) ?: return
                        onPreviewSlice(slice)
                    }

                    override fun onNothingSelected() = Unit
                })
                chart.setDrawCenterText(false)
                val selectedIndex = selectedSlice?.let { target -> slices.indexOfFirst { it.name == target.name } } ?: -1
                if (selectedIndex >= 0) {
                    chart.highlightValue(selectedIndex.toFloat(), 0)
                } else {
                    chart.highlightValues(null)
                }
                chart.invalidate()
            },
        )
        if (pressingSlice) selectedSlice?.let { slice ->
            PieHoverLabel(slice = slice, total = totalExpenseCents)
        }
    }
}

@Composable
private fun PieHoverLabel(slice: CategorySlice, total: Long) {
    val categoryTextStyle = MaterialTheme.typography.bodySmall
    val categoryTextWeight = FontWeight.Normal
    Surface(
        modifier = Modifier
            .wrapContentWidth()
            .offset(y = 4.dp),
        color = FrostedSurface.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, slice.color.copy(alpha = 0.38f)),
        shadowElevation = 7.dp,
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(slice.color),
            )
            Text(
                slice.name,
                color = MaterialTheme.colorScheme.onSurface,
                style = categoryTextStyle,
                fontWeight = categoryTextWeight,
                maxLines = 1,
            )
            Text(
                "${percentText(slice.amountCents, total)} · ${formatMoney(slice.amountCents)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = categoryTextStyle,
                fontWeight = categoryTextWeight,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CategoryLegend(slice: CategorySlice, total: Long, selected: Boolean, onClick: () -> Unit) {
    val categoryTextStyle = MaterialTheme.typography.bodyMedium
    val categoryTextWeight = FontWeight.Normal
    val dotSize by animateDpAsState(
        targetValue = if (selected) 13.dp else 10.dp,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.72f),
        label = "categoryLegendDot",
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = if (selected) 1.012f else 1f
                scaleY = if (selected) 1.012f else 1f
            }
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick),
        color = Color.Transparent,
        border = BorderStroke(0.dp, Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(slice.color),
            )
            Text(
                slice.name,
                modifier = Modifier.weight(1f),
                style = categoryTextStyle,
                fontWeight = categoryTextWeight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${percentText(slice.amountCents, total)} · ${formatMoney(slice.amountCents)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = categoryTextStyle,
                fontWeight = categoryTextWeight,
                maxLines = 1,
                textAlign = TextAlign.End,
            )
        }
    }
}

private data class CategorySlice(
    val category: CategorySummary?,
    val name: String,
    val amountCents: Long,
    val color: Color,
)

private fun buildSlices(categories: List<CategorySummary>): List<CategorySlice> {
    val palette = listOf(
        Color(0xFFE78699),
        Color(0xFFE2AB5C),
        Color(0xFF82CBB7),
        Color(0xFF8EA8E8),
        Color(0xFFB79AE6),
        Color(0xFF8FCB8F),
    )
    val primary = categories.take(6).mapIndexed { index, item ->
        CategorySlice(
            category = item,
            name = item.categoryName,
            amountCents = item.amountCents,
            color = Color(item.categoryColor).takeIf { item.categoryColor != 0L } ?: palette[index % palette.size],
        )
    }
    val other = categories.drop(6).sumOf { it.amountCents }
    return if (other > 0L) {
        primary + CategorySlice(null, "其他", other, Color(0xFFB7C4C0))
    } else {
        primary
    }
}

private fun filterFor(kind: DetailKind, category: CategorySummary?): ActivityFilterState {
    val type = when (kind) {
        DetailKind.Expense -> setOf(TransactionType.EXPENSE)
        DetailKind.Income -> setOf(TransactionType.INCOME)
        DetailKind.All -> emptySet()
    }
    return ActivityFilterState(
        types = type,
        categories = category?.let { setOf(it.categoryName) } ?: emptySet(),
    )
}

private fun defaultAxisRangeFor(month: YearMonth): AxisWindow {
    val today = LocalDate.now()
    val visibleCount = if (YearMonth.from(today) == month) {
        when {
            today.dayOfMonth <= 7 -> 7
            today.dayOfMonth <= 15 -> 15
            else -> month.lengthOfMonth()
        }
    } else {
        month.lengthOfMonth()
    }
    return axisWindowFor(month.atDay(1), visibleCount)
}

/**
 * 根据当前横坐标可见天数步进，步长 = visibleCount。
 *
 * Month 模式（end - start + 1 == 当月实际天数）：左右步进整月
 *   - 左端点严格 1 号，右端点严格 atEndOfMonth()
 *
 * 7/15 模式：左端点吸附到 [1, 1+step, 1+2*step, ...]，步长=step
 *   - 步进后立即对齐到最近合法 grid 点，确保不发生 2,3,4,9 等偏移
 */
private fun shiftAxisWindow(
    range: ClosedRange<LocalDate>,
    visibleCount: Int,
    previous: Boolean,
): AxisWindow {
    val startMonth = YearMonth.from(range.start)
    val monthLen = startMonth.lengthOfMonth()

    // Month 模式判断：range 覆盖整个月 或 visibleCount >= 月天数
    val isMonthMode = range.start.dayOfMonth == 1 && range.endInclusive == startMonth.atEndOfMonth()

    if (isMonthMode) {
        val newMonth = if (previous) startMonth.minusMonths(1) else startMonth.plusMonths(1)
        return AxisWindow(
            newMonth.atDay(1)..newMonth.atEndOfMonth(),
            newMonth.lengthOfMonth(), // visibleCount 更新为新月的实际天数
        )
    }

    // 7/15 模式：统一使用 [1, 1+step, 1+2*step, ...] 对齐 grid
    val step = visibleCount
    val gridDays = generateSequence(1) { it + step }.takeWhile { it <= monthLen }.toList()
    val currentDay = range.start.dayOfMonth
    val currentIdx = gridDays.indexOfFirst { it >= currentDay }.let { if (it < 0) gridDays.lastIndex else it }
    val alignedStart = if (previous) {
        if (currentIdx > 0) startMonth.atDay(gridDays[currentIdx - 1])
        else {
            val prevMonth = startMonth.minusMonths(1)
            val prevLen = prevMonth.lengthOfMonth()
            val prevGrid = generateSequence(1) { it + step }.takeWhile { it <= prevLen }.toList()
            prevMonth.atDay(prevGrid.last())
        }
    } else {
        if (currentIdx < gridDays.lastIndex) startMonth.atDay(gridDays[currentIdx + 1])
        else startMonth.plusMonths(1).atDay(1)
    }

    val endMonth = YearMonth.from(alignedStart)
    val newEnd = if (endMonth != startMonth && alignedStart.dayOfMonth == 1) {
        endMonth.atDay(step.coerceAtMost(endMonth.lengthOfMonth()))
    } else {
        alignedStart.plusDays((step - 1).toLong())
    }

    return AxisWindow(alignedStart..newEnd, visibleCount)
}

private fun axisWindowFor(start: LocalDate, requestedVisibleCount: Int): AxisWindow {
    val month = YearMonth.from(start)
    val monthLen = month.lengthOfMonth()
    val visibleCount = requestedVisibleCount.coerceIn(7, monthLen)
    // Month 模式：左端点1号，右端点月末最后一天
    if (visibleCount >= monthLen) {
        return AxisWindow(month.atDay(1)..month.atEndOfMonth(), visibleCount)
    }
    val end = start.plusDays((visibleCount - 1).toLong())
    return AxisWindow(start..end, visibleCount)
}

private fun buildTrendDays(items: List<DailySummary>, selectedMonth: YearMonth): List<DailySummary> {
    val start = selectedMonth.minusMonths(2).atDay(1)
    val end = selectedMonth.plusMonths(2).atEndOfMonth()
    val byDate = items.associateBy { it.date }
    return generateSequence(start) { date -> if (date < end) date.plusDays(1) else null }
        .map { date -> byDate[date] ?: DailySummary(date, 0L, 0L) }
        .toList()
}

private fun axisLabelCountForWindow(dayCount: Int): Int {
    return when {
        dayCount <= 7 -> dayCount.coerceAtLeast(2)
        dayCount <= 15 -> 5
        else -> 6
    }
}

private fun formatAxisDayLabel(date: LocalDate, range: ClosedRange<LocalDate>): String {
    val crossesMonth = YearMonth.from(range.start) != YearMonth.from(range.endInclusive)
    val isEdge = date == range.start || date == range.endInclusive
    return if (crossesMonth && isEdge) {
        val month = DateTimeFormatter.ofPattern("MMM", java.util.Locale.ENGLISH)
        "${date.format(month)} ${date.dayOfMonth}"
    } else {
        date.dayOfMonth.toString()
    }
}

private fun formatRangeLabel(range: ClosedRange<LocalDate>): String {
    val month = DateTimeFormatter.ofPattern("MMM", java.util.Locale.ENGLISH)
    return if (YearMonth.from(range.start) == YearMonth.from(range.endInclusive)) {
        "${range.start.format(month)} ${range.start.dayOfMonth}-${range.endInclusive.dayOfMonth}"
    } else {
        "${range.start.format(month)} ${range.start.dayOfMonth}-${range.endInclusive.format(month)} ${range.endInclusive.dayOfMonth}"
    }
}

private fun formatRangeTitle(range: ClosedRange<LocalDate>): String =
    "${formatRangeLabel(range)}, ${range.endInclusive.year}"

private fun LocalDate.dayLabel(): String = "${monthValue}月${dayOfMonth}日"

private fun calculateAxisMax(maxYuan: Float): Float {
    if (maxYuan <= 0f) return 100f
    val marks = listOf(100f, 200f, 500f, 1_000f, 2_000f, 3_000f, 4_000f, 5_000f, 6_000f, 8_000f, 10_000f)
    val target = maxYuan * 1.06f
    marks.firstOrNull { it >= target }?.let { return it }
    val step = 5_000f
    return kotlin.math.ceil(target / step).toInt().coerceAtLeast(3) * step
}

private fun axisLabelCount(axisMaxYuan: Float): Int {
    val steps = listOf(20f, 50f, 100f, 200f, 500f, 1_000f, 2_000f, 5_000f, 10_000f)
    val step = steps.firstOrNull { candidate ->
        val count = axisMaxYuan / candidate
        count in 3f..6f
    } ?: return 5
    return (axisMaxYuan / step).roundToInt() + 1
}

private fun axisGranularity(axisMaxYuan: Float): Float {
    val steps = listOf(20f, 50f, 100f, 200f, 500f, 1_000f, 2_000f, 5_000f, 10_000f)
    return steps.firstOrNull { candidate ->
        val count = axisMaxYuan / candidate
        count in 3f..6f
    } ?: (axisMaxYuan / 4f).coerceAtLeast(20f)
}

private fun compactMoney(value: Float): String =
    when {
        value >= 10_000f -> "${(value / 10_000f).roundToInt()}w"
        value >= 1_000f -> "${(value / 1_000f).roundToInt()}k"
        else -> value.roundToInt().toString()
    }

private fun percentText(amount: Long, total: Long): String =
    if (total <= 0L) "0%" else "${((amount * 100f) / total).roundToInt()}%"
