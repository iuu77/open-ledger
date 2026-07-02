package com.ledgerai

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ledgerai.core.backup.BackupSection
import com.ledgerai.core.designsystem.FrostedStroke
import com.ledgerai.core.designsystem.FrostedSurface
import com.ledgerai.core.designsystem.LedgerAiTheme
import com.ledgerai.core.designsystem.Muted
import com.ledgerai.core.ui.LedgerFeedback
import com.ledgerai.core.ui.LedgerFeedbackKind
import com.ledgerai.core.ui.LedgerMotion
import com.ledgerai.core.ui.LocalLedgerFeedback
import com.ledgerai.core.ui.softClickable
import com.ledgerai.feature.calendar.CalendarScreen
import com.ledgerai.feature.chat.ChatScreen
import com.ledgerai.feature.home.HomeScreen
import com.ledgerai.feature.settings.SettingsScreen
import com.ledgerai.feature.statistics.StatisticsScreen
import com.ledgerai.feature.transaction.LedgerViewModel
import com.ledgerai.feature.transaction.LedgerViewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val latestIntent = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        latestIntent.value = intent
        enableEdgeToEdge()
        window.navigationBarColor = FrostedSurface.toArgb()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        val container = (application as LedgerAiApplication).container
        setContent {
            LedgerAiTheme {
                val feedback = rememberLedgerFeedback()
                val viewModel: LedgerViewModel = viewModel(
                    factory = LedgerViewModelFactory(
                        repository = container.repository,
                        budgetPreferences = container.budgetPreferences,
                        backupFileStore = container.backupFileStore,
                        oneDriveBackupSyncProvider = { container.oneDriveBackupSync },
                        webDavBackupSyncProvider = { container.webDavBackupSync },
                        parser = container.parser,
                    ),
                )
                val debugIntent by latestIntent
                LaunchedEffect(debugIntent) {
                    val currentIntent = debugIntent
                    val webDavUrl = currentIntent?.getStringExtra("webdav_url")
                    val webDavUser = currentIntent?.getStringExtra("webdav_user")
                    val webDavPassword = currentIntent?.getStringExtra("webdav_password")
                    if (!webDavUrl.isNullOrBlank() && !webDavUser.isNullOrBlank() && !webDavPassword.isNullOrBlank()) {
                        viewModel.saveAndTestWebDavConfig(
                            baseUrl = webDavUrl,
                            username = webDavUser,
                            password = webDavPassword,
                            remoteDir = currentIntent?.getStringExtra("webdav_dir") ?: "/LedgerAI/",
                            autoBackup = currentIntent?.getBooleanExtra("webdav_auto", true) ?: true,
                        ) { _, _ -> }
                    } else if (currentIntent?.getBooleanExtra("webdav_upload_now", false) == true) {
                        viewModel.testWebDavConnection {}
                        delay(900)
                        viewModel.uploadWebDavBackup(BackupSection.entries.toSet()) {}
                    }
                    if (BuildConfig.DEBUG && currentIntent?.getBooleanExtra("debug_export_excel", false) == true) {
                        viewModel.exportTransactionsExcel { message ->
                            Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                CompositionLocalProvider(LocalLedgerFeedback provides feedback) {
                    LedgerAiApp(
                        viewModel = viewModel,
                        seedDemoOnLaunch = intent?.getBooleanExtra("seed_demo", false) == true,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntent.value = intent
    }
}

@Composable
private fun rememberLedgerFeedback(): LedgerFeedback {
    val context = LocalContext.current
    val feedback = remember(context) { LedgerFeedback(context) }
    DisposableEffect(feedback) {
        onDispose { feedback.release() }
    }
    return feedback
}

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val destinations = listOf(
    TopLevelDestination("home", "首页", Icons.Outlined.Home),
    TopLevelDestination("statistics", "统计", Icons.Outlined.Insights),
    TopLevelDestination("chat", "对话", Icons.Outlined.ChatBubbleOutline),
    TopLevelDestination("calendar", "日历", Icons.Outlined.CalendarMonth),
    TopLevelDestination("settings", "设置", Icons.Outlined.Settings),
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun LedgerAiApp(viewModel: LedgerViewModel, seedDemoOnLaunch: Boolean = false) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { destinations.size })
    var pageSwipeLocked by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val keyboardActuallyVisible = imeBottom > 120.dp
    var selectedBottomPage by remember { mutableStateOf(pagerState.currentPage) }
    var navigationJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(pagerState.currentPage, pagerState.targetPage) {
        selectedBottomPage = pagerState.targetPage.coerceIn(0, destinations.lastIndex)
    }
    val context = LocalContext.current
    LaunchedEffect(seedDemoOnLaunch) {
        if (seedDemoOnLaunch) viewModel.seedDemoData()
    }
    // 首次启动时从 assets 导入 Excel 备份数据（仅当无数据时）
    LaunchedEffect(Unit) {
        if (!seedDemoOnLaunch) {
            viewModel.seedFromExcelBackupAsset(context)
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        fun navigateToRoute(route: String) {
            val index = destinations.indexOfFirst { it.route == route }
            if (index >= 0 && index != pagerState.currentPage) {
                selectedBottomPage = index
                navigationJob?.cancel()
                navigationJob = scope.launch {
                    pagerState.animateScrollToPage(
                        page = index,
                        // 使用 tween 消除 Q 弹感，平滑过渡
                        animationSpec = tween(durationMillis = 260),
                    )
                }
            }
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize(),
            userScrollEnabled = !pageSwipeLocked,
            beyondViewportPageCount = destinations.lastIndex,
            key = { page -> destinations[page].route },
        ) { page ->
            val route = destinations[page].route
            val pageOffset = kotlin.math.abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                .coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // 跟手翻页过渡：减少缩放幅度，透明度过渡更直接
                        val settled = 1f - pageOffset
                        alpha = 0.98f + settled * 0.02f
                        scaleX = 0.985f + settled * 0.015f
                        scaleY = 0.985f + settled * 0.015f
                    },
            ) {
                key(route) {
                    when (route) {
                        "home" -> HomeScreen(viewModel)
                        "statistics" -> StatisticsScreen(
                            viewModel = viewModel,
                            onChartInteractionChange = { active -> pageSwipeLocked = active },
                        )
                        "chat" -> ChatScreen(viewModel)
                        "calendar" -> CalendarScreen(viewModel)
                        "settings" -> SettingsScreen(viewModel)
                    }
                }
            }
        }
        if (!keyboardActuallyVisible) {
            LedgerBottomBar(
                currentPage = selectedBottomPage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(4f),
                onNavigate = ::navigateToRoute,
            )
        }
    }
}

@Composable
private fun LedgerBottomBar(
    currentPage: Int,
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .offset(y = 0.dp),
        color = FrostedSurface.copy(alpha = 0.62f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        val currentRoute = destinations.getOrNull(currentPage)?.route
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(start = 12.dp, top = 0.dp, end = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.Bottom,
        ) {
            destinations.forEach { destination ->
                val selected = currentRoute == destination.route
                BottomNavItem(
                    destination = destination,
                    selected = selected,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(destination.route) },
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    destination: TopLevelDestination,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val selectedScale by animateFloatAsState(
        targetValue = if (selected) 1.035f else 1f,
        animationSpec = tween(110, easing = LedgerMotion.StandardEasing),
        label = "bottomNavSelectedScale",
    )
    val selectedBackgroundAlpha by animateFloatAsState(
        targetValue = if (selected) 0.10f else 0f,
        animationSpec = tween(120, easing = LedgerMotion.StandardEasing),
        label = "bottomNavSelectedBackground",
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (selected) 0.52f else 0f,
        animationSpec = tween(90, easing = LedgerMotion.StandardEasing),
        label = "bottomNavIndicatorAlpha",
    )
    val contentColor = if (selected) MaterialTheme.colorScheme.primary else Muted.copy(alpha = 0.92f)
    Column(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = selectedBackgroundAlpha))
            .softClickable(
                pressedScale = 0.965f,
                shape = RoundedCornerShape(18.dp),
                feedbackKind = LedgerFeedbackKind.Select,
                onClick = onClick,
            )
            .padding(top = 3.dp, bottom = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            destination.icon,
            contentDescription = destination.label,
            tint = contentColor,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = selectedScale
                    scaleY = selectedScale
                },
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            destination.label,
            color = contentColor,
            style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.sp, lineHeight = 15.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = indicatorAlpha)),
        )
    }
}
