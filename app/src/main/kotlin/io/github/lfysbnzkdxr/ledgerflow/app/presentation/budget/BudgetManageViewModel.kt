package io.github.lfysbnzkdxr.ledgerflow.app.presentation.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.CategoryBudget
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.SettingsStore
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.CategoryRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.TransactionRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import javax.inject.Inject

/** 选中的年月。 */
data class YearMonth(val year: Int, val month: Int) {
    fun key(): String = "%04d%02d".format(year, month)
}

/** 分类预算行：预算 + 当月该分类支出 + 进度。 */
data class CategoryBudgetRow(
    val categoryId: Long,
    val name: String,
    val budget: Money,
    val expense: Money,
    val progress: Int,
)

/** 预算管理页状态。 */
data class BudgetUiState(
    val yearMonth: YearMonth,
    val budget: Money,
    val expense: Money,
    /** 预算剩余 = 预算 − 支出；未设置预算为 null。 */
    val remaining: Money?,
    val progress: Int,
    /** 剩余日均可用；未设置预算或剩余天数<=0 为 null。 */
    val dailyAvailable: Money?,
    val remainingDays: Int,
    val categories: List<CategoryBudgetRow>,
    /** 已分配到分类的合计。 */
    val allocated: Money,
    /** 未分配额度 = 预算 − 已分配；未设置预算为 0。 */
    val unallocated: Money,
    val categoryNames: Map<Long, String> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetManageViewModel @Inject constructor(
    private val txRepo: TransactionRepository,
    private val categoryRepo: CategoryRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    private val _yearMonth = MutableStateFlow(currentYearMonth())
    val yearMonth: StateFlow<YearMonth> = _yearMonth

    /** 预算/分类预算变更后自增，触发重新读取 SharedPreferences。 */
    private val _revision = MutableStateFlow(0)

    val uiState: StateFlow<BudgetUiState> = combine(_yearMonth, _revision) { ym, _ -> ym }
        .flatMapLatest(::observeMonth)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildEmptyState(currentYearMonth()),
        )

    private fun observeMonth(ym: YearMonth): Flow<BudgetUiState> {
        val (from, to) = monthRange(ym.year, ym.month)
        return combine(
            txRepo.observeBetween(from, to),
            categoryRepo.observeAll(),
        ) { txs, categories ->
            val budgetMinor = settingsStore.budgetFor(ym.key())
            val catBudgets = settingsStore.categoryBudgetsFor(ym.key())
            buildState(
                yearMonth = ym,
                txs = txs,
                categories = categories,
                budgetMinor = budgetMinor,
                catBudgets = catBudgets,
                now = System.currentTimeMillis(),
            )
        }
    }

    fun selectMonth(year: Int, month: Int) {
        _yearMonth.value = YearMonth(year, month.coerceIn(1, 12))
    }

    /** 设置总预算（元字符串），空串清除。 */
    fun setBudgetYuan(input: String): Result<Unit> = runCatching {
        val trimmed = input.trim()
        val minor = if (trimmed.isEmpty()) 0L else Money.fromYuan(trimmed).minor
        require(minor >= 0) { "预算不能为负" }
        settingsStore.setBudgetFor(_yearMonth.value.key(), minor)
        bump()
    }

    /** 设置总预算（分）：键盘面板直接传入计算结果的整数分，避免浮点往返误差。 */
    fun setBudgetMinor(minor: Long) {
        settingsStore.setBudgetFor(_yearMonth.value.key(), minor.coerceAtLeast(0L))
        bump()
    }

    /**
     * 分配分类预算（元字符串）。校验：所有分类预算之和不得超过月总预算。
     */
    fun addCategoryBudget(categoryId: Long, input: String): Result<Unit> = runCatching {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "请输入金额" }
        val minor = Money.fromYuan(trimmed).minor
        require(minor > 0) { "金额必须大于 0" }
        val key = _yearMonth.value.key()
        val total = settingsStore.budgetFor(key)
        require(total > 0) { "请先设置本月总预算" }
        val existing = settingsStore.categoryBudgetsFor(key).filter { it.categoryId != categoryId }
        val allocated = existing.sumOf { it.amountMinor }
        require(allocated + minor <= total) { "超出未分配额度" }
        settingsStore.setCategoryBudgetFor(key, categoryId, minor)
        bump()
    }

    fun removeCategoryBudget(categoryId: Long) {
        settingsStore.setCategoryBudgetFor(_yearMonth.value.key(), categoryId, 0L)
        bump()
    }

    private fun bump() {
        _revision.value++
    }

    companion object {
        fun currentYearMonth(now: Long = System.currentTimeMillis()): YearMonth =
            Calendar.getInstance().apply { timeInMillis = now }.let { YearMonth(it.get(Calendar.YEAR), it.get(Calendar.MONTH) + 1) }

        /** 年滚轮范围：当前年份前后 10 年。 */
        fun yearRange(now: Long = System.currentTimeMillis()): IntRange {
            val y = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.YEAR)
            return (y - 10)..(y + 10)
        }

        /** 月份区间：[月初 00:00, 月末 23:59:59.999]。 */
        fun monthRange(year: Int, month: Int): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply {
                clear()
                set(year, month - 1, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val from = cal.timeInMillis
            val to = cal.apply {
                add(Calendar.MONTH, 1)
                add(Calendar.MILLISECOND, -1)
            }.timeInMillis
            return from to to
        }

        /** 剩余天数：当前月=明天到月末；其它月=整月天数。 */
        fun remainingDays(ym: YearMonth, now: Long = System.currentTimeMillis()): Int {
            val days = Calendar.getInstance().apply {
                clear()
                set(ym.year, ym.month, 0)
            }.get(Calendar.DAY_OF_MONTH)
            val nowCal = Calendar.getInstance().apply { timeInMillis = now }
            val isCurrent = nowCal.get(Calendar.YEAR) == ym.year && nowCal.get(Calendar.MONTH) + 1 == ym.month
            return if (isCurrent) (days - nowCal.get(Calendar.DAY_OF_MONTH)).coerceAtLeast(0) else days
        }

        fun progressPercent(expenseMinor: Long, budgetMinor: Long): Int =
            if (budgetMinor > 0) ((expenseMinor * 100.0 / budgetMinor) + 0.5).toInt() else 0

        fun buildEmptyState(ym: YearMonth) = BudgetUiState(
            yearMonth = ym,
            budget = Money.ZERO,
            expense = Money.ZERO,
            remaining = null,
            progress = 0,
            dailyAvailable = null,
            remainingDays = remainingDays(ym),
            categories = emptyList(),
            allocated = Money.ZERO,
            unallocated = Money.ZERO,
        )

        fun buildState(
            yearMonth: YearMonth,
            txs: List<Transaction>,
            categories: List<Category>,
            budgetMinor: Long,
            catBudgets: List<CategoryBudget>,
            now: Long,
        ): BudgetUiState {
            val expenseMinor = txs.filter { it.type == Transaction.Type.EXPENSE }
                .sumOf { it.amount.minor }
            val expenseByCat = txs.filter { it.type == Transaction.Type.EXPENSE }
                .groupBy { it.categoryId }
                .mapValues { (_, list) -> list.sumOf { it.amount.minor } }
            val names = categories.associate { it.id to it.name }

            val rows = catBudgets.map { cb ->
                val spent = expenseByCat[cb.categoryId] ?: 0L
                CategoryBudgetRow(
                    categoryId = cb.categoryId,
                    name = names[cb.categoryId] ?: "未分类",
                    budget = Money(cb.amountMinor),
                    expense = Money(spent),
                    progress = progressPercent(spent, cb.amountMinor),
                )
            }.sortedByDescending { it.progress }

            val allocatedMinor = catBudgets.sumOf { it.amountMinor }
            val remainingMinor = if (budgetMinor > 0) budgetMinor - expenseMinor else 0L
            val days = remainingDays(yearMonth, now)
            val daily = if (budgetMinor > 0 && days > 0) Money(remainingMinor / days) else null

            return BudgetUiState(
                yearMonth = yearMonth,
                budget = Money(budgetMinor),
                expense = Money(expenseMinor),
                remaining = if (budgetMinor > 0) Money(remainingMinor) else null,
                progress = progressPercent(expenseMinor, budgetMinor),
                dailyAvailable = daily,
                remainingDays = days,
                categories = rows,
                allocated = Money(allocatedMinor),
                unallocated = if (budgetMinor > 0) Money((budgetMinor - allocatedMinor).coerceAtLeast(0)) else Money.ZERO,
                categoryNames = names,
            )
        }
    }
}
