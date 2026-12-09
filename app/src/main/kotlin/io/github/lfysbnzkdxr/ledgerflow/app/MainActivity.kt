package io.github.lfysbnzkdxr.ledgerflow.app

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults.flingBehavior
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.SettingsStore
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.ThemeMode
import io.github.lfysbnzkdxr.ledgerflow.app.navigation.MainPagerState
import io.github.lfysbnzkdxr.ledgerflow.app.navigation.MainTab
import io.github.lfysbnzkdxr.ledgerflow.app.navigation.Route
import io.github.lfysbnzkdxr.ledgerflow.app.navigation.rememberMainPagerState
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.account.AccountManageScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.bill.BillListScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.budget.BudgetManageScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.record.RecordScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.settings.SettingsScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.statistics.StatisticsScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.wealth.WealthScreen
import io.github.lfysbnzkdxr.ledgerflow.app.security.AppLockState
import io.github.lfysbnzkdxr.ledgerflow.app.security.BiometricGate
import io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinHost
import io.github.lfysbnzkdxr.ledgerflow.app.theme.ProvidePageInsets
import io.github.lfysbnzkdxr.ledgerflow.app.theme.glass.FloatingBottomBar
import io.github.lfysbnzkdxr.ledgerflow.app.theme.glass.rememberLiquidGlassBackdrop
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import io.github.lfysbnzkdxr.ledgerflow.app.BuildConfig
import androidx.compose.runtime.withFrameNanos
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import javax.inject.Inject

/** P0 主入口：生物锁 gate + NavDisplay 导航 + 四栏 Pager + 悬浮液态玻璃底栏。 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var settingsStore: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        // 对齐 KernelSU：启动遮罩覆盖首帧（系统栏/主题尚未稳定）的闪动。
        val splashScreen = installSplashScreen()
        val splashStartedAt = SystemClock.uptimeMillis()
        super.onCreate(savedInstanceState)
        var contentReady = false
        // 遮罩只覆盖首帧闪动（至少 500ms），不等待数据：
        // 数据未到时由账单页自身的 loading 态占位，避免把"空列表闪现"换成"启动黑屏变长"。
        splashScreen.setKeepOnScreenCondition {
            !contentReady || SystemClock.uptimeMillis() - splashStartedAt < 500L
        }

        // S4 截图防护：财务敏感页禁止系统截图/录屏与最近任务缩略图
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )

        val gate = BiometricGate(this)
        AppLockState.reset() // 冷启动总是要求解锁（F7；受设置开关控制）

        // debug 构建可跳过生物锁 gate 以便自动化测试；release 恒为 false。
        val skipGate = BuildConfig.SKIP_BIOMETRIC_GATE
        val biometricAvailable = BiometricManager.from(this).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG,
        ) == BiometricManager.BIOMETRIC_SUCCESS

        setContent {
            val themeMode by settingsStore.themeMode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val dark = themeMode == ThemeMode.DARK || (themeMode == ThemeMode.SYSTEM && systemDark)

            // 对齐 KernelSU：透明状态栏/导航栏 + 关闭导航栏对比度强制，
            // 避免页面转场时边缘的深浅条变化造成"闪一下"的割裂感。
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { dark },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { dark },
                )
                window.isNavigationBarContrastEnforced = false
                onDispose { }
            }

            SkinHost(darkMode = dark) {
                // 主题内容真正上屏后才撤掉启动遮罩。
                SideEffect { contentReady = true }
                val colors = skinColors()
                val lockEnabled by settingsStore.biometricLockEnabled.collectAsState()
                val gateActive = !skipGate && lockEnabled && biometricAvailable
                val unlocked = remember { mutableStateOf(!gateActive) }
                val lifecycleOwner = LocalLifecycleOwner.current

                // 关闭开关或不可用时不显示锁屏；开启后立即重新上锁（不能等下次后台返回）。
                DisposableEffect(gateActive) {
                    if (!gateActive) {
                        unlocked.value = true
                        AppLockState.markUnlocked()
                    } else {
                        unlocked.value = false
                        AppLockState.reset()
                    }
                    onDispose { }
                }

                // 后台 >30s 返回前台时重新锁定（F7），仅在用户开启锁时生效
                DisposableEffect(lifecycleOwner, gateActive) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (gateActive && event == Lifecycle.Event.ON_RESUME && AppLockState.isLockedNow()) {
                            unlocked.value = false
                            AppLockState.reset()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                if (gateActive && !unlocked.value) {
                    LockScreen(colors = colors, onUnlock = {
                        gate.authenticate(
                            onSuccess = { AppLockState.markUnlocked(); unlocked.value = true },
                            onError = { /* P1 退避；这里保持锁定并允许重试 */ },
                        )
                    })
                } else {
                    MainNavigationContent(biometricAvailable = biometricAvailable)
                }
            }
        }
    }
}

