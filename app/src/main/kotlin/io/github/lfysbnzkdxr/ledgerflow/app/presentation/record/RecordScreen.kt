package io.github.lfysbnzkdxr.ledgerflow.app.presentation.record

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixDivider
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixShape
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference

/**
 * 记一笔：类型分段 / 金额 / 官方 Miuix 悬浮下拉（分类、支付渠道、扣款工具）/ 减免折叠 / 保存。
 * 编辑模式：传入 editingId 时标题与按钮切换。
 */
@Composable
fun RecordScreen(
    container: AppContainer,
    editingId: Long? = null,
    onSaved: () -> Unit,
) {
    val vm: RecordViewModel = viewModel(
        factory = RecordViewModel.Factory(
            container.transactionRepository,
            container.paymentChannelRepository,
            container.categoryRepository,
            container.accountRepository,
            editingId,
        )
    )
    val colors = skinColors()

    val type by vm.type.collectAsState()
    val amountInput by vm.amountInput.collectAsState()
    val discountInput by vm.discountInput.collectAsState()
    val note by vm.note.collectAsState()
    val selectedCategoryId by vm.selectedCategoryId.collectAsState()
    val selectedChannelId by vm.selectedChannelId.collectAsState()
    val selectedToolId by vm.selectedToolId.collectAsState()
    val tools by vm.tools.collectAsState()
    val channels by vm.channels.collectAsState(initial = emptyList())
    val categories by vm.categories.collectAsState(initial = emptyList())
    val message by vm.message.collectAsState()
    val savedCount by vm.savedCount.collectAsState()

    // 每次进入（含 tab 切回）重置输入与保存事件，避免残留状态导致误跳转
    LaunchedEffect(Unit) { vm.resetForEntry() }
    LaunchedEffect(savedCount) {
        if (savedCount > 0) {
            vm.consumeSaved()
            onSaved()
        }
    }

    var discountExpanded by remember { mutableStateOf(false) }
    val visibleCategories = categories.filter { it.type == categoryType(type) }

    Column(
        Modifier.fillMaxSize().background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 类型分段（Miuix 胶囊选择）
        MiuixCard {
            Row(Modifier.fillMaxWidth().padding(8.dp)) {
                Transaction.Type.entries.forEach { t ->
                    val active = type == t
                    Text(
                        if (t == Transaction.Type.EXPENSE) "支出" else "收入",
                        color = if (active) Color.White else colors.secondaryText,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(MiuixShape.Pill)
                            .background(if (active) colors.primary else colors.track)
                            .clickable { vm.setType(t) }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }

        // 大号金额（直接输入）
        MiuixCard {
            TextField(
                value = amountInput,
                onValueChange = vm::onAmountChange,
                label = "金额（元）",
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(
                    color = colors.primary, fontSize = 36.sp, fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }

        // 分类：官方 Miuix 悬浮下拉
        MiuixCard {
            OverlayDropdownPreference(
                title = "分类",
                items = visibleCategories.map { it.name },
                selectedIndex = visibleCategories.indexOfFirst { it.id == selectedCategoryId },
                onSelectedIndexChange = { index ->
                    visibleCategories.getOrNull(index)?.let { vm.selectCategory(it.id) }
                },
            )
        }

        // 支付方式：渠道 → 工具（官方 Miuix 悬浮下拉）
        MiuixCard {
            OverlayDropdownPreference(
                title = "支付渠道",
                items = channels.map { it.name },
                selectedIndex = channels.indexOfFirst { it.id == selectedChannelId },
                onSelectedIndexChange = { index ->
                    channels.getOrNull(index)?.let { vm.selectChannel(it.id) }
                },
            )
            MiuixDivider()
            OverlayDropdownPreference(
                title = "扣款工具",
                items = tools.map { it.name },
                selectedIndex = tools.indexOfFirst { it.id == selectedToolId },
                enabled = selectedChannelId != null,
                onSelectedIndexChange = { index ->
                    tools.getOrNull(index)?.let { vm.selectTool(it.id) }
                },
            )
        }

        // 减免折叠（仅支出）
        if (type == Transaction.Type.EXPENSE) {
            MiuixCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { discountExpanded = !discountExpanded }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${if (discountExpanded) "▾" else "▸"} 优惠/减免",
                            color = colors.onSurface, modifier = Modifier.weight(1f), fontSize = 16.sp,
                        )
                        Text("¥ ${discountInput.ifBlank { "0" }}", color = colors.secondaryText)
                    }
                    if (discountExpanded) {
                        TextField(
                            value = discountInput,
                            onValueChange = vm::onDiscountChange,
                            label = "减免金额（元）",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }

        // 备注
        MiuixCard {
            TextField(
                value = note,
                onValueChange = vm::onNoteChange,
                label = "备注（选填）",
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (message != null) {
            Text(message!!, color = colors.primary, fontSize = 13.sp)
        }

        Button(
            onClick = { vm.save() },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            cornerRadius = 28.dp,
        ) {
            Text(if (editingId != null) "保存修改" else "保存", fontSize = 16.sp)
        }
    }
}

private fun categoryType(type: Transaction.Type) =
    if (type == Transaction.Type.EXPENSE) Category.Type.EXPENSE else Category.Type.INCOME
