package io.github.lfysbnzkdxr.ledgerflow.app.domain.repository

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.CategoryTotal
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.PaymentChannel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TopExpense
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendGranularity
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendPoint
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TxDraft
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.Flow

/**
 * Repository 接口（领域边界）。
 * presentation/ViewModel 只依赖这些接口，禁止直接引用 AppDatabase / DAO。
 * 实现放在 data 层，Entity→Domain 映射也在 data 层完成。
 */
interface TransactionRepository {
    fun observeRecent(limit: Int = 50): Flow<List<Transaction>>
    suspend fun findById(id: Long): Transaction?

    /** 日期范围查询（毫秒时间戳闭区间）。 */
    fun observeBetween(from: Long, to: Long): Flow<List<Transaction>>

    /** 收支趋势：from/to 为毫秒时间戳闭区间，分桶按设备本地时区在 Kotlin 侧完成。 */
    fun observeTrend(
        from: Long,
        to: Long,
        granularity: TrendGranularity,
    ): Flow<List<TrendPoint>>

    /** 按分类聚合收支（带分类名），毫秒时间戳闭区间。 */
    fun observeCategoryTotals(from: Long, to: Long): Flow<List<CategoryTotal>>

    /** 单笔支出 Top N（带分类名/账户名），毫秒时间戳闭区间。 */
    fun observeTopExpenses(from: Long, to: Long, limit: Int): Flow<List<TopExpense>>

    /** 写入草稿：内核校验 + 交易 + 分录，同事务完成；余额由派生视图计算。返回新交易 id。 */
    suspend fun createDraft(draft: TxDraft): Long

    /** 便捷入口：把已算好金额的 Transaction 包装成草稿写入。 */
    suspend fun create(tx: Transaction): Long

    /** 编辑：保留原 id 更新交易并重建其分录，原子完成；余额随派生视图自动更新。 */
    suspend fun update(tx: Transaction)

    /** 删除：仅软删交易，原子完成；余额随派生视图自动回滚（F5）。 */
    suspend fun delete(id: Long)
}

interface AccountRepository {
    fun observeAll(): Flow<List<Account>>
    suspend fun create(account: Account): Long
    suspend fun update(account: Account)
    suspend fun archive(id: Long)

    /**
     * 手动调整余额：余额派生后为 no-op，仅保留接口兼容既有调用方。
     * @deprecated 余额只由 entries 派生，不可手动调整。
     */
    @Deprecated("余额派生后不可手动调整；保留接口兼容")
    suspend fun adjustBalance(id: Long, delta: Money)

    /**
     * 启动对账：余额由派生视图实时计算，无缓存可修复，调用保持兼容但为 no-op。
     */
    suspend fun reconcile()
}

interface PaymentChannelRepository {
    fun observeAll(): Flow<List<PaymentChannel>>
    suspend fun getAll(): List<PaymentChannel>

    /** 两级联动：按渠道列出支持的工具。 */
    suspend fun toolsForChannel(channelId: Long): List<DeductionTool>

    fun observeAllTools(): Flow<List<DeductionTool>>
    suspend fun createTool(tool: DeductionTool): Long
    suspend fun updateTool(tool: DeductionTool)

    /** 记住上次使用的渠道/工具（PRD §3.3 最小记忆）。持久化为 SharedPreferences。 */
    suspend fun saveLastUsed(channelId: Long, toolId: Long)
    suspend fun lastUsed(): Pair<Long, Long>?
}

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>
    suspend fun getAll(): List<Category>
}