@Composable
private fun LockScreen(colors: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens, onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(colors.background).systemBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("已锁定", color = colors.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("验证生物特征以查看账本", color = colors.secondaryText, fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 32.dp))
        Button(
            onClick = onUnlock,
            cornerRadius = 28.dp,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("生物解锁", fontSize = 16.sp) }
    }
}

@Composable
private fun MainNavigationContent(
    biometricAvailable: Boolean,
) {
    // NavBackStack 直接作为导航状态：栈底恒为 Route.Main，下钻路由压栈/弹栈。
    // rememberNavBackStack 提供配置变更与进程死亡后的持久化。
    val backStack = rememberNavBackStack<Route>(Route.Main)
    val navColors = skinColors()

    // 对齐 KernelSU：pagerState / mainPagerState 归 pager 自己持有。
    // 这里创建后只「写」不「读」，因此切页不会导致导航宿主重组；
    // 读取选中态的只有 MainScreen 内部（底栏 + FAB），重组范围被限制在那一层。
    // 记账保存后直接调用 animateToPage(0)，不再用整数信号让下游去猜。
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { MainTab.entries.size })
    val mainPagerState = rememberMainPagerState(pagerState = pagerState)
    fun requestBillTab() { mainPagerState.animateToPage(MainTab.Bill.ordinal) }

    // 没有全局 TopAppBar：每个页面自己包 PageScaffold，顶栏随页面横向滑动一起进入。
    // 关键：底栏+记一笔 FAB 放在 Route.Main 的 entry 内部（KernelSU 把 BottomBar 放在
    // MainScreen 的 Scaffold.bottomBar 里）。这样 NavDisplay 推进/弹出下钻页时，
    // 底栏是旧页面的一部分，随旧页面一起左移/一同返回，而不是 Activity 覆盖层那样瞬间消失。
    Box(Modifier.fillMaxSize().background(navColors.background)) {
        NavDisplay(
            backStack = backStack,
            onBack = { popBackStack(backStack) },
            effects = NavDisplayEffects(
                cornerClipRadius = rememberNavSystemCornerRadius(),
                backdropColor = navColors.background,
            ),
        ) {
            entry<Route.Main>(swipeDismiss = NavSwipeDirection.None) {
                MainScreen(
                    onEdit = { backStack.add(Route.EditTransaction(it)) },
                    onOpenAccounts = { backStack.add(Route.AccountManage) },
                    onOpenBudget = { backStack.add(Route.BudgetManage) },
                    onRecord = { backStack.add(Route.AddTransaction) },
                    pagerState = pagerState,
                    mainPagerState = mainPagerState,
                    biometricAvailable = biometricAvailable,
                )
            }
            entry<Route.AccountManage>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                AccountManageScreen(
                    navigationIcon = { BackArrow(onClick = { popBackStack(backStack) }) },
                )
            }
            entry<Route.BudgetManage>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                BudgetManageScreen(
                    navigationIcon = { BackArrow(onClick = { popBackStack(backStack) }) },
                )
            }
            entry<Route.AddTransaction>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                RecordScreen(
                    editingId = null,
                    onSaved = {
                        popBackStack(backStack)
                        requestBillTab()
                    },
                    navigationIcon = { BackArrow(onClick = { popBackStack(backStack) }) },
                )
            }
            entry<Route.EditTransaction>(swipeDismiss = NavSwipeDirection.LeftToRight) { key ->
                RecordScreen(
                    editingId = key.id,
                    onSaved = {
                        popBackStack(backStack)
                        requestBillTab()
                    },
                    navigationIcon = { BackArrow(onClick = { popBackStack(backStack) }) },
                )
            }
        }
    }

    // 与 KernelSU 对齐：不在 Activity 层拦截返回。弹窗（WindowDialog）状态归属页面自身、
    // 常驻组合树，退出动画由 Miuix DialogContentLayout 的 show 切换驱动；返回事件由弹窗内部
    // 的 NavigationBackHandler 消费，NavDisplay 只处理下钻页返回。
}

