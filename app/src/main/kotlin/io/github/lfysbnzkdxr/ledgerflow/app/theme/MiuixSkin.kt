package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * Miuix 皮肤：全局使用官方 Miuix 主题，LocalIndication 也由 MiuixTheme 提供。
 *
 * 语义 token **全部从 Miuix 官方配色派生**，不再本地复制一份色值：
 * 这样官方配色若调整，我们的页面会自动跟随，不会出现「两处各写一遍 #F7F7F7」的漂移。
 *
 * 映射说明（与 Miuix 官方 `lightColorScheme()` / `darkColorScheme()` 默认值一一对应）：
 * - `background` ← `surface`：本应用的「页面底色」取 Miuix 的 surface（#F7F7F7 / #000000），
 *   而不是 Miuix 的 background（白 / #242424）。这是既定视觉口径。
 * - `card` ← `surfaceContainer`：分组卡片底色。
 * - `secondaryText` ← `onBackgroundVariant`：次要文字。
 * - `track` ← `secondaryVariant`：未选中胶囊/开关轨道。
 */
object MiuixSkin : SkinDefinition {
    override val id: String = "miuix"
    override val displayName: String = "Miuix"
    override val supportedEffects: Set<SurfaceEffect> = emptySet()

    /**
     * 非组合环境的只读视图：同样取自官方配色（`lightColorScheme()` 默认值），
     * 因此与 [colorTokens] 组合版本保持同一事实源，不额外维护色值常量。
     */
    override val colorTokens: SkinColorTokens
        get() = lightColorScheme().toTokens(dark = false)

    @Composable
    override fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        // 官方 Miuix 主题：悬浮弹窗/遮罩/组件都从这里取色。
        MiuixTheme(
            controller = ThemeController(
                colorSchemeMode = if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light,
                isDark = dark,
                // keyColor 只影响 Monet 动态取色模式；此处固定 Light/Dark 时官方直接用默认配色。
                keyColor = if (dark) PrimaryDark else Primary,
            ),
        ) {
            content()
        }
    }

    @Composable
    override fun EffectSurface(effect: SurfaceEffect, modifier: Modifier, content: @Composable () -> Unit) {
        androidx.compose.foundation.layout.Box(modifier.background(colorTokens(dark = LocalDarkMode.current).card)) { content() }
    }

    /** 组合环境：直接读当前已安装的 Miuix 配色，是运行时唯一事实源。 */
    @Composable
    override fun colorTokens(dark: Boolean): SkinColorTokens =
        MiuixTheme.colorScheme.toTokens(dark = dark)

    override val shapeTokens: SkinShapeTokens = SkinShapeTokens(cornerRadius = 16f)
    override val typeTokens: SkinTypeTokens = SkinTypeTokens(30f, 16f, 13f)

    override val tokens: SkinTokens
        @Composable get() = SkinTokens(
            surfaceOverlay = Color.Transparent,
            cardElevation = 0f,
            cornerRadius = shapeTokens.cornerRadius,
        )
}

/** 把 Miuix 官方配色映射为应用语义 token（见 [MiuixSkin] 的映射说明）。 */
internal fun Colors.toTokens(dark: Boolean): SkinColorTokens = SkinColorTokens(
    primary = primary,
    onPrimary = onPrimary,
    background = surface,
    onBackground = onBackground,
    // 旧口径：浅色 #F0F0F0 / 深色 #242424，分别对应官方 secondaryVariant / surfaceContainer。
    surface = if (dark) surfaceContainer else secondaryVariant,
    onSurface = onSurface,
    outline = outline,
    secondaryText = onBackgroundVariant,
    card = surfaceContainer,
    track = secondaryVariant,
    disabledPrimary = disabledPrimary,
    expenseTint = error,
)

/** 官方 Miuix 默认主色（仅用于 ThemeController.keyColor 的 Monet 取色种子）。 */
private val Primary = Color(0xFF3482FF)
private val PrimaryDark = Color(0xFF277AF7)

/** Miuix 的圆角：卡片 16dp，按钮/条目胶囊 28dp。统一放这里避免各页硬编码。 */
object MiuixShape {
    val Card = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(28.dp)
    val Small = RoundedCornerShape(12.dp)
}
