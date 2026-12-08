package io.github.lfysbnzkdxr.ledgerflow.app.data

import io.github.lfysbnzkdxr.ledgerflow.app.data.db.view.AccountBalanceSql
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 派生视图 SQL 口径测试。
 *
 * 这里只做纯 SQL 字符串断言，不启动 Room：Room + SQLCipher 在 JVM in-memory 环境需要 native
 * 库，无法在纯 unit test 中可靠运行。SQL 常量同时被 @DatabaseView 与 Migration(1,2) 使用，
 * 因此断言该常量即可覆盖实际执行口径。
 */
class AccountBalanceViewTest {

    private val sql = AccountBalanceSql.buildAccountBalanceSql()

    @Test
    fun `派生视图过滤软删交易的分录`() {
        assertTrue(sql.contains("e.txId IN (SELECT id FROM transactions WHERE deleted = 0)"))
        // 必须在 ON 阶段过滤并在无有效分录时保留 NULL 补行；WHERE 过滤会让全软删账户从视图消失
        assertFalse(sql.contains("WHERE e.id IS NULL OR t.deleted = 0"))
    }

    @Test
    fun `派生视图按DEBIT正CREDIT负汇总`() {
        assertTrue(sql.contains("CASE WHEN e.side = 'DEBIT' THEN e.amountMinor ELSE -e.amountMinor END"))
        assertTrue(sql.contains("SUM("))
    }

    @Test
    fun `派生视图用LEFT JOIN与COALESCE保留零余额账户`() {
        assertTrue(sql.contains("LEFT JOIN entries e ON e.accountId = a.id"))
        assertTrue(sql.contains("COALESCE(SUM("))
        assertTrue(sql.contains("GROUP BY a.id"))
    }

    @Test
    fun `派生视图投影字段与DAO契约一致`() {
        assertTrue(sql.contains("a.id AS accountId"))
        assertTrue(sql.contains("AS balanceMinor"))
        assertEquals("account_balances", AccountBalanceSql.VIEW_NAME)
    }
}
