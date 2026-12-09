package io.github.lfysbnzkdxr.ledgerflow.app.presentation.bill

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.lfysbnzkdxr.ledgerflow.app.theme.PageScaffold
import io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.window.WindowDialog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 账单流水：顶部月度小结 + 按日期分组（今天/昨天/具体日期 + 当日收支）+ 空态引导。 */
@Composable
fun BillListScreen(
    onEdit: (Long) -> Unit,
    onOpenBudget: () -> Unit = {},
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
                    Column {
                        Text(
                            "月度小结",
                            color = colors.secondaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        MiuixCard {
                            Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
                                Row(Modifier.fillMaxWidth()) {
                                    SummaryCell("收入", formatMoney(state.income), colors.primary, Modifier.weight(1f))
                                    SummaryCell("支出", formatMoney(state.expense), colors.expenseTint, Modifier.weight(1f))
                                    SummaryCell("结余", formatMoney(state.balance), colors.onSurface, Modifier.weight(1f))
                                }
                                // 本月预算：整行可点击进预算管理页
                                BudgetRow(
                                    budget = state.budget,
                                    progress = state.budgetProgress,
                                    colors = colors,
                                    onClick = onOpenBudget,
                                    modifier = Modifier.padding(top = 18.dp),
                                )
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
                            DayHeader(
                                dayStart = group.dayStart,
                                todayStart = state.todayStart,
                                yesterdayStart = state.yesterdayStart,
                                income = group.income,
                                expense = group.expense,
                                colors = colors,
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

/**
 * 本月预算栏：左「本月预算」、中进度条（胶囊跟随进度末端显示百分比）、右「设置预算」。
 * 整行可点击进预算管理页；未设置预算时进度条为空、胶囊显示 0%；超支时如实 >100% 并变色。
 */
@Composable
private fun BudgetRow(
    budget: Money,
    progress: Int,
    colors: SkinColorTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overBudget = progress > 100
    val barColor = if (overBudget) colors.expenseTint else colors.primary
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("本月预算", color = colors.secondaryText, fontSize = 12.sp)
            Text(
                if (budget.minor > 0) formatMoney(budget) else "未设置",
                color = colors.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        // 进度条：胶囊跟随填充末端；用 BoxWithConstraints 按实际宽度定位。
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
                .height(20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val trackWidth = maxWidth
            // 视觉填充比例：最多画满轨道，超支部分由胶囊百分比如实呈现。
            val visualFraction = (progress.coerceAtMost(100).toFloat()) / 100f
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.track),
            )
            if (visualFraction > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(visualFraction)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor),
                )
            }
            // 胶囊中心对齐填充末端，并 clamp 在轨道内避免溢出。
            val capsuleHalf = 22.dp
            val centerX = (trackWidth * visualFraction).coerceIn(capsuleHalf, trackWidth - capsuleHalf)
            Box(
                Modifier
                    .offset(x = centerX - capsuleHalf)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (overBudget) colors.expenseTint else colors.primary)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    "$progress%",
                    color = colors.onPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            "设置预算",
            color = colors.primary,
            fontSize = 12.sp,
        )
    }
}

/**
 * 每日分组头：左侧日期（今天/昨天带字样，更早只显示日期），右侧当日收支 `收 ¥X · 支 ¥Y`。
 * 与 Miuix 分组标题保持同样的灰蓝色与留白节奏。
 */
@Composable
private fun DayHeader(
    dayStart: Long,
    todayStart: Long,
    yesterdayStart: Long,
    income: Money,
    expense: Money,
    colors: SkinColorTokens,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 18.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            formatDayLabel(dayStart, todayStart, yesterdayStart),
            color = colors.secondaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            "收 ¥${income} · 支 ¥${expense}",
            color = colors.secondaryText,
            fontSize = 12.sp,
        )
    }
}

/** 今天/昨天带字样，更早只显示日期；格式统一 `MM月dd日 • 星期X`。 */
private fun formatDayLabel(dayStart: Long, todayStart: Long, yesterdayStart: Long): String {
    val date = SimpleDateFormat("MM月dd日", Locale.CHINA).format(Date(dayStart))
    // 星期固定用中文：不随系统语言变成 "Wednesday"，与日期里的「月/日」保持一致。
    val weekday = Calendar.getInstance(Locale.CHINA).apply {
        timeInMillis = dayStart
    }.get(Calendar.DAY_OF_WEEK).let { CHINESE_WEEKDAYS[it - 1] }
    val prefix = when (dayStart) {
        todayStart -> "今天 • "
        yesterdayStart -> "昨天 • "
        else -> ""
    }
    return "$prefix$date • $weekday"
}

private val CHINESE_WEEKDAYS = arrayOf(
    "星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六",
)

private fun formatTime(ms: Long, withDate: Boolean): String =
    SimpleDateFormat(if (withDate) "MM-dd HH:mm" else "HH:mm", Locale.getDefault()).format(Date(ms))

private fun formatMoney(money: Money): String = "¥${money}"
