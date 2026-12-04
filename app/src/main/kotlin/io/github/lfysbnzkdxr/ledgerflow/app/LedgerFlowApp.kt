package io.github.lfysbnzkdxr.ledgerflow.app

import android.app.Application
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer

class LedgerFlowApp : Application() {

    /** 手动 DI 容器单例（决议3）。ViewModel 通过 ViewModelProvider.Factory 注入。 */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 首次启动灌种子 + 启动对账（从 entries 重算余额缓存）。
        container.initialize()
    }

    companion object {
        fun from(app: Application): LedgerFlowApp = app as LedgerFlowApp
    }
}
