package io.github.lfysbnzkdxr.ledgerflow.shared.model

import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money

/**
 * Hook 模块 → 主 App 的支付事件协议（唯一契约）。
 * 纯 Kotlin，两个产物共同依赖，保证字段一致、可独立演进。
 */
data class PayEvent(
    val id: String,                 // UUID，用于幂等去重
    val sourceApp: String,          // 来源 App 包名
    val channel: String,            // 付款项：微信支付 / 支付宝 / 云闪付 / 拼多多
    val deductionTool: String,      // 扣款项：零钱 / 花呗 / 银行卡…
    val amount: Money,              // 金额
    val merchant: String? = null,
    val discount: Money = Money.ZERO,
    val occurredAt: Long,           // Unix 毫秒
    val rawType: RawType,
) {
    enum class RawType { PAY_SUCCESS, REFUND, CASHBACK }
}
