package io.github.lfysbnzkdxr.ledgerflow.app.presentation.bill

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixDivider
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSectionTitle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.PageScaffold
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.window.WindowDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 账单流水：顶部今日小结 + 按日期分组（今天/昨天/具体日期）+ 空态引导。 */
@Composable
fun BillListScreen(
    onEdit: (Long) -> Unit,
    viewModel: BillListViewModel = hiltViewModel(),
) {
    val colors = skinColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var pendingDelete by remember { mutableStateOf<Transaction?>(null) }

    PageScaffold(title = "账单流水", colors = colors) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp)
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = innerPadding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "today-summary") {
                    MiuixCard {
                        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
                            Text(
                                "今日小结",
                                color = colors.secondaryText,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                SummaryCell("收入", formatMoney(state.income), colors.primary, Modifier.weight(1f))
                                SummaryCell("支出", formatMoney(state.expense), colors.expenseTint, Modifier.weight(1f))
                                SummaryCell("结余", formatMoney(state.balance), colors.onSurface, Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (state.isLoading) {
                    item(key = "loading") {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            InfiniteProgressIndicator(color = colors.primary)
                            Text("正在加载账单…", color = colors.secondaryText, fontSize = 13.sp)
                        }
                    }
                } else if (state.isEmpty) {
                    item(key = "empty") {
                        MiuixCard {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 40.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("还没有账单记录", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "点击底部「记一笔」开始记录今天的收支",
                                    color = colors.secondaryText,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                } else {
                    if (!state.isLoading) state.groups.forEach { group ->
                        item(key = "header-${group.dayStart}") {
                            MiuixSectionTitle(
                                when (group.dayStart) {
                                    state.todayStart -> "今天"
                                    state.yesterdayStart -> "昨天"
                                    else -> SimpleDateFormat("yyyy年M月d日", Locale.getDefault()).format(Date(group.dayStart))
                                },
                            )
                        }
                        group.items.forEach { tx ->
                            item(key = "tx-${tx.id}") {
                                MiuixCard {
                                    MiuixCardRow(modifier = Modifier.clickable { onEdit(tx.id) }) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                state.categoryNames[tx.categoryId] ?: "未分类",
                                                color = colors.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                            )
                                            val detail = buildString {
                                                append(state.accountNames[tx.accountId] ?: "未指定账户")
                                                tx.note?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                                            }
                                            Text(detail, color = colors.secondaryText, fontSize = 12.sp, maxLines = 1)
                                            Text(
                                                formatTime(tx.occurredAt, group.dayStart == state.todayStart || group.dayStart == state.yesterdayStart),
                                                color = colors.secondaryText,
                                                fontSize = 11.sp,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                "${if (tx.type == Transaction.Type.EXPENSE) "-" else "+"}${tx.amount}",
                                                color = if (tx.type == Transaction.Type.EXPENSE) colors.expenseTint else colors.primary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                            )
                                            TextButton(text = "删除", onClick = { pendingDelete = tx })
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (!state.isLoading) item(key = "list-end") { MiuixDivider() }
                }
            }
        }
    }

    WindowDialog(
        show = pendingDelete != null,
        title = "删除这笔记录？",
        summary = "删除后余额会同步回退，且不可恢复。",
        onDismissRequest = { pendingDelete = null },
    ) {
        Row(horizontalArrangement = Arrangement.End) {
            TextButton(text = "取消", onClick = { pendingDelete = null })
            TextButton(text = "删除", onClick = {
                pendingDelete?.let { tx -> viewModel.delete(tx.id) }
                pendingDelete = null
            })
        }
    }
}

@Composable
private fun SummaryCell(label: String, value: String, tint: Color, modifier: Modifier) {
    val colors = skinColors()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = colors.secondaryText, fontSize = 12.sp, textAlign = TextAlign.Center)
        Text(value, color = tint, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

private fun formatTime(ms: Long, withDate: Boolean): String =
    SimpleDateFormat(if (withDate) "MM-dd HH:mm" else "HH:mm", Locale.getDefault()).format(Date(ms))

private fun formatMoney(money: Money): String = "¥${money}"
