package io.github.lfysbnzkdxr.ledgerflow.app.theme

/**
 * 皮肤目录：皮肤注册表（单一事实源）。
 * 新增皮肤只需在此注册一行 + 实现 SkinDefinition；业务代码完全无感。
 */
object SkinCatalog {
    val all: List<SkinDefinition> = listOf(
        MaterialSkin,
        // 后续：MiuixSkin, LiquidGlassSkin, ...（各自实现 SkinDefinition）
    )

    fun find(id: String): SkinDefinition = all.firstOrNull { it.id == id } ?: MaterialSkin

    const val DEFAULT_ID = "material3"
}
