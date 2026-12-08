package io.github.lfysbnzkdxr.ledgerflow.app.presentation.bill

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * 账单页状态单测。
 *
 * 项目无 kotlinx-coroutines-test，因此只验证 companion 中抽取的纯函数
 * （[BillListViewModel.buildState] 及其日期辅助），不实例化 ViewModel。
 */
class BillListViewModelTest {

    private fun dayStart(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
        }.timeInMillis

    private fun tx(
        id: Long,
        type: Transaction.Type,
        amountMinor: Long,
        occurredAt: Long,
        accountId: Long = 1L,
        categoryId: Long? = 10L,
    ) = Transaction(
        id = id,
        type = type,
        amount = Money(amountMinor),
        accountId = accountId,
        categoryId = categoryId,
        occurredAt = occurredAt,
    )

    @Test
    fun `今日小结只统计当天交易`() {
        val today = dayStart(2026, 3, 10)
        val yesterday = BillListViewModel.shiftDay(today, -1)
        val now = today + 12 * 3_600_000L

        val state = BillListViewModel.buildState(
            txs = listOf(
                tx(1, Transaction.Type.INCOME, 100_00, today + 1_000),
                tx(2, Transaction.Type.EXPENSE, 30_00, today + 2_000),
                // 昨天的支出不应进入今日小结
                tx(3, Transaction.Type.EXPENSE, 999_00, yesterday + 1_000),
            ),
            accounts = emptyList(),
            categories = emptyList(),
            now = now,
        )

        assertEquals(Money(100_00), state.income)
        assertEquals(Money(30_00), state.expense)
        assertEquals(Money(70_00), state.balance)
    }

    @Test
    fun `分组按日期倒序且组内按时间倒序`() {
        val today = dayStart(2026, 3, 10)
        val yesterday = BillListViewModel.shiftDay(today, -1)

        val state = BillListViewModel.buildState(
            txs = listOf(
                tx(1, Transaction.Type.EXPENSE, 10_00, yesterday + 5_000),
                tx(2, Transaction.Type.EXPENSE, 20_00, today + 1_000),
                tx(3, Transaction.Type.EXPENSE, 30_00, today + 9_000),
            ),
            accounts = emptyList(),
            categories = emptyList(),
            now = today + 12 * 3_600_000L,
        )

        assertEquals(2, state.groups.size)
        assertEquals("首组应是今天", today, state.groups[0].dayStart)
        assertEquals("组内按时间倒序", listOf(3L, 2L), state.groups[0].items.map { it.id })
        assertEquals(yesterday, state.groups[1].dayStart)
    }

    @Test
    fun `空列表返回空态`() {
        val today = dayStart(2026, 3, 10)
        val state = BillListViewModel.buildState(
            txs = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            now = today + 1_000,
        )
        assertTrue(state.isEmpty)
        assertFalse("加载完成后的空列表才算空态", state.isLoading)
        assertTrue(state.groups.isEmpty())
        assertEquals(Money.ZERO, state.income)
    }

    @Test
    fun `账户与分类名称映射按 id 建立`() {
        val today = dayStart(2026, 3, 10)
        val state = BillListViewModel.buildState(
            txs = listOf(tx(1, Transaction.Type.EXPENSE, 10_00, today + 1_000)),
            accounts = listOf(
                Account(id = 1L, name = "支付宝", type = Account.Type.ASSET, groupCode = "ALIPAY", balance = Money.ZERO),
            ),
            categories = listOf(
                Category(id = 10L, name = "餐饮", type = Category.Type.EXPENSE),
            ),
            now = today + 12 * 3_600_000L,
        )

        assertEquals("支付宝", state.accountNames[1L])
        assertEquals("餐饮", state.categoryNames[10L])
        assertFalse(state.isEmpty)
    }

    @Test
    fun `初始状态为加载中避免冷启动误显示空态`() {
        val initial = BillUiState()
        assertTrue("stateIn 的初始空值必须标记为加载中", initial.isLoading)
        assertTrue(initial.isEmpty)
    }

    // ---- 回归：查询窗口上界必须能覆盖「刚记的一笔」----

    @Test
    fun `查询窗口覆盖晚于VM构造时刻的新交易`() {
        // 曾经的缺陷：上界写成构造时的 now，新交易的 occurredAt 永远更大，
        // 导致记完账回到账单页看不到这笔（VM 存活整个会话，不会自愈）。
        // 这里断言的是生产代码实际使用的 queryWindow()，而不是一个常量。
        val constructedAt = dayStart(2026, 3, 10) + 12 * 3_600_000L
        val (from, to) = BillListViewModel.queryWindow(constructedAt)
        val newTxAt = constructedAt + 5_000L // 记账发生在 VM 构造之后

        assertTrue("新交易必须落在查询下界之后", newTxAt >= from)
        assertTrue("新交易必须落在查询上界之内", newTxAt <= to)
        assertEquals(Long.MAX_VALUE, to)
        assertEquals(BillListViewModel.queryWindowStart(constructedAt), from)
    }

    @Test
    fun `查询下界为基准时刻回溯九十天`() {
        val now = 1_000_000_000_000L
        val start = BillListViewModel.queryWindowStart(now)
        assertEquals(now - 90L * 24 * 60 * 60 * 1000, start)
        // 下界必须早于基准时刻，且不会把基准时刻本身排除在外
        assertTrue(start < now)
        assertTrue(start <= now)
    }
}
