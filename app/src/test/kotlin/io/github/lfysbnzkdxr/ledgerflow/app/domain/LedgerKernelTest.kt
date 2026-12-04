package io.github.lfysbnzkdxr.ledgerflow.app.domain

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Entry
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TxDraft
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/**
 * 记账内核单测：验证平衡分录、减免口径、组合支付校验、反向分录冲销。
 */
class LedgerKernelTest {

    @Test
    fun `支出生成平衡分录 - 借费用贷账户`() {
        val draft = expense(amount = "35.00", categoryId = 10L, accountId = 1L)
        val entries = LedgerKernel.buildEntries(draft, txId = 5L)

        assertEquals(2, entries.size)
        assertEquals(Entry.Side.DEBIT, entries[0].side)
        assertEquals(-11L, entries[0].accountId) // 借方落在费用分类（虚拟账户，负 id）
        assertEquals(Money.fromYuan("35.00"), entries[0].amount)
        assertEquals(Entry.Side.CREDIT, entries[1].side)
        assertEquals(1L, entries[1].accountId) // 贷方落在付款账户
        assertEquals(Money.fromYuan("35.00"), entries[1].amount)

        // 净影响：付款账户 -35（资产减少）
        val delta = entries.filter { it.accountId == 1L }.fold(Money.ZERO) { a, e -> a + e.signedDelta() }
        assertEquals(Money.fromYuan("-35.00"), delta)
    }

    @Test
    fun `平台补贴口径 - 应付等于原价减免`() {
        val draft = expense(amount = "100.00", discount = "5.00", accountId = 1L)
        val entries = LedgerKernel.buildEntries(draft, txId = 0L)
        // 应付 95：借费用 95 / 贷账户 95
        assertEquals(Money.fromYuan("95.00"), entries[0].amount)
        assertEquals(Money.fromYuan("95.00"), entries[1].amount)
    }

    @Test
    fun `减免超过原价被拒绝`() {
        val draft = expense(amount = "5.00", discount = "10.00", accountId = 1L)
        assertFailsWith { LedgerKernel.buildEntries(draft, txId = 0L) }
    }

    @Test
    fun `组合支付不平衡被拒绝`() {
        val draft = expense(amount = "95.00", accountId = 1L)
        val parts = listOf(Money.fromYuan("30.00"), Money.fromYuan("70.00"))
        assertFailsWith {
            LedgerKernel.buildEntries(draft, txId = 0L, deductionParts = parts)
        }
    }

    @Test
    fun `组合支付平衡 - 生成多条贷方分录`() {
        val draft = expense(amount = "95.00", accountId = 1L)
        val parts = listOf(Money.fromYuan("30.00"), Money.fromYuan("65.00"))
        val entries = LedgerKernel.buildEntries(draft, txId = 0L, deductionParts = parts)
        // 1 条借方 + 2 条贷方
        assertEquals(3, entries.size)
        assertEquals(parts.sumOf { it.minor }, entries.filter { it.side == Entry.Side.CREDIT }.sumOf { it.amount.minor })
    }

    @Test
    fun `收入 - 借入账账户贷收入分类`() {
        val draft = TxDraft(
            type = Transaction.Type.INCOME,
            originalAmount = Money.fromYuan("1.67"),
            categoryId = 20L,
            accountId = 2L,
            occurredAt = 0L,
        )
        val entries = LedgerKernel.buildEntries(draft, txId = 1L)
        assertEquals(Entry.Side.DEBIT, entries[0].side)
        assertEquals(2L, entries[0].accountId) // 借：到账账户 +1.67
        assertEquals(Money.fromYuan("1.67"), entries[0].signedDelta())
        assertEquals(Entry.Side.CREDIT, entries[1].side)
        assertEquals(-21L, entries[1].accountId) // 贷：收入分类（虚拟账户，负 id）
    }

    @Test
    fun `返现工厂方法生成独立收入草稿`() {
        val draft = TxDraft.forCashback(
            amount = Money.fromYuan("1.67"),
            accountId = 2L,
            categoryId = 20L,
            occurredAt = 100L,
        )
        assertEquals(Transaction.Type.INCOME, draft.type)
        assertEquals(Money.ZERO, draft.discount)
        assertEquals(20L, draft.categoryId)
        assertEquals("返现", draft.note)
    }

    @Test
    fun `反向分录借货互换 - 净影响归零`() {
        val entries = listOf(
            Entry(txId = 1L, accountId = 9L, side = Entry.Side.DEBIT, amount = Money.fromYuan("35.00"), lineNo = 0),
            Entry(txId = 1L, accountId = 1L, side = Entry.Side.CREDIT, amount = Money.fromYuan("35.00"), lineNo = 1),
        )
        val reversed = LedgerKernel.reverseEntries(entries, newTxId = 2L)
        val originalDelta = entries.fold(Money.ZERO) { a, e -> a + e.signedDelta() }
        val reversedDelta = reversed.fold(Money.ZERO) { a, e -> a + e.signedDelta() }
        assertEquals(Money.ZERO, originalDelta + reversedDelta)
        assertEquals(Entry.Side.CREDIT, reversed[0].side)
        assertEquals(Entry.Side.DEBIT, reversed[1].side)
    }

    private inline fun assertFailsWith(block: () -> Unit) {
        try {
            block()
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }

    private fun expense(amount: String, discount: String = "0", accountId: Long, categoryId: Long? = null) =
        TxDraft(
            type = Transaction.Type.EXPENSE,
            originalAmount = Money.fromYuan(amount),
            discount = Money.fromYuan(discount),
            categoryId = categoryId,
            accountId = accountId,
            occurredAt = 0L,
        )
}
