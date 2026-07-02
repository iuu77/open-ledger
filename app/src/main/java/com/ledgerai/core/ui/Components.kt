package com.ledgerai.core.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Window
import android.view.WindowManager
import android.view.Gravity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.core.view.WindowCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import com.ledgerai.core.designsystem.Blush
import com.ledgerai.core.designsystem.Apricot
import com.ledgerai.core.designsystem.FrostedStroke
import com.ledgerai.core.designsystem.FrostedSurface
import com.ledgerai.core.designsystem.IncomeColor
import com.ledgerai.core.designsystem.Mint
import com.ledgerai.core.designsystem.MintLight
import com.ledgerai.core.designsystem.Muted
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.isSystemUncategorized
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.YearMonth
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

fun Modifier.softPressScale(
    pressedScale: Float = 0.975f,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = LedgerMotion.pressSpring,
        label = "softPressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun Modifier.softClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
    shape: Shape? = null,
    feedbackKind: LedgerFeedbackKind = LedgerFeedbackKind.Tap,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val feedback = LocalLedgerFeedback.current
    val view = LocalView.current
    val pressed by interactionSource.collectIsPressedAsState()
    val clipShape = shape ?: MaterialTheme.shapes.medium
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = LedgerMotion.pressSpring,
        label = "softClickableScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clip(clipShape).clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        onClick = {
            feedback?.perform(view, feedbackKind)
            onClick()
        },
    )
}

@Composable
fun NavigationBarColorEffect(
    active: Boolean,
    color: Color,
) {
    val view = LocalView.current
    DisposableEffect(active, color, view) {
        val window = view.currentSystemBarWindow()
        val previousNavigationColor = window?.navigationBarColor
        val previousDividerColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window?.navigationBarDividerColor
        } else {
            null
        }
        val previousContrastEnforced = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window?.isNavigationBarContrastEnforced
        } else {
            null
        }
        if (active && window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.navigationBarColor = color.toArgb()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window.navigationBarDividerColor = Color.Transparent.toArgb()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
        onDispose {
            if (active && window != null) {
                previousNavigationColor?.let { window.navigationBarColor = it }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    previousDividerColor?.let { window.navigationBarDividerColor = it }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    previousContrastEnforced?.let { window.isNavigationBarContrastEnforced = it }
                }
                WindowCompat.setDecorFitsSystemWindows(window, true)
            }
        }
    }
}

private fun android.view.View.currentSystemBarWindow(): Window? =
    (parent as? DialogWindowProvider)?.window ?: context.findActivity()?.window

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    val dialogShape = RoundedCornerShape(TransactionCardCornerRadius) // 统一 22dp 大圆角
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title = title,
        text = text,
        shape = dialogShape,
        containerColor = FrostedSurface.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        properties = properties,
    )
}

@Composable
fun LedgerTopBar(
    title: String,
    navigationIcon: ImageVector?,
    navigationDescription: String?,
    actionIcon: ImageVector,
    actionDescription: String?,
    onNavigationClick: () -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    onTitleClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(82.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(40.dp)
                .offset(y = (-4).dp),
            contentAlignment = Alignment.Center,
        ) {
            if (navigationIcon != null) {
                SoftIconButton(
                    icon = navigationIcon,
                    contentDescription = navigationDescription,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(y = 3.dp),
                    containerColor = Color.Transparent,
                    onClick = onNavigationClick,
                )
            } else {
                Box(modifier = Modifier.align(Alignment.CenterStart).size(52.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.sp,
                    lineHeight = 21.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 74.dp)
                    .clip(MaterialTheme.shapes.large)
                    .then(if (onTitleClick != null) Modifier.softClickable(shape = MaterialTheme.shapes.medium, onClick = onTitleClick) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            SoftIconButton(
                icon = actionIcon,
                contentDescription = actionDescription,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = 3.dp)
                    .size(48.dp),
                containerColor = Color.Transparent,
                onClick = onActionClick,
            )
        }
    }
}

@Composable
fun ActionPillButton(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    containerColor: Color = if (filled) MaterialTheme.colorScheme.primaryContainer else FrostedSurface,
    contentColor: Color = if (filled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 44.dp)
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = if (filled) 2.dp else 0.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (filled) containerColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.52f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Text(text, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun LedgerFloatingButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(FrostedSurface.copy(alpha = 0.96f))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.34f),
                        accent.copy(alpha = 0.08f),
                    ),
                ),
            )
            .border(1.4.dp, accent.copy(alpha = 0.34f), CircleShape)
            .softClickable(pressedScale = 0.94f, shape = CircleShape, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides accent) {
            Box(contentAlignment = Alignment.Center, content = content)
        }
    }
}

