package io.github.lfysbnzkdxr.ledgerflow.app.presentation.bill

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.SettingsStore
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.AccountRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.CategoryRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.TransactionRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/** 账单页单日分组：dayStart 为当地零点毫秒时间戳，items 已按时间倒序。 */
data class DayGroup(
    val dayStart: Long,
    val items: List<Transaction>,
    /** 当日收入（正数金额求和）。 */
    val income: Money = Money.ZERO,
    /** 当日支出（正数金额求和）。 */
    val expense: Money = Money.ZERO,
)

/**
 * 账单流水页状态（UDF：不可变 UiState + StateFlow）。
 *
 * 「月度小结」与分组在 VM 内一次算好，composable 不再持有任何派生业务逻辑；
 * 页面删除交易的确认状态仍留在 composable（纯瞬时 UI 状态）。
 */
data class BillUiState(
    val groups: List<DayGroup> = emptyList(),
    val accountNames: Map<Long, String> = emptyMap(),
    val categoryNames: Map<Long, String> = emptyMap(),
    /** 本自然月收入合计（正数金额求和）。 */
    val income: Money = Money.ZERO,
    /** 本自然月支出合计（正数金额求和）。 */
    val expense: Money = Money.ZERO,
    /** 本自然月结余 = 收入 − 支出。 */
    val balance: Money = Money.ZERO,
    /** 本自然月预算（单位：分），0 表示未设置。 */
    val budget: Money = Money.ZERO,
    /** 本月支出 / 预算 的百分比（如 85 表示 85%），未设置预算为 0；超支如实超过 100。 */
    val budgetProgress: Int = 0,
    val todayStart: Long = 0L,
    val yesterdayStart: Long = 0L,
    val isEmpty: Boolean = true,
    /** 首屏数据尚未到达时为 true；用于区分「加载中」与「真的没有记录」。 */
    val isLoading: Boolean = true,
)

@HiltViewModel
class BillListViewModel @Inject constructor(
    private val txRepo: TransactionRepository,
    accountRepo: AccountRepository,
    categoryRepo: CategoryRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    /**
     * 近期区间查询：最多回溯 90 天，覆盖「今天/昨天/历史日期」分组展示。
     *
     * 上界必须是 [Long.MAX_VALUE] 而不能是「构造时的 now」：
     * 新交易的 occurredAt 永远晚于 VM 构造时刻，若用固定上界，刚记的一笔会查询不到——
     * 而 VM 的作用域是整个 Route.Main 条目（整个会话），表现为「记完账账单里没有」。
     * 下界固定为「构造时刻 - 90 天」只会让窗口随时间单调变宽，不会漏掉历史。
     */
    private val queryWindow: Pair<Long, Long> = queryWindow(System.currentTimeMillis())

    val uiState: StateFlow<BillUiState> = combine(
        txRepo.observeBetween(queryWindow.first, queryWindow.second),
        accountRepo.observeAll(),
        categoryRepo.observeAll(),
        settingsStore.monthlyBudget,
    ) { txs, accounts, categories, budgetMinor ->
        // 「今天/昨天」与月度小结必须按**查询发生时刻**计算，否则跨过午夜后分组会错位。
        buildState(txs, accounts, categories, System.currentTimeMillis(), budgetMinor)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BillUiState(isLoading = true),
    )

    /** 删除：软删交易，余额随派生视图自动回滚（F5）。 */
    fun delete(id: Long) {
        viewModelScope.launch { txRepo.delete(id) }
    }

    companion object {
        /** 账单查询窗口天数：最多回溯 90 天。 */
        internal const val WINDOW_DAYS = 90L

        /**
         * 查询上界恒为 Long 最大值。
         *
         * 不要改成 `System.currentTimeMillis()`：新交易的 occurredAt 必然晚于该值，
         * 会让「刚记的一笔」在账单里查不到（VM 存活整个会话，不会自愈）。
         */
        internal const val QUERY_UPPER_BOUND = Long.MAX_VALUE

        /** 查询下界：基准时刻回溯 [WINDOW_DAYS] 天。 */
        internal fun queryWindowStart(now: Long): Long = now - WINDOW_DAYS * 24 * 60 * 60 * 1000

        /**
         * 生产代码实际使用的查询窗口。单测断言这个函数的返回值，
         * 就能验证「新交易不会被构造时刻上界过滤掉」——而不是对着常量做恒真断言。
         */
        internal fun queryWindow(now: Long): Pair<Long, Long> =
            queryWindowStart(now) to QUERY_UPPER_BOUND

        /** 纯函数形态便于单测：给定交易/账户/分类与「当前时刻」产出完整页面状态。 */
        internal fun buildState(
            txs: List<Transaction>,
            accounts: List<Account>,
            categories: List<Category>,
            now: Long,
            budgetMinor: Long = 0L,
        ): BillUiState {
            val todayStart = startOfDay(now)
            val yesterdayStart = shiftDay(todayStart, -1)
            val groups = txs.groupBy { startOfDay(it.occurredAt) }
                .toSortedMap(compareByDescending { it })
                .map { (day, items) ->
                    val sorted = items.sortedByDescending { it.occurredAt }
                    DayGroup(
                        dayStart = day,
                        items = sorted,
                        income = sorted.filter { it.type == Transaction.Type.INCOME }
                            .fold(Money.ZERO) { acc, tx -> acc + tx.amount },
                        expense = sorted.filter { it.type == Transaction.Type.EXPENSE }
                            .fold(Money.ZERO) { acc, tx -> acc + tx.amount },
                    )
                }

            // 月度小结：按本自然月（1 号零点至下月 1 号零点）统计，而非按今天。
            val monthStart = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val monthItems = txs.filter { it.occurredAt >= monthStart }
            val income = monthItems.filter { it.type == Transaction.Type.INCOME }
                .fold(Money.ZERO) { acc, tx -> acc + tx.amount }
            val expense = monthItems.filter { it.type == Transaction.Type.EXPENSE }
                .fold(Money.ZERO) { acc, tx -> acc + tx.amount }

            return BillUiState(
                groups = groups,
                accountNames = accounts.associate { it.id to it.name },
                categoryNames = categories.associate { it.id to it.name },
                income = income,
                expense = expense,
                balance = income - expense,
                budget = Money(budgetMinor),
                budgetProgress = if (budgetMinor > 0) {
                    // 如实百分比：超支会 >100；四舍五入到整数。
                    ((expense.minor * 100.0 / budgetMinor) + 0.5).toInt()
                } else 0,
                todayStart = todayStart,
                yesterdayStart = yesterdayStart,
                isEmpty = groups.isEmpty(),
                isLoading = false,
            )
        }

        internal fun startOfDay(ms: Long): Long = Calendar.getInstance().apply {
            timeInMillis = ms
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        internal fun shiftDay(ms: Long, days: Int): Long = Calendar.getInstance().apply {
            timeInMillis = ms
            add(Calendar.DAY_OF_MONTH, days)
        }.timeInMillis
    }
}
