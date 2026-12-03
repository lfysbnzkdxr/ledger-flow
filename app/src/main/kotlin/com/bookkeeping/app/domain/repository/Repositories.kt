package com.bookkeeping.app.domain.repository

import com.bookkeeping.app.domain.model.Transaction
import com.bookkeeping.app.domain.model.Account
import kotlinx.coroutines.flow.Flow

/**
 * Repository 接口（领域边界）。
 * presentation/ViewModel 只依赖这些接口，禁止直接引用 AppDatabase / DAO。
 * 实现放在 data 层，Entity→Domain 映射也在 data 层完成。
 */
interface TransactionRepository {
    fun observeRecent(limit: Int = 50): Flow<List<Transaction>>
    suspend fun create(tx: Transaction): Long
    suspend fun update(tx: Transaction)
    suspend fun delete(id: Long)
}

interface AccountRepository {
    fun observeAll(): Flow<List<Account>>
    suspend fun create(account: Account)
    suspend fun adjustBalance(id: Long, deltaMinor: Long)
}