@Composable
fun SoftIconButton(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: androidx.compose.ui.unit.Dp = 52.dp,
    iconSize: androidx.compose.ui.unit.Dp = 25.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.58f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val feedback = LocalLedgerFeedback.current
    val view = LocalView.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = LedgerMotion.pressSpring,
        label = "softIconButtonScale",
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.medium)
            .background(
                when {
                    !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                    containerColor == Color.Transparent -> Color.Transparent
                    else -> containerColor
                },
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    feedback?.perform(view, LedgerFeedbackKind.Tap)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun DialogActionButton(
    text: String,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val tint = if (destructive) Blush else MaterialTheme.colorScheme.primary
    val background = when {
        !enabled && filled && !destructive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
        filled && destructive -> Blush.copy(alpha = 0.16f)
        filled -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.34f)
    }
    val foreground = if (!enabled && filled && !destructive) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
    } else if (!enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else if (filled && !destructive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        tint
    }
    Box(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .softClickable(enabled = enabled, shape = MaterialTheme.shapes.medium, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = foreground, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun SoftChoiceChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    fillContent: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 42.dp)
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.42f),
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = if (selected) 1.dp else 0.dp,
        border = BorderStroke(1.dp, if (selected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Row(
            modifier = Modifier
                .then(if (fillContent) Modifier.fillMaxWidth() else Modifier)
                .padding(horizontal = 13.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leadingIcon?.invoke()
            Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun SoftOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    contentHorizontalPadding: androidx.compose.ui.unit.Dp = 12.dp,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            modifier = Modifier.height(46.dp),
            shape = MaterialTheme.shapes.medium,
            color = if (isError) Blush.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.24f),
            border = BorderStroke(
                1.dp,
                if (isError) Blush.copy(alpha = 0.70f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = contentHorizontalPadding, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                leadingIcon?.invoke()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isBlank()) {
                        Text(
                            label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = keyboardOptions,
                        visualTransformation = visualTransformation,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    )
                }
            }
        }
        supportingText?.let {
            Box(Modifier.padding(horizontal = 14.dp)) {
                it()
            }
        }
    }
}

@Composable
fun SoftPlainInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    Surface(
        modifier = modifier
            .height(64.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isBlank()) {
                Text(
                    placeholder,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = keyboardOptions,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            )
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val color = FrostedSurface.copy(alpha = 1f)
    val border = BorderStroke(1.dp, FrostedStroke.copy(alpha = 0.72f))
    val shape = MaterialTheme.shapes.large
    val gradient = Brush.radialGradient(
        0f to Color.White.copy(alpha = 0.30f),
        0.70f to Color.White.copy(alpha = 0.14f),
        1f to Color.White.copy(alpha = 0f),
    )
    if (onClick == null) {
        Surface(
            modifier = modifier,
            color = color,
            border = border,
            shadowElevation = 2.dp,
            shape = shape,
        ) {
            Box {
                Box(Modifier.matchParentSize().background(gradient, shape))
                content()
            }
        }
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.985f else 1f,
            animationSpec = LedgerMotion.pressSpring,
            label = "glassCardPress",
        )
        Surface(
            modifier = modifier
                .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
                .softClickable(shape = shape, onClick = onClick),
            color = color,
            border = border,
            shadowElevation = 2.dp,
            shape = shape,
        ) {
            Box {
                Box(Modifier.matchParentSize().background(gradient, shape))
                content()
            }
        }
    }
}

@Composable
fun SectionTitle(title: String, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelLarge, color = Muted)
        }
    }
}

@Composable
fun CategoryBadge(
    categoryName: String,
    iconText: String? = null,
    color: Long? = null,
    size: androidx.compose.ui.unit.Dp = 44.dp,
    iconSize: androidx.compose.ui.unit.TextUnit = 22.sp,
) {
    val visual = categoryVisual(categoryName)
    val tint = color?.let { Color(it) } ?: visual.tint
    val container = tint.copy(alpha = 0.14f)
    val emoji = iconText?.takeIf { it.isNotBlank() } ?: categoryEmoji(categoryName)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        if (emoji != null) {
            Text(emoji, fontSize = iconSize, textAlign = TextAlign.Center)
        } else {
            Text(categoryName.take(1), color = tint, fontWeight = FontWeight.Bold)
        }
    }
}

fun categoryEmoji(categoryName: String): String? = when (categoryName) {
    "餐饮" -> "🍽️"
    "购物" -> "🛍️"
    "交通" -> "🚗"
    "医疗" -> "💊"
    "家庭" -> "👨‍👩‍👧"
    "伴侣", "女朋友" -> "💗"
    "居住" -> "🏠"
    "生活服务" -> "🧾"
    "学习" -> "📚"
    "娱乐" -> "🎮"
    "旅行" -> "✈️"
    "人情往来", "红包" -> "🎁"
    "其他" -> "•••"
    "工资" -> "💼"
    "副业" -> "💻"
    "理财收入" -> "📈"
    "报销" -> "🧾"
    "其他收入" -> "💰"
    else -> null
}

