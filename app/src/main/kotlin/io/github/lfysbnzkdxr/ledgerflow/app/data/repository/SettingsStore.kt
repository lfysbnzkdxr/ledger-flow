package io.github.lfysbnzkdxr.ledgerflow.app.data.repository

import android.content.Context
import androidx.core.content.edit
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 主题模式：跟随系统 / 强制浅色 / 强制深色。 */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** 分类预算：某分类在某月的预算上限（单位：分）。 */
data class CategoryBudget(val categoryId: Long, val amountMinor: Long)

/**
 * 应用设置持久化（P0：生物锁开关 + 主题模式；预算：按月总预算 + 按月分类预算）。
 *
 * 决议 4：生物识别只是 UI 门禁，数据库始终由 Keystore 包装口令 + SQLCipher 加密。
 *
 * 预算存储：key 为 `budget_month_yyyyMM`（总预算，元字符串）与
 * `budget_cat_yyyyMM_<categoryId>`（分类预算，元字符串）。金额以「元」字符串落盘，
 * 读取时统一走 [Money.fromYuan]，避免浮点误差。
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

    /**
     * 当前自然月的总预算（单位：分），0 表示未设置。
     * 供账单页月度小结读取；预算管理页通过 [budgetFor] 读取任意月份。
     */
    private val _monthlyBudget = MutableStateFlow(budgetFor(currentMonthKey()))
    val monthlyBudget: StateFlow<Long> = _monthlyBudget.asStateFlow()

    /** 读取任意年月（yyyyMM）的总预算（单位：分），未设置为 0。 */
    fun budgetFor(monthKey: String): Long = readMinor(KEY_BUDGET_PREFIX + monthKey)

    /** 读取任意年月的全部分类预算。 */
    fun categoryBudgetsFor(monthKey: String): List<CategoryBudget> {
        val prefix = KEY_CAT_PREFIX + monthKey + "_"
        return prefs.all.filterKeys { it.startsWith(prefix) }.mapNotNull { (key, value) ->
            val id = key.removePrefix(prefix).toLongOrNull() ?: return@mapNotNull null
            val minor = (value as? String)?.let { parseMinor(it) } ?: 0L
            if (minor > 0) CategoryBudget(id, minor) else null
        }
    }

    /** 设置任意年月的总预算（单位：分），<=0 表示清除。 */
    fun setBudgetFor(monthKey: String, minor: Long) {
        writeMinor(KEY_BUDGET_PREFIX + monthKey, minor)
        if (monthKey == currentMonthKey()) _monthlyBudget.value = budgetFor(monthKey)
    }

    /** 设置任意年月某分类的预算（单位：分），<=0 表示清除。 */
    fun setCategoryBudgetFor(monthKey: String, categoryId: Long, minor: Long) {
        writeMinor(KEY_CAT_PREFIX + monthKey + "_" + categoryId, minor)
    }

    fun currentMonthKey(): String = monthKey(Date())

    fun monthKey(date: Date): String = SimpleDateFormat("yyyyMM", Locale.ROOT).format(date)

    private fun readMinor(key: String): Long =
        prefs.getString(key, null)?.let { parseMinor(it) } ?: 0L

    private fun parseMinor(raw: String): Long =
        runCatching { Money.fromYuan(raw).minor }.getOrDefault(0L)

    private fun writeMinor(key: String, minor: Long) {
        if (minor <= 0) prefs.edit { remove(key) }
        else prefs.edit { putString(key, formatYuan(minor)) }
    }

    /** 以分为单位转「元」字符串（保留两位小数），供 Money.fromYuan 读取。 */
    private fun formatYuan(minor: Long): String =
        "${minor / 100}.${(minor % 100).toString().padStart(2, '0')}"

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
        const val KEY_BUDGET_PREFIX = "budget_month_"
        const val KEY_CAT_PREFIX = "budget_cat_"
    }
}
