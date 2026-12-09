package io.github.lfysbnzkdxr.ledgerflow.app.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lfysbnzkdxr.ledgerflow.app.data.repository.ThemeMode
import io.github.lfysbnzkdxr.ledgerflow.app.navigation.MainTab
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixArrowRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCard
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixCardRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSectionTitle
import io.github.lfysbnzkdxr.ledgerflow.app.theme.MiuixSwitchRow
import io.github.lfysbnzkdxr.ledgerflow.app.theme.PageScaffold
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Text

/**
 * 设置页（Miuix 风格）：
 * - 生物识别加锁开关（默认关闭，仅 UI 门禁，不影响 SQLCipher 加密）
 * - 主题模式：跟随系统 / 浅色 / 深色
 * - 账户管理入口（二级页面）
 */
@Composable
fun SettingsScreen(
    onOpenAccounts: () -> Unit,
    onOpenBudget: () -> Unit,
    biometricAvailable: Boolean,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val c = skinColors()
    val lockEnabled by viewModel.biometricLockEnabled.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val budgetMinor by viewModel.monthlyBudget.collectAsStateWithLifecycle()

    PageScaffold(title = MainTab.Settings.title, colors = c) { innerPadding ->
        // 必须可滚动：大字号或小屏时三组设置会超过一屏，无滚动会直接裁掉「账户管理」。
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding(),
                ),
        ) {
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
                onCheckedChange = viewModel::setBiometricLockEnabled,
            )
        }

        MiuixSectionTitle("主题")
        MiuixCard {
            listOf(
                ThemeMode.SYSTEM to "跟随系统",
                ThemeMode.LIGHT to "浅色",
                ThemeMode.DARK to "深色",
            ).forEach { (mode, label) ->
                MiuixCardRow(modifier = Modifier.clickable { viewModel.setThemeMode(mode) }) {
                    Text(label, color = c.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    RadioButton(
                        selected = themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                    )
                }
            }
        }

        MiuixSectionTitle("预算")
        MiuixCard {
            MiuixCardRow(modifier = Modifier.clickable { onOpenBudget() }) {
                Column(Modifier.weight(1f)) {
                    Text("预算管理", color = c.onSurface, fontSize = 16.sp)
                    Text(
                        if (budgetMinor > 0) "本月预算 ¥${Money(budgetMinor)}" else "本月预算未设置",
                        color = c.secondaryText,
                        fontSize = 12.sp,
                    )
                }
                Text("›", color = c.secondaryText, fontSize = 26.sp)
            }
        }

        MiuixSectionTitle("账户")
        MiuixCard {
            MiuixArrowRow(title = "账户管理", onClick = onOpenAccounts)
        }
    }
    }
}
