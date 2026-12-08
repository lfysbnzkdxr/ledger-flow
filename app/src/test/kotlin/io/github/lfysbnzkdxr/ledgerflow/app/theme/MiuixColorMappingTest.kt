package io.github.lfysbnzkdxr.ledgerflow.app.theme

import org.junit.Assert.assertEquals
import org.junit.Test
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 主题映射契约测试。
 *
 * 断言的是「语义 token ← Miuix 官方配色」的映射关系，而不是硬编码色值：
 * Miuix 升级时若调整默认色板，映射关系仍然成立，测试不应因此失败。
 */
class MiuixColorMappingTest {

    @Test
    fun `浅色 token 映射关系正确`() {
        val scheme = lightColorScheme()
        val tokens = scheme.toTokens(dark = false)
        assertEquals(scheme.primary, tokens.primary)
        assertEquals(scheme.onPrimary, tokens.onPrimary)
        assertEquals(scheme.surface, tokens.background)
        assertEquals(scheme.onBackground, tokens.onBackground)
        assertEquals(scheme.secondaryVariant, tokens.surface)
        assertEquals(scheme.onSurface, tokens.onSurface)
        assertEquals(scheme.outline, tokens.outline)
        assertEquals(scheme.onBackgroundVariant, tokens.secondaryText)
        assertEquals(scheme.surfaceContainer, tokens.card)
        assertEquals(scheme.secondaryVariant, tokens.track)
        assertEquals(scheme.disabledPrimary, tokens.disabledPrimary)
        assertEquals(scheme.error, tokens.expenseTint)
    }

    @Test
    fun `深色 token 映射关系正确`() {
        val scheme = darkColorScheme()
        val tokens = scheme.toTokens(dark = true)
        assertEquals(scheme.surfaceContainer, tokens.surface)
        assertEquals(scheme.error, tokens.expenseTint)
    }

    @Test
    fun `非组合只读视图等价于浅色 token`() {
        assertEquals(lightColorScheme().toTokens(dark = false), MiuixSkin.colorTokens)
    }
}
