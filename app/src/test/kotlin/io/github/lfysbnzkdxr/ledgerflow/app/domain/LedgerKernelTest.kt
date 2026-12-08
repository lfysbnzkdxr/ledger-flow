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

    @Test
    fun `支出无分类 - 借贷都落资金账户且净影响为零`() {
        val draft = expense(amount = "12.34", accountId = 7L)
        val entries = LedgerKernel.buildEntries(draft, txId = 42L)

        assertEquals(2, entries.size)
        assertEquals(Entry.Side.DEBIT, entries[0].side)
        assertEquals(7L, entries[0].accountId) // 无分类：借方兜底仍落资金账户
        assertEquals(Money.fromYuan("12.34"), entries[0].amount)
        assertEquals(Entry.Side.CREDIT, entries[1].side)
        assertEquals(7L, entries[1].accountId) // 贷方为同一资金账户
        assertEquals(Money.fromYuan("12.34"), entries[1].amount)
        assertEquals(listOf(0, 1), entries.map { it.lineNo })
        assertEquals(listOf(42L, 42L), entries.map { it.txId })
        assertEquals(Money.ZERO, entries.fold(Money.ZERO) { acc, e -> acc + e.signedDelta() })
    }

    @Test
    fun `收入无分类 - 借贷都落入账账户且净影响为零`() {
        val draft = TxDraft(
            type = Transaction.Type.INCOME,
            originalAmount = Money.fromYuan("8.00"),
            accountId = 3L,
            occurredAt = 0L,
        )
        val entries = LedgerKernel.buildEntries(draft, txId = 9L)

        assertEquals(2, entries.size)
        assertEquals(Entry.Side.DEBIT, entries[0].side)
        assertEquals(3L, entries[0].accountId)
        assertEquals(Entry.Side.CREDIT, entries[1].side)
        assertEquals(3L, entries[1].accountId) // 无分类：贷方兜底仍落同一账户
        assertEquals(Money.ZERO, entries.fold(Money.ZERO) { acc, e -> acc + e.signedDelta() })
    }

    @Test
    fun `payable 等于原价减减免 - 零减免等于原价`() {
        val draft = expense(amount = "100.00", discount = "5.00", accountId = 1L)
        assertEquals(Money.fromYuan("95.00"), draft.payable())
        assertEquals(Money.fromYuan("100.00"), draft.copy(discount = Money.ZERO).payable())
    }

    @Test
    fun `虚拟分类账户 id 为负且避开真实账户 - categoryId 为零映射为负一`() {
        val draft = expense(amount = "1.00", accountId = 0L, categoryId = 0L)
        val entries = LedgerKernel.buildEntries(draft, txId = 1L)

        assertEquals(-1L, entries[0].accountId) // -(0 + 1)
        assertEquals(Entry.Side.DEBIT, entries[0].side)
        assertEquals(0L, entries[1].accountId) // 贷方为资金账户 accountId = 0，与虚拟 -1 不碰撞
        assertEquals(Entry.Side.CREDIT, entries[1].side)
    }

    @Test
    fun `组合支付平衡 - 三条贷方合计等于 payable 且 lineNo 连续`() {
        val draft = expense(
            amount = "100.00",
            discount = "5.00",
            accountId = 1L,
            categoryId = 3L,
        )
        val parts = listOf(
            Money.fromYuan("20.00"),
            Money.fromYuan("30.00"),
            Money.fromYuan("45.00"),
        )
        val entries = LedgerKernel.buildEntries(draft, txId = 77L, deductionParts = parts)

        assertEquals(4, entries.size) // 1 借 + 3 贷
        assertEquals(-4L, entries[0].accountId) // 虚拟分类 -(3 + 1)
        assertEquals(Money.fromYuan("95.00"), entries[0].amount) // 应付 = 100 - 5
        assertEquals(draft.payable(), entries[0].amount)

        val credits = entries.filter { it.side == Entry.Side.CREDIT }
        assertEquals(3, credits.size)
        assertEquals(parts, credits.map { it.amount })
        assertEquals(Money.fromYuan("95.00"), credits.fold(Money.ZERO) { acc, e -> acc + e.amount })
        assertEquals(listOf(1, 2, 3), credits.map { it.lineNo })
        assertEquals(Money.ZERO, entries.fold(Money.ZERO) { acc, e -> acc + e.signedDelta() })
    }

    @Test
    fun `反向分录 - 金额不变 lineNo 重排为 index txId 更新 id 归零`() {
        val original = listOf(
            Entry(id = 11L, txId = 1L, accountId = 9L, side = Entry.Side.DEBIT, amount = Money.fromYuan("35.00"), lineNo = 7),
            Entry(id = 12L, txId = 1L, accountId = 1L, side = Entry.Side.CREDIT, amount = Money.fromYuan("35.00"), lineNo = 9),
            Entry(id = 13L, txId = 1L, accountId = 9L, side = Entry.Side.DEBIT, amount = Money.fromYuan("1.00"), lineNo = 2),
            Entry(id = 14L, txId = 1L, accountId = 1L, side = Entry.Side.CREDIT, amount = Money.fromYuan("1.00"), lineNo = 5),
        )
        val reversed = LedgerKernel.reverseEntries(original, newTxId = 99L)

        assertEquals(4, reversed.size)
        assertEquals(listOf(99L, 99L, 99L, 99L), reversed.map { it.txId })
        assertEquals(listOf(0L, 0L, 0L, 0L), reversed.map { it.id })
        assertEquals(listOf(0, 1, 2, 3), reversed.map { it.lineNo }) // 重排为 index，而非原 lineNo
        assertEquals(listOf(Money.fromYuan("35.00"), Money.fromYuan("35.00"), Money.fromYuan("1.00"), Money.fromYuan("1.00")), reversed.map { it.amount })
        assertEquals(
            listOf(Entry.Side.CREDIT, Entry.Side.DEBIT, Entry.Side.CREDIT, Entry.Side.DEBIT),
            reversed.map { it.side },
        )
        assertEquals(listOf(9L, 1L, 9L, 1L), reversed.map { it.accountId }) // 账户载体不变
        assertEquals(Money.ZERO, original.fold(Money.ZERO) { acc, e -> acc + e.signedDelta() })
        assertEquals(Money.ZERO, reversed.fold(Money.ZERO) { acc, e -> acc + e.signedDelta() })

        // 连续冲销两次应回到原始借贷方向与金额
        val twice = LedgerKernel.reverseEntries(reversed, newTxId = 100L)
        assertEquals(original.map { it.side }, twice.map { it.side })
        assertEquals(original.map { it.amount }, twice.map { it.amount })
        assertEquals(listOf(0, 1, 2, 3), twice.map { it.lineNo })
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
