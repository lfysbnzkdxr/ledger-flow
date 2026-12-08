package io.github.lfysbnzkdxr.ledgerflow.app.presentation.statistics

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendGranularity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 统计页周期计算与本地分桶单测（纯 JVM，不依赖 coroutines-test / Room）。
 */
class StatisticsViewModelTest {

    private val anchor = LocalDate.of(2026, 3, 10) // 2026-03-10 是周二
    private val shanghai = ZoneId.of("Asia/Shanghai")

    @Test
    fun `周区间从周一开始共七天`() {
        val (from, to) = StatisticsViewModel.periodRange(StatPeriod.WEEK, anchor)
        assertEquals(LocalDate.of(2026, 3, 9), from)
        assertEquals(LocalDate.of(2026, 3, 15), to)
    }

    @Test
    fun `周区间在周一当天不退到上一周`() {
        val monday = LocalDate.of(2026, 3, 9)
        val (from, to) = StatisticsViewModel.periodRange(StatPeriod.WEEK, monday)
        assertEquals(monday, from)
        assertEquals(LocalDate.of(2026, 3, 15), to)
    }

    @Test
    fun `月区间覆盖整月`() {
        val (from, to) = StatisticsViewModel.periodRange(StatPeriod.MONTH, anchor)
        assertEquals(LocalDate.of(2026, 3, 1), from)
        assertEquals(LocalDate.of(2026, 3, 31), to)
    }

    @Test
    fun `年区间覆盖全年`() {
        val (from, to) = StatisticsViewModel.periodRange(StatPeriod.YEAR, anchor)
        assertEquals(LocalDate.of(2026, 1, 1), from)
        assertEquals(LocalDate.of(2026, 12, 31), to)
    }

    @Test
    fun `翻页按周期粒度移动`() {
        assertEquals(LocalDate.of(2026, 3, 3), StatisticsViewModel.shift(anchor, StatPeriod.WEEK, -1))
        assertEquals(LocalDate.of(2026, 4, 10), StatisticsViewModel.shift(anchor, StatPeriod.MONTH, 1))
        assertEquals(LocalDate.of(2025, 3, 10), StatisticsViewModel.shift(anchor, StatPeriod.YEAR, -1))
    }

    @Test
    fun `区间标签按周期切换格式`() {
        val (weekFrom, weekTo) = StatisticsViewModel.periodRange(StatPeriod.WEEK, anchor)
        assertEquals(
            "2026-03-09 ~ 2026-03-15",
            StatisticsViewModel.periodLabel(StatPeriod.WEEK, weekFrom, weekTo),
        )

        val (monthFrom, monthTo) = StatisticsViewModel.periodRange(StatPeriod.MONTH, anchor)
        assertEquals(
            "2026年3月",
            StatisticsViewModel.periodLabel(StatPeriod.MONTH, monthFrom, monthTo),
        )

        val (yearFrom, yearTo) = StatisticsViewModel.periodRange(StatPeriod.YEAR, anchor)
        assertEquals(
            "2026年",
            StatisticsViewModel.periodLabel(StatPeriod.YEAR, yearFrom, yearTo),
        )
    }

    @Test
    fun `本地周一0030落在当周bucket而不是上周`() {
        // UTC+8 周一 00:30 = UTC 周日 16:30；旧 SQL 会放进上一周
        val monday0030 = Instant.parse("2026-03-08T16:30:00Z").toEpochMilli()
        assertEquals(
            "2026-03-09",
            StatisticsViewModel.bucketOf(monday0030, TrendGranularity.WEEK, shanghai),
        )
        assertEquals(
            "2026-03-09",
            StatisticsViewModel.bucketOf(monday0030, TrendGranularity.DAY, shanghai),
        )
    }

    @Test
    fun `周日不拆分到下一周`() {
        // 2026-03-15 是周日，bucket 应为该周周一 03-09
        val sundayNoon = Instant.parse("2026-03-15T12:00:00Z").toEpochMilli()
        assertEquals(
            "2026-03-09",
            StatisticsViewModel.bucketOf(sundayNoon, TrendGranularity.WEEK, shanghai),
        )
    }

    @Test
    fun `月末与年末边界分桶正确`() {
        // UTC+8 2026-03-01 00:30 = UTC 2026-02-28 16:30
        val monthBoundary = Instant.parse("2026-02-28T16:30:00Z").toEpochMilli()
        assertEquals(
            "2026-03",
            StatisticsViewModel.bucketOf(monthBoundary, TrendGranularity.MONTH, shanghai),
        )
        // UTC+8 2026-01-01 00:30 = UTC 2025-12-31 16:30
        val yearBoundary = Instant.parse("2025-12-31T16:30:00Z").toEpochMilli()
        assertEquals(
            "2026-01",
            StatisticsViewModel.bucketOf(yearBoundary, TrendGranularity.MONTH, shanghai),
        )
    }

    @Test
    fun `筛选条件的SavedStateHandle序列化往返`() {
        val original = StatisticsFilter(period = StatPeriod.MONTH, anchor = LocalDate.of(2025, 12, 31))
        val (anchorStr, periodStr) = StatisticsViewModel.filterToStrings(original)
        assertEquals("2025-12-31", anchorStr)
        assertEquals("MONTH", periodStr)
        assertEquals(original, StatisticsViewModel.filterFromStrings(anchorStr, periodStr))
    }

    @Test
    fun `筛选条件恢复时损坏值回退默认值`() {
        val restored = StatisticsViewModel.filterFromStrings("not-a-date", "NOT_A_PERIOD")
        assertEquals(StatPeriod.WEEK, restored.period)
        // anchor 回退当天，只断言非空避免依赖时钟
        assertEquals(LocalDate.now(), restored.anchor)
    }
}
