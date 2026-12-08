// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package io.github.lfysbnzkdxr.ledgerflow.app.theme.glass

import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.shader.isRenderEffectSupported
import io.github.lfysbnzkdxr.ledgerflow.app.theme.skinColors

/**
 * Creates the backdrop used by [FloatingBottomBar], guarded for minSdk 33.
 *
 * The liquid-glass pipeline requires RenderEffect (API 31+) and RuntimeShader (API 33+).
 * minSdk is 33 so the runtime guards are only a defensive fallback.
 *
 * The returned [LayerBackdrop] must be attached to the content container via
 * `Modifier.layerBackdrop(this)` by the caller (usually at the app root), otherwise the
 * sampled background is empty.
 */
@Composable
fun rememberLiquidGlassBackdrop(enabled: Boolean = true): LayerBackdrop? {
    if (!enabled || !isRenderEffectSupported() || !isRuntimeShaderSupported()) return null
    // Paint the same background token used by PageScaffold's containerColor, so the glass
    // samples the page color instead of a transparent/empty layer (which reads as dark charcoal).
    val baseColor = skinColors().background
    return rememberLayerBackdrop {
        drawRect(baseColor)
        drawContent()
    }
}
