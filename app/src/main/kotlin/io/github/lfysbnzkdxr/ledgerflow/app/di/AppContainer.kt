package io.github.lfysbnzkdxr.ledgerflow.app.di

import android.content.Context
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.AccountRepositoryImpl
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.CategoryRepositoryImpl
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.PaymentChannelRepositoryImpl
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.SettingsStore
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.TransactionRepositoryImpl
import io.github.lfysbnzkdxr.ledgerflow.app.data.seed.DatabaseSeeder
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.AccountRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.CategoryRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.PaymentChannelRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.TransactionRepository
import io.github.lfysbnzkdxr.ledgerflow.app.security.DbKeyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 手动 DI 容器（决议3）：持有 Database / Repository / 安全模块。
 * P0 不引入 Hilt；LedgerFlowApp 持有单例。
 *
 * 数据库用 Keystore 包装的 passphrase 打开；生物锁只是 UI gate（security 模块）。
 */
class AppContainer(private val context: Context) {

    private val appContext = context.applicationContext

    /** Keystore 包装的安全模块。 */
    val dbKeyManager by lazy { DbKeyManager(appContext) }

    /** 数据库：用解包后的 passphrase 打开（首次启动生成并包装）。 */
    val database: AppDatabase by lazy {
        AppDatabase.get(appContext, dbKeyManager.getOrCreatePassphrase())
    }

    val transactionRepository: TransactionRepository by lazy {
        TransactionRepositoryImpl(database)
    }

    val accountRepository: AccountRepository by lazy {
        AccountRepositoryImpl(database)
    }

    val paymentChannelRepository: PaymentChannelRepository by lazy {
        PaymentChannelRepositoryImpl(database, appContext)
    }

    val categoryRepository: CategoryRepository by lazy {
        CategoryRepositoryImpl(database)
    }

    /** 应用设置（含生物锁开关，默认关闭）。 */
    val settingsStore by lazy { SettingsStore(appContext) }

    private val seeder by lazy { DatabaseSeeder(appContext, database) }

    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 首次初始化：灌种子 + 启动对账（异步，不阻塞启动）。 */
    fun initialize() {
        initScope.launch {
            seeder.seedIfNeeded()
            accountRepository.reconcile()
        }
    }
}