@Composable
fun CategorySelectorGrid(
    categories: List<String>,
    selectedCategory: String?,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 3,
    maxVisibleRows: Int? = null,
    icons: Map<String, String> = emptyMap(),
    colors: Map<String, Long> = emptyMap(),
    type: TransactionType? = null,
) {
    val gridModifier = maxVisibleRows?.let { rows ->
        val rowHeight = 48.dp
        val spacing = 6.dp
        modifier
            .requiredHeightIn(max = rowHeight * rows + spacing * (rows - 1).coerceAtLeast(0))
            .verticalScroll(rememberScrollState())
    } ?: modifier
    Column(modifier = gridModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        categories.chunked(columns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { name ->
                    CategoryChoiceCard(
                        name = name,
                        selected = selectedCategory == name,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelected(name) },
                        icon = icons[name].takeUnless { it.isNullOrBlank() } ?: categoryEmoji(name).orEmpty(),
                        color = colors[name]?.let { Color(it) } ?: categoryVisual(name).container,
                        type = type,
                        compact = true,
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun MultiCategorySelectorGrid(
    categories: List<String>,
    selectedCategories: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 3,
    compact: Boolean = false,
    icons: Map<String, String> = emptyMap(),
    colors: Map<String, Long> = emptyMap(),
    types: Map<String, TransactionType> = emptyMap(),
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
        categories.chunked(columns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { name ->
                    CategoryChoiceCard(
                        name = name,
                        selected = selectedCategories.contains(name),
                        modifier = Modifier.weight(1f),
                        onClick = { onToggle(name) },
                        icon = icons[name].takeUnless { it.isNullOrBlank() } ?: categoryEmoji(name).orEmpty(),
                        color = colors[name]?.let { Color(it) } ?: categoryVisual(name).container,
                        type = types[name],
                        compact = compact,
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CategoryChoiceCard(
    name: String,
    selected: Boolean,
    icon: String,
    color: Color,
    type: TransactionType?,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val typeTint = when (type) {
        TransactionType.INCOME -> IncomeColor
        TransactionType.EXPENSE -> Blush
        null -> color
    }
    Surface(
        modifier = modifier
            .heightIn(min = if (compact) 48.dp else 58.dp)
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) FrostedSurface.copy(alpha = 0.92f) else color.copy(alpha = 0.07f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) typeTint.copy(alpha = 0.72f) else typeTint.copy(alpha = 0.18f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 9.dp, vertical = if (compact) 6.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 26.dp else 30.dp)
                    .clip(CircleShape)
                    .background(if (selected) typeTint.copy(alpha = 0.24f) else color.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(icon.ifBlank { name.take(1) }, fontSize = if (compact) 14.sp else 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Text(
                name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) typeTint else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun TransactionRow(
    transaction: LedgerTransaction,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    titleStyle: TextStyle? = null,
    titleFontWeight: FontWeight = FontWeight.SemiBold,
    amountStyle: TextStyle? = null,
    amountFontWeight: FontWeight = FontWeight.Bold,
) {
    TransactionCard(
        transaction = transaction,
        modifier = modifier,
        onClick = onClick,
        titleStyle = titleStyle,
        titleFontWeight = titleFontWeight,
        amountStyle = amountStyle,
        amountFontWeight = amountFontWeight,
    )
}

val TransactionCardSpacing = 4.dp
val TransactionCardCornerRadius = 22.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SwipeableTransactionRow(
    transaction: LedgerTransaction,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle? = null,
    titleFontWeight: FontWeight = FontWeight.SemiBold,
    amountStyle: TextStyle? = null,
    amountFontWeight: FontWeight = FontWeight.Bold,
) {
    var showActionsDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val viewConfiguration = LocalViewConfiguration.current
    val slowerLongPressConfiguration = remember(viewConfiguration) {
        object : ViewConfiguration by viewConfiguration {
            override val longPressTimeoutMillis: Long =
                (viewConfiguration.longPressTimeoutMillis * LedgerMotion.LONG_PRESS_TIMEOUT_MULTIPLIER).toLong()
        }
    }
    val feedback = LocalLedgerFeedback.current
    val localView = LocalView.current

    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { distance -> distance * 0.50f },
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    // 右滑 → 直接进入编辑
                    feedback?.perform(localView, LedgerFeedbackKind.Select)
                    onEdit()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    // 左滑 → 直接显示删除确认
                    feedback?.perform(localView, LedgerFeedbackKind.Select)
                    showDeleteConfirm = true
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    // 滑动进度（实时跟随手指）
    val swipeProgress by remember(dismissState.currentValue) {
        derivedStateOf {
            when (dismissState.currentValue) {
                SwipeToDismissBoxValue.Settled -> 0f
                SwipeToDismissBoxValue.StartToEnd -> dismissState.progress
                SwipeToDismissBoxValue.EndToStart -> dismissState.progress
            }
        }
    }

    // 滑动淡出效果：从滑动一开始就显示操作提示
    val showProgress = (swipeProgress * 1.2f).coerceIn(0f, 1f)
    val actionAlpha by animateFloatAsState(
        targetValue = 0.20f + showProgress * 0.80f,
        animationSpec = LedgerMotion.swipeActionSpring,
        label = "swipeActionAlpha",
    )
    val actionScale by animateFloatAsState(
        targetValue = 0.80f + showProgress * 0.20f,
        animationSpec = LedgerMotion.swipeActionSpring,
        label = "swipeActionScale",
    )
    val rowScale by animateFloatAsState(
        targetValue = 1f - swipeProgress * 0.025f,
        animationSpec = LedgerMotion.swipeRowSpring,
        label = "swipeRowScale",
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val target = dismissState.dismissDirection
            if (target == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            val isDelete = target == SwipeToDismissBoxValue.EndToStart

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(TransactionCardCornerRadius))
                    .graphicsLayer {
                        scaleX = actionScale
                        scaleY = actionScale
                        alpha = actionAlpha
                    }
                    .background(
                        if (isDelete)
                            Color(0xFFFFF0F0).copy(alpha = 0.92f + swipeProgress * 0.08f)
                        else
                            Color(0xFFF0F8FF).copy(alpha = 0.92f + swipeProgress * 0.08f),
                    )
                    .border(
                        width = 1.dp,
                        color = if (isDelete)
                            Color(0xFFFFCCCC).copy(alpha = 0.6f + swipeProgress * 0.4f)
                        else
                            Color(0xFFCCE5FF).copy(alpha = 0.6f + swipeProgress * 0.4f),
                        shape = RoundedCornerShape(TransactionCardCornerRadius),
                    )
                    .padding(horizontal = 22.dp),
                horizontalArrangement = if (isDelete) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .graphicsLayer {
                            alpha = 0.5f + swipeProgress * 0.5f
                        }
                        .background(
                            if (isDelete)
                                Color(0xFFEF4444).copy(alpha = 0.1f + swipeProgress * 0.2f)
                            else
                                Color(0xFF3B82F6).copy(alpha = 0.1f + swipeProgress * 0.2f),
                        ),
                    shape = CircleShape,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isDelete) Icons.Outlined.Delete else Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (isDelete) Color(0xFFEF4444) else Color(0xFF3B82F6),
                        )
                    }
                }
                Text(
                    text = if (isDelete) "删除" else "编辑",
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDelete) Color(0xFFEF4444) else Color(0xFF3B82F6),
                )
            }
        },
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = rowScale
                    scaleY = rowScale
                },
        ) {
            CompositionLocalProvider(LocalViewConfiguration provides slowerLongPressConfiguration) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(TransactionCardCornerRadius)) // 长按动效圆角裁剪，避免突兀方框
                        .combinedClickable(
                            onClick = {
                                feedback?.perform(localView, LedgerFeedbackKind.Tap)
                                onEdit()
                            },
                            onLongClick = {
                                feedback?.perform(localView, LedgerFeedbackKind.Select)
                                showActionsDialog = true
                            },
                        ),
                ) {
                    TransactionRow(
                        transaction = transaction,
                        onClick = null,
                        titleStyle = titleStyle,
                        titleFontWeight = titleFontWeight,
                        amountStyle = amountStyle,
                        amountFontWeight = amountFontWeight,
                    )
                }
            }
        }
    }
    if (showActionsDialog) {
        GlassAlertDialog(
            onDismissRequest = { showActionsDialog = false },
            title = { Text("账单操作", fontWeight = FontWeight.Bold) },
            text = { Text("选择要对这笔账单执行的操作。") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogActionButton(
                        text = "编辑",
                        filled = true,
                        onClick = {
                            showActionsDialog = false
                            onEdit()
                        },
                    )
                    DialogActionButton(
                        text = "删除",
                        destructive = true,
                        onClick = {
                            showActionsDialog = false
                            onDelete()
                        },
                    )
                }
            },
            dismissButton = {
                DialogActionButton(text = "取消", onClick = { showActionsDialog = false })
            },
        )
    }
    if (showDeleteConfirm) {
        GlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这笔记录？") },
            text = { Text("${transaction.categoryName} · ${transaction.note} · ${formatMoney(transaction.amountCents)}") },
            confirmButton = {
                DialogActionButton(
                    text = "确认删除",
                    destructive = true,
                    filled = true,
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                )
            },
            dismissButton = {
                DialogActionButton(text = "取消", onClick = { showDeleteConfirm = false })
            },
        )
    }
}

