package io.github.lfysbnzkdxr.ledgerflow.app.presentation.settings

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 设置页滚动能力的结构性回归测试。
 *
 * 本环境无法运行 Robolectric/Compose UI 测试（android-all jar 需联网下载），
 * 因此用源码结构断言锁定「设置页必须有 verticalScroll」这一已修回归：
 * 大字号/小屏下缺少它会导致「账户管理」入口被裁掉且无法滚动到。
 */
class SettingsScrollStructureTest {

    @Test
    fun `设置页使用verticalScroll保证内容可滚动`() {
        val source = File("src/main/kotlin/io/github/lfysbnzkdxr/ledgerflow/app/presentation/settings/SettingsScreen.kt")
        assertTrue("测试工作目录应包含 app 模块", source.exists())
        val text = source.readText()
        assertTrue("设置页必须使用 verticalScroll，否则小屏下账户管理入口被裁掉", text.contains("verticalScroll("))
        assertTrue("必须提供 rememberScrollState", text.contains("rememberScrollState()"))
    }
}
