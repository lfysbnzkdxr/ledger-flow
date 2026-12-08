package io.github.lfysbnzkdxr.ledgerflow.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppInitializer
import javax.inject.Inject

/**
 * Hilt 应用入口。@HiltAndroidApp 生成 Hilt 的 Application 基类并创建 SingletonComponent；
 * 数据库初始化逻辑由 [AppInitializer] 注入后异步执行。
 */
@HiltAndroidApp
class LedgerFlowApp : Application() {

    @Inject
    lateinit var initializer: AppInitializer

    override fun onCreate() {
        super.onCreate()
        // 首次启动灌种子 + 启动对账（余额派生后 reconcile 为 no-op），异步不阻塞启动。
        initializer.initialize()
    }
}
