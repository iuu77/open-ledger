package com.ledgerai.feature.chat

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.ledgerai.core.designsystem.Blush
import com.ledgerai.core.designsystem.FrostedStroke
import com.ledgerai.core.designsystem.FrostedSurface
import com.ledgerai.core.designsystem.IncomeColor
import com.ledgerai.core.designsystem.Ink
import com.ledgerai.core.designsystem.Mint
import com.ledgerai.core.designsystem.MintLight
import com.ledgerai.core.designsystem.Muted
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.isSystemUncategorized
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.TransactionType
import com.ledgerai.core.ui.ActionPillButton
import com.ledgerai.core.ui.CategoryBadge
import com.ledgerai.core.ui.CategorySelectorGrid
import com.ledgerai.core.ui.DialogActionButton
import com.ledgerai.core.ui.EmptyState
import com.ledgerai.core.ui.GlassCard
import com.ledgerai.core.ui.LedgerTopBar
import com.ledgerai.core.ui.SoftIconButton
import com.ledgerai.core.ui.SoftOutlinedTextField
import com.ledgerai.core.ui.BudgetProgress
import com.ledgerai.core.ui.TransactionCard
import com.ledgerai.core.ui.TransactionCardSpacing
import com.ledgerai.core.ui.TransactionEditorSheet
import com.ledgerai.core.ui.categoryVisual
import com.ledgerai.core.ui.formatMoney
import com.ledgerai.core.ui.formatWholeMoney
import com.ledgerai.core.ui.softClickable
import com.ledgerai.feature.home.BudgetDetailSheet
import com.ledgerai.feature.transaction.ChatMessage
import com.ledgerai.feature.transaction.ChatCategoryPreview
import com.ledgerai.feature.transaction.LedgerViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ChatBottomBarHeight = 76.dp
private val ChatBottomEdgeGap = 2.dp
private const val ChatQuickActionsPrefs = "chat_quick_actions"
private const val ChatQuickActionsOrderKey = "order"

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(viewModel: LedgerViewModel) {
    val messages by viewModel.chatUiState.collectAsState()
    val categories by viewModel.categoriesUiState.collectAsState()
    val homeState by viewModel.homeUiState.collectAsState()
    var input by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var selectedTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var selectedCategoryPreview by remember { mutableStateOf<ChatCategoryPreview?>(null) }
    var selectedCategoryAnalysis by remember { mutableStateOf<List<ChatCategoryPreview>?>(null) }
    var selectedMetricDetail by remember { mutableStateOf<ChatMetricDetail?>(null) }
    var showBudgetDetail by remember { mutableStateOf(false) }
    var highlightedMessageId by remember { mutableStateOf<Long?>(null) }
    var deletingChatMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var inputFocused by remember { mutableStateOf(false) }
    val searchResults = remember(messages, query) {
        val keyword = query.trim()
        if (keyword.isBlank()) emptyList() else messages.mapIndexedNotNull { index, message ->
            if (message.fromUser && message.matchesChatQuery(keyword)) index to message else null
        }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = messages.lastIndex.coerceAtLeast(0),
    )
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var hasPositionedToLatest by remember { mutableStateOf(false) }
    val clearFocusOnScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y != 0f) focusManager.clearFocus(force = true)
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            if (!hasPositionedToLatest) {
                listState.scrollToItem(messages.lastIndex)
                hasPositionedToLatest = true
            } else {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }
    val sendInput = {
        if (input.isNotBlank()) {
            viewModel.sendChat(input)
            input = ""
        }
    }
    val chatPanelShape = RoundedCornerShape(12.dp)
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val keyboardActuallyVisible = imeBottom > 120.dp
    val bottomInputLimit = if (keyboardActuallyVisible) {
        imeBottom + ChatBottomEdgeGap
    } else {
        ChatBottomBarHeight + ChatBottomEdgeGap
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        LedgerTopBar(
            title = "对话",
            navigationIcon = null,
            navigationDescription = null,
            actionIcon = Icons.Outlined.Search,
            actionDescription = "搜索历史",
            onNavigationClick = {},
            onActionClick = { showSearch = true },
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 4.dp, end = 14.dp, bottom = 4.dp)
                .clip(chatPanelShape)
                .weight(1f),
            shape = chatPanelShape,
            color = FrostedSurface.copy(alpha = 0.55f),
            border = BorderStroke(0.5.dp, FrostedStroke.copy(alpha = 0.35f)),
            shadowElevation = 0.dp,
        ) {
            LazyColumn(
                modifier = Modifier
                    .nestedScroll(clearFocusOnScrollConnection)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                state = listState,
                contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                    // 性能优化：去掉所有入场动画（animateDpAsState + animateFloatAsState），
                    // 避免大量消息时每项独立弹簧动画导致帧冲突、卡顿和快速滑动空白闪烁。
                    // LazyColumn 配合 stable key 已有足够的复用和预渲染能力。
                    val previous = messages.getOrNull(index - 1)
                    if (previous == null || message.createdAtMillis - previous.createdAtMillis > 5 * 60 * 1000L) {
                        ChatTimeDivider(message.createdAtMillis)
                    }
                    MessageBlock(
                        message = message,
                            highlighted = highlightedMessageId == message.id,
                            onOpenTransaction = { selectedTransaction = it },
                            onOpenCategory = { selectedCategoryPreview = it },
                            onOpenMetricDetail = { selectedMetricDetail = it },
                            onOpenBudget = { showBudgetDetail = true },
                            onOpenMessageDetail = { message ->
                                when (chatResultKind(message)) {
                                    ChatResultKind.Budget -> showBudgetDetail = true
                                    ChatResultKind.CategoryInsight -> {
                                        selectedCategoryAnalysis = message.categoryPreviews.ifEmpty {
                                            parseCategoryAnalysisPreviews(message.text)
                                        }
                                    }
                                    ChatResultKind.RecentRecords -> selectedTransaction = message.transactionPreviews.firstOrNull()
                                    ChatResultKind.Advice -> {
                                        selectedCategoryAnalysis = message.categoryPreviews.ifEmpty {
                                            parseCategoryAnalysisPreviews(message.text)
                                        }
                                    }
                                    else -> Unit
                                }
                            },
                            onConfirmDelete = { viewModel.resolvePendingDelete(confirm = true, transaction = message.transactionPreview, messageId = message.id) },
                            onCancelDelete = { viewModel.resolvePendingDelete(confirm = false, transaction = message.transactionPreview, messageId = message.id) },
                            onLongDelete = { deletingChatMessage = message },
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = bottomInputLimit),
        ) {
            ChatQuickActions(
                modifier = Modifier.padding(start = 18.dp, top = 0.dp, end = 18.dp, bottom = 3.dp),
                onQuickAction = viewModel::sendChat,
                onFillInput = { input = it },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, top = 0.dp, end = 18.dp, bottom = 3.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChatInputField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 330.dp)
                        .onFocusChanged { focusState ->
                            inputFocused = focusState.isFocused
                        },
                    placeholder = "今天花了什么？",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendInput() }),
                )
                SoftIconButton(
                    icon = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "发送",
                    enabled = input.isNotBlank(),
                    size = 44.dp,
                    iconSize = 22.dp,
                    containerColor = if (input.isNotBlank()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f) else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                    contentColor = if (input.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    onClick = sendInput,
                )
            }
        }
    }

    if (showSearch) {
        ChatSearchDialog(
            query = query,
            onQueryChange = { query = it },
            results = searchResults,
            onDismiss = {
                showSearch = false
                query = ""
            },
            onResultClick = { index ->
                showSearch = false
                query = ""
                val target = messages.getOrNull(index)
                scope.launch {
                    listState.animateScrollToItem(index)
                    highlightedMessageId = target?.id
                    delay(1_100)
                    highlightedMessageId = null
                }
            },
        )
    }

    selectedTransaction?.let { transaction ->
        TransactionEditorSheet(
            transaction = transaction,
            categories = categories,
            onDismiss = { selectedTransaction = null },
            onSave = { amount, note, type, category, date, dateTime ->
                viewModel.updateTransaction(transaction, amount, note, type, category, date, dateTime)
                selectedTransaction = null
            },
            onDelete = {
                viewModel.deleteTransaction(transaction.id)
                selectedTransaction = null
            },
        )
    }

    selectedCategoryPreview?.let { preview ->
        ChatCategoryPreviewDialog(
            preview = preview,
            onDismiss = { selectedCategoryPreview = null },
            onTransactionClick = {
                selectedCategoryPreview = null
                selectedTransaction = it
            },
        )
    }

    selectedCategoryAnalysis?.let { previews ->
        ChatCategoryAnalysisDialog(
            previews = previews,
            onDismiss = { selectedCategoryAnalysis = null },
            onCategoryClick = {
                selectedCategoryAnalysis = null
                selectedCategoryPreview = it
            },
        )
    }

    selectedMetricDetail?.let { detail ->
        ChatMetricDetailDialog(
            detail = detail,
            onDismiss = { selectedMetricDetail = null },
            onTransactionClick = {
                selectedMetricDetail = null
                selectedTransaction = it
            },
        )
    }

    if (showBudgetDetail) {
        Dialog(onDismissRequest = { showBudgetDetail = false }) {
            ChatBudgetDialog(
                budgetCents = homeState.budget.amountCents,
                expenseCents = homeState.summary.expenseCents,
                onSaveBudget = {
                    viewModel.setMonthlyBudget(it)
                    showBudgetDetail = false
                },
            )
        }
    }

    deletingChatMessage?.let { message ->
        Dialog(onDismissRequest = { deletingChatMessage = null }) {
            GlassCard(modifier = Modifier.widthIn(max = 372.dp)) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("删除这条对话？", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "仅删除这条消息记录，不影响真实账单数据。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        DialogActionButton(
                            text = "取消",
                            modifier = Modifier.weight(1f),
                            onClick = { deletingChatMessage = null },
                        )
                        DialogActionButton(
                            text = "删除",
                            destructive = true,
                            filled = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                viewModel.deleteChatMessage(message.id)
                                deletingChatMessage = null
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun ChatMessage.matchesChatQuery(keyword: String): Boolean {
    if (text.contains(keyword, ignoreCase = true)) return true
    return (listOfNotNull(transactionPreview) + transactionPreviews).any { preview ->
        preview.note.contains(keyword, ignoreCase = true) ||
            preview.categoryName.contains(keyword, ignoreCase = true) ||
            formatMoney(preview.amountCents).contains(keyword, ignoreCase = true) ||
            preview.amountCents.toString().contains(keyword)
    }
}

@Composable
private fun ChatTimeDivider(timestamp: Long) {
    val text = remember(timestamp) {
        Instant.ofEpochMilli(timestamp)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, FrostedStroke.copy(alpha = 0.42f)),
        ) {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun ChatQuickActions(
    modifier: Modifier = Modifier,
    onQuickAction: (String) -> Unit,
    onFillInput: (String) -> Unit,
) {
    val context = LocalContext.current
    val defaultActions = remember {
        listOf(
            QuickActionSpec("template", "模板", Icons.Outlined.Payments, "今天咖啡12元", fillInput = true),
            QuickActionSpec("spending", "花哪了", Icons.Outlined.Insights, "本月花在哪"),
            QuickActionSpec("income", "收入", Icons.Outlined.Savings, "本月收入"),
            QuickActionSpec("today", "今天", Icons.Outlined.Search, "今天收支"),
            QuickActionSpec("week", "本周", Icons.Outlined.Insights, "本周收支"),
            QuickActionSpec("budget", "预算", Icons.Outlined.Savings, "预算还剩多少"),
            QuickActionSpec("recent", "最近", Icons.Outlined.Search, "最近记录"),
            QuickActionSpec("advice", "建议", Icons.Outlined.Payments, "消费建议"),
            QuickActionSpec("delete", "删上一笔", Icons.Outlined.Delete, "撤销上一笔"),
        )
    }
    val actions = remember(defaultActions) {
        mutableStateListOf<QuickActionSpec>().also { list ->
            list.addAll(loadQuickActionOrder(context, defaultActions))
        }
    }
    val density = LocalDensity.current
    val reorderStepPx = remember(density) { with(density) { 72.dp.toPx() } }
    val pushDistance = 42.dp
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableStateOf(-1) }
    var dragOffsetPx by remember { mutableStateOf(0f) }
    val previewIndex = remember(draggingId, dragStartIndex, dragOffsetPx, actions.size) {
        if (draggingId == null || dragStartIndex < 0) {
            -1
        } else {
            (dragStartIndex + (dragOffsetPx / reorderStepPx).roundToInt()).coerceIn(0, actions.lastIndex)
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 0.dp, bottom = 0.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        actions.forEachIndexed { index, action ->
            val isDragging = draggingId == action.id
            val pushOffset = when {
                draggingId == null || dragStartIndex < 0 || previewIndex < 0 || isDragging -> 0.dp
                previewIndex > dragStartIndex && index in (dragStartIndex + 1)..previewIndex -> -pushDistance
                previewIndex < dragStartIndex && index in previewIndex until dragStartIndex -> pushDistance
                else -> 0.dp
            }
            val animatedPushOffset by animateDpAsState(
                targetValue = pushOffset,
                animationSpec = spring(stiffness = 360f, dampingRatio = 0.52f),
                label = "chatQuickActionPush",
            )
            val chipScale by animateFloatAsState(
                targetValue = if (isDragging) 1.12f else 1f,
                animationSpec = spring(stiffness = 430f, dampingRatio = 0.48f),
                label = "chatQuickActionScale",
            )
            val animatedDragOffset by animateDpAsState(
                targetValue = if (isDragging) with(density) { dragOffsetPx.toDp() } else 0.dp,
                animationSpec = spring(stiffness = 500f, dampingRatio = 0.50f),
                label = "chatQuickActionDragOffset",
            )
            ChatActionChip(
                text = action.title,
                icon = action.icon,
                dragging = isDragging,
                modifier = Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .offset(x = if (isDragging) animatedDragOffset else animatedPushOffset)
                    .scale(chipScale)
                    .pointerInput(action.id, actions.size) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingId = action.id
                                dragStartIndex = actions.indexOfFirst { it.id == action.id }
                                dragOffsetPx = 0f
                            },
                            onDragCancel = {
                                draggingId = null
                                dragStartIndex = -1
                                dragOffsetPx = 0f
                            },
                            onDragEnd = {
                                val fromIndex = actions.indexOfFirst { it.id == action.id }
                                if (fromIndex >= 0 && dragStartIndex >= 0) {
                                    val shift = (dragOffsetPx / reorderStepPx).roundToInt()
                                    val toIndex = (dragStartIndex + shift).coerceIn(0, actions.lastIndex)
                                    if (toIndex != fromIndex) {
                                        val moved = actions.removeAt(fromIndex)
                                        actions.add(toIndex.coerceAtMost(actions.size), moved)
                                    }
                                    saveQuickActionOrder(context, actions)
                                }
                                draggingId = null
                                dragStartIndex = -1
                                dragOffsetPx = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (draggingId != action.id) return@detectDragGesturesAfterLongPress
                                dragOffsetPx += dragAmount.x
                            },
                        )
                    },
            ) {
                if (action.fillInput) onFillInput(action.prompt) else onQuickAction(action.prompt)
            }
        }
        Spacer(Modifier.size(18.dp))
    }
}

private data class QuickActionSpec(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val prompt: String,
    val fillInput: Boolean = false,
)

private fun loadQuickActionOrder(
    context: Context,
    defaultActions: List<QuickActionSpec>,
): List<QuickActionSpec> {
    val byId = defaultActions.associateBy { it.id }
    val savedIds = context
        .getSharedPreferences(ChatQuickActionsPrefs, Context.MODE_PRIVATE)
        .getString(ChatQuickActionsOrderKey, null)
        ?.split(",")
        ?.filter { it.isNotBlank() }
        .orEmpty()
    val ordered = savedIds.mapNotNull { byId[it] }
    return ordered + defaultActions.filterNot { savedIds.contains(it.id) }
}

private fun saveQuickActionOrder(context: Context, actions: List<QuickActionSpec>) {
    context
        .getSharedPreferences(ChatQuickActionsPrefs, Context.MODE_PRIVATE)
        .edit()
        .putString(ChatQuickActionsOrderKey, actions.joinToString(",") { it.id })
        .apply()
}

@Composable
private fun ChatSearchDialog(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<Pair<Int, ChatMessage>>,
    onDismiss: () -> Unit,
    onResultClick: (Int) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = FrostedSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, FrostedStroke),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("搜索对话", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    DialogActionButton(text = "关闭", onClick = onDismiss)
                }
                ChatInputField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = "输入金额、分类或备注",
                )
                if (query.isBlank()) {
                    Text("结果会随着输入实时出现。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                } else if (results.isEmpty()) {
                    EmptyState("没有找到相关对话")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                        results.take(12).forEach { (index, message) ->
                            SearchResultRow(message = message, onClick = { onResultClick(index) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    message: ChatMessage,
    onClick: () -> Unit,
) {
    val dateText = remember(message.createdAtMillis) {
        Instant.ofEpochMilli(message.createdAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("M月d日"))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.34f))
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        message.transactionPreview?.let {
            CategoryBadge(
                categoryName = it.categoryName,
                iconText = it.categoryIcon,
                color = it.categoryColor,
            )
        } ?: Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (message.fromUser) "你说" else "账本回复", fontWeight = FontWeight.SemiBold)
                Text(dateText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Text(message.text, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ChatActionChip(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    dragging: Boolean = false,
    onClick: () -> Unit,
) {
    val frostedBackground = Mint.copy(alpha = if (dragging) 0.18f else 0.12f)
    val frostedBorder = Mint.copy(alpha = if (dragging) 0.40f else 0.30f)
    val frostedContent = Mint
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .height(36.dp)
            .softClickable(pressedScale = 0.97f, shape = shape, onClick = onClick),
        shape = shape,
        color = frostedBackground,
        contentColor = frostedContent,
        border = BorderStroke(1.dp, frostedBorder),
        shadowElevation = if (dragging) 5.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = frostedContent)
            Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = frostedContent)
        }
    }
}

@Composable
private fun ChatInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    Surface(
        modifier = modifier.heightIn(min = 44.dp, max = 92.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leadingIcon?.invoke()
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isBlank()) {
                    Text(
                        placeholder,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 1,
                    maxLines = 3,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBlock(
    message: ChatMessage,
    highlighted: Boolean,
    onOpenTransaction: (LedgerTransaction) -> Unit,
    onOpenCategory: (ChatCategoryPreview) -> Unit,
    onOpenMetricDetail: (ChatMetricDetail) -> Unit,
    onOpenBudget: () -> Unit,
    onOpenMessageDetail: (ChatMessage) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onLongDelete: () -> Unit,
) {
    val viewConfiguration = LocalViewConfiguration.current
    val slowerLongPressConfiguration = remember(viewConfiguration) {
        object : ViewConfiguration by viewConfiguration {
            override val longPressTimeoutMillis: Long =
                (viewConfiguration.longPressTimeoutMillis * com.ledgerai.core.ui.LedgerMotion.LONG_PRESS_TIMEOUT_MULTIPLIER).toLong()
        }
    }
    val highlightColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent,
        label = "chatMessageHighlight",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(highlightColor)
            .padding(2.dp),
        horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start,
    ) {
        CompositionLocalProvider(LocalViewConfiguration provides slowerLongPressConfiguration) {
            if (message.fromUser) {
                val userBubbleShape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 8.dp,
                )
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val bubbleScale by animateFloatAsState(
                    targetValue = if (pressed) 0.985f else 1f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = 520f,
                    ),
                    label = "userBubblePressScale",
                )
                val bubbleColor by animateColorAsState(
                    targetValue = if (pressed) Color(0xFFCFEFE7).copy(alpha = 0.82f) else Color(0xFFE4F6F0).copy(alpha = 0.90f),
                    label = "userBubblePressColor",
                )
                Box(
                    modifier = Modifier
                        .widthIn(min = 0.dp, max = 218.dp)
                        .scale(bubbleScale)
                        .clip(userBubbleShape)
                        .background(bubbleColor)
                        .background(Color.White.copy(alpha = if (pressed) 0.14f else 0.22f))
                        .border(
                            BorderStroke(0.7.dp, Mint.copy(alpha = if (pressed) 0.26f else 0.18f)),
                            userBubbleShape,
                        )
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {},
                            onLongClick = onLongDelete,
                        )
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = message.text,
                        color = Ink,
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                    )
                }
            } else {
                ChatResultCard(
                    message = message,
                    onOpenTransaction = onOpenTransaction,
                    onOpenCategory = onOpenCategory,
                    onOpenMetricDetail = onOpenMetricDetail,
                    onOpenBudget = onOpenBudget,
                    onOpenMessageDetail = onOpenMessageDetail,
                    onConfirmDelete = onConfirmDelete,
                    onCancelDelete = onCancelDelete,
                    onLongDelete = onLongDelete,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatResultCard(
    message: ChatMessage,
    onOpenTransaction: (LedgerTransaction) -> Unit,
    onOpenCategory: (ChatCategoryPreview) -> Unit,
    onOpenMetricDetail: (ChatMetricDetail) -> Unit,
    onOpenBudget: () -> Unit,
    onOpenMessageDetail: (ChatMessage) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onLongDelete: () -> Unit,
) {
    val preview = message.transactionPreview
    val kind = chatResultKind(message)
    val cardShape = RoundedCornerShape(24.dp)
    val recentPreviews = remember(message.transactionPreviews, kind) {
        if (kind == ChatResultKind.RecentRecords) message.transactionPreviews.recentThreeDays() else message.transactionPreviews
    }
    val metrics = remember(message.text, kind) { extractChatMetrics(message.text, kind).take(3) }
    val primaryClickAction: (() -> Unit)? = when {
        preview != null -> ({ onOpenTransaction(preview) })
        kind == ChatResultKind.Budget -> onOpenBudget
        kind == ChatResultKind.RecentRecords && recentPreviews.isNotEmpty() -> ({ onOpenMessageDetail(message) })
        else -> null
    }

    Box(
        modifier = Modifier
            .widthIn(max = 308.dp)
            .clip(cardShape)
            .background(kind.containerColor(message, metrics))
            .border(BorderStroke(1.dp, kind.borderColor(message, metrics)), cardShape)
            .combinedClickable(
                onClick = { primaryClickAction?.invoke() ?: Unit },
                onLongClick = onLongDelete,
            ),
    ) {
        val previews = recentPreviews
        val categoryPreviews = message.categoryPreviews
        val showBodyText = preview == null && previews.isEmpty() && categoryPreviews.isEmpty() && metrics.isEmpty()
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val title = kind.titleFor(message, metrics)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(kind.tint(message, metrics).copy(alpha = if (kind == ChatResultKind.Budget) 0.22f else 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(kind.icon(), contentDescription = null, tint = kind.tint(message, metrics), modifier = Modifier.size(17.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold, color = kind.tint(message, metrics), fontSize = 16.sp)
                    if (showBodyText) {
                        Text(
                            message.text,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (categoryPreviews.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    categoryPreviews.take(3).forEach { categoryPreview ->
                        ChatCategoryCard(
                            preview = categoryPreview,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenCategory(categoryPreview) },
                        )
                    }
                }
            } else if (kind == ChatResultKind.Budget && metrics.isNotEmpty()) {
                BudgetMetricBlock(metrics = metrics)
            } else if (metrics.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    metrics.forEach { metric ->
                        val singleMetricRepeatsTitle = metrics.size == 1 && title == "${metric.label}概览"
                        ChatMetricCard(
                            label = if (singleMetricRepeatsTitle) "" else metric.label,
                            value = metric.value,
                            color = metric.color(),
                            enabled = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onOpenMetricDetail(
                                    ChatMetricDetail(
                                        metric = metric,
                                        rangeLabel = message.rangeLabel(),
                                        transactions = message.transactionsForMetric(metric),
                                    ),
                                )
                            },
                        )
                    }
                }
            }
            if (previews.isNotEmpty() && kind == ChatResultKind.RecentRecords) {
                Column(verticalArrangement = Arrangement.spacedBy(TransactionCardSpacing)) {
                    previews.forEach { transaction ->
                        ChatTransactionRow(
                            transaction = transaction,
                            onClick = { onOpenTransaction(transaction) },
                        )
                    }
                }
            }
            preview?.let {
                ChatTransactionRow(
                    transaction = it,
                    onClick = { onOpenTransaction(it) },
                )
            }
            if (kind == ChatResultKind.DeletePending && !message.resolved) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DialogActionButton(text = "取消", modifier = Modifier.weight(1f), onClick = onCancelDelete)
                    DialogActionButton(text = "确认删除", destructive = true, filled = true, modifier = Modifier.weight(1f), onClick = onConfirmDelete)
                }
            }
        }
    }
}

private data class ChatMetric(
    val label: String,
    val value: String,
)

private data class ChatMetricDetail(
    val metric: ChatMetric,
    val rangeLabel: String,
    val transactions: List<LedgerTransaction>,
)

@Composable
private fun BudgetMetricBlock(metrics: List<ChatMetric>) {
    val primary = metrics.firstOrNull { metric ->
        metric.label.contains("还剩") || metric.label.contains("剩余") || metric.label.contains("超预算")
    } ?: metrics.first()
    val supporting = metrics.filterNot { it == primary }.take(2)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MintLight.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, Mint.copy(alpha = 0.20f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                primary.value,
                color = primary.color(),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                softWrap = false,
            )
            if (supporting.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    supporting.forEach { metric ->
                        Text(
                            "${metric.label} ${metric.value}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMetric.color(): Color = when {
    label.contains("支出") || label.contains("超") -> Blush
    label.contains("收入") -> IncomeColor
    label.contains("剩") || label.contains("结余") || label.contains("预算") -> {
        if (value.trim().startsWith("-")) Blush else IncomeColor
    }
    else -> MaterialTheme.colorScheme.primary
}

private fun ChatResultKind.titleFor(message: ChatMessage, metrics: List<ChatMetric>): String {
    if (this != ChatResultKind.Note) return title
    val labels = metrics.map { it.label }
    return when {
        labels.any { it.contains("收入") } && labels.any { it.contains("支出") } -> "收支概览"
        labels.any { it.contains("收入") } -> "收入概览"
        labels.any { it.contains("支出") } -> "支出概览"
        message.text.contains("结余") -> "结余概览"
        else -> title
    }
}

private fun ChatMessage.rangeLabel(): String = when {
    text.contains("今天") || text.contains("今日") -> "今天"
    text.contains("本周") || text.contains("这周") -> "本周"
    text.contains("本月") -> "本月"
    else -> "当前区间"
}

private fun ChatMessage.transactionsForMetric(metric: ChatMetric): List<LedgerTransaction> = when {
    metric.label.contains("收入") -> transactionPreviews.filter { it.type == TransactionType.INCOME }
    metric.label.contains("支出") -> transactionPreviews.filter { it.type == TransactionType.EXPENSE }
    metric.label.contains("结余") || metric.label.contains("预算") || metric.label.contains("剩") -> transactionPreviews
    else -> transactionPreviews
}.sortedByDescending { it.occurredAtMillis }

private fun List<LedgerTransaction>.recentThreeDays(): List<LedgerTransaction> {
    val cutoff = LocalDate.now()
        .minusDays(2)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    return filter { it.occurredAtMillis >= cutoff }
}

@Composable
private fun ChatCategoryCard(
    preview: ChatCategoryPreview,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = Color(preview.categoryColor)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.38f)),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .softClickable(pressedScale = 0.98f, shape = RoundedCornerShape(16.dp), onClick = onClick)
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tint),
                )
                Text(preview.categoryName, color = tint, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Text(preview.amountText, color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text("${preview.transactions.size} 笔", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

private fun extractChatMetrics(text: String, kind: ChatResultKind): List<ChatMetric> {
    if (kind == ChatResultKind.Recorded || kind == ChatResultKind.DeletePending || kind == ChatResultKind.Deleted) return emptyList()
    if (kind == ChatResultKind.RecentRecords) return emptyList()
    if (kind == ChatResultKind.CategoryInsight) {
        val categoryRegex = Regex("([^、，\\n｜|\\s]+)[\\s｜|]+([+-]?¥[0-9,]+(?:\\.\\d{2})?)")
        val ignore = setOf("收入", "支出", "结余", "预算", "还剩", "超预算", "已用", "剩余")
        return categoryRegex.findAll(text).mapNotNull { match ->
            val label = match.groupValues[1].trim('：', ':', '。')
            if (label == "分类占比") return@mapNotNull null
            if (label in ignore || label.length > 8) null else ChatMetric(label, match.groupValues[2])
        }.toList()
    }
    val pairRegex = Regex("(收入|支出|结余|预算还剩|还剩|超预算|预算|已用|剩余)\\s*([+-]?¥[0-9,]+(?:\\.\\d{2})?)")
    val pairs = pairRegex.findAll(text).map { match -> ChatMetric(match.groupValues[1], match.groupValues[2]) }.toList()
    if (pairs.isNotEmpty()) return pairs.distinctBy { it.label to it.value }

    if (kind == ChatResultKind.Budget || kind == ChatResultKind.Advice) return emptyList()
    val moneyRegex = Regex("[+-]?¥[0-9,]+(?:\\.\\d{2})?")
    return moneyRegex.findAll(text).mapIndexed { index, match ->
        ChatMetric(if (index == 0) "金额" else "金额 ${index + 1}", match.value)
    }.toList()
}

@Composable
private fun ChatMetricCard(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = false,
    onClick: () -> Unit = {},
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .then(
                if (enabled) {
                    Modifier.softClickable(pressedScale = 0.98f, shape = shape, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(color.copy(alpha = 0.14f))
            .border(BorderStroke(1.dp, color.copy(alpha = 0.38f)), shape),
    ) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (label.isNotBlank()) {
                Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            Text(
                value,
                color = color,
                fontWeight = FontWeight.Bold,
                fontSize = if (value.length >= 10) 13.sp else 15.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ChatTransactionRow(
    transaction: LedgerTransaction,
    onClick: () -> Unit,
) {
    TransactionCard(
        transaction = transaction,
        onClick = onClick,
    )
}

private enum class ChatResultKind(val title: String) {
    Recorded("已记账"),
    DeletePending("待确认删除"),
    Deleted("已删除"),
    Budget("预算概览"),
    CategoryInsight("分类分析"),
    RecentRecords("最近记录"),
    Advice("消费建议"),
    Notice("需要补充"),
    Note("账本回复");

    @Composable
    fun tint(): Color = when (this) {
        Recorded -> Color(0xFF67B99A)
        DeletePending -> Blush
        Deleted -> Blush
        Budget -> Color(0xFF8A7FD8)
        CategoryInsight -> Color(0xFFD8A45F)
        RecentRecords -> Color(0xFF5E9BD8)
        Advice -> Color(0xFF55AFA3)
        Notice -> Color(0xFFB98B5F)
        Note -> Color(0xFF6FCDBB)
    }

    @Composable
    fun tint(message: ChatMessage, metrics: List<ChatMetric>): Color {
        if (this != Note) return tint()
        val labels = metrics.map { it.label }
        return when {
            message.text.contains("今天") || message.text.contains("今日") -> Color(0xFF5E9BD8)
            message.text.contains("本周") || message.text.contains("这周") -> Color(0xFF8A7FD8)
            labels.any { it.contains("收入") } && labels.none { it.contains("支出") } -> Color(0xFF67B99A)
            labels.any { it.contains("支出") } && labels.none { it.contains("收入") } -> Blush
            labels.any { it.contains("收入") } && labels.any { it.contains("支出") } -> Color(0xFF55AFA3)
            else -> tint()
        }
    }

    @Composable
    fun containerColor(): Color = when (this) {
        Budget -> tint().copy(alpha = 0.13f)
        CategoryInsight -> tint().copy(alpha = 0.14f)
        RecentRecords -> tint().copy(alpha = 0.13f)
        Advice -> tint().copy(alpha = 0.13f)
        DeletePending, Deleted -> tint().copy(alpha = 0.11f)
        Notice -> tint().copy(alpha = 0.12f)
        Note -> tint().copy(alpha = 0.12f)
        else -> tint().copy(alpha = 0.11f)
    }

    @Composable
    fun containerColor(message: ChatMessage, metrics: List<ChatMetric>): Color =
        tint(message, metrics).copy(alpha = if (this == CategoryInsight) 0.14f else 0.12f)

    @Composable
    fun borderColor(): Color = when (this) {
        Budget, CategoryInsight, RecentRecords, Advice, Notice, Note -> tint().copy(alpha = 0.30f)
        else -> tint().copy(alpha = 0.34f)
    }

    @Composable
    fun borderColor(message: ChatMessage, metrics: List<ChatMetric>): Color =
        tint(message, metrics).copy(alpha = 0.30f)

    fun icon(): ImageVector = when (this) {
        Recorded -> Icons.Outlined.Done
        DeletePending -> Icons.Outlined.WarningAmber
        Deleted -> Icons.Outlined.Delete
        Budget -> Icons.Outlined.Savings
        CategoryInsight -> Icons.Outlined.Insights
        RecentRecords -> Icons.Outlined.Search
        Advice -> Icons.Outlined.Payments
        Notice -> Icons.Outlined.WarningAmber
        Note -> Icons.Outlined.Insights
    }
}

private fun chatResultKind(message: ChatMessage): ChatResultKind {
    if (message.kind?.startsWith("delete_pending") == true) return ChatResultKind.DeletePending
    if (message.kind == "advice") return ChatResultKind.Advice
    if (message.kind == "budget") return ChatResultKind.Budget
    if (message.kind == "recent") return ChatResultKind.RecentRecords
    if (message.kind == "insight" && message.categoryPreviews.isNotEmpty()) return ChatResultKind.CategoryInsight
    if (message.kind == "insight") return ChatResultKind.Note
    if (message.transactionPreview != null) return ChatResultKind.Recorded
    if (message.text.startsWith("已删除")) return ChatResultKind.Deleted
    if (message.text.contains("没找到") || message.text.contains("可以说") || message.text.contains("无法")) return ChatResultKind.Notice
    if (message.text.contains("建议") || message.text.contains("优化") || message.text.contains("控制")) return ChatResultKind.Advice
    if (message.text.contains("预算") || message.text.contains("还剩") || message.text.contains("超预算")) return ChatResultKind.Budget
    if (message.text.startsWith("分类占比") || message.text.contains("花在哪") || message.text.contains("分类") || message.text.contains("主要在") || message.text.contains("最大支出")) return ChatResultKind.CategoryInsight
    if (message.text.contains("｜")) return ChatResultKind.RecentRecords
    return ChatResultKind.Note
}

private fun parseCategoryAnalysisPreviews(text: String): List<ChatCategoryPreview> {
    val regex = Regex("([^、，\\n｜|\\s]+)[\\s｜|]+([+-]?¥[0-9,]+(?:\\.\\d{2})?)")
    val ignore = setOf("分类占比", "收入", "支出", "结余", "预算", "还剩", "超预算", "已用", "剩余")
    return regex.findAll(text).mapNotNull { match ->
        val name = match.groupValues[1].trim('：', ':', '。')
        val amount = match.groupValues[2]
        if (name in ignore || name.length > 8) null else ChatCategoryPreview(name, amount, emptyList())
    }.take(6).toList()
}

@Composable
private fun ChatCategoryAnalysisDialog(
    previews: List<ChatCategoryPreview>,
    onDismiss: () -> Unit,
    onCategoryClick: (ChatCategoryPreview) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = FrostedSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, FrostedStroke.copy(alpha = 0.72f)),
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MintLight.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Insights, contentDescription = null, tint = Mint, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("分类分析", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("点按分类查看明细", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (previews.isEmpty()) {
                    EmptyState("暂时没有可展开的分类")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        previews.forEach { preview ->
                            ChatCategoryAnalysisRow(preview = preview, onClick = { onCategoryClick(preview) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatCategoryAnalysisRow(
    preview: ChatCategoryPreview,
    onClick: () -> Unit,
) {
    val tint = Color(preview.categoryColor)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .softClickable(shape = RoundedCornerShape(18.dp), onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.18f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryBadge(preview.categoryName, iconText = preview.categoryIcon, color = preview.categoryColor)
            Column(Modifier.weight(1f)) {
                Text(preview.categoryName, fontWeight = FontWeight.Bold)
                Text("${preview.transactions.size} records", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Text(preview.amountText, color = tint, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ChatMetricDetailDialog(
    detail: ChatMetricDetail,
    onDismiss: () -> Unit,
    onTransactionClick: (LedgerTransaction) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(modifier = Modifier.widthIn(max = 392.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${detail.rangeLabel}${detail.metric.label}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                    )
                    Text(
                        "${detail.metric.value} · ${detail.transactions.size} 笔",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (detail.transactions.isEmpty()) {
                    EmptyState("这个区间还没有对应明细")
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(TransactionCardSpacing),
                    ) {
                        detail.transactions.forEach { transaction ->
                            ChatTransactionRow(transaction = transaction, onClick = { onTransactionClick(transaction) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatCategoryPreviewDialog(
    preview: ChatCategoryPreview,
    onDismiss: () -> Unit,
    onTransactionClick: (LedgerTransaction) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(modifier = Modifier.widthIn(max = 392.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(preview.categoryName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${preview.amountText} · ${preview.transactions.size} 笔", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (preview.transactions.isEmpty()) {
                    EmptyState("这个分类本月还没有明细")
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(TransactionCardSpacing),
                    ) {
                        preview.transactions.forEach { transaction ->
                            ChatTransactionRow(transaction = transaction, onClick = { onTransactionClick(transaction) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBudgetDialog(
    budgetCents: Long,
    expenseCents: Long,
    onSaveBudget: (String) -> Unit,
) {
    BudgetDetailSheet(
        budgetCents = budgetCents,
        expenseCents = expenseCents,
        onSaveBudget = onSaveBudget,
    )
}

@Composable
private fun ChatTransactionDialog(
    transaction: LedgerTransaction,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, TransactionType, String, LocalDate) -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember(transaction.id) { mutableStateOf(false) }
    var amount by remember(transaction.id) { mutableStateOf(centsToYuanInput(transaction.amountCents)) }
    var note by remember(transaction.id) { mutableStateOf(transaction.note) }
    var type by remember(transaction.id) { mutableStateOf(transaction.type) }
    var category by remember(transaction.id) {
        mutableStateOf(transaction.categoryName.takeUnless { it == "无分类" }.orEmpty())
    }
    val initialDate = remember(transaction.id) {
        Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val initialTime = remember(transaction.id) {
        Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalTime()
    }
    var dateText by remember(transaction.id) { mutableStateOf(initialDate.toString()) }
    var timeText by remember(transaction.id) { mutableStateOf(initialTime.toString().take(5)) }
    val availableCategories = categories
        .filter { it.type == type && !it.isSystemUncategorized() }
        .sortedWith(compareBy<Category> { it.sortOrder }.thenBy { it.name })
    val parsedDate = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("账单详情", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    SoftIconButton(
                        icon = Icons.Outlined.Delete,
                        contentDescription = "删除",
                        containerColor = Blush.copy(alpha = 0.10f),
                        contentColor = Blush,
                        onClick = { confirmDelete = true },
                    )
                    DialogActionButton(
                        text = "保存",
                        filled = true,
                        enabled = amount.isNotBlank() && parsedDate != null && category.isNotBlank(),
                        onClick = { onSave(amount, note, type, category, parsedDate ?: initialDate) },
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPillButton(text = "支出", icon = Icons.Outlined.Delete, filled = type == TransactionType.EXPENSE, onClick = {
                        type = TransactionType.EXPENSE
                        category = categories.firstOrNull { it.type == TransactionType.EXPENSE && !it.isSystemUncategorized() }?.name ?: category
                    })
                    ActionPillButton(text = "收入", icon = Icons.Outlined.Savings, filled = type == TransactionType.INCOME, onClick = {
                        type = TransactionType.INCOME
                        category = categories.firstOrNull { it.type == TransactionType.INCOME && !it.isSystemUncategorized() }?.name ?: category
                    })
                }
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("金额") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(18.dp),
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("备注") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = { dateText = it },
                            modifier = Modifier.weight(1.2f),
                            label = { Text("日期") },
                            supportingText = if (parsedDate == null) {
                                { Text("格式：2026-06-13") }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                        )
                        OutlinedTextField(
                            value = timeText,
                            onValueChange = { timeText = it },
                            modifier = Modifier.weight(0.8f),
                            label = { Text("时间") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                        )
                    }
                    CategorySelectorGrid(
                        categories = availableCategories.map { it.name },
                        selectedCategory = category,
                        onSelected = { category = it },
                        icons = availableCategories.associate { it.name to it.icon },
                        colors = availableCategories.associate { it.name to it.color },
                        type = type,
                    )
            }
        }
    }

    if (confirmDelete) {
        Dialog(onDismissRequest = { confirmDelete = false }) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = FrostedSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, FrostedStroke),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("删除这笔记录？", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${transaction.categoryName} · ${transaction.note} · ${formatMoney(transaction.amountCents)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        DialogActionButton(text = "取消", modifier = Modifier.weight(1f), onClick = { confirmDelete = false })
                        DialogActionButton(text = "确认删除", destructive = true, filled = true, modifier = Modifier.weight(1f), onClick = onDelete)
                    }
                }
            }
        }
    }
}

private fun centsToYuanInput(cents: Long): String {
    val yuan = cents / 100
    val fen = cents % 100
    return if (fen == 0L) yuan.toString() else "$yuan.${fen.toString().padStart(2, '0')}"
}
