package io.github.lfysbnzkdxr.ledgerflow.app.presentation.bill

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixDivider
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 账单流水（PRD §5）：按时间倒序，点击编辑，左滑/按钮删除。 */
@Composable
fun BillListScreen(
    container: AppContainer,
    onEdit: (Long) -> Unit,
) {
    val colors = skinColors()
    val scope = rememberCoroutineScope()
    val txs by container.transactionRepository.observeRecent(100).collectAsState(initial = emptyList())
    val accounts by container.accountRepository.observeAll().collectAsState(initial = emptyList())
    var pendingDelete by remember { mutableStateOf<Transaction?>(null) }

    Column(Modifier.fillMaxSize().background(colors.background).padding(16.dp)) {
        Text("账单流水", color = colors.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (txs.isEmpty()) {
                item {
                    Text("暂无账单", color = colors.secondaryText, fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 16.dp))
                }
            } else {
                item {
                    MiuixCard {
                        txs.forEachIndexed { index, tx ->
                            if (index > 0) MiuixDivider()
                            MiuixCardRow(modifier = Modifier.clickable { onEdit(tx.id) }) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (tx.type == Transaction.Type.EXPENSE) "支出" else "收入",
                                        color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                                    )
                                    Text(formatTime(tx.occurredAt), color = colors.secondaryText, fontSize = 12.sp)
                                    tx.note?.let { Text(it, color = colors.secondaryText, fontSize = 12.sp) }
                                }
                                Text(
                                    "${if (tx.type == Transaction.Type.EXPENSE) "-" else "+"}${tx.amount}",
                                    color = if (tx.type == Transaction.Type.EXPENSE) colors.onSurface else colors.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                TextButton(onClick = { pendingDelete = tx }) { Text("删除", color = colors.primary) }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这笔记录？") },
            text = { Text("删除后将回滚账户余额。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { container.transactionRepository.delete(tx.id) }
                    pendingDelete = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
        )
    }
}

private fun formatTime(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
