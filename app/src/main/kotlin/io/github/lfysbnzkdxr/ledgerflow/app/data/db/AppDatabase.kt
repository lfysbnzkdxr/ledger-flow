package io.github.lfysbnzkdxr.ledgerflow.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SQLiteDatabaseHook
import net.zetetic.database.sqlcipher.SQLiteConnection
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.AccountDao
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.CategoryDao
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.ChannelToolSupportDao
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.DeductionToolDao
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.EntryDao
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.PaymentChannelDao
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.TransactionDao
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.AccountEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.CategoryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.ChannelToolSupportEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.DeductionToolEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.EntryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.PaymentChannelEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.TransactionEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.view.AccountBalanceSql
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.view.AccountBalanceView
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
    views = [AccountBalanceView::class],
    version = 3,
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
        /**
         * v1 → v2：余额改为派生视图。
         *
         * accounts 表结构（含 balanceMinor 列）保持不变：历史缓存值不再作为事实源使用，
         * 只是保留列以兼容旧库与历史数据。Room 在 schema 升级时不会自动执行 CREATE VIEW
         * （createAllTables 只在建库/破坏性重建时调用），因此迁移里必须显式创建视图；
         * 否则 onValidateSchema 会因缺少 account_balances 视图而拒绝打开数据库。
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP VIEW IF EXISTS `${AccountBalanceSql.VIEW_NAME}`")
                db.execSQL("CREATE VIEW `${AccountBalanceSql.VIEW_NAME}` AS ${AccountBalanceSql.QUERY}")
            }
        }

        /**
         * v2 → v3：补齐业务查询索引（Room 运行时 schema 校验包含索引，名称/列顺序/方向
         * 必须与 @Index 注解逐字一致），并刷新 sqlite_stat1 让 planner 使用新索引。
         *
         * 视图定义未变，无需 DROP/CREATE；索引全部 `IF NOT EXISTS` 保证重复执行安全。
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_tx_deleted_occurred_id` ON `transactions` (`deleted`, `occurredAt` DESC, `id` DESC)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_tx_deleted_type_occurred` ON `transactions` (`deleted`, `type`, `occurredAt` DESC)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_entries_tx_line` ON `entries` (`txId`, `lineNo`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_entries_account_tx` ON `entries` (`accountId`, `txId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_accounts_archived_sort` ON `accounts` (`archived`, `sortOrder`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_categories_archived_sort` ON `categories` (`archived`, `sortOrder`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_tools_account` ON `deduction_tools` (`accountId`)")
                db.execSQL("ANALYZE")
            }
        }

        /**
         * SQLCipher 打开后的安全 PRAGMA。
         *
         * - journal_mode/synchronous/busy_timeout/temp_store/cache_size 必须在 key 之后设置；
         * - WAL 帧同样加密，synchronous=NORMAL 仅在 WAL 下安全；
         * - 绝不改 cipher_page_size / kdf_iter / mmap_size（会让旧库不可读或破坏加密）。
         */
        private val PRAGMAS = object : SQLiteDatabaseHook {
            override fun preKey(db: SQLiteConnection) { /* cipher_* 保持 SQLCipher 4 默认值 */ }

            override fun postKey(db: SQLiteConnection) {
                db.executeRaw("PRAGMA journal_mode = WAL", emptyArray(), null)
                db.executeRaw("PRAGMA synchronous = NORMAL", emptyArray(), null)
                db.executeRaw("PRAGMA busy_timeout = 5000", emptyArray(), null)
                db.executeRaw("PRAGMA temp_store = MEMORY", emptyArray(), null)
                db.executeRaw("PRAGMA cache_size = -2000", emptyArray(), null)
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context, passphrase: ByteArray): AppDatabase =
            instance ?: synchronized(this) {
                System.loadLibrary("sqlcipher")
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ledgerflow.db",
                )
                    .openHelperFactory(SupportOpenHelperFactory(passphrase, PRAGMAS, true))
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }

        /**
         * 在启动遮罩窗口内预热数据库：显式打开 writable helper 触发 SQLCipher KDF、
         * schema 校验与 WAL PRAGMA，并跑一次轻量查询，使首个页面订阅不必等这些固定成本。
         * 必须在 IO 线程调用；失败不应阻止 UI 正常启动（后续查询会重试打开）。
         */
        suspend fun warmUp(db: AppDatabase) = withContext(Dispatchers.IO) {
            runCatching {
                db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM transactions").use { it.moveToFirst() }
            }
        }
    }
}
