package io.github.lfysbnzkdxr.ledgerflow.app.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.ThemeMode
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixArrowRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSectionTitle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSwitchRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors

/**
 * 设置页（Miuix 风格）：
 * - 生物识别加锁开关（默认关闭，仅 UI 门禁，不影响 SQLCipher 加密）
 * - 主题模式：跟随系统 / 浅色 / 深色
 * - 账户管理入口（二级页面）
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenAccounts: () -> Unit,
    biometricAvailable: Boolean,
) {
    val c = skinColors()
    val lockEnabled by container.settingsStore.biometricLockEnabled.collectAsState()
    val themeMode by container.settingsStore.themeMode.collectAsState()

    Column(Modifier.fillMaxSize().background(c.background).padding(horizontal = 16.dp)) {
        Text(
            "设置",
            color = c.onBackground,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 20.dp),
        )

        MiuixSectionTitle("安全")
        MiuixCard {
            MiuixSwitchRow(
                title = "生物识别加锁",
                summary = if (biometricAvailable) {
                    "开启后冷启动/后台返回需验证生物特征（数据始终加密）"
                } else {
                    "本机不支持或未录入生物特征"
                },
                checked = lockEnabled,
                enabled = biometricAvailable,
                onCheckedChange = { container.settingsStore.setBiometricLockEnabled(it) },
            )
        }

        MiuixSectionTitle("主题")
        MiuixCard {
            listOf(
                ThemeMode.SYSTEM to "跟随系统",
                ThemeMode.LIGHT to "浅色",
                ThemeMode.DARK to "深色",
            ).forEach { (mode, label) ->
                MiuixCardRow(modifier = Modifier.clickable { container.settingsStore.setThemeMode(mode) }) {
                    Text(label, color = c.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    RadioButton(
                        selected = themeMode == mode,
                        onClick = { container.settingsStore.setThemeMode(mode) },
                    )
                }
            }
        }

        MiuixSectionTitle("账户")
        MiuixCard {
            MiuixArrowRow(title = "账户管理", onClick = onOpenAccounts)
        }
    }
}
