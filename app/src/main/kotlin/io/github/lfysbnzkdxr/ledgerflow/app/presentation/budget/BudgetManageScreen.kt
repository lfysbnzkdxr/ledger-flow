package io.github.lfysbnzkdxr.ledgerflow.app.presentation.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixDivider
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSectionTitle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.PageScaffold
import io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Edit
import top.yukonga.miuix.kmp.icon.extended.ExpandMore
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 预算管理下钻页：
 * - 顶部中间「预算管理」标题（PageScaffold 提供）
 * - 左上当前年月 + 下拉箭头，点击底部弹窗选年月（左年右月滚轮）
 * - 右上「月预算剩余」
 * - 长进度条 + 支出/总预算
 * - 剩余日均可用
 * - 分类预算（+添加，受未分配额度约束）
 */
@Composable
fun BudgetManageScreen(
    navigationIcon: @Composable () -> Unit = {},
    viewModel: BudgetManageViewModel = hiltViewModel(),
) {
    val colors = skinColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showMonthSheet by rememberSaveable { mutableStateOf(false) }
    var showBudgetSheet by rememberSaveable { mutableStateOf(false) }
    var showAddCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var keypadState by remember { mutableStateOf(KeypadState()) }
    var formError by remember { mutableStateOf<String?>(null) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var categoryInput by remember { mutableStateOf("") }

    LaunchedEffect(showBudgetSheet) {
        if (showBudgetSheet) {
            keypadState = BudgetKeypad.fromAmount(if (state.budget.minor > 0) state.budget.toString() else "")
            formError = null
        }
    }
    LaunchedEffect(showAddCategoryDialog) {
        if (showAddCategoryDialog) {
            categoryInput = ""
            formError = null
        }
    }

    PageScaffold(
        title = "预算管理",
        colors = colors,
        navigationIcon = navigationIcon,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding(),
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "month-header") {
                MiuixCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier.clickable { showMonthSheet = true },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${state.yearMonth.year}年${state.yearMonth.month}月",
                                    color = colors.onSurface,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    MiuixIcons.ExpandMore,
                                    contentDescription = "选择月份",
                                    tint = colors.secondaryText,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                            }
                            Row(
                                Modifier.weight(1f),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("月预算剩余", color = colors.secondaryText, fontSize = 12.sp)
                                Text(
                                    state.remaining?.let { "¥${it}" } ?: "未设置",
                                    color = if ((state.remaining?.minor ?: 0) < 0) colors.expenseTint else colors.primary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "progress") {
                MiuixCard {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { showBudgetSheet = true }
                            .padding(16.dp),
                    ) {
                        StateProgressBar(state.progress, colors)
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("支出：${state.expense}", color = colors.secondaryText, fontSize = 12.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("总预算：${state.budget}", color = colors.secondaryText, fontSize = 12.sp)
                                Icon(
                                    MiuixIcons.Edit,
                                    contentDescription = "设置月预算",
                                    tint = colors.primary,
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "daily") {
                MiuixCard {
                    MiuixCardRow {
                        Text("剩余日均可用", color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        val daily = state.dailyAvailable?.let { "¥${it}/天" }
                            ?: if (state.budget.minor == 0L) "未设置" else "—"
                        Text(daily, color = colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item(key = "cat-title") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MiuixSectionTitle("分类预算")
                    TextButton(
                        text = "+ 添加",
                        onClick = { showAddCategoryDialog = true },
                        enabled = state.unallocated.minor > 0,
                    )
                }
            }

            if (state.categories.isEmpty()) {
                item(key = "cat-empty") {
                    MiuixCard {
                        Text(
                            if (state.budget.minor == 0L) "请先设置本月总预算" else "暂无分类预算，点「+ 添加」分配",
                            color = colors.secondaryText,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(state.categories.size, key = { it }) { index ->
                    val row = state.categories[index]
                    MiuixCard {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(row.name, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(
                                    "¥${row.expense} / ¥${row.budget} (${row.progress}%)",
                                    color = if (row.progress > 100) colors.expenseTint else colors.secondaryText,
                                    fontSize = 12.sp,
                                )
                                TextButton(text = "删除", onClick = { viewModel.removeCategoryBudget(row.categoryId) })
                            }
                            StateProgressBar(row.progress, colors, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }

            item(key = "summary") {
                Text(
                    "未分配额度：¥${state.unallocated}",
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }

    // 月份选择：底部弹窗，左年右月滚轮 + 确认长条按钮
    MonthPickerSheet(
        show = showMonthSheet,
        initial = state.yearMonth,
        colors = colors,
        onDismiss = { showMonthSheet = false },
        onConfirm = { y, m ->
            viewModel.selectMonth(y, m)
            showMonthSheet = false
        },
    )

    // 月预算设置：由下往上顺滑弹出的数字键盘面板
    BudgetKeypadSheet(
        show = showBudgetSheet,
        title = "设置月预算",
        keypadState = keypadState,
        error = formError,
        colors = colors,
        onStateChange = { keypadState = it; formError = null },
        onDismiss = { showBudgetSheet = false },
        onDone = {
            val minor = BudgetKeypad.evaluateMinor(keypadState.expression)
            viewModel.setBudgetMinor(minor)
            showBudgetSheet = false
        },
    )

    // 添加分类预算弹窗
    val availableCategories = remember(state.categoryNames, state.categories) {
        state.categoryNames.filterKeys { id -> state.categories.none { it.categoryId == id } }
    }
    WindowDialog(
        show = showAddCategoryDialog,
        title = "添加分类预算",
        summary = "可分配额度 ¥${state.unallocated}",
        onDismissRequest = { showAddCategoryDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (availableCategories.isEmpty()) {
                Text("没有可分配的分类", color = colors.secondaryText, fontSize = 13.sp)
            } else {
                Text("选择分类：", color = colors.secondaryText, fontSize = 12.sp)
                availableCategories.forEach { (id, name) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { selectedCategoryId = id }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, color = if (selectedCategoryId == id) colors.primary else colors.onSurface, fontSize = 14.sp)
                        if (selectedCategoryId == id) Text(" ✓", color = colors.primary, fontSize = 14.sp)
                    }
                }
                MiuixDivider()
                TextField(value = categoryInput, onValueChange = { categoryInput = it; formError = null }, label = "分配金额（元）", singleLine = true)
                if (formError != null) Text(formError!!, color = colors.expenseTint, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(text = "取消", onClick = { showAddCategoryDialog = false })
                TextButton(text = "确定", onClick = {
                    val id = selectedCategoryId
                    if (id == null) {
                        formError = "请先选择分类"
                    } else {
                        viewModel.addCategoryBudget(id, categoryInput)
                            .onSuccess { showAddCategoryDialog = false }
                            .onFailure { formError = it.message ?: "输入无效" }
                    }
                })
            }
        }
    }
}

/** 长进度条：胶囊跟随末端（超支画满、百分比如实显示）。 */
@Composable
private fun StateProgressBar(
    progress: Int,
    colors: SkinColorTokens,
    modifier: Modifier = Modifier,
) {
    val over = progress > 100
    val tint = if (over) colors.expenseTint else colors.primary
    BoxWithConstraints(modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterStart) {
        val w = maxWidth
        val fraction = progress.coerceAtMost(100).toFloat() / 100f
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(colors.track))
        if (fraction > 0f) {
            Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(RoundedCornerShape(4.dp)).background(tint))
        }
        val half = 22.dp
        val center = (w * fraction).coerceIn(half, w - half)
        Box(
            Modifier
                .offset(x = center - half)
                .clip(RoundedCornerShape(10.dp))
                .background(tint)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text("$progress%", color = colors.onPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 年月选择底部弹窗：左年滚轮 / 右月滚轮 / 中下方确认长按钮。 */
@Composable
private fun MonthPickerSheet(
    show: Boolean,
    initial: YearMonth,
    colors: SkinColorTokens,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    var pickedYear by remember(show, initial) { mutableStateOf(initial.year) }
    var pickedMonth by remember(show, initial) { mutableStateOf(initial.month) }
    val years = remember { BudgetManageViewModel.yearRange() }

    LaunchedEffect(show) {
        if (show) {
            pickedYear = initial.year.coerceIn(years.first, years.last)
            pickedMonth = initial.month
        }
    }

    WindowBottomSheet(
        show = show,
        title = "选择月份",
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.weight(1f)) {
                    NumberPicker(
                        value = pickedYear,
                        onValueChange = { pickedYear = it },
                        range = years,
                        label = { "${it}年" },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(Modifier.weight(1f)) {
                    NumberPicker(
                        value = pickedMonth,
                        onValueChange = { pickedMonth = it },
                        range = 1..12,
                        label = { "${it}月" },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Button(
                onClick = { onConfirm(pickedYear, pickedMonth) },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(48.dp),
                cornerRadius = 24.dp,
            ) {
                Text("确定", fontSize = 15.sp)
            }
        }
    }
}

/**
 * 月预算数字键盘面板：由下往上顺滑弹出，支持 +/− 连算。
 * 金额框两行：第一行大字体 ¥<实时结果>，第二行显示算式。
 * 键盘 3x4：1 2 3 删除 / 4 5 6 + / 7 8 9 − / 清空 0 . 完成。
 */
@Composable
private fun BudgetKeypadSheet(
    show: Boolean,
    title: String,
    keypadState: KeypadState,
    error: String?,
    colors: SkinColorTokens,
    onStateChange: (KeypadState) -> Unit,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
) {
    fun press(key: String) {
        when (key) {
            "清空" -> onStateChange(BudgetKeypad.clear())
            "删除" -> onStateChange(BudgetKeypad.backspace(keypadState))
            "+" -> onStateChange(BudgetKeypad.operator(keypadState, '+'))
            "−" -> onStateChange(BudgetKeypad.operator(keypadState, '-'))
            "." -> onStateChange(BudgetKeypad.dot(keypadState))
            else -> onStateChange(BudgetKeypad.digit(keypadState, key.single()))
        }
    }

    val resultMinor = BudgetKeypad.evaluateMinor(keypadState.expression)
    val expression = keypadState.expression

    WindowBottomSheet(
        show = show,
        title = title,
        defaultWindowInsetsPadding = false,
        // 弹窗灰色背景；内容统一「白框」：金额框与按钮均用 surface/card 白底，无描边。
        backgroundColor = colors.surface,
        onDismissRequest = onDismiss,
    ) {
        // 抬高面板：底部留约半个按钮高度（按钮 52dp 的一半 = 26dp）的空隙，
        // 同时关闭默认 window insets padding，避免系统导航条把空隙撑得过大。
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 26.dp)) {
            // 金额框：两行（¥ + 实时结果 / 算式）；与全局一致的白底卡片。
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    "¥${BudgetKeypad.displayResult(resultMinor)}",
                    color = colors.onSurface,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                // 仅在输入过 +/− 运算符后才显示算式；纯数字阶段第二行留空。
                if (keypadState.committed.isNotEmpty()) {
                    Text(
                        expression,
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (error != null) {
                Text(error, color = colors.expenseTint, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }

            Spacer(Modifier.height(12.dp))

            // 3x4 键盘，第四列：删除 / + / − / 完成
            val rows = listOf(
                listOf("1", "2", "3", "删除"),
                listOf("4", "5", "6", "+"),
                listOf("7", "8", "9", "−"),
                listOf("清空", "0", ".", "完成"),
            )
            rows.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { key ->
                        val isDone = key == "完成"
                        val tint = when (key) {
                            "删除", "清空" -> colors.expenseTint
                            "+", "−" -> colors.primary
                            else -> colors.onSurface
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isDone) colors.primary else colors.card)
                                .clickable { if (isDone) onDone() else press(key) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                key,
                                color = if (isDone) colors.onPrimary else tint,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}
