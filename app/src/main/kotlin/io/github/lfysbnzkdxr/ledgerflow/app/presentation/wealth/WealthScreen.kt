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
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors

/** 财富总览（PRD §4）：大号净资产 + 总资产/总负债 + 按 group 分组；负余额账户进负债组。 */
@Composable
fun WealthScreen(container: AppContainer) {
    val colors = skinColors()
    val accounts by container.accountRepository.observeAll().collectAsState(initial = emptyList())
    val summary = summarizeWealth(accounts)

    Column(
        Modifier.fillMaxSize().background(colors.background).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("净资产", color = colors.onBackground, fontSize = 14.sp)
            Text("¥ ${summary.netWorth}", color = colors.primary, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            Text(
                "总资产 ¥${summary.assets}   总负债 ¥${summary.liabilities}",
                color = colors.onBackground, fontSize = 13.sp,
            )
        }

        Text("资产", color = colors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        summary.assetGroups.forEach { (group, total) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(group, color = colors.onBackground)
                Text("¥ $total", color = colors.onBackground)
            }
        }

        if (summary.liabilityAccounts.isNotEmpty()) {
            Text("负债", color = colors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            summary.liabilityAccounts.forEach { (account, amount) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(account.name, color = colors.onBackground)
                    Text("¥ $amount", color = colors.onBackground) // 正数显示
                }
            }
        }
    }
}