/** Miuix 风格悬浮「记一笔」：仅首页显示、底栏上方，圆形 + 号按钮。 */
@Composable
private fun FloatingRecordButton(
    onClick: () -> Unit,
    bottomPadding: Dp,
    enabled: Boolean = true,
) {
    val colors = skinColors()
    // bottomPadding 已包含悬浮底栏自身的导航栏内边距；其上方再留 16dp 间隙。
    val aboveBar = bottomPadding + 16.dp
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = aboveBar),
        contentAlignment = Alignment.BottomCenter,
    ) {
        FloatingActionButton(
            onClick = { if (enabled) onClick() },
            containerColor = colors.primary,
            minWidth = 60.dp,
            minHeight = 60.dp,
        ) {
            Icon(
                imageVector = MiuixIcons.Add,
                contentDescription = "记一笔",
                tint = colors.onPrimary,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/** 弹栈下钻页；保留栈底 Route.Main，不把根页面弹出。 */
private fun popBackStack(backStack: NavBackStack) {
    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
}

@Composable
private fun BackArrow(onClick: () -> Unit) {
    val navColors = skinColors()
    IconButton(onClick = onClick) {
        Icon(
            imageVector = MiuixIcons.Back,
            contentDescription = "返回",
            tint = navColors.onBackground,
        )
    }
}

private val mainNavItems: List<NavigationItem> =
    MainTab.entries.map { NavigationItem(it.label, it.icon) }

/**
 * 主页面（对应 KernelSU 的 MainScreen）：Pager + 悬浮底栏 + 记一笔 FAB 作为一个 entry。
 *
 * 对齐 KernelSU 的三点：
 * 1) pagerState / mainPagerState 自己持有，导航宿主不随切页重组；
 * 2) BottomBar 与 FAB 位于 entry 内部，随 Main entry 一起左移/返回；
 * 3) contentReady 之前不组合全部四页，避免首次 push 时做 LazyColumn 测量导致掉帧。
 */
@Composable
private fun MainScreen(
    onEdit: (Long) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenBudget: () -> Unit,
    onRecord: () -> Unit,
    pagerState: PagerState,
    mainPagerState: MainPagerState,
    biometricAvailable: Boolean,
) {
    // 普通切页在 MainScreen 内部闭环；这里只同步底栏选中态。
    val currentPage = pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }

    // 对齐 KernelSU 的 rememberContentReady：转场动画结束 + 1 帧后才组合重内容，
    // 保证掉帧发生在页面已经静止时；值 sticky，退出转场时内容仍在。
    val contentReady = rememberNavContentReady()
    val transitionRunning = LocalNavTransitionScope.current.isRunning

    // 顶层 backdrop 从属于 Main entry 的页面内容取像，因此与底栏一起放在 entry 内；
    // API<33 自动降级为 null，底栏退化为普通 Miuix 胶囊。
    val glassBackdrop = rememberLiquidGlassBackdrop(enabled = true)

    // 对齐 KernelSU：底栏虽为悬浮胶囊，但由 Scaffold.bottomBar 真实测量其高度，
    // 再把该高度回传给每个页面作为底部内容留白，滚到底时最后一项不会被胶囊遮挡。
    // FAB 只属于首页；使用 MainPagerState.selectedPage 而非 currentPage，避免程序化切页经过中间页时闪现。
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            Box(Modifier.fillMaxWidth()) {
                FloatingBottomBar(
                    items = mainNavItems,
                    // KernelSU 对齐：底栏选中读 MainPagerState.selectedPage（导航期间忽略中间页）。
                    selectedIndex = mainPagerState.selectedPage,
                    onItemClick = { index -> mainPagerState.animateToPage(index) },
                    backdrop = glassBackdrop,
                    blurActive = glassBackdrop != null,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        },
    ) { innerPadding ->
        val bottomPadding = innerPadding.calculateBottomPadding()
        // 底栏高度只在这里测量一次，经 CompositionLocal 下发给全部页面；
        // 页面通过 PageScaffold 统一消费，不再逐页传参。
        // FAB 只属于账单页，故仅在账单页额外让开它占据的高度（按钮 60dp + 与底栏 16dp 间隙）。
        val onBillTab = mainPagerState.selectedPage == MainTab.Bill.ordinal
        ProvidePageInsets(
            padding = PaddingValues(bottom = bottomPadding),
            fabClearance = if (onBillTab) 76.dp else 0.dp,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (glassBackdrop != null) Modifier.layerBackdrop(glassBackdrop) else Modifier),
            ) {
                MainPager(
                    onEdit = onEdit,
                    onOpenAccounts = onOpenAccounts,
                    onOpenBudget = onOpenBudget,
                    pagerState = pagerState,
                    contentReady = contentReady,
                    biometricAvailable = biometricAvailable,
                )
            }

            // 仅账单页显示「记一笔」；转场期间禁用，避免点保存后立刻点 FAB 重复压栈。
            if (onBillTab) {
                FloatingRecordButton(
                    onClick = onRecord,
                    bottomPadding = bottomPadding,
                    enabled = !transitionRunning,
                )
            }
        }
    }
}

