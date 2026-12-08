package io.github.lfysbnzkdxr.ledgerflow.app.presentation.statistics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.CategoryTotal
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TopExpense
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendGranularity
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendPoint
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.TransactionRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import javax.inject.Inject

/** UI 分段：周/月/年；底层聚合粒度只有 WEEK/MONTH，年视图按月聚合 12 个点。 */
enum class StatPeriod { WEEK, MONTH, YEAR }

/** 统计页筛选条件（周期 + 锚点日期），由 VM 持有以便配置变更与进程恢复后保留。 */
data class StatisticsFilter(
    val period: StatPeriod = StatPeriod.WEEK,
    val anchor: LocalDate = LocalDate.now(),
)

/**
 * 统计页完整状态：筛选条件 + 查询区间标签 + 三组聚合结果 + 汇总。
 */
data class StatisticsUiState(
    val filter: StatisticsFilter = StatisticsFilter(),
    val rangeLabel: String = "",
    val trend: List<TrendPoint> = emptyList(),
    val expenseCategories: List<CategoryTotal> = emptyList(),
    val topExpenses: List<TopExpense> = emptyList(),
    val totalExpense: Money = Money.ZERO,
    val totalIncome: Money = Money.ZERO,
    val balance: Money = Money.ZERO,
    val isEmpty: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val txRepo: TransactionRepository,
) : ViewModel() {

    private val filterState = MutableStateFlow(restoreFilter(savedStateHandle))

    /**
     * 用户在页面上显式翻过周期后置 true。
     *
     * 未翻页时「周/月/年」应始终跟随当前时间（跨过午夜或周末边界后自动进入新的本周/本月），
     * 而不是停在 VM 构造那一刻的日期。翻过页则尊重用户选择，不再自动跟随时钟。
     */
    private var userNavigated = false

    /**
     * 60 秒 ticker，只在 [uiState] 有订阅者时被收集：
     * stateIn(WhileSubscribed) 控制下游订阅，无订阅时上游不收集，ticker 不空转。
     * tick 本身不直接改变 filterState；跨日检查在下游 flatMapLatest 中完成，
     * 且只在日期真正变化时才调用 filterState.update，避免重复发射同一实例。
     */
    private val ticker: Flow<Unit> = flow {
        while (true) {
            delay(60_000L)
            emit(Unit)
        }
    }

    val uiState: StateFlow<StatisticsUiState> = filterState
        .combine(ticker.onStart { emit(Unit) }) { filter, _ -> filter }
        .flatMapLatest { filter ->
            // 未翻页时只在日期真正变化时才更新 filterState（不发射同一实例）
            val effectiveFilter = if (!userNavigated) {
                val today = LocalDate.now()
                if (filter.anchor != today) {
                    filterState.update { it.copy(anchor = today) }
                }
                filter.copy(anchor = today)
            } else {
                filter
            }
            queryState(effectiveFilter)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatisticsUiState(),
        )

    private fun queryState(filter: StatisticsFilter): Flow<StatisticsUiState> {
        val (from, to) = periodRange(filter.period, filter.anchor)
        persistFilter(savedStateHandle, filter)
        val fromMillis = from.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val toMillis = to.atTime(LocalTime.MAX).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val granularity = when (filter.period) {
            StatPeriod.WEEK -> TrendGranularity.WEEK
            StatPeriod.MONTH, StatPeriod.YEAR -> TrendGranularity.MONTH
        }
        return combine(
            txRepo.observeTrend(fromMillis, toMillis, granularity),
            txRepo.observeCategoryTotals(fromMillis, toMillis),
            txRepo.observeTopExpenses(fromMillis, toMillis, 5),
        ) { trend, categoryTotals, topExpenses ->
            buildState(filter, from, to, trend, categoryTotals, topExpenses)
        }
    }

    fun setPeriod(period: StatPeriod) {
        filterState.update { it.copy(period = period) }
    }

    /** 翻页：标记用户已接管，之后不再自动跟随系统日期。 */
    fun shiftPeriod(delta: Int) {
        userNavigated = true
        filterState.update { it.copy(anchor = shift(it.anchor, it.period, delta)) }
    }

    companion object {
        internal val DayFormatter: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
        internal val MonthFormatter: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)

        private const val KEY_ANCHOR = "anchor"
        private const val KEY_PERIOD = "period"

        private fun restoreFilter(handle: SavedStateHandle): StatisticsFilter =
            filterFromStrings(handle.get<String>(KEY_ANCHOR), handle.get<String>(KEY_PERIOD))

        private fun persistFilter(handle: SavedStateHandle, filter: StatisticsFilter) {
            handle[KEY_ANCHOR] = filter.anchor.toString()
            handle[KEY_PERIOD] = filter.period.name
        }

        /** 纯函数：把 SavedStateHandle 中的字符串还原成筛选条件，便于单测覆盖进程恢复。 */
        internal fun filterFromStrings(anchor: String?, period: String?): StatisticsFilter {
            val restoredAnchor = anchor?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: LocalDate.now()
            val restoredPeriod = period?.let { runCatching { StatPeriod.valueOf(it) }.getOrNull() }
                ?: StatPeriod.WEEK
            return StatisticsFilter(period = restoredPeriod, anchor = restoredAnchor)
        }

        /** 纯函数：筛选条件序列化为 SavedStateHandle 键/值，便于单测覆盖持久化。 */
        internal fun filterToStrings(filter: StatisticsFilter): Pair<String, String> =
            filter.anchor.toString() to filter.period.name

        /**
         * 本地日期转 epoch 毫秒闭区间：from 为当日 00:00，to 为当日 23:59:59.999…。
         * 使用设备默认时区，与 [bucketOf] 的本地分桶口径一致。
         */
        internal fun epochBounds(
            from: LocalDate,
            to: LocalDate,
            zone: ZoneId = ZoneId.systemDefault(),
        ): Pair<Long, Long> =
            from.atStartOfDay(zone).toInstant().toEpochMilli() to
                to.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()

        /** 测试用：把 UTC 毫秒按指定时区转成本地日历日（默认设备时区）。 */
        internal fun localDateOf(occurredAt: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
            LocalDateTime.ofInstant(Instant.ofEpochMilli(occurredAt), zone).toLocalDate()

        /** 暴露给纯 JVM 单测的本地分桶 helper，与仓储内统计分桶口径一致。 */
        internal fun bucketOf(
            occurredAt: Long,
            granularity: TrendGranularity,
            zone: ZoneId = ZoneId.systemDefault(),
        ): String {
            val date = localDateOf(occurredAt, zone)
            return when (granularity) {
                TrendGranularity.DAY -> date.format(DayFormatter)
                TrendGranularity.WEEK -> date
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .format(DayFormatter)

                TrendGranularity.MONTH -> date.format(DateTimeFormatter.ofPattern("yyyy-MM", Locale.US))
            }
        }

        internal fun buildState(
            filter: StatisticsFilter,
            from: LocalDate,
            to: LocalDate,
            trend: List<TrendPoint>,
            categoryTotals: List<CategoryTotal>,
            topExpenses: List<TopExpense>,
        ): StatisticsUiState {
            val totalExpense = trend.fold(Money.ZERO) { acc, p -> acc + p.expense }
            val totalIncome = trend.fold(Money.ZERO) { acc, p -> acc + p.income }
            val expenseCategories = categoryTotals
                .filter { it.type == Transaction.Type.EXPENSE }
                .sortedByDescending { it.total.minor }

            return StatisticsUiState(
                filter = filter,
                rangeLabel = periodLabel(filter.period, from, to),
                trend = trend,
                expenseCategories = expenseCategories,
                topExpenses = topExpenses,
                totalExpense = totalExpense,
                totalIncome = totalIncome,
                balance = totalIncome - totalExpense,
                isEmpty = trend.isEmpty() && expenseCategories.isEmpty() && topExpenses.isEmpty(),
            )
        }

        internal fun periodRange(period: StatPeriod, anchor: LocalDate): Pair<LocalDate, LocalDate> =
            when (period) {
                StatPeriod.WEEK -> {
                    val start = anchor.with(
                        TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
                    )
                    start to start.plusDays(6)
                }

                StatPeriod.MONTH -> {
                    val start = anchor.withDayOfMonth(1)
                    start to start.with(TemporalAdjusters.lastDayOfMonth())
                }

                StatPeriod.YEAR -> {
                    val start = anchor.withDayOfYear(1)
                    start to start.with(TemporalAdjusters.lastDayOfYear())
                }
            }

        internal fun shift(date: LocalDate, period: StatPeriod, delta: Int): LocalDate =
            when (period) {
                StatPeriod.WEEK -> date.plus(delta.toLong(), ChronoUnit.WEEKS)
                StatPeriod.MONTH -> date.plusMonths(delta.toLong())
                StatPeriod.YEAR -> date.plusYears(delta.toLong())
            }

        internal fun periodLabel(period: StatPeriod, from: LocalDate, to: LocalDate): String =
            when (period) {
                StatPeriod.WEEK -> "${from.format(DayFormatter)} ~ ${to.format(DayFormatter)}"
                StatPeriod.MONTH -> from.format(MonthFormatter)
                StatPeriod.YEAR -> "${from.year}年"
            }
    }
}
