package io.github.lfysbnzkdxr.ledgerflow.app.presentation.wealth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer
import io.github.lfysbnzkdxr.ledgerflow.app.domain.summarizeWealth
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSectionTitle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors

/** 财富总览（PRD §4）：大号净资产 + 总资产/总负债 + 按 group 分组；负余额账户进负债组。 */
@Composable
fun WealthScreen(container: AppContainer) {
    val c = skinColors()
    val accounts by container.accountRepository.observeAll().collectAsState(initial = emptyList())
    val summary = summarizeWealth(accounts)

    Column(
        Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("财富", color = c.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp))

        // 净资产大卡片
        MiuixCard {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("净资产", color = c.secondaryText, fontSize = 13.sp)
                Text("¥ ${summary.netWorth}", color = c.primary, fontSize = 40.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp))
                Text(
                    "总资产 ¥${summary.assets}    总负债 ¥${summary.liabilities}",
                    color = c.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        MiuixSectionTitle("资产分组")
        MiuixCard {
            summary.assetGroups.forEach { (group, total) ->
                MiuixCardRow {
                    Text(group, color = c.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text("¥ $total", color = c.onSurface, fontSize = 16.sp)
                }
            }
        }

        if (summary.liabilityAccounts.isNotEmpty()) {
            MiuixSectionTitle("负债")
            MiuixCard {
                summary.liabilityAccounts.forEach { (account, amount) ->
                    MiuixCardRow {
                        Text(account.name, color = c.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text("¥ $amount", color = c.onSurface, fontSize = 16.sp) // 正数显示
                    }
                }
            }
        }
    }
}
