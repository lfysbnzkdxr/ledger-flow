package io.github.lfysbnzkdxr.ledgerflow.app.data.seed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 纯 JVM 单测：内置兜底目录的引用完整性契约。
 * 不依赖 Android/assets，确保回退数据本身始终自洽。
 */
class DefaultCatalogTest {

    private val catalog = DefaultCatalog.DEFAULT

    @Test
    fun `账户key唯一`() {
        assertTrue(catalog.accounts.isNotEmpty())
        assertEquals(
            catalog.accounts.size,
            catalog.accounts.map { it.accountKey }.distinct().size,
        )
    }

    @Test
    fun `工具引用的accountKey都存在`() {
        val accountKeys = catalog.accounts.map { it.accountKey }.toSet()
        assertTrue(catalog.tools.isNotEmpty())
        catalog.tools.forEach { tool ->
            assertTrue(
                "Unknown accountKey '${tool.accountKey}' referenced by tool '${tool.toolKey}'",
                tool.accountKey in accountKeys,
            )
        }
    }

    @Test
    fun `关联引用的channelKey和toolKey都存在`() {
        val channelKeys = catalog.channels.map { it.channelKey }.toSet()
        val toolKeys = catalog.tools.map { it.toolKey }.toSet()
        assertTrue(catalog.linkages.isNotEmpty())
        catalog.linkages.forEach { link ->
            assertTrue(
                "Unknown channelKey '${link.channelKey}'",
                link.channelKey in channelKeys,
            )
            assertTrue(
                "Unknown toolKey '${link.toolKey}'",
                link.toolKey in toolKeys,
            )
        }
    }

    @Test
    fun `分类type合法`() {
        assertTrue(catalog.categories.isNotEmpty())
        catalog.categories.forEach { category ->
            assertTrue(
                "Illegal category type '${category.type}'",
                category.type in setOf("EXPENSE", "INCOME"),
            )
        }
    }

    @Test
    fun `内置目录业务键唯一且validate通过`() {
        catalog.validate() // 包含账户名+分组、渠道名+类型、工具名+账户、关联、分类名+类型的唯一性
        assertEquals(
            catalog.accounts.size,
            catalog.accounts.map { "${it.name}|${it.groupCode}" }.distinct().size,
        )
        assertEquals(
            catalog.channels.size,
            catalog.channels.map { "${it.name}|${it.kind}" }.distinct().size,
        )
        assertEquals(
            catalog.tools.size,
            catalog.tools.map { "${it.name}|${it.accountKey}" }.distinct().size,
        )
        assertEquals(
            catalog.categories.size,
            catalog.categories.map { "${it.name}|${it.type}" }.distinct().size,
        )
    }

    @Test
    fun `validate拒绝重复业务键`() {
        val dupAccount = catalog.copy(
            accounts = catalog.accounts + catalog.accounts.first().copy(accountKey = "DUPLICATE_KEY"),
        )
        assertRejected(dupAccount, "account name+groupCode")

        val dupChannel = catalog.copy(
            channels = catalog.channels + catalog.channels.first().copy(channelKey = "DUPLICATE_KEY"),
        )
        assertRejected(dupChannel, "channel name+kind")

        val dupTool = catalog.copy(
            tools = catalog.tools + catalog.tools.first().copy(toolKey = "DUPLICATE_KEY"),
        )
        assertRejected(dupTool, "tool name+accountKey")

        val dupCategory = catalog.copy(categories = catalog.categories + catalog.categories.first())
        assertRejected(dupCategory, "category name+type")

        // 关联的唯一性由 channelKey+toolKey 表达；整行重复时库表自身也不允许（复合主键）。
        val dupLink = catalog.copy(
            linkages = catalog.linkages + catalog.linkages.first().copy(isDefault = !catalog.linkages.first().isDefault),
        )
        assertRejected(dupLink, "linkage channelKey+toolKey")
    }

    private fun assertRejected(candidate: DefaultCatalog, expectedLabel: String) {
        try {
            candidate.validate()
            fail("Expected validate() to reject duplicate $expectedLabel")
        } catch (e: IllegalArgumentException) {
            assertTrue(
                "Unexpected message: ${e.message}",
                e.message?.contains(expectedLabel) == true,
            )
        }
    }
}
