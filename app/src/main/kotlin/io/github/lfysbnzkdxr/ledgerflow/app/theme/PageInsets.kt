package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 页面内容内边距，由根部唯一的 Scaffold 统一下发。
 *
 * 存在的理由：底栏是悬浮胶囊，其真实高度只有 Scaffold 测量后才知道。旧做法是把这个高度
 * 作为参数一路手工传给每个页面，每加一页就要记得再消费一次，漏一次就会被底栏遮住内容。
 * 改成 CompositionLocal 后，「有没有消费内边距」不再依赖开发者记性。
 *
 * [padding] 已包含底栏高度 + 系统栏内边距；页面**不应**再额外叠加 bottom 方向的内边距。
 */
data class PageInsets(
    val padding: PaddingValues = PaddingValues(),
    /**
     * 首页「记一笔」FAB 需要独占的额外底部空间。
     *
     * FAB 悬浮在底栏上方，只出现在账单页；账单列表最后几行若不额外让开这段距离，
     * 就会被 FAB 盖住。其它页面此值为 0，无需关心。
     */
    val fabClearance: Dp = 0.dp,
)

val LocalPageInsets: ProvidableCompositionLocal<PageInsets> =
    compositionLocalOf { PageInsets() }

/**
 * 注入页面内边距。只应在根部 Scaffold 的内容槽里调用一次。
 */
@Composable
fun ProvidePageInsets(
    padding: PaddingValues,
    fabClearance: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val insets = remember(padding, fabClearance) { PageInsets(padding, fabClearance) }
    CompositionLocalProvider(LocalPageInsets provides insets, content = content)
}

/** 读取当前页面内边距；未注入时返回零内边距（便于预览与单测）。 */
@Composable
fun pageInsets(): PaddingValues = LocalPageInsets.current.padding

/** 读取 FAB 需要额外让开的底部空间；非账单页为 0。 */
@Composable
fun fabClearance(): Dp = LocalPageInsets.current.fabClearance
