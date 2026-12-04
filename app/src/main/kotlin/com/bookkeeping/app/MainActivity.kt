package com.bookkeeping.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.bookkeeping.app.presentation.account.AccountManageScreen
import com.bookkeeping.app.presentation.bill.BillListScreen
import com.bookkeeping.app.presentation.record.RecordScreen
import com.bookkeeping.app.presentation.wealth.WealthScreen
import com.bookkeeping.app.security.AppLockState
import com.bookkeeping.app.security.BiometricGate
import com.bookkeeping.app.theme.SkinHost
import com.bookkeeping.app.theme.skinColors
import com.bookkeeping.app.BuildConfig

/** P0 主入口：生物锁 gate + 底部导航（记一笔 / 财富 / 账单 / 账户）。 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // S4 截图防护：财务敏感页禁止系统截图/录屏与最近任务缩略图
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )

        val container = (application as BookkeepingApp).container
        val gate = BiometricGate(this)
        AppLockState.reset() // 冷启动总是要求解锁（F7）

        // debug 构建可跳过生物锁 gate 以便自动化测试；release 恒为 false。
        val skipGate = BuildConfig.SKIP_BIOMETRIC_GATE

        setContent {
            SkinHost {
                val colors = skinColors()
                val unlocked = remember { mutableStateOf(skipGate) }
                val lifecycleOwner = LocalLifecycleOwner.current

                // 后台 >30s 返回前台时重新锁定（F7）
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (!skipGate && event == Lifecycle.Event.ON_RESUME && AppLockState.isLockedNow()) {
                            unlocked.value = false
                            AppLockState.reset()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                if (!unlocked.value) {
                    LockScreen(colors = colors, onUnlock = {
                        gate.authenticate(
                            onSuccess = { AppLockState.markUnlocked(); unlocked.value = true },
                            onError = { /* P1 退避；这里保持锁定并允许重试 */ },
                        )
                    })
                } else {
                    MainNavigationContent(container)
                }
            }
        }
    }
}

@Composable
private fun LockScreen(colors: com.bookkeeping.app.theme.SkinColorTokens, onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(colors.background).systemBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("记账本已锁定", color = colors.onBackground)
        Button(onClick = onUnlock) { Text("生物解锁") }
    }
}

@Composable
private fun MainNavigationContent(container: com.bookkeeping.app.di.AppContainer) {
    var selected by remember { mutableIntStateOf(0) }
    var editingId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                val items = listOf("记一笔", "财富", "账单", "账户")
                items.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selected == index && editingId == null,
                        onClick = { editingId = null; selected = index },
                        icon = { Text(if (index == 0) "＋" else if (index == 1) "¥" else if (index == 2) "≡" else "◈") },
                        label = { Text(label) },
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                editingId != null -> RecordScreen(
                    container = container,
                    editingId = editingId,
                    onSaved = { editingId = null; selected = 2 },
                )
                selected == 0 -> RecordScreen(container = container, onSaved = { selected = 2 })
                selected == 1 -> WealthScreen(container)
                selected == 2 -> BillListScreen(container, onEdit = { editingId = it })
                selected == 3 -> AccountManageScreen(container)
            }
        }
    }
}
