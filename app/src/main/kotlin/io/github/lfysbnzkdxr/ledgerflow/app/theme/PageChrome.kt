package io.github.lfysbnzkdxr.ledgerflow.app.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar

/**
 * Shared compact top bar for every main/drill-down page.
 *
 * KernelSU has no application-level top bar: each pager page owns its own `Scaffold(topBar = …)`,
 * so the chrome physically slides in with its page during a horizontal swipe. We mirror that by
 * having every screen call [PageScaffold] itself instead of a single global top bar.
 *
 * Bottom inset (floating bar height) is NOT a parameter: it is injected by the root `Scaffold`
 * through [pageInsets] and consumed here. `Scaffold` already measures the injected padding into
 * `innerPadding` — we must not add it again; we only add the bill-tab FAB clearance.
 */
@Composable
fun PageScaffold(
    title: String,
    colors: SkinColorTokens = skinColors(),
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val outerInsets = pageInsets()
    val extraFabClearance = fabClearance()
    Scaffold(
        containerColor = colors.background,
        topBar = {
            // SmallTopAppBar 是 Miuix 的紧凑顶栏；顶层 TopAppBar 默认带可展开大标题，
            // 会额外预留 ~50dp 的不可见空间，导致记录/设置页内容被推到折叠线以下。
            SmallTopAppBar(
                title = title,
                color = colors.background,
                titleColor = colors.onBackground,
                navigationIcon = navigationIcon,
                actions = actions,
            )
        },
        // 保留 Miuix 默认的 displayCutout（刘海屏），只限制在有内容的四边。
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
        ),
        content = { innerPadding ->
            val layoutDirection = LocalLayoutDirection.current
            val merged = remember(innerPadding, outerInsets, extraFabClearance, layoutDirection) {
                mergePagePadding(innerPadding, outerInsets, extraFabClearance, layoutDirection)
            }
            content(merged)
        },
    )
}

/**
 * 纯函数：合并 Scaffold 测量到的内边距与注入的底栏/FAB 留白。
 *
 * 抽取出来是为了让「FAB 不遮挡列表最后一行」「下钻页不被导航栏遮挡」可被 JVM 单测锁定，
 * 而不需要启动 Compose UI 测试环境。
 */
internal fun mergePagePadding(
    inner: PaddingValues,
    outer: PaddingValues,
    fabClearance: Dp,
    layoutDirection: LayoutDirection,
): PaddingValues {
    // PageInsets 由根部 Scaffold 测量后经 CompositionLocal 下发，不在 Scaffold 的
    // contentWindowInsets 里，innerPadding 不包含悬浮底栏高度 —— 必须显式取用。
    // 主页面：注入的底栏高度优先；下钻页（注入为 0）：回退到系统栏底部内边距。
    val floatingBarBottom = outer.calculateBottomPadding()
    val bottom = (
        if (floatingBarBottom > 0.dp) floatingBarBottom else inner.calculateBottomPadding()
        ) + fabClearance
    return PaddingValues(
        top = inner.calculateTopPadding(),
        bottom = bottom,
        // 注意：这里必须按 Ltr 读取原始 start/end 字段再原样写回。
        // 若按当前方向读取再写回 start/end，RTL 下会发生二次交换，左右内边距反转。
        start = inner.calculateStartPadding(LayoutDirection.Ltr),
        end = inner.calculateEndPadding(LayoutDirection.Ltr),
    )
}
