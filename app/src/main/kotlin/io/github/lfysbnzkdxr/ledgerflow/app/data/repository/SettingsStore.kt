package io.github.lfysbnzkdxr.ledgerflow.app.data.repository

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 应用设置持久化（P0 仅生物锁开关）。
 *
 * 决议 4：生物识别只是 UI 门禁，数据库始终由 Keystore 包装口令 + SQLCipher 加密。
 * 因此该开关默认关闭；开启后仅影响冷启动/后台返回的解锁提示，不削弱数据加密。
 */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ledgerflow_settings", Context.MODE_PRIVATE)
    private val _biometricLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC_LOCK, false))
    val biometricLockEnabled: StateFlow<Boolean> = _biometricLockEnabled.asStateFlow()

    fun setBiometricLockEnabled(enabled: Boolean) {
        _biometricLockEnabled.value = enabled
        prefs.edit { putBoolean(KEY_BIOMETRIC_LOCK, enabled) }
    }

    private companion object {
        const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
    }
}