@Composable
fun TransactionCard(
    transaction: LedgerTransaction,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: androidx.compose.ui.unit.Dp = TransactionCardCornerRadius,
    minHeight: androidx.compose.ui.unit.Dp = 0.dp,
    titleColor: Color? = null,
    titleStyle: TextStyle? = null,
    titleFontWeight: FontWeight = FontWeight.SemiBold,
    amountStyle: TextStyle? = null,
    amountFontWeight: FontWeight = FontWeight.Bold,
    flat: Boolean = false,
) {
    val time = Instant.ofEpochMilli(transaction.occurredAtMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
    val categorySurface = Color(transaction.categoryColor)
    val transactionTone = if (transaction.type == TransactionType.EXPENSE) Blush else IncomeColor
    val shape = RoundedCornerShape(cornerRadius)
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CategoryBadge(
                categoryName = transaction.categoryName,
                iconText = transaction.categoryIcon,
                color = transaction.categoryColor,
                size = 38.dp,
                iconSize = 19.sp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    transaction.categoryName,
                    style = titleStyle ?: MaterialTheme.typography.bodyMedium,
                    fontWeight = titleFontWeight,
                    color = titleColor ?: transactionTone,
                )
                Text(
                    text = "${transaction.note} · $time",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val signed = if (transaction.type == TransactionType.EXPENSE) -transaction.amountCents else transaction.amountCents
            Text(
                text = formatMoney(signed, withSign = true),
                color = transactionTone,
                style = amountStyle ?: MaterialTheme.typography.bodyMedium,
                fontWeight = amountFontWeight,
            )
        }
    }

    if (flat) {
        if (onClick == null) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .then(if (minHeight > 0.dp) Modifier.heightIn(min = minHeight) else Modifier),
            ) { content() }
        } else {
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.985f else 1f,
                animationSpec = LedgerMotion.pressSpring,
                label = "transactionRowPressFlat",
            )
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .then(if (minHeight > 0.dp) Modifier.heightIn(min = minHeight) else Modifier)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .softClickable(shape = shape, onClick = onClick),
            ) { content() }
        }
    } else if (onClick == null) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .then(if (minHeight > 0.dp) Modifier.heightIn(min = minHeight) else Modifier),
            colors = CardDefaults.cardColors(containerColor = categorySurface.copy(alpha = 0.07f)),
            border = BorderStroke(1.dp, categorySurface.copy(alpha = 0.18f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            shape = shape,
        ) { content() }
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.985f else 1f,
            animationSpec = LedgerMotion.pressSpring,
            label = "transactionRowPress",
        )
        Card(
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                .then(if (minHeight > 0.dp) Modifier.heightIn(min = minHeight) else Modifier)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            interactionSource = interactionSource,
            colors = CardDefaults.cardColors(containerColor = categorySurface.copy(alpha = 0.07f)),
            border = BorderStroke(1.dp, categorySurface.copy(alpha = 0.18f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            shape = shape,
        ) { content() }
    }
}

