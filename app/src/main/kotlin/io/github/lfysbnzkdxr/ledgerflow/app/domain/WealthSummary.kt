package io.github.lfysbnzkdxr.ledgerflow.app.domain

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money

/**
 * 财富总览汇总（纯函数，无 Android 依赖，可单测）。
 * PRD §4 显示规则：
 * - 只有余额为负的账户进入「负债」组，金额以正数显示；
 * - 余额 ≥ 0 的账户进入「资产」组（按 groupCode 分组）；
 * - 净资产 = 总资产 − 总负债，恒等式必须成立。
 */
data class WealthSummary(
    val assets: Money,
    val liabilities: Money,
    val netWorth: Money,
    val assetGroups: Map<String, Money>,
    val liabilityAccounts: List<Pair<Account, Money>>, // 负债账户 + 转正后的金额
)

fun summarizeWealth(accounts: List<Account>): WealthSummary {
    val assetAccounts = accounts.filter { it.balance.minor >= 0 && it.type == Account.Type.ASSET }
    val liabilityAccounts = accounts.filter { it.balance.minor < 0 }

    val assets = assetAccounts.fold(Money.ZERO) { acc, a -> acc + a.balance }
    // 负债金额转正显示；负债账户即使 type=ASSET 但余额为负也进负债组（PRD 口径）
    val liabilities = liabilityAccounts.fold(Money.ZERO) { acc, a -> acc - a.balance }

    return WealthSummary(
        assets = assets,
        liabilities = liabilities,
        netWorth = assets - liabilities,
        assetGroups = assetAccounts.groupBy { it.groupCode }
            .mapValues { (_, list) -> list.fold(Money.ZERO) { acc, a -> acc + a.balance } },
        liabilityAccounts = liabilityAccounts.map { it to -it.balance },
    )
}
