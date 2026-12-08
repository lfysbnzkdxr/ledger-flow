package io.github.lfysbnzkdxr.ledgerflow.app.data.repository

import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.mapper.toDomain
import io.github.lfysbnzkdxr.ledgerflow.app.data.mapper.toEntity
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.AccountRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 账户仓储实现。余额来自 account_balances 派生视图（entries 为唯一事实源），
 * accounts.balanceMinor 历史列保留但不再读取为余额。
 */
class AccountRepositoryImpl(
    private val db: AppDatabase,
) : AccountRepository {

    private val accountDao = db.accountDao()

    /**
     * 账户基本信息 + 派生余额（account_balances 视图）的单条 JOIN 查询。
     *
     * 旧实现是两条冷流 combine：任一表变化都会触发两次独立失效与重复映射，
     * 且 combine 要等两条流都发出首值。单查询由 Room InvalidationTracker 统一失效，
     * LEFT JOIN + COALESCE 保留零余额账户，语义与旧的 `?: 0L` 一致。
     */
    override fun observeAll(): Flow<List<Account>> =
        accountDao.observeAccountsWithBalance().map { rows -> rows.map { it.toDomain() } }

    override suspend fun create(account: Account): Long = accountDao.insert(account.toEntity())

    override suspend fun update(account: Account) {
        accountDao.update(account.toEntity())
    }

    override suspend fun archive(id: Long) {
        accountDao.archive(id, System.currentTimeMillis())
    }

    /**
     * 余额派生后不可手动调整；保留接口仅为兼容既有调用方（其他子智能体可能仍在改 presentation）。
     */
    @Deprecated("余额派生后不可手动调整；保留接口兼容")
    override suspend fun adjustBalance(id: Long, delta: Money) {
        // no-op：accounts.balanceMinor 已不再是事实源，手动调整没有意义
    }

    /**
     * 启动对账改为 no-op：余额由 account_balances 视图实时从 entries 派生，
     * 不存在需要修复的物化缓存。保留接口以免破坏 AppInitializer 等调用方。
     */
    override suspend fun reconcile() {
        // no-op：派生视图天然与事实源一致，无缓存可修复
    }
}
