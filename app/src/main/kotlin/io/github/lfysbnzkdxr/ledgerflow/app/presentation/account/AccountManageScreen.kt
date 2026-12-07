package io.github.lfysbnzkdxr.ledgerflow.app.presentation.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.window.WindowDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import kotlinx.coroutines.launch

/**
 * 账户管理（PRD §2 G3 + 决议6）：资产/负债账户增删改；用户新增账户时自动创建绑定工具。
 * 余额由分录驱动，不在此直接改（保持 Entry 事实源）。
 */
@Composable
fun AccountManageScreen(
    container: AppContainer,
    showAddDialog: Boolean,
    onAddDialogDismiss: () -> Unit,
) {
    val colors = skinColors()
    val scope = rememberCoroutineScope()
    val accounts by container.accountRepository.observeAll().collectAsState(initial = emptyList())
    val tools by container.paymentChannelRepository.observeAllTools().collectAsState(initial = emptyList())

    var editing by remember { mutableStateOf<Account?>(null) }
    var pendingArchive by remember { mutableStateOf<Account?>(null) }

    Column(Modifier.fillMaxSize().background(colors.background).padding(16.dp)) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                MiuixCard {
                    accounts.forEach { acc ->
                        MiuixCardRow(modifier = Modifier.clickable { editing = acc }) {
                            Column(Modifier.weight(1f)) {
                                Text(acc.name, color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    "${if (acc.type == Account.Type.ASSET) "资产" else "负债"} · ${acc.groupCode} · ¥${acc.balance}",
                                    color = colors.secondaryText, fontSize = 12.sp,
                                )
                                val bound = tools.count { it.accountId == acc.id }
                                Text("绑定工具 $bound 个", color = colors.secondaryText, fontSize = 11.sp)
                            }
                            TextButton(text = "归档", onClick = { pendingArchive = acc })
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AccountDialog(
            title = "新增账户",
            colors = colors,
            onDismiss = onAddDialogDismiss,
            onConfirm = { name, type, group ->
                scope.launch {
                    val id = container.accountRepository.create(
                        Account(name = name, type = type, groupCode = group, balance = io.github.lfysbnzkdxr.ledgerflow.shared.money.Money.ZERO)
                    )
                    // 决议6：新增账户自动生成绑定工具
                    container.paymentChannelRepository.createTool(
                        DeductionTool(name = name, accountId = id, kind = if (type == Account.Type.ASSET)
                            DeductionTool.Kind.ASSET else DeductionTool.Kind.CREDIT)
                    )
                    onAddDialogDismiss()
                }
            },
        )
    }

    editing?.let { acc ->
        AccountDialog(
            title = "编辑账户",
            initialName = acc.name,
            initialType = acc.type,
            initialGroup = acc.groupCode,
            colors = colors,
            onDismiss = { editing = null },
            onConfirm = { name, type, group ->
                scope.launch {
                    container.accountRepository.update(acc.copy(name = name, type = type, groupCode = group))
                    editing = null
                }
            },
        )
    }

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
                    scope.launch { container.accountRepository.archive(acc.id) }
                    pendingArchive = null
                })
            }
        }
    }
}

@Composable
private fun AccountDialog(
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

    WindowDialog(
        show = true,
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
