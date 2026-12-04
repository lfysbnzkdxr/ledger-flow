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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixShape
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import kotlinx.coroutines.launch

/**
 * 账户管理（PRD §2 G3 + 决议6）：资产/负债账户增删改；用户新增账户时自动创建绑定工具。
 * 余额由分录驱动，不在此直接改（保持 Entry 事实源）。
 */
@Composable
fun AccountManageScreen(container: AppContainer) {
    val colors = skinColors()
    val scope = rememberCoroutineScope()
    val accounts by container.accountRepository.observeAll().collectAsState(initial = emptyList())
    val tools by container.paymentChannelRepository.observeAllTools().collectAsState(initial = emptyList())

    var showAddDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Account?>(null) }
    var pendingArchive by remember { mutableStateOf<Account?>(null) }

    Column(Modifier.fillMaxSize().background(colors.background).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { showAddDialog = true },
                shape = MiuixShape.Pill,
            ) { Text("新增账户") }
        }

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
                            TextButton(onClick = { pendingArchive = acc }) { Text("归档", color = colors.primary) }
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
            onDismiss = { showAddDialog = false },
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
                    showAddDialog = false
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

    pendingArchive?.let { acc ->
        AlertDialog(
            onDismissRequest = { pendingArchive = null },
            title = { Text("归档账户「${acc.name}」？") },
            text = { Text("归档后不再显示，历史交易不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { container.accountRepository.archive(acc.id) }
                    pendingArchive = null
                }) { Text("归档") }
            },
            dismissButton = { TextButton(onClick = { pendingArchive = null }) { Text("取消") } },
        )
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("账户名称") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = type == Account.Type.ASSET, onClick = { type = Account.Type.ASSET })
                    Text("资产", color = colors.onBackground)
                    RadioButton(selected = type == Account.Type.LIABILITY, onClick = { type = Account.Type.LIABILITY })
                    Text("负债", color = colors.onBackground)
                }
                OutlinedTextField(value = group, onValueChange = { group = it }, label = { Text("分组代码") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onConfirm(name.trim(), type, group.trim().uppercase()) }) {
                Text("确定")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