/**
 * 与 KernelSU `rememberContentReady()` 等价：仅当导航转场结束且再过一帧后才返回 true。
 * 让重内容（四页 LazyColumn）的首次组合发生在页面已静止时，避免转场开头掉帧。
 */
@Composable
private fun rememberNavContentReady(): Boolean {
    val transitionScope = LocalNavTransitionScope.current
    val ready = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // 用 snapshotFlow 观察「转场空闲」这一条件，而不是在组合期读布尔值：
        // 组合期读到 true 后若首帧又发生 settle，旧的 LaunchedEffect 键不会重跑，
        // 导致重内容永不组合。这里在条件持续稳定的一帧后置 ready。
        snapshotFlow { !transitionScope.isRunning }
            .collect { idle ->
                if (idle && !ready.value) {
                    withFrameNanos { }
                    ready.value = true
                }
            }
    }
    return ready.value
}

/** 四个主 tab 的 Pager，使用 Miuix 0.9.4 弹簧手势与跨轴拦截。 */
@Composable
private fun MainPager(
    onEdit: (Long) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenBudget: () -> Unit,
    pagerState: PagerState,
    contentReady: Boolean,
    biometricAvailable: Boolean,
) {
    HorizontalPager(
        modifier = Modifier
            .fillMaxSize()
            .pagerGestureOverride(
                pagerState = pagerState,
                mode = PagerInterceptionMode.CrossAxisInterceptor,
                enabled = true,
            ),
        state = pagerState,
        beyondViewportPageCount = if (contentReady) 3 else 0,
        overscrollEffect = null,
        // CrossAxisInterceptor 模式下交给 Miuix 的嵌套滚动连接接管手势。
        userScrollEnabled = false,
        pageNestedScrollConnection = PagerGestureNestedScrollConnection,
        flingBehavior = flingBehavior(
            state = pagerState,
            snapAnimationSpec = PagerNavigationSpringSpec,
        ),
    ) { page ->
        val isCurrentPage = page == pagerState.currentPage
        when (MainTab.entries[page]) {
            MainTab.Bill -> if (contentReady || isCurrentPage) BillListScreen(
                onEdit = onEdit,
                onOpenBudget = onOpenBudget,
            )
            MainTab.Statistics -> if (contentReady || isCurrentPage) StatisticsScreen()
            MainTab.Wealth -> if (contentReady || isCurrentPage) WealthScreen(onOpenAccounts = onOpenAccounts)
            MainTab.Settings -> if (contentReady || isCurrentPage) SettingsScreen(
                biometricAvailable = biometricAvailable,
                onOpenAccounts = onOpenAccounts,
                onOpenBudget = onOpenBudget,
            )
        }
    }
}
