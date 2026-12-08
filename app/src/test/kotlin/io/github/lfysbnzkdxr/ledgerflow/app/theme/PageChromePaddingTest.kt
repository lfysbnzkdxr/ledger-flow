package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 页面内边距合并逻辑单测。
 *
 * 锁定两个曾出过问题的行为：
 * - 账单页的 FAB 额外留白必须计入内容底部 padding，否则最后几行被 FAB 遮挡；
 * - 下钻页无悬浮底栏时，回退到系统栏底部内边距，否则内容被导航栏遮挡。
 */
class PageChromePaddingTest {

    private val inner = PaddingValues(top = 56.dp, bottom = 16.dp, start = 16.dp, end = 16.dp)

    @Test
    fun `主页面底栏高度优先且叠加FAB留白`() {
        // 悬浮底栏高度（含系统导航栏）100dp；账单页 FAB 额外 76dp。
        val outer = PaddingValues(bottom = 100.dp)
        val merged = mergePagePadding(inner, outer, 76.dp, LayoutDirection.Ltr)

        assertEquals(56.dp, merged.calculateTopPadding())
        assertEquals(176.dp, merged.calculateBottomPadding())
        assertEquals(16.dp, merged.calculateStartPadding(LayoutDirection.Ltr))
        assertEquals(16.dp, merged.calculateEndPadding(LayoutDirection.Ltr))
    }

    @Test
    fun `非账单页底栏高度优先但不加FAB留白`() {
        val outer = PaddingValues(bottom = 100.dp)
        val merged = mergePagePadding(inner, outer, 0.dp, LayoutDirection.Ltr)
        assertEquals(100.dp, merged.calculateBottomPadding())
    }

    @Test
    fun `下钻页无悬浮底栏时回退到系统栏内边距`() {
        // outerInsets 为零时说明是下钻页，此时用 Scaffold 测得的 innerPadding 底部值。
        val merged = mergePagePadding(inner, PaddingValues(), 0.dp, LayoutDirection.Ltr)
        assertEquals(16.dp, merged.calculateBottomPadding())
    }

    @Test
    fun `RTL下左右内边距语义保持不变`() {
        // 合并前后用同一布局方向读取，start/end 必须保持一致——
        // 若实现按当前方向读取又写回 start/end，会发生二次交换导致左右反转。
        val asymmetric = PaddingValues(start = 8.dp, end = 24.dp)
        val merged = mergePagePadding(asymmetric, PaddingValues(), 0.dp, LayoutDirection.Rtl)
        assertEquals(
            asymmetric.calculateStartPadding(LayoutDirection.Rtl),
            merged.calculateStartPadding(LayoutDirection.Rtl),
        )
        assertEquals(
            asymmetric.calculateEndPadding(LayoutDirection.Rtl),
            merged.calculateEndPadding(LayoutDirection.Rtl),
        )
    }
}
