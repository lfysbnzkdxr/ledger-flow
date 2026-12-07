package io.github.lfysbnzkdxr.ledgerflow.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.account.AccountManageScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.bill.BillListScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.record.RecordScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.settings.SettingsScreen
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.wealth.WealthScreen
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.ThemeMode
import io.github.lfysbnzkdxr.ledgerflow.app.security.AppLockState
import io.github.lfysbnzkdxr.ledgerflow.app.security.BiometricGate
import io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinHost
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import io.github.lfysbnzkdxr.ledgerflow.app.BuildConfig
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.ListView
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Store

/** P0 主入口：生物锁 gate + 底部导航（记一笔 / 财富 / 账单 / 设置）。 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // S4 截图防护：财务敏感页禁止系统截图/录屏与最近任务缩略图
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )

        val container = (application as LedgerFlowApp).container
        val gate = BiometricGate(this)
        AppLockState.reset() // 冷启动总是要求解锁（F7；受设置开关控制）

        // debug 构建可跳过生物锁 gate 以便自动化测试；release 恒为 false。
        val skipGate = BuildConfig.SKIP_BIOMETRIC_GATE
        val biometricAvailable = BiometricManager.from(this).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG,
        ) == BiometricManager.BIOMETRIC_SUCCESS

        setContent {
            val themeMode by container.settingsStore.themeMode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val dark = themeMode == ThemeMode.DARK || (themeMode == ThemeMode.SYSTEM && systemDark)
            SkinHost(darkMode = dark) {
                val colors = skinColors()
                val lockEnabled by container.settingsStore.biometricLockEnabled.collectAsState()
                val gateActive = !skipGate && lockEnabled && biometricAvailable
                val unlocked = remember { mutableStateOf(!gateActive) }
                val lifecycleOwner = LocalLifecycleOwner.current

                // 关闭开关或不可用时不显示锁屏；开启后立即要求解锁。
                DisposableEffect(gateActive) {
                    if (!gateActive) {
                        unlocked.value = true
                        AppLockState.markUnlocked()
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
                    MainNavigationContent(
                        container = container,
                        biometricAvailable = biometricAvailable,
                    )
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
    container: io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer,
    biometricAvailable: Boolean,
) {
    var selected by remember { mutableIntStateOf(0) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var showAccounts by remember { mutableStateOf(false) }
    var showAddAccount by remember { mutableStateOf(false) }

    // 系统返回键：按层级逐层消费，避免弹窗打开时直接关掉整个二级页。
    val anyOverlay = showAddAccount || showAccounts || editingId != null
    BackHandler(enabled = anyOverlay) {
        when {
            showAddAccount -> showAddAccount = false
            showAccounts -> { showAccounts = false; showAddAccount = false }
            editingId != null -> editingId = null
        }
    }

    // 统一顶栏：所有页面（主页四栏 + 下钻页）共用 Miuix TopAppBar，标题高度一致。
    val drillDown = showAccounts || editingId != null
    val screenTitle = when {
        showAccounts -> "账户管理"
        editingId != null -> "编辑交易"
        selected == 0 -> "记一笔"
        selected == 1 -> "财富"
        selected == 2 -> "账单流水"
        selected == 3 -> "设置"
        else -> "记一笔"
    }
    val onUp: () -> Unit = {
        if (showAccounts) { showAccounts = false; showAddAccount = false } else editingId = null
    }

    val navColors = skinColors()
    Scaffold(
        topBar = {
            TopAppBar(
                title = screenTitle,
                color = navColors.background,
                titleColor = navColors.onBackground,
                navigationIcon = {
                    if (drillDown) {
                        IconButton(onClick = onUp) {
                            Icon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = "返回",
                                tint = navColors.onBackground,
                            )
                        }
                    }
                },
                actions = {
                    if (showAccounts) {
                        Button(
                            onClick = { showAddAccount = true },
                            cornerRadius = 28.dp,
                        ) { Text("新增账户") }
                    }
                },
            )
        },
        bottomBar = {
            if (!drillDown) {
                MiuixBottomNav(
                    selected = selected,
                    colors = navColors,
                    onSelect = { editingId = null; showAccounts = false; showAddAccount = false; selected = it },
                )
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                showAccounts -> AccountManageScreen(
                    container = container,
                    showAddDialog = showAddAccount,
                    onAddDialogDismiss = { showAddAccount = false },
                )
                editingId != null -> RecordScreen(
                    container = container,
                    editingId = editingId,
                    onSaved = { editingId = null; selected = 2 },
                )
                selected == 0 -> RecordScreen(container = container, onSaved = { selected = 2 })
                selected == 1 -> WealthScreen(container)
                selected == 2 -> BillListScreen(container, onEdit = { editingId = it })
                selected == 3 -> SettingsScreen(
                    container = container,
                    biometricAvailable = biometricAvailable,
                    onOpenAccounts = { showAccounts = true; showAddAccount = false },
                )
            }
        }
    }
}

/** Miuix 风格底部导航：记一笔 / 财富 / 账单 / 设置。 */
@Composable
private fun MiuixBottomNav(
    selected: Int,
    colors: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens,
    onSelect: (Int) -> Unit,
) {
    val labels = listOf("记一笔", "财富", "账单", "设置")
    val icons = listOf(MiuixIcons.Add, MiuixIcons.Store, MiuixIcons.ListView, MiuixIcons.Settings)
    NavigationBar(
        modifier = Modifier,
        color = colors.background,
        showDivider = false,
        defaultWindowInsetsPadding = true,
    ) {
        labels.forEachIndexed { index, label ->
            NavigationBarItem(
                selected = selected == index,
                onClick = { onSelect(index) },
                icon = icons[index],
                label = label,
            )
        }
    }
}
