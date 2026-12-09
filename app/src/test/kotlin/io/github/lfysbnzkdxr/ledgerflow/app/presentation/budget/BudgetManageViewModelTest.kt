package io.github.lfysbnzkdxr.ledgerflow.app.presentation.budget

import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.CategoryBudget
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

/**
 * 预算管理纯函数单测：年月范围、进度、剩余日均、分类预算聚合。
 * 无 coroutines-test，只测 companion 内的纯函数。
 */
class BudgetManageViewModelTest {

    private fun dayStart(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
        }.timeInMillis

    private fun tx(id: Long, type: Transaction.Type, minor: Long, at: Long, catId: Long? = 1L) = Transaction(
        id = id,
        type = type,
        amount = Money(minor),
        categoryId = catId,
        accountId = 1L,
        occurredAt = at,
    )

    @Test
    fun `月份区间覆盖整月且不含下月`() {
        val (from, to) = BudgetManageViewModel.monthRange(2026, 3)
        assertEquals(dayStart(2026, 3, 1), from)
        assertEquals(dayStart(2026, 4, 1) - 1, to)
        // 月初与月末在范围内，下月月初不在
        assert(from <= dayStart(2026, 3, 1))
        assert(to >= dayStart(2026, 3, 31))
        assert(to < dayStart(2026, 4, 1))
    }

    @Test
    fun `年滚轮范围为当前年前后十年`() {
        val range = BudgetManageViewModel.yearRange(dayStart(2026, 3, 10))
        assertEquals(2016, range.first)
        assertEquals(2036, range.last)
    }

    @Test
    fun `进度按支出除预算并四舍五入`() {
        assertEquals(50, BudgetManageViewModel.progressPercent(50_00, 100_00))
        assertEquals(150, BudgetManageViewModel.progressPercent(150_00, 100_00))
        assertEquals(0, BudgetManageViewModel.progressPercent(50_00, 0L))
    }

    @Test
    fun `预算状态计算剩余与未分配`() {
        val ym = YearMonth(2026, 3)
        val now = dayStart(2026, 3, 10) + 12 * 3_600_000L
        val state = BudgetManageViewModel.buildState(
            yearMonth = ym,
            txs = listOf(
                tx(1, Transaction.Type.EXPENSE, 80_00, now),
                tx(2, Transaction.Type.INCOME, 999_00, now), // 收入不计入预算支出
            ),
            categories = listOf(Category(1L, "餐饮", Category.Type.EXPENSE)),
            budgetMinor = 200_00,
            catBudgets = listOf(CategoryBudget(1L, 100_00)),
            now = now,
        )

        assertEquals(Money(200_00), state.budget)
        assertEquals(Money(80_00), state.expense)
        assertEquals(Money(120_00), state.remaining)
        assertEquals(40, state.progress)
        assertEquals(Money(100_00), state.unallocated)
        assertEquals(1, state.categories.size)
        assertEquals("餐饮", state.categories[0].name)
        assertEquals(Money(80_00), state.categories[0].expense)
        assertEquals(80, state.categories[0].progress)
    }

    @Test
    fun `未设置预算时剩余与日均为空`() {
        val ym = YearMonth(2026, 3)
        val now = dayStart(2026, 3, 10) + 12 * 3_600_000L
        val state = BudgetManageViewModel.buildState(
            yearMonth = ym,
            txs = listOf(tx(1, Transaction.Type.EXPENSE, 50_00, now)),
            categories = emptyList(),
            budgetMinor = 0L,
            catBudgets = emptyList(),
            now = now,
        )
        assertNull(state.remaining)
        assertNull(state.dailyAvailable)
        assertEquals(0, state.progress)
    }

    @Test
    fun `剩余日均按剩余预算除剩余天数`() {
        val ym = YearMonth(2026, 3)
        // 3月10日：剩余天数 = 31 - 10 = 21
        val now = dayStart(2026, 3, 10) + 12 * 3_600_000L
        val state = BudgetManageViewModel.buildState(
            yearMonth = ym,
            txs = listOf(tx(1, Transaction.Type.EXPENSE, 20_00, now)),
            categories = emptyList(),
            budgetMinor = 230_00,
            catBudgets = emptyList(),
            now = now,
        )
        assertEquals(21, state.remainingDays)
        // (230 - 20) / 21 = 10.00
        assertEquals(Money(10_00), state.dailyAvailable)
    }
}
