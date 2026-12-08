package io.github.lfysbnzkdxr.ledgerflow.app.data.seed

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 种子账户完整性：9 个账户覆盖 4 资产 + 5 负债。
 * 校验 app/src/main/assets/default_catalog.json 真实资源（与运行时 loadCatalog 同一来源）,
 * 并确认资产与内置兜底目录 [DefaultCatalog.DEFAULT] 未发生漂移。
 */
class SeedCatalogCompletenessTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadAssetCatalog(): DefaultCatalog {
        val candidates = listOf(
            File("src/main/assets/default_catalog.json"),
            File("app/src/main/assets/default_catalog.json"),
        )
        candidates.firstOrNull { it.isFile }?.let { file ->
            return json.decodeFromString<DefaultCatalog>(file.readText()).also { it.validate() }
        }
        error("assets/default_catalog.json not found (looked in: ${candidates.joinToString()})")
    }

    @Test
    fun `JSON资产目录包含九个种子账户且validate通过`() {
        val catalog = loadAssetCatalog()
        val accounts = catalog.accounts
        assertEquals(9, accounts.size)
        assertEquals(4, accounts.count { it.type == "ASSET" })
        assertEquals(5, accounts.count { it.type == "LIABILITY" })

        val names = accounts.map { it.name }.toSet()
        listOf("支付宝", "微信", "储蓄卡", "现金", "花呗", "白条", "抖音月付", "美团月付", "信用卡")
            .forEach { assertTrue("缺少账户: $it", names.any { n -> n.contains(it) }) }

        // 资产文件与内置兜底目录保持一致（避免二者漂移导致预/回退行为不同）。
        assertEquals(DefaultCatalog.DEFAULT.accounts.map { it.accountKey }, accounts.map { it.accountKey })
        assertEquals(DefaultCatalog.DEFAULT.channels.map { it.channelKey }, catalog.channels.map { it.channelKey })
        assertEquals(DefaultCatalog.DEFAULT.tools.map { it.toolKey }, catalog.tools.map { it.toolKey })
        assertEquals(
            DefaultCatalog.DEFAULT.linkages.map { "${it.channelKey}|${it.toolKey}" },
            catalog.linkages.map { "${it.channelKey}|${it.toolKey}" },
        )
        assertEquals(DefaultCatalog.DEFAULT.categories.map { it.name }, catalog.categories.map { it.name })

        // 兜底目录也保持自洽
        DefaultCatalog.DEFAULT.validate()
    }
}
