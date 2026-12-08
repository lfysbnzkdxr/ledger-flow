package io.github.lfysbnzkdxr.ledgerflow.app.di

import android.util.Log
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.seed.DatabaseSeeder
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.AccountRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 应用启动初始化：首次启动灌种子 + 从 entries 重算账户余额缓存，异步执行不阻塞 Application.onCreate。
 *
 * 幂等：即使 [initialize] 被多次调用（如 Application.onCreate 因进程重建被重复触发），
 * 也只启动一次初始化任务。[ready] 在初始化任务正常结束后变为 true；失败保持 false，
 * 便于启动页/UI 在需要时等待。异常被捕获并记录，不会让异步任务静默崩溃。
 */
@Singleton
class AppInitializer @Inject constructor(
    private val seeder: DatabaseSeeder,
    private val accountRepository: AccountRepository,
    private val db: AppDatabase,
) {
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val _ready = MutableStateFlow(false)

    /** 初始化是否完成；UI 可用它来 gate 启动页（失败时为 false，下一次启动再试）。 */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    fun initialize() {
        if (!started.compareAndSet(false, true)) return
        initScope.launch {
            try {
                // 先在 IO 线程触发 KDF/schema/WAL 预热，再做种子与对账；
                // 不阻塞 Application.onCreate，也不需要 UI 额外等待。
                AppDatabase.warmUp(db)
                seeder.seedIfNeeded()
                accountRepository.reconcile()
                _ready.value = true
            } catch (t: Throwable) {
                // 不输出财务数据；仅记录异常类型与非敏感概要消息。
                Log.w(TAG, "Initialize failed (will retry next launch): ${t.javaClass.simpleName}: ${t.message}")
            }
        }
    }

    private companion object {
        const val TAG = "AppInitializer"
    }
}
