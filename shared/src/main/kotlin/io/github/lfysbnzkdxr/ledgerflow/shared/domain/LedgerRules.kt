package io.github.lfysbnzkdxr.ledgerflow.shared.domain

import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money

/**
 * 领域不变量：纯函数、无 Android 依赖、可单测。
 * 用户交互是单式，内核是复式——这里给出首版需要的平衡校验。
 */
object LedgerRules {

    /** 应付 = 原价 - 减免（平台补贴口径），不得为负。 */
    fun payable(original: Money, discount: Money): Money {
        val result = original - discount
        require(result.minor >= 0) { "减免不得超过原价" }
        return result
    }

    /**
     * 组合支付平衡校验：各扣款工具金额之和必须等于应付。
     * 不通过则拒绝提交（例如「30+70 再减 5」这类错误输入）。
     */
    fun requireBalanced(payable: Money, parts: List<Money>) {
        val sum = parts.fold(Money.ZERO) { acc, m -> acc + m }
        require(sum == payable) { "支付明细合计 $sum 与应付 $payable 不一致" }
    }

    /** 净资产 = 总资产 - 总负债。 */
    fun netWorth(assets: Money, liabilities: Money): Money = assets - liabilities
}
