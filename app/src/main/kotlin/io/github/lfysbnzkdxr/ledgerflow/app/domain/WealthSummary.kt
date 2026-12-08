package io.github.lfysbnzkdxr.ledgerflow.app.domain

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money

/**
 * 财富总览汇总（纯函数，无 Android 依赖，可单测）。
 *
 * 统一口径（PRD §4 / 开发目标与验收标准 F4）：
 * - 余额 < 0 的账户进入负债分组，金额以正整数显示；
 * - 余额 >= 0 且 type = ASSET 的账户进入资产分组，按 groupCode 聚合；
 * - 余额 >= 0 的 LIABILITY 账户（已还清/溢缴）负债贡献为 0，不显示为资产；
 * - 净资产 = 总资产 − 总负债。
 *
 * 本函数是资产页金额口径的**唯一事实源**：[WealthViewModel] 直接调用它，
 * 不再在 ViewModel 中重复实现分组/求和逻辑。
 */
data class WealthSummary(
    val assets: Money,
    val liabilities: Money,
    val netWorth: Money,
    val assetGroups: Map<String, Money>,
    val liabilityAccounts: List<Pair<Account, Money>>, // 负债账户 + 转正后的金额
)

fun summarizeWealth(accounts: List<Account>): WealthSummary {
    // 负债看余额符号：任何余额为负的账户（含 type=ASSET 的透支账户）都进负债侧。
    val liabilityAccounts = accounts.filter { it.balance.minor < 0 }
    // 资产看 type + 非负余额：LIABILITY 类型即使余额为正也不计为资产。
    val assetAccounts = accounts.filter {
        it.type == Account.Type.ASSET && it.balance.minor >= 0
    }

    val assets = assetAccounts.fold(Money.ZERO) { acc, a -> acc + a.balance }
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
