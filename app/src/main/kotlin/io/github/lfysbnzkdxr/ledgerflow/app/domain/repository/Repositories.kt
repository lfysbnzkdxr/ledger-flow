package io.github.lfysbnzkdxr.ledgerflow.app.domain.repository

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.PaymentChannel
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

    /** 写入草稿：内核校验 + 分录 + 余额缓存，四步同事务。返回新交易 id。 */
    suspend fun createDraft(draft: TxDraft): Long

    /** 便捷入口：把已算好金额的 Transaction 包装成草稿写入。 */
    suspend fun create(tx: Transaction): Long

    /** 编辑：软删旧交易 + 反向分录 + 新交易，原子完成。 */
    suspend fun update(tx: Transaction)

    /** 删除：软删 + 反向分录，原子完成（F5 余额回滚）。 */
    suspend fun delete(id: Long)
}

interface AccountRepository {
    fun observeAll(): Flow<List<Account>>
    suspend fun create(account: Account): Long
    suspend fun update(account: Account)
    suspend fun archive(id: Long)

    /** 手动调整余额（保留给 P1；P0 余额只由分录驱动）。参数改为 Money，不再用裸 Long。 */
    suspend fun adjustBalance(id: Long, delta: Money)

    /** 启动对账：从 entries 重算各账户余额，不一致则以 entry 为准修复。 */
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
