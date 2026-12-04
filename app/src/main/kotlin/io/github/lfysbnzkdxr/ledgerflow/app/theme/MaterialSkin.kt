package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * 首版默认皮肤：Material 3。
 * Material3 的具体类型被【完全封装在本文件内部】，不泄漏到 SkinDefinition 契约。
 * 新增 Miuix / 液态玻璃皮肤时只需实现 SkinDefinition，业务代码零改动。
 */
object MaterialSkin : SkinDefinition {
    override val id: String = "material3"
    override val displayName: String = "默认"
    override val supportedEffects: Set<SurfaceEffect> = emptySet() // 首版不实现模糊/玻璃

    private val lightColors: ColorScheme = lightColorScheme(
        primary = Color(0xFF2E7D32), onPrimary = Color.White,
        surface = Color(0xFFFFFFFF), background = Color(0xFFFFFFFF),
    )
    private val darkColors: ColorScheme = darkColorScheme(
        primary = Color(0xFF81C784), onPrimary = Color.Black,
        surface = Color(0xFF121212), background = Color(0xFF121212),
    )
    private val typography = Typography()
    private val shapes = Shapes()

    // 语义 token 自有定义，不再从环境 MaterialTheme 读取（消除循环依赖）
    private val lightTokens = SkinColorTokens(
        primary = Color(0xFF2E7D32), onPrimary = Color.White,
        background = Color(0xFFFFFFFF), onBackground = Color(0xFF1B1B1B),
        surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1B1B1B),
        outline = Color(0xFF9E9E9E),
    )
    private val darkTokens = SkinColorTokens(
        primary = Color(0xFF81C784), onPrimary = Color.Black,
        background = Color(0xFF121212), onBackground = Color(0xFFE0E0E0),
        surface = Color(0xFF1E1E1E), onSurface = Color(0xFFE0E0E0),
        outline = Color(0xFF616161),
    )

    @Composable
    override fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        MaterialTheme(
            colorScheme = if (dark) darkColors else lightColors,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }

    @Composable
    override fun EffectSurface(
        effect: SurfaceEffect,
        modifier: Modifier,
        content: @Composable () -> Unit,
    ) {
        // 不支持的效果自动降级为普通 surface，业务无需写 if 分支
        Box(modifier.background(MaterialTheme.colorScheme.surface)) { content() }
    }

    override val colorTokens: SkinColorTokens
        get() = lightTokens // 语义 token 的 dark 选择由 colorTokensFor(dark) 提供

    @Composable
    override fun colorTokens(dark: Boolean): SkinColorTokens = colorTokensFor(dark)

    override val shapeTokens: SkinShapeTokens = SkinShapeTokens(cornerRadius = 16f)
    override val typeTokens: SkinTypeTokens = SkinTypeTokens(20f, 14f, 12f)

    override val tokens: SkinTokens
        @Composable get() = SkinTokens(
            surfaceOverlay = Color.Transparent,
            cardElevation = 2f,
            cornerRadius = shapeTokens.cornerRadius,
        )

    /** 供 LocalSkin 使用者按明暗取语义色。 */
    fun colorTokensFor(dark: Boolean): SkinColorTokens = if (dark) darkTokens else lightTokens
}