@Composable
private fun categoryRowColor(categoryName: String): Color =
    categoryVisual(categoryName).tint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    transaction: LedgerTransaction,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, TransactionType, String, LocalDate, LocalDateTime) -> Unit,
    onDelete: () -> Unit,
    title: String = "账单详情",
    showDelete: Boolean = true,
) {
    val originalDate = remember(transaction.id) {
        Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val originalTime = remember(transaction.id) {
        Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0)
    }
    var amount by remember(transaction.id) { mutableStateOf((transaction.amountCents / 100.0).toString().trimEnd('0').trimEnd('.')) }
    var note by remember(transaction.id) { mutableStateOf(transaction.note) }
    var type by remember(transaction.id) { mutableStateOf(transaction.type) }
    var category by remember(transaction.id) {
        mutableStateOf(transaction.categoryName.takeUnless { it == "无分类" }.orEmpty())
    }
    var dateText by remember(transaction.id) { mutableStateOf(originalDate.format(DateTimeFormatter.ISO_LOCAL_DATE)) }
    var timeText by remember(transaction.id) { mutableStateOf(originalTime.format(DateTimeFormatter.ofPattern("HH:mm"))) }
    var showDeleteConfirm by remember(transaction.id) { mutableStateOf(false) }
    var showDatePicker by remember(transaction.id) { mutableStateOf(false) }
    var showTimePicker by remember(transaction.id) { mutableStateOf(false) }
    val filteredCategories = categories
        .filter { it.type == type && !it.isSystemUncategorized() }
        .sortedWith(compareByDescending<Category> { it.priority }
            .thenBy { it.sortOrder }
            .thenBy { it.name })
    val displayCategories = filteredCategories
    val parsedDate = runCatching { LocalDate.parse(dateText.trim(), DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
    val parsedTime = runCatching { LocalTime.parse(timeText.trim(), DateTimeFormatter.ofPattern("HH:mm")) }.getOrNull()
    val parsedDateTime = if (parsedDate != null && parsedTime != null) LocalDateTime.of(parsedDate, parsedTime) else null
    val amountCents = yuanToCents(amount)

    StableTransactionEditorDialog(onDismiss = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 430.dp),
            shape = MaterialTheme.shapes.large,
            color = FrostedSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, FrostedStroke),
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showDelete) {
                        SoftIconButton(
                            icon = Icons.Outlined.Delete,
                            contentDescription = "删除",
                            containerColor = Blush.copy(alpha = 0.10f),
                            contentColor = Blush,
                            onClick = { showDeleteConfirm = true },
                        )
                    }
                    DialogActionButton(
                        text = "保存",
                        filled = true,
                        enabled = amountCents > 0L && parsedDateTime != null && category.isNotBlank(),
                        onClick = {
                            if (parsedDate != null && parsedDateTime != null) {
                                onSave(amount, note, type, category, parsedDate, parsedDateTime)
                            }
                        },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SoftOutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = "金额",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                TypeToggleButton(
                    type = type,
                    onToggle = {
                        type = if (type == TransactionType.EXPENSE) TransactionType.INCOME else TransactionType.EXPENSE
                        category = categories.firstOrNull { it.type == type && !it.isSystemUncategorized() }?.name
                            ?: if (type == TransactionType.EXPENSE) "餐饮" else "工资"
                    },
                )
            }
            SoftOutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = "备注",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DateTimeDisplayField(
                    label = "日期",
                    value = dateText,
                    icon = Icons.Outlined.CalendarToday,
                    isError = dateText.isNotBlank() && parsedDate == null,
                    modifier = Modifier.weight(1.12f),
                    onClick = { showDatePicker = true },
                )
                DateTimeDisplayField(
                    label = "时间",
                    value = timeText,
                    icon = Icons.Outlined.AccessTime,
                    isError = timeText.isNotBlank() && parsedTime == null,
                    modifier = Modifier.weight(0.88f),
                    onClick = { showTimePicker = true },
                )
            }
            Text("分类", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            CategorySelectorGrid(
                categories = filteredCategories.map { it.name },
                selectedCategory = category,
                onSelected = { category = it },
                maxVisibleRows = 4,
                icons = filteredCategories.associate { it.name to it.icon },
                colors = filteredCategories.associate { it.name to it.color },
                type = type,
            )
        }
        }
    }

    if (showDeleteConfirm) {
        GlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这笔账单？") },
            text = { Text("删除后这条记录会从本机账本中移除。") },
            confirmButton = {
                DialogActionButton(text = "确认删除", destructive = true, filled = true, onClick = {
                    showDeleteConfirm = false
                    onDelete()
                })
            },
            dismissButton = {
                DialogActionButton(text = "取消", onClick = { showDeleteConfirm = false })
            },
        )
    }

    if (showDatePicker) {
        DatePickerDialogLite(
            initialDate = parsedDate ?: originalDate,
            onDismiss = { showDatePicker = false },
            onSelected = {
                dateText = it.format(DateTimeFormatter.ISO_LOCAL_DATE)
                showDatePicker = false
            },
        )
    }

    if (showTimePicker) {
        TimePickerDialogLite(
            initialTime = parsedTime ?: originalTime,
            onDismiss = { showTimePicker = false },
            onSelected = {
                timeText = it.format(DateTimeFormatter.ofPattern("HH:mm"))
                showTimePicker = false
            },
        )
    }
}

