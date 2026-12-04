package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Miuix 风格皮肤（仿 compose-miuix-ui/miuix，不引入其依赖）。
 *
 * 视觉取自官方配色：主色 #3482FF、浅灰底、白色圆角分组卡片、胶囊按钮/导航。
 * Material3 具体类型仍被封装在本文件内部，不泄漏到 SkinDefinition 契约。
 */
object MiuixSkin : SkinDefinition {
    override val id: String = "miuix"
    override val displayName: String = "Miuix"
    override val supportedEffects: Set<SurfaceEffect> = emptySet()

    private val lightColors = lightColorScheme(
        primary = Primary, onPrimary = Color.White,
        surface = SurfaceLight, background = BackgroundLight,
    )
    private val darkColors = darkColorScheme(
        primary = PrimaryDark, onPrimary = Color.White,
        surface = SurfaceDark, background = BackgroundDark,
    )

    private val lightTokens = SkinColorTokens(
        primary = Primary, onPrimary = Color.White,
        background = BackgroundLight, onBackground = Color(0xFF000000),
        surface = SurfaceLight, onSurface = Color(0xFF000000),
        outline = Color(0xFFD9D9D9),
        secondaryText = Color(0xFF8C93B0),
        card = Color.White,
        track = Color(0xFFF0F0F0),
        disabledPrimary = Color(0xFFC2D9FF),
    )
    private val darkTokens = SkinColorTokens(
        primary = PrimaryDark, onPrimary = Color.White,
        background = BackgroundDark, onBackground = Color(0xE6FFFFFF),
        surface = SurfaceDark, onSurface = Color(0xFFF2F2F2),
        outline = Color(0xFF404040),
        secondaryText = Color(0xFF787E96),
        card = Color(0xFF242424),
        track = Color(0xFF434343),
        disabledPrimary = Color(0xFF253E64),
    )

    @Composable
    override fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        MaterialTheme(
            colorScheme = if (dark) darkColors else lightColors,
            content = content,
        )
    }

    @Composable
    override fun EffectSurface(effect: SurfaceEffect, modifier: Modifier, content: @Composable () -> Unit) {
        androidx.compose.foundation.layout.Box(modifier.background(cardColor())) { content() }
    }

    override val colorTokens: SkinColorTokens get() = lightTokens

    @Composable
    override fun colorTokens(dark: Boolean): SkinColorTokens = if (dark) darkTokens else lightTokens

    override val shapeTokens: SkinShapeTokens = SkinShapeTokens(cornerRadius = 16f)
    override val typeTokens: SkinTypeTokens = SkinTypeTokens(30f, 16f, 13f)

    override val tokens: SkinTokens
        @Composable get() = SkinTokens(
            surfaceOverlay = Color.Transparent,
            cardElevation = 0f,
            cornerRadius = shapeTokens.cornerRadius,
        )

    @Composable
    private fun cardColor(): Color = colorTokens(LocalDarkMode.current).card

}

private val Primary = Color(0xFF3482FF)
private val PrimaryDark = Color(0xFF277AF7)
private val BackgroundLight = Color(0xFFF7F7F7)
private val BackgroundDark = Color(0xFF000000)
private val SurfaceLight = Color(0xFFF0F0F0)
private val SurfaceDark = Color(0xFF242424)

/** Miuix 的圆角：卡片 16dp，按钮/条目胶囊 28dp。统一放这里避免各页硬编码。 */
object MiuixShape {
    val Card = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(28.dp)
    val Small = RoundedCornerShape(12.dp)
}
