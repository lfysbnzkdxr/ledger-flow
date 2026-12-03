package com.bookkeeping.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.bookkeeping.app.data.db.entity.AccountEntity
import com.bookkeeping.app.data.db.entity.CategoryEntity
import com.bookkeeping.app.data.db.entity.EntryEntity
import com.bookkeeping.app.data.db.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Query("SELECT * FROM transactions WHERE deleted = 0 ORDER BY occurredAt DESC, id DESC LIMIT :limit OFFSET :offset")
    fun page(limit: Int, offset: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun findById(id: Long): TransactionEntity?
}

@Dao
interface EntryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<EntryEntity>)
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sortOrder")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("UPDATE accounts SET balanceMinor = balanceMinor + :delta WHERE id = :id")
    suspend fun adjustBalance(id: Long, delta: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder")
    fun observeAll(): Flow<List<CategoryEntity>>
}
