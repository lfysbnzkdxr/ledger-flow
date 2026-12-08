package io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.AccountEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.CategoryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.ChannelToolSupportEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.DeductionToolEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.EntryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.PaymentChannelEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.TransactionEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.view.AccountBalanceSql
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.view.AccountBalanceView
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Query("SELECT * FROM transactions WHERE deleted = 0 ORDER BY occurredAt DESC, id DESC LIMIT :limit OFFSET :offset")
    fun page(limit: Int, offset: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id AND deleted = 0")
    suspend fun findById(id: Long): TransactionEntity?

    /**
     * 编辑事务：原地 UPDATE 保留 id（与 saved back-stack 路由 EditTransaction(oldId) 对齐）。
     * 不触碰 createdAt / currency / deleted，只更新用户可编辑字段与 updatedAt。
     */
    @Query(StatsSql.UPDATE_TRANSACTION_IN_PLACE)
    suspend fun updateEntity(
        id: Long,
        type: String,
        amountMinor: Long,
        channelId: Long?,
        deductionToolId: Long?,
        categoryId: Long?,
        accountId: Long,
        discountMinor: Long,
        note: String?,
        occurredAt: Long,
        updatedAt: Long,
    )

    /** 软删（F5 回滚入口）：保留原始行，查询一律过滤 deleted = 0。 */
    @Query("UPDATE transactions SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)

    @Query("SELECT * FROM transactions WHERE deleted = 0 ORDER BY occurredAt DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<TransactionEntity>

    /** 日期范围查询（毫秒时间戳闭区间），供账单筛选/统计明细使用。 */
    @Query(
        "SELECT * FROM transactions WHERE deleted = 0 " +
            "AND occurredAt BETWEEN :from AND :to ORDER BY occurredAt DESC, id DESC"
    )
    fun between(from: Long, to: Long): Flow<List<TransactionEntity>>

    /** 统计原始行：毫秒闭区间过滤，分桶在 Kotlin 侧按设备本地时区完成。 */
    @Query(
        "SELECT occurredAt, amountMinor, type FROM transactions " +
            "WHERE deleted = 0 AND occurredAt BETWEEN :from AND :to"
    )
    fun trendRows(from: Long, to: Long): Flow<List<RawTrendRow>>

    /** 分类聚合：毫秒闭区间过滤，保留 LEFT JOIN 取分类名（不过滤归档分类）。 */
    @Query(
        "SELECT t.categoryId AS categoryId, COALESCE(c.name, '') AS categoryName, " +
            "t.type AS txType, COALESCE(SUM(t.amountMinor), 0) AS totalMinor " +
            "FROM transactions t LEFT JOIN categories c ON c.id = t.categoryId " +
            "WHERE t.deleted = 0 AND t.occurredAt BETWEEN :from AND :to " +
            "GROUP BY t.categoryId, t.type ORDER BY totalMinor DESC, t.categoryId ASC"
    )
    fun categoryRows(from: Long, to: Long): Flow<List<CategoryAggRow>>

    /** 单笔支出 Top N：毫秒闭区间过滤，按金额倒序、时间倒序取前 N。 */
    @Query(
        "SELECT t.id AS txId, t.amountMinor AS amountMinor, " +
            "t.categoryId AS categoryId, COALESCE(c.name, '') AS categoryName, " +
            "t.accountId AS accountId, COALESCE(a.name, '') AS accountName, " +
            "t.note AS note, t.occurredAt AS occurredAt " +
            "FROM transactions t " +
            "LEFT JOIN categories c ON c.id = t.categoryId " +
            "LEFT JOIN accounts a ON a.id = t.accountId " +
            "WHERE t.deleted = 0 AND t.occurredAt BETWEEN :from AND :to AND t.type = 'EXPENSE' " +
            "ORDER BY t.amountMinor DESC, t.occurredAt DESC, t.id DESC LIMIT :limit"
    )
    fun topExpenseRows(from: Long, to: Long, limit: Int): Flow<List<TopExpenseRow>>
}

@Dao
interface EntryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<EntryEntity>)

    @Query("SELECT * FROM entries WHERE txId = :txId ORDER BY lineNo")
    suspend fun findByTxId(txId: Long): List<EntryEntity>

    /** 编辑时先物理删除旧分录，再按新内容重建；余额由派生视图实时重算。 */
    @Query(StatsSql.DELETE_ENTRIES_BY_TX)
    suspend fun deleteByTxId(txId: Long)

    /** 启动对账：按账户汇总所有分录的带符号余额（DEBIT 正、CREDIT 负）。 */
    @Query("SELECT accountId, SUM(CASE WHEN side = 'DEBIT' THEN amountMinor ELSE -amountMinor END) AS total FROM entries GROUP BY accountId")
    suspend fun sumsByAccount(): List<AccountBalanceSum>

    /** 对账修正：直接覆写缓存余额。 */
    @Query("UPDATE accounts SET balanceMinor = :balance, updatedAt = :now WHERE id = :accountId")
    suspend fun setBalance(accountId: Long, balance: Long, now: Long)
}