@Composable
fun TransactionEditorSheet(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, TransactionType, String, LocalDate, LocalDateTime) -> Unit,
    title: String = "记一笔",
    initialDate: LocalDate = LocalDate.now(),
    initialTime: LocalTime = LocalTime.now().withSecond(0).withNano(0),
    initialType: TransactionType = TransactionType.EXPENSE,
    initialCategory: String? = null,
) {
    val initialKey = remember(initialDate, initialTime, initialType, initialCategory) {
        "${initialDate}_${initialTime}_${initialType}_${initialCategory.orEmpty()}"
    }
    var amount by remember(initialKey) { mutableStateOf("") }
    var note by remember(initialKey) { mutableStateOf("") }
    var type by remember(initialKey) { mutableStateOf(initialType) }
    var category by remember(initialKey) {
        mutableStateOf(
            initialCategory
                ?.takeUnless { it == "无分类" }
                ?: categories.firstOrNull { it.type == initialType && !it.isSystemUncategorized() }?.name
                ?: if (initialType == TransactionType.EXPENSE) "餐饮" else "工资",
        )
    }
    var dateText by remember(initialKey) { mutableStateOf(initialDate.format(DateTimeFormatter.ISO_LOCAL_DATE)) }
    var timeText by remember(initialKey) { mutableStateOf(initialTime.format(DateTimeFormatter.ofPattern("HH:mm"))) }
    var showDatePicker by remember(initialKey) { mutableStateOf(false) }
    var showTimePicker by remember(initialKey) { mutableStateOf(false) }
    val filteredCategories = categories
        .filter { it.type == type && !it.isSystemUncategorized() }
        .sortedWith(compareByDescending<Category> { it.priority }
            .thenBy { it.sortOrder }
            .thenBy { it.name })
    val displayCategories = filteredCategories
    val parsedDate = runCatching { LocalDate.parse(dateText.trim(), DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
    val parsedTime = runCatching { LocalTime.parse(timeText.trim(), DateTimeFormatter.ofPattern("HH:mm")) }.getOrNull()
    val parsedDateTime = if (parsedDate != null && parsedTime != null) LocalDateTime.of(parsedDate, parsedTime) else null
    val amountCents = yuanToCents(amount)

    StableTransactionEditorDialog(onDismiss = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 430.dp),
            shape = MaterialTheme.shapes.large,
            color = FrostedSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, FrostedStroke),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    DialogActionButton(
                        text = "保存",
                        filled = true,
                        enabled = amountCents > 0L && parsedDateTime != null && category.isNotBlank(),
                        onClick = {
                            if (parsedDate != null && parsedDateTime != null) {
                                onSave(amount, note, type, category, parsedDate, parsedDateTime)
                            }
                        },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SoftOutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = "金额",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    TypeToggleButton(
                        type = type,
                        onToggle = {
                            type = if (type == TransactionType.EXPENSE) TransactionType.INCOME else TransactionType.EXPENSE
                            category = categories.firstOrNull { it.type == type && !it.isSystemUncategorized() }?.name
                                ?: if (type == TransactionType.EXPENSE) "餐饮" else "工资"
                        },
                    )
                }
                SoftOutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "备注",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DateTimeDisplayField(
                        label = "日期",
                        value = dateText,
                        icon = Icons.Outlined.CalendarToday,
                        isError = dateText.isNotBlank() && parsedDate == null,
                        modifier = Modifier.weight(1.12f),
                        onClick = { showDatePicker = true },
                    )
                    DateTimeDisplayField(
                        label = "时间",
                        value = timeText,
                        icon = Icons.Outlined.AccessTime,
                        isError = timeText.isNotBlank() && parsedTime == null,
                        modifier = Modifier.weight(0.88f),
                        onClick = { showTimePicker = true },
                    )
                }
                Text("分类", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                CategorySelectorGrid(
                    categories = filteredCategories.map { it.name },
                    selectedCategory = category,
                    onSelected = { category = it },
                    maxVisibleRows = 4,
                    icons = filteredCategories.associate { it.name to it.icon },
                    colors = filteredCategories.associate { it.name to it.color },
                    type = type,
                )
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialogLite(
            initialDate = parsedDate ?: initialDate,
            onDismiss = { showDatePicker = false },
            onSelected = {
                dateText = it.format(DateTimeFormatter.ISO_LOCAL_DATE)
                showDatePicker = false
            },
        )
    }

    if (showTimePicker) {
        TimePickerDialogLite(
            initialTime = parsedTime ?: initialTime,
            onDismiss = { showTimePicker = false },
            onSelected = {
                timeText = it.format(DateTimeFormatter.ofPattern("HH:mm"))
                showTimePicker = false
            },
        )
    }
}

