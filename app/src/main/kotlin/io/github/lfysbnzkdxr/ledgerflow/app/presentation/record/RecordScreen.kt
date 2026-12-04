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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSectionTitle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixShape
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors

/**
 * 记一笔（PRD §3）：类型分段 / 大号金额 / 单级分类网格 / 渠道-工具两级联动 / 减免折叠 / 保存。
 * 编辑模式：传入 editingId 时标题与按钮切换。
 */
@OptIn(ExperimentalMaterial3Api::class)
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
        Text(
            if (editingId != null) "编辑交易" else "记一笔",
            color = colors.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold,
        )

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

        // 大号金额（键盘式录入）
        MiuixCard {
            Text(
                if (amountInput.isBlank()) "¥ 0" else "¥ $amountInput",
                color = colors.primary, fontSize = 44.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), textAlign = TextAlign.Center,
            )
        }

        // 单级分类网格（按当前类型过滤）
        MiuixSectionTitle("分类")
        MiuixCard {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.height(128.dp).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visibleCategories) { cat ->
                    CategoryChip(
                        cat = cat,
                        selected = selectedCategoryId == cat.id,
                        color = colors,
                        onClick = { vm.selectCategory(cat.id) },
                    )
                }
            }
        }

        // 两级联动：渠道 → 工具
        MiuixSectionTitle("支付方式")
        MiuixCard {
            Column(Modifier.padding(8.dp)) {
                ChannelToolSelector(
                    channels = channels,
                    tools = tools,
                    selectedChannelId = selectedChannelId,
                    selectedToolId = selectedToolId,
                    colors = colors,
                    onChannel = { vm.selectChannel(it) },
                    onTool = { vm.selectTool(it) },
                )
            }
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
                        OutlinedTextField(
                            value = discountInput,
                            onValueChange = vm::onDiscountChange,
                            label = { Text("减免金额（元）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }

        // 备注
        MiuixCard {
            OutlinedTextField(
                value = note,
                onValueChange = vm::onNoteChange,
                label = { Text("备注（选填）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // 常驻数字键盘（PRD §3.1）：±×÷，3 秒记一笔
        MiuixSectionTitle("输入金额")
        NumericKeypad(colors = colors, vm = vm)

        if (message != null) {
            Text(message!!, color = colors.primary, fontSize = 13.sp)
        }

        Button(
            onClick = { vm.save() },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = MiuixShape.Pill,
        ) {
            Text(if (editingId != null) "保存修改" else "保存", fontSize = 16.sp)
        }
    }
}

@Composable
private fun CategoryChip(cat: Category, selected: Boolean, color: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens, onClick: () -> Unit) {
    Text(
        cat.name,
        color = if (selected) Color.White else color.onSurface,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MiuixShape.Small)
            .background(if (selected) color.primary else color.track)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelToolSelector(
    channels: List<io.github.lfysbnzkdxr.ledgerflow.app.domain.model.PaymentChannel>,
    tools: List<io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool>,
    selectedChannelId: Long?,
    selectedToolId: Long?,
    colors: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens,
    onChannel: (Long) -> Unit,
    onTool: (Long) -> Unit,
) {
    var channelExpanded by remember { mutableStateOf(false) }
    var toolExpanded by remember { mutableStateOf(false) }
    val channelName = channels.firstOrNull { it.id == selectedChannelId }?.name ?: "选择渠道"
    val toolName = tools.firstOrNull { it.id == selectedToolId }?.name ?: "选择工具"

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExposedDropdownMenuBox(expanded = channelExpanded, onExpandedChange = { channelExpanded = it }, modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                value = channelName, onValueChange = {}, readOnly = true,
                label = { Text("支付渠道") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(channelExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(), singleLine = true,
            )
            ExposedDropdownMenu(expanded = channelExpanded, onDismissRequest = { channelExpanded = false }) {
                channels.forEach { ch ->
                    DropdownMenuItem(text = { Text(ch.name) }, onClick = {
                        onChannel(ch.id); channelExpanded = false
                    })
                }
            }
        }
        ExposedDropdownMenuBox(expanded = toolExpanded, onExpandedChange = { toolExpanded = it }, modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                value = toolName, onValueChange = {}, readOnly = true,
                label = { Text("扣款工具") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(toolExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(), singleLine = true,
                enabled = selectedChannelId != null,
            )
            ExposedDropdownMenu(expanded = toolExpanded, onDismissRequest = { toolExpanded = false }) {
                tools.forEach { t ->
                    DropdownMenuItem(text = { Text(t.name) }, onClick = {
                        onTool(t.id); toolExpanded = false
                    })
                }
            }
        }
    }
}

/**
 * 常驻数字键盘（PRD §3.1）：7 8 9 ÷ / 4 5 6 × / 1 2 3 − / . 0 ⌫ +。
 * 每键可点，运算符走 ViewModel 计算器，结果联动大号金额。
 */
@Composable
private fun NumericKeypad(
    colors: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens,
    vm: RecordViewModel,
) {
    val keys = listOf(
        "7", "8", "9", "÷",
        "4", "5", "6", "×",
        "1", "2", "3", "−",
        ".", "0", "⌫", "+",
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    KeyButton(
                        key = key, colors = colors, modifier = Modifier.weight(1f),
                        onClick = {
                            when (key) {
                                "÷" -> vm.pressOperator('÷')
                                "×" -> vm.pressOperator('×')
                                "−" -> vm.pressOperator('−')
                                "+" -> vm.pressOperator('+')
                                "⌫" -> vm.pressBackspace()
                                else -> vm.pressKey(key)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    key: String,
    colors: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val isOperator = key in listOf("÷", "×", "−", "+", "⌫")
    Text(
        key,
        color = if (isOperator) colors.primary else colors.onSurface,
        fontSize = 20.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(MiuixShape.Small)
            .background(colors.card)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    )
}

private fun categoryType(type: Transaction.Type) =
    if (type == Transaction.Type.EXPENSE) Category.Type.EXPENSE else Category.Type.INCOME
