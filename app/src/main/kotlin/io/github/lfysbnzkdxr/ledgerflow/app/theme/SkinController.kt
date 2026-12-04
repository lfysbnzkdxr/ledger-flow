package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/**
 * 全局皮肤切换的唯一入口。
 * 业务页面通过 LocalSkin 读取语义 token；SkinHost 只注入皮肤并委托其安装主题。
 */
val LocalSkin = compositionLocalOf<SkinDefinition> {
    error("LocalSkin 未在 SkinHost 中提供")
}

/** 当前是否深色模式；业务调用 skinColors() 时默认取此值。 */
val LocalDarkMode = compositionLocalOf { false }

/**
 * 皮肤宿主：注入当前皮肤，并把主题安装【委托给皮肤自己】。
 * 切换皮肤 = 替换 skin 实例，整棵 UI 树自动重组；SkinHost 不含任何具体主题代码。
 */
@Composable
fun SkinHost(
    skin: SkinDefinition = SkinCatalog.find(SkinCatalog.DEFAULT_ID),
    darkMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalSkin provides skin, LocalDarkMode provides darkMode) {
        skin.Theme(dark = darkMode, content = content)
    }
}

/**
 * 业务组件声明效果需求的唯一入口。
 * 支持与否、如何实现、如何降级全部由皮肤内部决定，业务不写 if 分支。
 */
@Composable
fun SkinEffectSurface(
    effect: SurfaceEffect,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    LocalSkin.current.EffectSurface(effect = effect, modifier = modifier, content = content)
}

/** 读取当前皮肤的语义颜色（默认按当前明暗模式）。 */
@Composable
fun skinColors(dark: Boolean = LocalDarkMode.current): SkinColorTokens = LocalSkin.current.colorTokens(dark)
