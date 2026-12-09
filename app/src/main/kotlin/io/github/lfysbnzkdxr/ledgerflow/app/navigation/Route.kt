package io.github.lfysbnzkdxr.ledgerflow.app.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ListView
import top.yukonga.miuix.kmp.icon.extended.MindMap
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Store
import top.yukonga.miuix.kmp.nav.core.NavKey

/**
 * Type-safe navigation keys for miuix-nav.
 *
 * The four main tabs are modelled as routes as well, so the back stack can drive both the
 * horizontal pager (tab switching) and the drill-down pages (account management / edit entry).
 */
@Serializable
sealed interface Route : NavKey {

    /** Root entry hosting the four-tab pager. */
    @Serializable
    data object Main : Route

    /** Drill-down: account management (nested under Settings). */
    @Serializable
    data object AccountManage : Route

    /** Drill-down: add a new transaction (launched by the floating "记一笔" button). */
    @Serializable
    data object AddTransaction : Route

    /** Drill-down: edit an existing transaction. */
    @Serializable
    data class EditTransaction(val id: Long) : Route

    /** Drill-down: budget management (monthly + category budgets). */
    @Serializable
    data object BudgetManage : Route
}

/**
 * The four top-level tabs, in pager order.
 *
 * Single source of truth for the floating bar label/icon and each page's top-bar title, so the
 * two can never drift apart (e.g. "账单" in the bar vs "账单流水" in the title).
 */
enum class MainTab(
    val label: String,
    val title: String,
    val icon: ImageVector,
) {
    Bill("账单", "账单流水", MiuixIcons.ListView),
    Statistics("统计", "统计", MiuixIcons.MindMap),
    Wealth("资产", "资产", MiuixIcons.Store),
    Settings("设置", "设置", MiuixIcons.Settings),
}
