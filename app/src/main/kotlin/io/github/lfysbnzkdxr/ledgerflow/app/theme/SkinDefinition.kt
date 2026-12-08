package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * 皮肤（Skin）抽象：把「视觉风格」与「业务 UI」彻底解耦。
 *
 * 设计契约（P0 重构后）：
 * 1. 接口【不暴露任何 Material3 具体类型】——皮肤 ≠ Material 换色。
 *    Miuix / 液态玻璃 / 任意主题都可通过实现本接口接入。
 * 2. 每个皮肤自行安装主题（[Theme]），SkinHost 不硬编码任何具体主题。
 *    => 新增皮肤只需实现接口 + 注册，业务零改动。
 * 3. 高级效果（模糊/玻璃）通过 [EffectSurface] SPI 由皮肤渲染；
 *    业务只声明「我要什么效果」，不写具体实现，也不写 if 分支。
 */
interface SkinDefinition {
    val id: String
    val displayName: String

    /** 该皮肤支持的效果；不支持时由 EffectSurface 内部降级，业务无感。 */
    val supportedEffects: Set<SurfaceEffect>

    /**
     * 由皮肤安装自己的主题树。
     * 每个皮肤自行安装自己的主题（如 MiuixSkin 安装 MiuixTheme）。
     * SkinHost 只调用此方法，不感知任何具体主题实现。
     */
    @Composable
    fun Theme(dark: Boolean, content: @Composable () -> Unit)

    /**
     * 效果渲染 SPI：皮肤决定如何实现模糊/玻璃/降级。
     * 业务组件用 [SkinEffectSurface] 调用它，不直接触碰本方法。
     */
    @Composable
    fun EffectSurface(
        effect: SurfaceEffect,
        modifier: Modifier,
        content: @Composable () -> Unit,
    )

    /** 语义 token：业务组件只读这些自有类型，不依赖任何 UI 主题库。 */
    val colorTokens: SkinColorTokens

    /**
     * 按明暗取语义颜色。默认实现返回 [colorTokens]，
     * 支持明暗的皮肤应覆写此方法。
     */
    @Composable
    fun colorTokens(dark: Boolean): SkinColorTokens = colorTokens

    val shapeTokens: SkinShapeTokens
    val typeTokens: SkinTypeTokens
    val tokens: SkinTokens
        @Composable get
}

/** 效果能力标记——业务只声明需求，实现由皮肤负责。 */
enum class SurfaceEffect { BLUR, LIQUID_GLASS }

/** 语义颜色 token（皮肤自有类型，与 Material3 解耦）。 */
data class SkinColorTokens(
    val primary: Color,
    val onPrimary: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val outline: Color,
    /** 次要文字 / 分组标题（Miuix: onBackgroundVariant / #8C93B0）。 */
    val secondaryText: Color = onBackground,
    /** 分组卡片底色（Miuix: surfaceContainer，浅色白、深色 #242424）。 */
    val card: Color = surface,
    /** 未选中胶囊/开关轨道（Miuix: secondaryVariant / #F0F0F0）。 */
    val track: Color = outline,
    /** 主色禁用态（Miuix: disabledPrimary / #C2D9FF）。 */
    val disabledPrimary: Color = primary,
    /** 支出/负债警示色（Miuix: error）。 */
    val expenseTint: Color = primary,
)

/** 语义形状 token。 */
data class SkinShapeTokens(val cornerRadius: Float)

/** 语义排版 token（仅字号/字重语义，不绑定 Material Typography）。 */
data class SkinTypeTokens(val titleSp: Float, val bodySp: Float, val captionSp: Float)

/** 扩展 token：皮肤专属值通过 [extra] 提供，避免新增字段改公共契约。 */
data class SkinTokens(
    val surfaceOverlay: Color,
    val cardElevation: Float,
    val cornerRadius: Float,
    val extra: Map<String, Any> = emptyMap(),
)
