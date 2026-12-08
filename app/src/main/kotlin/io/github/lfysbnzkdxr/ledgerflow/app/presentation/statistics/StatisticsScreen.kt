package io.github.lfysbnzkdxr.ledgerflow.app.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixDivider
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSectionTitle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixShape
import io.github.lfysbnzkdxr.ledgerflow.app.theme.PageScaffold
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import java.util.Locale

/** 统计页：周/月/年切换 + 周期翻页 + 自绘趋势折线/分类环形/Top 榜。 */
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val colors = skinColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val period = state.filter.period

    PageScaffold(title = "统计", colors = colors) { innerPadding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "period") {
                MiuixCard {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PeriodSwitcher(period) { viewModel.setPeriod(it) }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            IconButton(onClick = { viewModel.shiftPeriod(-1) }) {
                                Icon(MiuixIcons.ChevronBackward, contentDescription = "上一个周期", tint = colors.onSurface)
                            }
                            Text(
                                state.rangeLabel,
                                color = colors.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.weight(1f, fill = false).padding(horizontal = 4.dp),
                            )
                            IconButton(onClick = { viewModel.shiftPeriod(1) }) {
                                Icon(MiuixIcons.ChevronForward, contentDescription = "下一个周期", tint = colors.onSurface)
                            }
                        }
                    }
                }
            }

            item(key = "summary") {
                MiuixCard {
                    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            StatCell("总收入", "¥${state.totalIncome}", colors.primary, Modifier.weight(1f))
                            StatCell("总支出", "¥${state.totalExpense}", colors.expenseTint, Modifier.weight(1f))
                            StatCell("结余", "¥${state.balance}", colors.onSurface, Modifier.weight(1f))
                        }
                    }
                }
            }

            if (state.isEmpty) {
                item(key = "stat-empty") {
                    MiuixCard {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("本周期暂无数据", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("切换周期或记一笔后即可查看统计", color = colors.secondaryText, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                item(key = "trend") {
                    MiuixSectionTitle("收支趋势")
                    MiuixCard {
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                            TrendLineChart(state.trend, colors, colors.expenseTint)
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.Center) {
                                LegendDot("支出", colors.expenseTint, colors)
                                LegendDot("收入", colors.primary, colors)
                            }
                        }
                    }
                }

                item(key = "category") {
                    MiuixSectionTitle("支出分类构成")
                    MiuixCard {
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                            val slices = state.expenseCategories.mapIndexed { index, c ->
                                DonutSlice(c.categoryName.ifBlank { "未分类" }, c.total, donutColor(index))
                            }
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CategoryDonutChart(slices, state.totalExpense, colors)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("总支出", color = colors.secondaryText, fontSize = 12.sp)
                                    Text("¥${state.totalExpense}", color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            state.expenseCategories.forEachIndexed { index, c ->
                                MiuixDivider()
                                MiuixCardRow {
                                    Box(
                                        Modifier.padding(end = 10.dp).background(donutColor(index), RoundedCornerShape(4.dp))
                                            .padding(6.dp),
                                    )
                                    Text(
                                        c.categoryName.ifBlank { "未分类" },
                                        color = colors.onSurface,
                                        fontSize = 14.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    val pct = if (state.totalExpense.minor > 0) c.total.minor * 100f / state.totalExpense.minor else 0f
                                    Text(
                                        "¥${c.total}  ${String.format(Locale.getDefault(), "%.1f", pct)}%",
                                        color = colors.secondaryText,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "top") {
                    MiuixSectionTitle("单笔支出 Top ${state.topExpenses.size}")
                    MiuixCard {
                        if (state.topExpenses.isEmpty()) {
                            Text(
                                "本周期暂无支出记录",
                                color = colors.secondaryText,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            state.topExpenses.forEachIndexed { index, tx ->
                                if (index > 0) MiuixDivider()
                                MiuixCardRow {
                                    Box(
                                        Modifier.padding(end = 12.dp).background(colors.track, MiuixShape.Pill)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text("${index + 1}", color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            tx.categoryName.ifBlank { "未分类" },
                                            color = colors.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            "${tx.accountName}${tx.note?.let { " · $it" }.orEmpty()}",
                                            color = colors.secondaryText,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                        )
                                    }
                                    Text("¥${tx.amount}", color = colors.expenseTint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodSwitcher(current: StatPeriod, onChange: (StatPeriod) -> Unit) {
    val colors = skinColors()
    val tabs: List<Pair<StatPeriod, String>> = listOf(
        StatPeriod.WEEK to "周",
        StatPeriod.MONTH to "月",
        StatPeriod.YEAR to "年",
    )
    Row(Modifier.background(colors.track, MiuixShape.Pill).padding(3.dp)) {
        tabs.forEach { (period, label) ->
            val active = period == current
            // Miuix 全局 Indication 是矩形灰层；分段控件与官方 TabRow 一致关闭它，避免方角灰框露在胶囊外。
            val interactionSource = remember { MutableInteractionSource() }
            Text(
                label,
                color = if (active) colors.onPrimary else colors.secondaryText,
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = { onChange(period) },
                    )
                    .background(if (active) colors.primary else Color.Transparent, MiuixShape.Pill)
                    .padding(vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, tint: Color, modifier: Modifier) {
    val colors = skinColors()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = colors.secondaryText, fontSize = 12.sp, textAlign = TextAlign.Center)
        Text(value, color = tint, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LegendDot(label: String, color: Color, colors: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp)) {
        Box(Modifier.padding(end = 6.dp).background(color, RoundedCornerShape(50)).padding(5.dp))
        Text(label, color = colors.secondaryText, fontSize = 12.sp)
    }
}
