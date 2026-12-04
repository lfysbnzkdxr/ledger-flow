package com.bookkeeping.app

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import com.bookkeeping.app.domain.model.TxDraft
import com.bookkeeping.app.domain.model.Transaction
import com.bookkeeping.app.security.AppLockState
import com.bookkeeping.app.security.BiometricGate
import com.bookkeeping.app.theme.SkinHost
import com.bookkeeping.app.theme.skinColors
import com.bookkeeping.shared.money.Money
import kotlinx.coroutines.launch

/**
 * 最小闭环验证页：
 * - 冷启动/唤醒触发生物锁 UI gate（不影响 DB 加密本身）；
 * - 「记一笔」调用 Repository 事务写入（校验→分录→余额缓存）；
 * - 账户余额列表来自 accounts 表（由 entries 驱动并在启动时对账）。
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as BookkeepingApp
        val container = app.container
        val gate = BiometricGate(this)

        setContent {
            SkinHost {
                val colors = skinColors()
                val unlocked = remember { androidx.compose.runtime.mutableStateOf(!AppLockState.isLockedNow()) }
                val scope = rememberCoroutineScope()

                if (!unlocked.value) {
                    Column(Modifier.fillMaxSize().background(colors.background).systemBarsPadding().padding(16.dp)) {
                        Text("记账本已锁定", color = colors.onBackground)
                        Button(onClick = {
                            gate.authenticate(
                                onSuccess = { AppLockState.markUnlocked(); unlocked.value = true },
                                onError = { /* 保持锁定；P1 做退避 */ },
                            )
                        }) { Text("生物解锁", color = colors.onPrimary) }
                    }
                } else {
                    val accounts by container.accountRepository.observeAll().collectAsState(initial = emptyList())
                    Column(
                        Modifier.fillMaxSize().background(colors.background).systemBarsPadding().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("账户余额", color = colors.onBackground)
                        accounts.forEach { acc ->
                            Text("${acc.name}：${acc.balance}", color = colors.onBackground)
                        }
                        Button(onClick = {
                            scope.launch {
                                container.transactionRepository.createDraft(
                                    TxDraft(
                                        type = Transaction.Type.EXPENSE,
                                        originalAmount = Money.fromYuan("35.00"),
                                        categoryId = 1L, // 餐饮（种子）
                                        accountId = 1L,  // 微信零钱（种子）
                                        note = "午餐",
                                        occurredAt = System.currentTimeMillis(),
                                    )
                                )
                            }
                        }) { Text("记一笔 35 元", color = colors.onPrimary) }
                    }
                }
            }
        }
    }
}
