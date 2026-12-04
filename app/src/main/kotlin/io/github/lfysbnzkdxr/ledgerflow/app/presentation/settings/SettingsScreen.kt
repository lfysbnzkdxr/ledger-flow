package io.github.lfysbnzkdxr.ledgerflow.app.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lfysbnzkdxr.ledgerflow.app.di.AppContainer
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors

/**
 * 设置页（P0）：
 * - 生物识别加锁开关（默认关闭，仅作 UI 门禁，不影响 SQLCipher 加密）
 * - 账户管理入口（从底部导航移入，作为二级页面）
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenAccounts: () -> Unit,
    biometricAvailable: Boolean,
) {
    val colors = skinColors()
    val lockEnabled by container.settingsStore.biometricLockEnabled.collectAsState()

    Column(Modifier.fillMaxSize().background(colors.background).padding(16.dp)) {
        Text("设置", color = colors.onBackground, fontSize = 20.sp, fontWeight = FontWeight.Bold)

        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 20.dp)
                .clickable(enabled = biometricAvailable) {
                    container.settingsStore.setBiometricLockEnabled(!lockEnabled)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("生物识别加锁", color = colors.onBackground, fontWeight = FontWeight.Bold)
                Text(
                    if (biometricAvailable) {
                        "开启后冷启动/后台返回需验证生物特征（数据始终加密）"
                    } else {
                        "本机不支持或未录入生物特征"
                    },
                    color = colors.onBackground,
                    fontSize = 12.sp,
                )
            }
            Switch(
                checked = lockEnabled,
                onCheckedChange = { container.settingsStore.setBiometricLockEnabled(it) },
                enabled = biometricAvailable,
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenAccounts)
                .padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("账户管理", color = colors.onBackground, fontWeight = FontWeight.Bold)
            Text("›", color = colors.onBackground, fontSize = 22.sp)
        }
    }
}
