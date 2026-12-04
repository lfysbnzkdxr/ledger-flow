package io.github.lfysbnzkdxr.ledgerflow.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixShape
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
            shape = MiuixShape.Pill,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("生物解锁", fontSize = 16.sp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainNavigationContent(
    container: io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer,
    biometricAvailable: Boolean,
) {
    var selected by remember { mutableIntStateOf(0) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var showAccounts by remember { mutableStateOf(false) }

    // 系统返回键：二级页先消费，返回上级而不是直接退出 Activity。
    BackHandler(enabled = showAccounts) { showAccounts = false }
    BackHandler(enabled = editingId != null) { editingId = null }

    // 下钻页（账户管理 / 编辑交易）用标准 TopAppBar + 隐藏底部导航，形成真正的二级目录。
    val drillDown = showAccounts || editingId != null
    val upTitle = when {
        showAccounts -> "账户管理"
        editingId != null -> "编辑交易"
        else -> ""
    }
    val onUp: () -> Unit = {
        if (showAccounts) showAccounts = false else editingId = null
    }

    val navColors = skinColors()
    Scaffold(
        topBar = {
            if (drillDown) {
                TopAppBar(
                    title = { Text(upTitle, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        TextButton(onClick = onUp) { Text("‹ 返回", color = navColors.primary) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = navColors.background,
                        titleContentColor = navColors.onBackground,
                    ),
                )
            }
        },
        bottomBar = {
            if (!drillDown) {
                MiuixBottomNav(
                    selected = selected,
                    colors = navColors,
                    onSelect = { editingId = null; showAccounts = false; selected = it },
                )
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                showAccounts -> AccountManageScreen(container)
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
                    onOpenAccounts = { showAccounts = true },
                )
            }
        }
    }
}

/** Miuix 风格悬浮胶囊底部导航：浅色底 + 选中项胶囊高亮。 */
@Composable
private fun MiuixBottomNav(
    selected: Int,
    colors: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens,
    onSelect: (Int) -> Unit,
) {
    val labels = listOf("记一笔", "财富", "账单", "设置")
    val icons = listOf("＋", "¥", "≡", "⚙")
    Box(Modifier.fillMaxWidth().background(colors.background).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(colors.card),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { index, label ->
                val active = selected == index
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(if (active) colors.track else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onSelect(index) }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        icons[index],
                        color = if (active) colors.primary else colors.secondaryText,
                        fontSize = 20.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text(
                        label,
                        color = if (active) colors.onBackground else colors.secondaryText,
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}
