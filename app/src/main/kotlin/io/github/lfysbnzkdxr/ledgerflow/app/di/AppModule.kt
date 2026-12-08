package io.github.lfysbnzkdxr.ledgerflow.app.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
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
import javax.inject.Singleton

/**
 * Hilt 单例图：数据库 / 仓库 / 安全模块 / 设置存储的唯一提供者。
 *
 * 数据库使用 [AppDatabase.get] 返回的进程级 Room 单例，整个 App 只打开一次。
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDbKeyManager(@ApplicationContext context: Context): DbKeyManager =
        DbKeyManager(context)

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyManager: DbKeyManager,
    ): AppDatabase = AppDatabase.get(context, keyManager.getOrCreatePassphrase())

    @Provides
    @Singleton
    fun provideTransactionRepository(db: AppDatabase): TransactionRepository =
        TransactionRepositoryImpl(db)

    @Provides
    @Singleton
    fun provideAccountRepository(db: AppDatabase): AccountRepository =
        AccountRepositoryImpl(db)

    @Provides
    @Singleton
    fun provideCategoryRepository(db: AppDatabase): CategoryRepository =
        CategoryRepositoryImpl(db)

    @Provides
    @Singleton
    fun providePaymentChannelRepository(
        db: AppDatabase,
        @ApplicationContext context: Context,
    ): PaymentChannelRepository = PaymentChannelRepositoryImpl(db, context)

    @Provides
    @Singleton
    fun provideSettingsStore(@ApplicationContext context: Context): SettingsStore =
        SettingsStore(context)

    @Provides
    @Singleton
    fun provideDatabaseSeeder(
        @ApplicationContext context: Context,
        db: AppDatabase,
    ): DatabaseSeeder = DatabaseSeeder(context, db)
}