@Composable
private fun StableTransactionEditorDialog(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        LockDialogSoftInputToOverlay()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun LockDialogSoftInputToOverlay() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val originalMode = window?.attributes?.softInputMode
        val originalGravity = window?.attributes?.gravity
        val originalWidth = window?.attributes?.width
        val originalHeight = window?.attributes?.height
        window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED,
        )
        window?.setGravity(Gravity.CENTER)
        window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
        )
        onDispose {
            if (originalMode != null) {
                window.setSoftInputMode(originalMode)
            }
            if (originalGravity != null && originalWidth != null && originalHeight != null) {
                window.attributes = window.attributes.apply {
                    gravity = originalGravity
                    width = originalWidth
                    height = originalHeight
                }
            }
        }
    }
}

@Composable
fun TypeToggleButton(
    type: TransactionType,
    onToggle: () -> Unit,
) {
    val selectedExpense = type == TransactionType.EXPENSE
    val tint = if (selectedExpense) Blush else IncomeColor
    Surface(
        modifier = Modifier
            .width(82.dp)
            .height(46.dp)
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onToggle),
        shape = MaterialTheme.shapes.medium,
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.2.dp, tint.copy(alpha = 0.42f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (selectedExpense) "支出" else "收入",
                color = tint,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
            )
        }
    }
}

