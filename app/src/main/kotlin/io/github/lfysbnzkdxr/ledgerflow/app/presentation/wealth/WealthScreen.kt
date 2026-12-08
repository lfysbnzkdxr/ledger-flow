package io.github.lfysbnzkdxr.ledgerflow.app.presentation.wealth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixDivider
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSectionTitle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.PageScaffold
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import top.yukonga.miuix.kmp.basic.Text

/** 财富总览：净资产 + 总资产/总负债 + 严格按 Account.type 分组的资产/负债账户 + 账户管理入口。 */
@Composable
fun WealthScreen(
    onOpenAccounts: () -> Unit = {},
    viewModel: WealthViewModel = hiltViewModel(),
) {
    val colors = skinColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    PageScaffold(title = "资产", colors = colors) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(top = innerPadding.calculateTopPadding())
                .padding(bottom = innerPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MiuixCard {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("净资产", color = colors.secondaryText, fontSize = 13.sp)
                    Text(
                        "¥ ${state.netWorth}",
                        color = colors.primary,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("总资产", color = colors.secondaryText, fontSize = 12.sp)
                            Text("¥${state.totalAssets}", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("总负债", color = colors.secondaryText, fontSize = 12.sp)
                            Text("¥${state.totalLiabilities}", color = colors.expenseTint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            MiuixSectionTitle(
                "账户管理",
                modifier = Modifier.clickable { onOpenAccounts() },
            )
            MiuixCard {
                MiuixCardRow(modifier = Modifier.clickable { onOpenAccounts() }) {
                    Text("管理资产 / 负债账户", color = colors.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text("›", color = colors.secondaryText, fontSize = 26.sp)
                }
            }

            if (state.isEmpty) {
                MiuixSectionTitle("账户")
                MiuixCard {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("还没有账户", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("进入账户管理添加支付宝/微信/银行卡等", color = colors.secondaryText, fontSize = 13.sp)
                    }
                }
            } else {
                MiuixSectionTitle("资产账户")
                MiuixCard {
                    state.assetGroups.forEach { group ->
                        AssetGroupRows(
                            group.groupCode,
                            group.total,
                            state.assetAccounts.filter { it.groupCode == group.groupCode },
                        )
                    }
                }

                if (state.liabilityAccounts.isNotEmpty()) {
                    MiuixSectionTitle("负债账户")
                    MiuixCard {
                        state.liabilityGroups.forEach { group ->
                            LiabilityGroupRows(
                                group.groupCode,
                                group.total,
                                state.liabilityAccounts.filter { it.groupCode == group.groupCode },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetGroupRows(group: String, total: Money, accounts: List<Account>) {
    val colors = skinColors()
    MiuixCardRow {
        Text(groupLabel(group), color = colors.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text("¥$total", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
    accounts.forEach { account ->
        MiuixDivider()
        MiuixCardRow {
            Column(Modifier.weight(1f)) {
                Text(account.name, color = colors.onSurface, fontSize = 14.sp)
                Text(
                    "${account.typeLabel()} · ${account.groupCode}",
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                )
            }
            Text("¥${account.balance}", color = colors.secondaryText, fontSize = 14.sp)
        }
    }
}

/**
 * 负债行：金额一律以正数展示。
 *
 * 余额为负（欠款）时显示 `-balance`；余额为正（多还/溢缴）时显示 0，
 * 与 [WealthViewModel] 的 `coerceAtLeast(0)` 口径保持一致，避免出现「¥-100」这种负数负债。
 */
@Composable
private fun LiabilityGroupRows(group: String, total: Money, accounts: List<Account>) {
    val colors = skinColors()
    MiuixCardRow {
        Text(groupLabel(group), color = colors.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text("¥$total", color = colors.expenseTint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
    accounts.forEach { account ->
        MiuixDivider()
        MiuixCardRow {
            Column(Modifier.weight(1f)) {
                Text(account.name, color = colors.onSurface, fontSize = 14.sp)
                Text(
                    "${account.typeLabel()} · ${account.groupCode}",
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                )
            }
            val owed = Money(maxOf(-account.balance.minor, 0L))
            Text("¥$owed", color = colors.expenseTint, fontSize = 14.sp)
        }
    }
}

private fun Account.typeLabel(): String = when (type) {
    Account.Type.ASSET -> "资产"
    Account.Type.LIABILITY -> "负债"
}

/** groupCode → 可读类型标签；覆盖常见资产/信用产品，未知代码原样显示。 */
private fun groupLabel(code: String): String = when (code.uppercase()) {
    "ALIPAY" -> "支付宝"
    "WECHAT", "WEIXIN" -> "微信"
    "BANK", "BANK_CARD", "DEBIT_CARD" -> "储蓄卡"
    "CASH" -> "现金"
    "HUABEI" -> "花呗"
    "BAIQIAO", "JD_BAIQIAO", "JINGDONG" -> "白条"
    "DOUYIN_MONTHLY", "DOUYIN", "DY_MONTHLY" -> "抖音月付"
    "MEITUAN_MONTHLY", "MEITUAN", "MT_MONTHLY" -> "美团月付"
    else -> code
}
