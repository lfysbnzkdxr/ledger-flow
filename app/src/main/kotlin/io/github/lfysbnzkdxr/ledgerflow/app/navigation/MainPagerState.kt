package io.github.lfysbnzkdxr.ledgerflow.app.navigation

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/**
 * 悬浮底栏选中态管理，对齐 KernelSU `MainPagerState`。
 *
 * 关键：程序化切页（springAnimateToPage）期间 [PagerState.currentPage] 会逐帧经过中间页。
 * 若底栏直接读 currentPage，药丸会先跳到中间页再跳到目标页（卡顿）。
 * 这里用 [selectedPage] 作为底栏唯一选中源；[isNavigating] 期间禁止 currentPage 回写。
 */
class MainPagerState(
    val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
    initialPage: Int = 0,
) {
    var selectedPage by mutableIntStateOf(initialPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var navJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        // 导航进行中即使目标等于 selectedPage 也要重启动画：
        // 上一次动画被取消时 selectedPage 可能已回退，早退会把 pager 卡在中间页。
        if (targetIndex == selectedPage && !isNavigating) return
        navJob?.cancel()
        selectedPage = targetIndex
        isNavigating = true
        navJob = coroutineScope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.springAnimateToPage(targetIndex)
            } finally {
                // 被新导航取消的旧 job 不得把 isNavigating 清掉，也不得纠错选中页。
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) {
                        selectedPage = pagerState.currentPage
                    }
                }
            }
        }
    }

    /** 手势滑动时同步底栏；程序化导航期间忽略 currentPage 的中间值。 */
    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            selectedPage = pagerState.currentPage
        }
    }
}

@Composable
fun rememberMainPagerState(
    pagerState: PagerState,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
): MainPagerState = remember(pagerState, coroutineScope) {
    // 刻意不在构造体里读 pagerState.currentPage：那是一次组合期快照读取，
    // 会把外层组合作用域登记成 currentPage 的读取方，导致每滑动一页整个导航宿主重组。
    // 初始选中态由 MainScreen 的 LaunchedEffect(currentPage) { syncPage() } 在首帧校正。
    MainPagerState(pagerState, coroutineScope, initialPage = 0)
}
