package com.bookkeeping.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.bookkeeping.app.data.db.dao.AccountDao
import com.bookkeeping.app.data.db.dao.CategoryDao
import com.bookkeeping.app.data.db.dao.ChannelToolSupportDao
import com.bookkeeping.app.data.db.dao.DeductionToolDao
import com.bookkeeping.app.data.db.dao.EntryDao
import com.bookkeeping.app.data.db.dao.PaymentChannelDao
import com.bookkeeping.app.data.db.dao.TransactionDao
import com.bookkeeping.app.data.db.entity.AccountEntity
import com.bookkeeping.app.data.db.entity.CategoryEntity
import com.bookkeeping.app.data.db.entity.ChannelToolSupportEntity
import com.bookkeeping.app.data.db.entity.DeductionToolEntity
import com.bookkeeping.app.data.db.entity.EntryEntity
import com.bookkeeping.app.data.db.entity.PaymentChannelEntity
import com.bookkeeping.app.data.db.entity.TransactionEntity
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * 加密数据库。SQLCipher 4.21.0 已支持 16KB page size。
 * 密钥由 Keystore 包装，不落明文（首版先用占位，安全模块后续接入）。
 */
@Database(
    entities = [
        AccountEntity::class, TransactionEntity::class, EntryEntity::class,
        CategoryEntity::class, PaymentChannelEntity::class,
        DeductionToolEntity::class, ChannelToolSupportEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun entryDao(): EntryDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun paymentChannelDao(): PaymentChannelDao
    abstract fun deductionToolDao(): DeductionToolDao
    abstract fun channelToolSupportDao(): ChannelToolSupportDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context, passphrase: ByteArray): AppDatabase =
            instance ?: synchronized(this) {
                System.loadLibrary("sqlcipher")
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "bookkeeping.db",
                )
                    .openHelperFactory(SupportOpenHelperFactory(passphrase))
                    .build()
                    .also { instance = it }
            }
    }
}
