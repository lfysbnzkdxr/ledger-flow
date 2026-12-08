package io.github.lfysbnzkdxr.ledgerflow.app.domain

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Entry
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TxDraft
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.shared.domain.LedgerRules
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money

/**
 * 记账内核（纯函数，无 Android/Room 依赖，可单测）。
 *
 * 复式分录口径（技术方案 §3.2 / §3.4 口径 A：平台补贴）：
 * - 支出：借「费用分类」应付 / 贷「扣款账户」应付
 *   - 若提供 categoryId，借方的 accountId 用 categoryId（分类作为借方载体）；
 *     否则借方落在同一个资金账户（兜底，保证平衡）。
 * - 收入：借「入账账户」应付 / 贷「收入分类」应付
 *   - 若提供 categoryId，贷方用 categoryId；否则贷方落在入账账户（兜底）。
 *
 * 首版单式交互：draft 只有一个扣款账户 + 可选分类 + 减免（平台补贴），
 * 因此只需两条分录即可平衡。组合支付（多账户）作为 P1 增强：
 * 届时可传 deductionParts 拆成多条贷方分录。
 */
object LedgerKernel {

    /**
     * 根据草稿生成平衡分录。会先做 payable / balanced 校验，失败抛 [IllegalArgumentException]。
     * @param deductionParts 可选的扣款分摊（组合支付），为空则整体记在 accountId 上。
     */
    fun buildEntries(
        draft: TxDraft,
        txId: Long,
        deductionParts: List<Money> = emptyList(),
    ): List<Entry> {
        val payable = draft.payable() // 校验减免不得超过原价
        val parts = deductionParts.ifEmpty { listOf(payable) }
        LedgerRules.requireBalanced(payable, parts) // 校验组合支付合计 == 应付

        return when (draft.type) {
            Transaction.Type.EXPENSE -> buildExpense(draft, txId, payable, parts)
            Transaction.Type.INCOME -> buildIncome(draft, txId, payable)
        }
    }

    /**
     * 生成反向分录（编辑/删除时冲销原交易）。
     * 借↔贷互换、金额取原值；调用方保证在事务内、且只冲销未删除交易。
     *
     * 已废弃：余额改为派生视图后，编辑/删除只需软删交易，派生视图按 deleted=0
     * 自动排除旧分录，不再需要反向分录。保留函数仅兼容潜在引用。
     */
    @Deprecated("余额改为派生视图，编辑/删除不再需要反向分录")
    fun reverseEntries(original: List<Entry>, newTxId: Long): List<Entry> =
        original.mapIndexed { index, e ->
            e.copy(
                id = 0,
                txId = newTxId,
                side = when (e.side) {
                    Entry.Side.DEBIT -> Entry.Side.CREDIT
                    Entry.Side.CREDIT -> Entry.Side.DEBIT
                },
                lineNo = index,
            )
        }

    /**
     * 分类作为「虚拟账户」占位：用负数 id 与真实账户 id 空间隔离。
     * 分类腿不参与账户余额缓存更新（accounts 表无此 id），但对账的 SUM 会包含它，
     * 因此用一个不可能与真实账户碰撞的负数即可。
     */
    private fun virtualAccountId(categoryId: Long): Long = -(categoryId + 1)

    private fun buildExpense(
        draft: TxDraft,
        txId: Long,
        payable: Money,
        parts: List<Money>,
    ): List<Entry> {
        // 借方：费用分类（若有）或资金账户兜底
        val debitAccount = draft.categoryId?.let { virtualAccountId(it) } ?: draft.accountId
        val entries = mutableListOf(
            Entry(
                txId = txId,
                accountId = debitAccount,
                side = Entry.Side.DEBIT,
                amount = payable,
                lineNo = 0,
            )
        )
        // 贷方：扣款账户（组合支付时拆多条）
        parts.forEachIndexed { index, part ->
            entries += Entry(
                txId = txId,
                accountId = draft.accountId,
                side = Entry.Side.CREDIT,
                amount = part,
                lineNo = index + 1,
            )
        }
        return entries
    }

    private fun buildIncome(
        draft: TxDraft,
        txId: Long,
        payable: Money,
    ): List<Entry> {
        // 借：入账账户（资产增加）
        // 贷：收入分类（若有）或入账账户兜底
        val creditAccount = draft.categoryId?.let { virtualAccountId(it) } ?: draft.accountId
        return listOf(
            Entry(
                txId = txId,
                accountId = draft.accountId,
                side = Entry.Side.DEBIT,
                amount = payable,
                lineNo = 0,
            ),
            Entry(
                txId = txId,
                accountId = creditAccount,
                side = Entry.Side.CREDIT,
                amount = payable,
                lineNo = 1,
            ),
        )
    }
}
