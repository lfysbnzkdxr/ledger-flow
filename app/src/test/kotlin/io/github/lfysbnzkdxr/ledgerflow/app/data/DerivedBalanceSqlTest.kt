package io.github.lfysbnzkdxr.ledgerflow.app.data

import io.github.lfysbnzkdxr.ledgerflow.app.data.db.view.AccountBalanceSql
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 派生余额 SQL 的口径断言（引用生产常量，不再自证）。
 *
 * 锁定三条契约：
 *   1. 必须过滤软删交易（e.id IS NULL OR t.deleted = 0）；
 *   2. 必须按 DEBIT 加、CREDIT 减计算带符号余额；
 *   3. 必须用 LEFT JOIN 保留零余额账户（即没有任何分录的账户也要出现，余额为 0）。
 */
class DerivedBalanceSqlTest {

    private val productionSql = AccountBalanceSql.buildAccountBalanceSql()

    @Test
    fun `派生余额 SQL 过滤软删交易`() {
        val sql = productionSql.lowercase()
        assertTrue(
            "必须在 entries 的 ON 阶段用 e.txId IN (SELECT id FROM transactions WHERE deleted = 0) 排除软删分录",
            sql.contains("e.txid in (select id from transactions where deleted = 0)"),
        )
        assertFalse(
            "不得在 WHERE 用 e.id IS NULL OR t.deleted = 0 过滤（会让全软删账户从视图消失）",
            sql.contains("where e.id is null or t.deleted = 0"),
        )
    }

    @Test
    fun `派生余额 SQL - DEBIT 加 CREDIT 减`() {
        val sql = productionSql.uppercase()
        assertTrue("SQL 必须包含 DEBIT 分支", sql.contains("'DEBIT'"))
        assertTrue("DEBIT 必须取正号", sql.contains("THEN E.AMOUNTMINOR"))
        assertTrue("CREDIT 必须取负号", sql.contains("ELSE -E.AMOUNTMINOR"))
    }

    @Test
    fun `派生余额 SQL - LEFT JOIN 保留零余额账户`() {
        val sql = productionSql.uppercase()
        assertTrue("必须使用 LEFT JOIN 连接 accounts 与 entries", sql.contains("LEFT JOIN ENTRIES"))
        assertTrue("必须使用 COALESCE 把无分录账户补零", sql.contains("COALESCE(") && sql.contains(", 0)"))
        assertFalse("不得用 INNER JOIN 丢弃无分录账户", sql.contains("INNER JOIN ENTRIES"))
    }
}
