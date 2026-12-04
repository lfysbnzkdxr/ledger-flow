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
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Query("SELECT * FROM transactions WHERE deleted = 0 ORDER BY occurredAt DESC, id DESC LIMIT :limit OFFSET :offset")
    fun page(limit: Int, offset: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id AND deleted = 0")
    suspend fun findById(id: Long): TransactionEntity?

    /** 软删（F5 回滚入口）：保留原始行，查询一律过滤 deleted = 0。 */
    @Query("UPDATE transactions SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)

    @Query("SELECT * FROM transactions WHERE deleted = 0 ORDER BY occurredAt DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<TransactionEntity>
}

@Dao
interface EntryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<EntryEntity>)

    @Query("SELECT * FROM entries WHERE txId = :txId ORDER BY lineNo")
    suspend fun findByTxId(txId: Long): List<EntryEntity>

    /** 启动对账：按账户汇总所有分录的带符号余额（DEBIT 正、CREDIT 负）。 */
    @Query("SELECT accountId, SUM(CASE WHEN side = 'DEBIT' THEN amountMinor ELSE -amountMinor END) AS total FROM entries GROUP BY accountId")
    suspend fun sumsByAccount(): List<AccountBalanceSum>

    /** 对账修正：直接覆写缓存余额。 */
    @Query("UPDATE accounts SET balanceMinor = :balance, updatedAt = :now WHERE id = :accountId")
    suspend fun setBalance(accountId: Long, balance: Long, now: Long)
}

/** 对账汇总投影（Room 自动生成实现）。 */
data class AccountBalanceSum(val accountId: Long, val total: Long)

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sortOrder")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sortOrder")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun findById(id: Long): AccountEntity?

    /** 增量调整缓存余额（事务内配合分录使用）。 */
    @Query("UPDATE accounts SET balanceMinor = balanceMinor + :delta, updatedAt = :now WHERE id = :id")
    suspend fun adjustBalance(id: Long, delta: Long, now: Long)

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