/** 对账汇总投影（Room 自动生成实现）。 */
data class AccountBalanceSum(val accountId: Long, val total: Long)

/** 账户 + 派生余额的单查询投影；字段与 [AccountEntity] 对齐，便于复用 mapper。 */
data class AccountWithBalanceRow(
    val id: Long,
    val name: String,
    val type: String,
    val groupCode: String,
    val balanceMinor: Long,
)

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sortOrder")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sortOrder")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun findById(id: Long): AccountEntity?

    /** 增量调整缓存余额（余额派生后不再使用，接口保留兼容）。 */
    @Query("UPDATE accounts SET balanceMinor = balanceMinor + :delta, updatedAt = :now WHERE id = :id")
    suspend fun adjustBalance(id: Long, delta: Long, now: Long)

    /**
     * 账户基础信息 + 派生余额的单条查询。
     *
     * 取代「observeAll().combine(observeBalances())」两条冷流：
     * 单条查询只有一次 Room InvalidationTracker 订阅、一次映射；
     * LEFT JOIN 保证零余额/全软删账户仍以 0 出现，与旧 combine 的 `?: 0L` 兜底等价。
     */
    @Query(
        "SELECT a.id AS id, a.name AS name, a.type AS type, a.groupCode AS groupCode, " +
            "COALESCE(b.balanceMinor, 0) AS balanceMinor " +
            "FROM accounts a LEFT JOIN account_balances b ON b.accountId = a.id " +
            "WHERE a.archived = 0 ORDER BY a.sortOrder"
    )
    fun observeAccountsWithBalance(): Flow<List<AccountWithBalanceRow>>

    /** 账户余额派生视图：唯一余额来源（排除软删交易的分录）。 */
    @Query("SELECT accountId, balanceMinor FROM ${AccountBalanceSql.VIEW_NAME}")
    fun observeBalances(): Flow<List<AccountBalanceView>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET archived = 1, updatedAt = :now WHERE id = :id")
    suspend fun archive(id: Long, now: Long)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)
}

@Dao
interface PaymentChannelDao {
    @Query("SELECT * FROM payment_channels ORDER BY id")
    fun observeAll(): Flow<List<PaymentChannelEntity>>

    @Query("SELECT * FROM payment_channels ORDER BY id")
    suspend fun getAll(): List<PaymentChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<PaymentChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(channel: PaymentChannelEntity): Long
}

@Dao
interface DeductionToolDao {
    @Query("SELECT * FROM deduction_tools ORDER BY id")
    fun observeAll(): Flow<List<DeductionToolEntity>>

    @Query("SELECT * FROM deduction_tools WHERE accountId = :accountId ORDER BY id")
    suspend fun findByAccount(accountId: Long): List<DeductionToolEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tools: List<DeductionToolEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tool: DeductionToolEntity): Long

    @Update
    suspend fun update(tool: DeductionToolEntity)
}

@Dao
interface ChannelToolSupportDao {
    /** 两级联动：按渠道列出支持的工具。 */
    @Query(
        """
        SELECT t.* FROM deduction_tools t
        INNER JOIN channel_tool_support s ON s.toolId = t.id
        WHERE s.channelId = :channelId
        ORDER BY s.isDefault DESC, t.id
        """
    )
    suspend fun toolsForChannel(channelId: Long): List<DeductionToolEntity>

    @Query("SELECT * FROM channel_tool_support")
    fun observeAll(): Flow<List<ChannelToolSupportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(links: List<ChannelToolSupportEntity>)
}
