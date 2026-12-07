package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.Text

/**
 * Miuix 风格通用组件：分组卡片 / 分组标题 / 设置行。
 * 只依赖语义 token，皮肤可替换；这里用 Miuix 的具体几何但颜色全部来自当前皮肤。
 */

/** 白色（深色黑）圆角分组卡片。内边距为 0，与 Miuix CardDefaults.InsideMargin 一致。 */
@Composable
fun MiuixCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = skinColors()
    Column(
        modifier
            .fillMaxWidth()
            .clip(MiuixShape.Card)
            .background(c.card),
        content = content,
    )
}

/**
 * 卡片内一行。
 *
 * 与 Miuix 的 BasicComponent 一致：行本身不画分割线。需要分隔时由调用方在两行之间
 * 显式插入 [MiuixDivider]，避免最后一行下方多出一条线。
 */
@Composable
fun MiuixCardRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 对应 Miuix 的 HorizontalDivider：仅在调用方明确需要时插入。 */
@Composable
fun MiuixDivider(modifier: Modifier = Modifier) {
    val c = skinColors()
    Box(
        modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .padding(horizontal = 16.dp)
            .background(c.outline),
    )
}

/** 分组标题（小号灰蓝字，Miuix 风格）。 */
@Composable
fun MiuixSectionTitle(text: String, modifier: Modifier = Modifier) {
    val c = skinColors()
    Text(
        text,
        color = c.secondaryText,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp),
    )
}

/** 设置行：标题 + 副标题 + 开关。 */
@Composable
fun MiuixSwitchRow(
    title: String,
    summary: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = skinColors()
    MiuixCardRow(modifier = Modifier.clickable(enabled = enabled) { onCheckedChange(!checked) }) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (enabled) c.onSurface else c.secondaryText, fontSize = 16.sp)
            if (summary != null) {
                Text(summary, color = c.secondaryText, fontSize = 12.sp)
            }
        }
        MiuixSwitch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}

/** 设置行：标题 + 右箭头（下钻），整行可点。 */
@Composable
fun MiuixArrowRow(title: String, onClick: () -> Unit) {
    val c = skinColors()
    MiuixCardRow(modifier = Modifier.clickable(onClick = onClick)) {
        Text(title, color = c.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text("›", color = c.secondaryText, fontSize = 26.sp)
    }
}

/** Miuix 蓝色胶囊开关。 */
@Composable
fun MiuixSwitch(
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = skinColors()
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.switchColors(
            checkedThumbColor = Color.White,
            checkedTrackColor = c.primary,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = c.track,
            disabledCheckedThumbColor = Color.White,
            disabledCheckedTrackColor = c.disabledPrimary,
            disabledUncheckedThumbColor = Color.White,
            disabledUncheckedTrackColor = c.track,
        ),
    )
}

/** 分组标题下的留白隔断。 */
@Composable
fun MiuixSpacer(height: Int = 12) {
    Box(Modifier.fillMaxWidth().height(height.dp))
}
