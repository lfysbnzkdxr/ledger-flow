package io.github.lfysbnzkdxr.ledgerflow.app.data

import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.AccountWithBalanceRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 索引迁移与单查询账户余额的结构性回归。
 *
 * 纯 JVM 环境无法启动 Room+SQLCipher，因此用源码/迁移对象断言锁定
 * 「@Index 注解 ↔ MIGRATION_2_3 的 CREATE INDEX」一一对应，避免开库时
 * Room onValidateSchema 因索引不一致而抛异常。
 */
class DatabaseIndexMigrationTest {

    private val entitiesSource = File("src/main/kotlin/io/github/lfysbnzkdxr/ledgerflow/app/data/db/entity/Entities.kt").readText()
    private val dbSource = File("src/main/kotlin/io/github/lfysbnzkdxr/ledgerflow/app/data/db/AppDatabase.kt").readText()
    private val daoSource = File("src/main/kotlin/io/github/lfysbnzkdxr/ledgerflow/app/data/db/dao/Daos.kt").readText()

    private val expectedIndexes = listOf(
        "idx_tx_deleted_occurred_id",
        "idx_tx_deleted_type_occurred",
        "idx_entries_tx_line",
        "idx_entries_account_tx",
        "idx_accounts_archived_sort",
        "idx_categories_archived_sort",
        "idx_tools_account",
    )

    @Test
    fun `数据库版本升级到三且注册了二到三迁移`() {
        assertTrue(dbSource.contains("version = 3"))
        assertTrue(dbSource.contains("MIGRATION_2_3"))
        assertTrue(dbSource.contains("addMigrations(MIGRATION_1_2, MIGRATION_2_3)"))
    }

    @Test
    fun `每个业务索引同时在实体注解与迁移SQL中声明`() {
        expectedIndexes.forEach { name ->
            assertTrue("实体缺少索引 $name", entitiesSource.contains("\"$name\""))
            assertTrue("迁移缺少 CREATE INDEX $name", dbSource.contains("CREATE INDEX IF NOT EXISTS `$name`"))
        }
    }

    @Test
    fun `迁移索引列顺序与注解方向一致`() {
        assertTrue(dbSource.contains("`transactions` (`deleted`, `occurredAt` DESC, `id` DESC)"))
        assertTrue(dbSource.contains("`transactions` (`deleted`, `type`, `occurredAt` DESC)"))
        assertTrue(dbSource.contains("`entries` (`txId`, `lineNo`)"))
        assertTrue(dbSource.contains("`entries` (`accountId`, `txId`)"))
        assertTrue(entitiesSource.contains("Index.Order.ASC, Index.Order.DESC, Index.Order.DESC"))
        assertTrue(entitiesSource.contains("Index.Order.ASC, Index.Order.ASC, Index.Order.DESC"))
        assertTrue(dbSource.contains("ANALYZE"))
    }

    @Test
    fun `账户查询用单条LEFT JOIN查询取代两条Flow合并`() {
        assertTrue(daoSource.contains("observeAccountsWithBalance(): Flow<List<AccountWithBalanceRow>>"))
        assertTrue(daoSource.contains("LEFT JOIN account_balances b ON b.accountId = a.id"))
        assertTrue(daoSource.contains("COALESCE(b.balanceMinor, 0) AS balanceMinor"))
        assertTrue(daoSource.contains("WHERE a.archived = 0 ORDER BY a.sortOrder"))
    }

    @Test
    fun `单查询投影字段与领域账户映射所需字段一致`() {
        val constructorParams = AccountWithBalanceRow::class.java.declaredConstructors
            .first().parameterTypes.map { it.simpleName }.toSet()
        assertEquals(
            setOf("long", "String", "String", "String", "long"),
            constructorParams,
        )
    }

    @Test
    fun `迁移对象版本链正确`() {
        // Migration(1,2) / Migration(2,3) 的 startVersion/endVersion 就是构造参数原值。
        assertEquals(1, AppDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, AppDatabase.MIGRATION_1_2.endVersion)
        assertEquals(2, AppDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, AppDatabase.MIGRATION_2_3.endVersion)
    }
}