@Composable
fun DateTimeDisplayField(
    label: String,
    value: String,
    icon: ImageVector,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
            modifier = modifier
            .height(46.dp)
            .clip(MaterialTheme.shapes.medium)
            .softClickable(shape = MaterialTheme.shapes.medium, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.24f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            1.dp,
            if (isError) Blush.copy(alpha = 0.70f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                value,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
            )
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun DatePickerDialogLite(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSelected: (LocalDate) -> Unit,
) {
    var visibleMonth by remember(initialDate) { mutableStateOf(YearMonth.from(initialDate)) }
    var selectedDate by remember(initialDate) { mutableStateOf(initialDate) }
    val monthPagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    LaunchedEffect(monthPagerState.settledPage) {
        when (monthPagerState.settledPage) {
            0 -> visibleMonth = visibleMonth.minusMonths(1)
            2 -> visibleMonth = visibleMonth.plusMonths(1)
        }
    }
    LaunchedEffect(visibleMonth) {
        if (monthPagerState.currentPage != 1 || monthPagerState.settledPage != 1) {
            monthPagerState.scrollToPage(1)
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            shape = MaterialTheme.shapes.large,
            color = FrostedSurface.copy(alpha = 0.98f),
            border = BorderStroke(1.dp, FrostedStroke),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SoftIconButton(Icons.Outlined.ChevronLeft, contentDescription = "上个月") {
                        visibleMonth = visibleMonth.minusMonths(1)
                    }
                    Text(
                        visibleMonth.format(DateTimeFormatter.ofPattern("yyyy 年 M 月")),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    SoftIconButton(Icons.Outlined.ChevronRight, contentDescription = "下个月") {
                        visibleMonth = visibleMonth.plusMonths(1)
                    }
                }
                HorizontalPager(
                    state = monthPagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxWidth(),
                ) { page ->
                    DatePickerMonthPage(
                        visibleMonth = visibleMonth.plusMonths((page - 1).toLong()),
                        selectedDate = selectedDate,
                        onSelected = { selectedDate = it },
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogActionButton(text = "返回", modifier = Modifier.weight(1f), onClick = onDismiss)
                    DialogActionButton(text = "选定", filled = true, modifier = Modifier.weight(1f), onClick = { onSelected(selectedDate) })
                }
            }
        }
    }
}

@Composable
private fun DatePickerMonthPage(
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    onSelected: (LocalDate) -> Unit,
) {
    val firstDayOffset = (visibleMonth.atDay(1).dayOfWeek.value % 7)
    val cells = remember(visibleMonth) {
        val start = visibleMonth.atDay(1).minusDays(firstDayOffset.toLong())
        List(42) { start.plusDays(it.toLong()) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("日", "一", "二", "三", "四", "五", "六").chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { label ->
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { date ->
                    val inMonth = YearMonth.from(date) == visibleMonth
                    val selected = date == selectedDate
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .softClickable(shape = CircleShape) { onSelected(date) },
                        shape = CircleShape,
                        color = when {
                            selected -> MintLight
                            !inMonth -> Color.Transparent
                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.22f)
                        },
                        border = BorderStroke(1.dp, if (selected) Mint else Color.Transparent),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                date.dayOfMonth.toString(),
                                color = if (inMonth) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimePickerDialogLite(
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onSelected: (LocalTime) -> Unit,
) {
    var hour by remember(initialTime) { mutableStateOf(initialTime.hour) }
    var minute by remember(initialTime) { mutableStateOf(initialTime.minute) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 380.dp),
            shape = MaterialTheme.shapes.large,
            color = FrostedSurface.copy(alpha = 0.98f),
            border = BorderStroke(1.dp, FrostedStroke),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("选择时间", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TimePickerWheels(
                    hour = hour,
                    minute = minute,
                    onHourSelected = { hour = it },
                    onMinuteSelected = { minute = it },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogActionButton(text = "返回", modifier = Modifier.weight(1f), onClick = onDismiss)
                    DialogActionButton(text = "选定", filled = true, modifier = Modifier.weight(1f), onClick = { onSelected(LocalTime.of(hour, minute)) })
                }
            }
        }
    }
}

@Composable
private fun TimePickerWheels(
    hour: Int,
    minute: Int,
    onHourSelected: (Int) -> Unit,
    onMinuteSelected: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "时",
                modifier = Modifier.width(104.dp),
                textAlign = TextAlign.Center,
                color = Color.Black,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(34.dp))
            Text(
                "分",
                modifier = Modifier.width(104.dp),
                textAlign = TextAlign.Center,
                color = Color.Black,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeWheel(
                values = (0..23).toList(),
                selected = hour,
                onSelected = { onHourSelected(it.coerceIn(0, 23)) },
            )
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(214.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    ":",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                )
            }
            TimeWheel(
                values = (0..59).toList(),
                selected = minute,
                onSelected = { onMinuteSelected(it.coerceIn(0, 59)) },
            )
        }
    }
}

@Composable
private fun TimeWheel(
    values: List<Int>,
    selected: Int,
    onSelected: (Int) -> Unit,
) {
    val middleRepeat = 1_000
    val initialIndex = remember(values) {
        val selectedIndex = values.indexOf(selected).takeIf { it >= 0 } ?: 0
        values.size * middleRepeat + selectedIndex
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()
    val centeredIndex by remember {
        derivedStateOf { listState.nearestCenteredItemIndex() ?: listState.firstVisibleItemIndex }
    }
    val centeredValue = values[centeredIndex.floorMod(values.size)]

    LaunchedEffect(listState, values) {
        snapshotFlow { listState.nearestCenteredItemIndex() }
            .distinctUntilChanged()
            .collect { index ->
                if (index != null) {
                    onSelected(values[index.floorMod(values.size)])
                }
            }
    }

    LaunchedEffect(selected, values) {
        val targetValue = values[centeredIndex.floorMod(values.size)]
        if (selected != targetValue && !listState.isScrollInProgress) {
            val selectedIndex = values.indexOf(selected).takeIf { it >= 0 } ?: return@LaunchedEffect
            val base = centeredIndex - centeredIndex.floorMod(values.size)
            listState.animateScrollToItem(base + selectedIndex)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        modifier = Modifier
            .width(104.dp)
            .height(214.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 80.dp),
    ) {
        items(count = values.size * 2_001, key = { it }) { index ->
            val value = values[index.floorMod(values.size)]
            val distance = circularDistance(index, centeredIndex, values.size)
            val active = value == centeredValue && distance == 0
            val faded = distance >= 2
            val itemHeight = when (distance) {
                0 -> 48.dp
                1 -> 40.dp
                else -> 32.dp
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .softClickable {
                        scope.launch {
                            listState.animateScrollToItem(index)
                            onSelected(value)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "%02d".format(value),
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = if (active) Color.Black.copy(alpha = 0.92f) else Color.Black.copy(alpha = if (faded) 0.10f else 0.30f),
                    fontSize = when (distance) {
                        0 -> 36.sp
                        1 -> 28.sp
                        else -> 23.sp
                    },
                    lineHeight = when (distance) {
                        0 -> 40.sp
                        1 -> 32.sp
                        else -> 27.sp
                    },
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun LazyListState.nearestCenteredItemIndex(): Int? {
    val layoutInfo = layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    if (visibleItems.isEmpty()) return null
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return visibleItems.minByOrNull { item ->
        abs((item.offset + item.size / 2) - viewportCenter)
    }?.index
}

private fun Int.floorMod(modulus: Int): Int = ((this % modulus) + modulus) % modulus

private fun circularDistance(index: Int, center: Int, size: Int): Int {
    val direct = abs(index - center)
    return minOf(direct, size - (direct % size))
}

@Composable
fun BudgetProgress(usedCents: Long, budgetCents: Long) {
    val rawRatio = if (budgetCents <= 0) 0f else (usedCents.toFloat() / budgetCents)
    val clampedProgress = rawRatio.coerceIn(0f, 1f)
    val statusColor = budgetStatusColor(usedCents, budgetCents)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
        label = "budgetProgressAnim",
    )
    val percentText = "${(rawRatio * 100).toInt()}%"
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = animatedProgress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(statusColor),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("已用 ${formatMoney(usedCents)}", style = MaterialTheme.typography.bodySmall, color = if(rawRatio > 0.85f) statusColor else Muted)
            Text("$percentText · 预算 ${formatMoney(budgetCents)}", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable
fun budgetStatusColor(usedCents: Long, budgetCents: Long) = when {
    budgetCents <= 0L -> MaterialTheme.colorScheme.primary
    usedCents > budgetCents -> MaterialTheme.colorScheme.error
    usedCents.toFloat() / budgetCents >= 0.85f -> Blush
    usedCents.toFloat() / budgetCents >= 0.65f -> Apricot
    else -> Mint
}

@Composable
fun EmptyState(
    text: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(28.dp),
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("✦", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        Text(text, color = Muted)
    }
}

@Composable
fun Spacer16() {
    Spacer(Modifier.height(16.dp))
}
