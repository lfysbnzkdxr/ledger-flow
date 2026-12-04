package io.github.lfysbnzkdxr.ledgerflow.app.data.repository

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 主题模式：跟随系统 / 强制浅色 / 强制深色。 */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * 应用设置持久化（P0：生物锁开关 + 主题模式）。
 *
 * 决议 4：生物识别只是 UI 门禁，数据库始终由 Keystore 包装口令 + SQLCipher 加密。
 */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ledgerflow_settings", Context.MODE_PRIVATE)

    private val _biometricLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC_LOCK, false))
    val biometricLockEnabled: StateFlow<Boolean> = _biometricLockEnabled.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM),
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setBiometricLockEnabled(enabled: Boolean) {
        _biometricLockEnabled.value = enabled
        prefs.edit { putBoolean(KEY_BIOMETRIC_LOCK, enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
    }

    private companion object {
        const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        const val KEY_THEME_MODE = "theme_mode"
    }
}
