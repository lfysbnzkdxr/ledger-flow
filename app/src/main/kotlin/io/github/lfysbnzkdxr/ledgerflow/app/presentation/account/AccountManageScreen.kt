package io.github.lfysbnzkdxr.ledgerflow.app.presentation.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.window.WindowDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import io.github.lfysbnzkdxr.ledgerflow.app.theme.PageScaffold
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors

/**
 * 账户管理（PRD §2 G3 + 决议6）：资产/负债账户增删改；用户新增账户时自动创建绑定工具。
 * 余额由分录驱动，不在此直接改（保持 Entry 事实源）。
 */
@Composable
fun AccountManageScreen(
    navigationIcon: @Composable () -> Unit = {},
    viewModel: AccountManageViewModel = hiltViewModel(),
) {
    val colors = skinColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // 与 KernelSU 对齐：弹窗状态归属页面自身（rememberSaveable），WindowDialog 常驻组合树，
    // 退出动画由 Miuix DialogContentLayout 的 show 切换驱动，返回事件由弹窗内部 NavigationBackHandler 消费。
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Account?>(null) }
    var pendingArchive by remember { mutableStateOf<Account?>(null) }

    PageScaffold(
        title = "账户管理",
        colors = colors,
        navigationIcon = navigationIcon,
        actions = { top.yukonga.miuix.kmp.basic.TextButton(text = "新增账户", onClick = { showAddDialog = true }) },
    ) { innerPadding ->
    Column(Modifier.fillMaxSize().padding(16.dp).padding(top = innerPadding.calculateTopPadding())) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                MiuixCard {
                    state.accounts.forEach { row ->
                        val acc = row.account
                        MiuixCardRow(modifier = Modifier.clickable { editing = acc }) {
                            Column(Modifier.weight(1f)) {
                                Text(acc.name, color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    "${if (acc.type == Account.Type.ASSET) "资产" else "负债"} · ${acc.groupCode} · ¥${acc.balance}",
                                    color = colors.secondaryText, fontSize = 12.sp,
                                )
                                Text("绑定工具 ${row.boundToolCount} 个", color = colors.secondaryText, fontSize = 11.sp)
                            }
                            TextButton(text = "归档", onClick = { pendingArchive = acc })
                        }
                    }
                }
            }
        }
    }
    }

    // 与 KernelSU 对齐：WindowDialog 必须始终留在组合树里，仅用 show 参数切换，
    // 否则 show=false 时整个 composable 被卸载，DialogContentLayout 收不到退出信号，动画直接被跳过。
    AccountDialog(
        show = showAddDialog,
        title = "新增账户",
        colors = colors,
        onDismiss = { showAddDialog = false },
        onConfirm = { name, type, group ->
            viewModel.createAccount(name, type, group)
            showAddDialog = false
        },
    )

    AccountDialog(
        show = editing != null,
        title = "编辑账户",
        initialName = editing?.name.orEmpty(),
        initialType = editing?.type ?: Account.Type.ASSET,
        initialGroup = editing?.groupCode ?: "BANK",
        colors = colors,
        onDismiss = { editing = null },
        onConfirm = { name, type, group ->
            editing?.let { acc ->
                viewModel.updateAccount(acc.copy(name = name, type = type, groupCode = group))
                editing = null
            }
        },
    )

    WindowDialog(
        show = pendingArchive != null,
        title = pendingArchive?.let { "归档账户「${it.name}」？" },
        summary = "归档后不再显示，历史交易不受影响。",
        onDismissRequest = { pendingArchive = null },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(text = "取消", onClick = { pendingArchive = null })
            pendingArchive?.let { acc ->
                TextButton(text = "归档", onClick = {
                    viewModel.archiveAccount(acc.id)
                    pendingArchive = null
                })
            }
        }
    }
}

@Composable
private fun AccountDialog(
    show: Boolean,
    title: String,
    initialName: String = "",
    initialType: Account.Type = Account.Type.ASSET,
    initialGroup: String = "BANK",
    colors: io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens,
    onDismiss: () -> Unit,
    onConfirm: (String, Account.Type, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var type by remember { mutableStateOf(initialType) }
    var group by remember { mutableStateOf(initialGroup) }

    // 弹窗常驻组合树，每次重新打开时重置表单，避免残留上次输入。
    LaunchedEffect(show) {
        if (show) {
            name = initialName
            type = initialType
            group = initialGroup
        }
    }

    WindowDialog(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(value = name, onValueChange = { name = it }, label = "账户名称", singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = type == Account.Type.ASSET, onClick = { type = Account.Type.ASSET })
                Text("资产", color = colors.onBackground)
                RadioButton(selected = type == Account.Type.LIABILITY, onClick = { type = Account.Type.LIABILITY })
                Text("负债", color = colors.onBackground)
            }
            TextField(value = group, onValueChange = { group = it }, label = "分组代码", singleLine = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(text = "取消", onClick = onDismiss)
                TextButton(
                    text = "确定",
                    onClick = { if (name.isNotBlank()) onConfirm(name.trim(), type, group.trim().uppercase()) },
                )
            }
        }
    }
}
