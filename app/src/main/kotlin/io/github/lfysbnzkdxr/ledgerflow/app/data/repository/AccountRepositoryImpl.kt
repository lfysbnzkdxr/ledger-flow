package io.github.lfysbnzkdxr.ledgerflow.app.data.repository

import android.util.Log
import androidx.room.withTransaction
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.mapper.toDomain
import io.github.lfysbnzkdxr.ledgerflow.app.data.mapper.toEntity
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.AccountRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 账户仓储实现。余额列是 entries 的物化缓存，启动对账以 entry 为准修复。
 */
class AccountRepositoryImpl(
    private val db: AppDatabase,
) : AccountRepository {

    private val accountDao = db.accountDao()
    private val entryDao = db.entryDao()

    override fun observeAll(): Flow<List<Account>> =
        accountDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun create(account: Account): Long = accountDao.insert(account.toEntity())

    override suspend fun update(account: Account) {
        accountDao.update(account.toEntity())
    }

    override suspend fun archive(id: Long) {
        accountDao.archive(id, System.currentTimeMillis())
    }

    override suspend fun adjustBalance(id: Long, delta: Money) {
        accountDao.adjustBalance(id, delta.minor, System.currentTimeMillis())
    }

    override suspend fun reconcile() = db.withTransaction {
        // 从 entries 重算各账户余额（DEBIT 正、CREDIT 负）
        val sums = entryDao.sumsByAccount().associate { it.accountId to it.total }
        val now = System.currentTimeMillis()
        var repaired = 0
        accountDao.getAll().forEach { account ->
            val expected = sums[account.id] ?: 0L
            if (account.balanceMinor != expected) {
                // 只记日志，不打金额（避免敏感财务信息进日志）
                Log.w("AccountReconcile", "账户 ${account.id} 余额缓存不一致，已按 entry 修复")
                entryDao.setBalance(account.id, expected, now)
                repaired++
            }
        }
        if (repaired > 0) Log.i("AccountReconcile", "启动对账完成，修复 $repaired 个账户")
        Unit
    }
}
