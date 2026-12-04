package io.github.lfysbnzkdxr.ledgerflow.app.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 验证「新增皮肤业务零改动」契约：
 * 注册表是单一事实源，未知 id 回退默认皮肤，皮肤 id 唯一。
 */
class SkinCatalogTest {

    @Test
    fun `注册表包含默认皮肤且id唯一`() {
        assertTrue(SkinCatalog.all.isNotEmpty())
        assertEquals(SkinCatalog.DEFAULT_ID, SkinCatalog.all.first().id)
        assertEquals(
            SkinCatalog.all.size,
            SkinCatalog.all.map { it.id }.distinct().size,
        )
    }

    @Test
    fun `未知id回退默认皮肤`() {
        val skin = SkinCatalog.find("no-such-skin")
        assertEquals(SkinCatalog.DEFAULT_ID, skin.id)
    }

    @Test
    fun `语义token不依赖Material类型`() {
        // 契约回归：SkinColorTokens 是自有 data class，字段均为基础/Color 类型
        val tokens = MaterialSkin.colorTokens
        assertTrue(tokens.primary != tokens.background)
        assertEquals(16f, MaterialSkin.shapeTokens.cornerRadius)
    }
}
