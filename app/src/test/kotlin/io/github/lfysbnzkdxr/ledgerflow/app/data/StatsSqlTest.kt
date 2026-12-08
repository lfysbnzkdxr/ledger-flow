package io.github.lfysbnzkdxr.ledgerflow.app.data

import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.StatsSql
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendGranularity
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.statistics.StatPeriod
import io.github.lfysbnzkdxr.ledgerflow.app.presentation.statistics.StatisticsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 统计口径断言（纯 JVM，不依赖 Room / coroutines-test）。
 *
 * 锁定：本地日历日分桶（UTC+8 边界）、周一为周的起点、yyyy-MM-dd / yyyy-MM
 * bucket 格式兼容图表标签，以及本地 00:00:00 ~ 23:59:59.999 的 epoch 毫秒闭区间。
 */
class StatsSqlTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    @Test
    fun `UTC+8 本地午夜后交易归入本地当天而非 UTC 前一天`() {
        // 2026-03-09 00:30 Asia/Shanghai = 2026-03-08 16:30 UTC
        val millis = Instant.parse("2026-03-08T16:30:00Z").toEpochMilli()
        assertEquals(
            "本地 bucket 必须是 03-09 而非 UTC 的 03-08",
            "2026-03-09",
            StatisticsViewModel.bucketOf(millis, TrendGranularity.DAY, shanghai),
        )
        assertEquals(
            "周一 bucket 以周一为起点",
            "2026-03-09",
            StatisticsViewModel.bucketOf(millis, TrendGranularity.WEEK, shanghai),
        )
        assertEquals(
            "月 bucket 为 yyyy-MM",
            "2026-03",
            StatisticsViewModel.bucketOf(millis, TrendGranularity.MONTH, shanghai),
        )
    }

    @Test
    fun `周日归入上一个周一所在周而不是下一周`() {
        // 2026-03-15 是周日（Asia/Shanghai），UTC 下仍是 03-15
        val sunday = Instant.parse("2026-03-15T12:00:00Z").toEpochMilli()
        assertEquals(
            "周 bucket 必须是那周的周一 03-09，而不是 03-16",
            "2026-03-09",
            StatisticsViewModel.bucketOf(sunday, TrendGranularity.WEEK, shanghai),
        )
    }

    @Test
    fun `epoch 毫秒边界覆盖本地一整天 UTC+8`() {
        // 组合真实调用链：periodRange(周一锚点) -> epochBounds
        val (fromDate, toDate) = StatisticsViewModel.periodRange(
            StatPeriod.WEEK,
            LocalDate.of(2026, 3, 10),
        )
        assertEquals(LocalDate.of(2026, 3, 9), fromDate)
        assertEquals(LocalDate.of(2026, 3, 15), toDate)
        val (from, to) = StatisticsViewModel.epochBounds(fromDate, toDate, shanghai)
        // 上海 2026-03-09 00:00:00 = UTC 2026-03-08 16:00:00
        assertEquals(Instant.parse("2026-03-08T16:00:00Z").toEpochMilli(), from)
        // 上海 2026-03-15 23:59:59.999… = UTC 2026-03-15 15:59:59.999…
        assertEquals(Instant.parse("2026-03-15T15:59:59.999Z").toEpochMilli(), to)

        // 本地 00:30 落在闭区间内
        val local0030 = Instant.parse("2026-03-08T16:30:00Z").toEpochMilli()
        assertTrue("本地 00:30 必须在区间内", local0030 in from..to)
    }

    @Test
    fun `编辑交易原地UPDATE保留id且不触碰软删与创建时间`() {
        val sql = StatsSql.UPDATE_TRANSACTION_IN_PLACE.uppercase()
        assertTrue("必须按 id 定位", sql.contains("WHERE ID = :ID"))
        assertTrue("必须更新金额", sql.contains("AMOUNTMINOR = :AMOUNTMINOR"))
        assertTrue("必须更新时间戳", sql.contains("UPDATEDAT = :UPDATEDAT"))
        assertFalse("不得重新软删", sql.contains("DELETED"))
        assertFalse("不得改写创建时间", sql.contains("CREATEDAT"))
        assertFalse("不得改写币种", sql.contains("CURRENCY"))
        assertFalse("不得插入新行", sql.contains("INSERT"))

        val deleteSql = StatsSql.DELETE_ENTRIES_BY_TX.uppercase()
        assertTrue("分录按 txId 物理删除", deleteSql.contains("DELETE FROM ENTRIES WHERE TXID = :TXID"))
    }
}
