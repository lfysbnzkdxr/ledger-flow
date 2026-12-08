package io.github.lfysbnzkdxr.ledgerflow.app.presentation.settings

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.SettingsStore
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.ThemeMode
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * 设置页状态。
 *
 * [SettingsStore] 自己持有 StateFlow，因此这里直接暴露其只读视图，不再复制一份状态，
 * 避免「VM 状态」与「持久化真值」两处漂移。
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
) : ViewModel() {

    val biometricLockEnabled: StateFlow<Boolean> = settingsStore.biometricLockEnabled
    val themeMode: StateFlow<ThemeMode> = settingsStore.themeMode

    fun setBiometricLockEnabled(enabled: Boolean) {
        settingsStore.setBiometricLockEnabled(enabled)
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsStore.setThemeMode(mode)
    }
}
