package io.github.lfysbnzkdxr.ledgerflow.app.domain.model

import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money

/**
 * 领域模型（app 层）：使用 shared.Money 值对象，不使用裸 Long。
 * data 层负责 Entity ↔ Domain 映射。
 *
 * 领域口径（见技术方案 §3 与开发前决议）：
 * - 渠道描述「在哪付款」、工具描述「用什么扣款」、账户描述「余额载体」、分录描述「余额变化」。
 * - Entry 是余额的唯一事实源；accounts.balance 只是物化缓存。
 * - 减免是平台补贴（口径 A），作为 TxDraft.discount 字段；返现是独立 income 交易。
 */

/** 支付渠道：微信支付 / 支付宝 / 云闪付 / 拼多多(PLATFORM) / 现金(OFFLINE)。 */
data class PaymentChannel(
    val id: Long = 0,
    val name: String,
    val kind: Kind,
    val parentId: Long? = null,
) {
    enum class Kind { GATEWAY, PLATFORM, OFFLINE }
}

/** 扣款工具：绑定到资金/信用账户；信用工具代表负债。 */
data class DeductionTool(
    val id: Long = 0,
    val name: String,
    val accountId: Long,
    val kind: Kind,
) {
    enum class Kind { ASSET, CREDIT }
}

/** 单级分类：expense / income。 */
data class Category(
    val id: Long = 0,
    val name: String,
    val type: Type,
    val sortOrder: Int = 0,
) {
    enum class Type { EXPENSE, INCOME }
}

/**
 * 复式分录：余额变化的最小事实。
 * - DEBIT（借）：资产增加 / 费用增加 / 负债减少
 * - CREDIT（贷）：资产减少 / 收入增加 / 负债增加
 * 对账户余额的影响：DEBIT 记 +amount，CREDIT 记 -amount。
 */
data class Entry(
    val id: Long = 0,
    val txId: Long,
    val accountId: Long,
    val side: Side,
    val amount: Money,
    val lineNo: Int,
) {
    enum class Side { DEBIT, CREDIT }

    /** 该分录对账户余额的带符号影响。 */
    fun signedDelta(): Money = when (side) {
        Side.DEBIT -> amount
        Side.CREDIT -> -amount
    }
}

/** 交易（用户可见的单式交互层）。 */
data class Transaction(
    val id: Long = 0,
    val type: Type,
    val amount: Money,
    val channelId: Long? = null,
    val deductionToolId: Long? = null,
    val categoryId: Long? = null,
    val accountId: Long,
    val discount: Money = Money.ZERO,
    val note: String? = null,
    val occurredAt: Long,
) {
    enum class Type { EXPENSE, INCOME } // 首版无 TRANSFER
}

/** 账户：资产余额为正，负债余额以负数表示（见决议/PRD 简化口径）。 */
data class Account(
    val id: Long = 0,
    val name: String,
    val type: Type,
    val groupCode: String,
    val balance: Money,
) {
    enum class Type { ASSET, LIABILITY }
}

/** 收支趋势粒度：按 UTC 日历日 / 周 / 月聚合。 */
enum class TrendGranularity { DAY, WEEK, MONTH }

/** 趋势聚合点：bucket 为 YYYY-MM-DD / YYYY-Www / YYYY-MM，金额均为正数。 */
data class TrendPoint(
    val bucket: String,
    val expense: Money,
    val income: Money,
)

/** 分类收支聚合：categoryId 为 null 表示无分类交易，categoryName 为空串。 */
data class CategoryTotal(
    val categoryId: Long?,
    val categoryName: String,
    val type: Transaction.Type,
    val total: Money,
)

/** 单笔支出 Top N 条目：带分类名与账户名。 */
data class TopExpense(
    val txId: Long,
    val amount: Money,
    val categoryId: Long?,
    val categoryName: String,
    val accountId: Long,
    val accountName: String,
    val note: String?,
    val occurredAt: Long,
)

/**
 * 记账草稿（写入内核）：含原价与减免，由内核根据 LedgerRules 生成分录。
 * 写入事务：校验 → insert transaction → insertAll entries → 更新 accounts.balance。
 */
data class TxDraft(
    val type: Transaction.Type,
    val originalAmount: Money,
    val discount: Money = Money.ZERO,
    val channelId: Long? = null,
    val deductionToolId: Long? = null,
    val categoryId: Long? = null,
    val accountId: Long,
    val note: String? = null,
    val occurredAt: Long,
) {
    /** 应付 = 原价 - 减免（平台补贴口径）。 */
    fun payable(): Money = io.github.lfysbnzkdxr.ledgerflow.shared.domain.LedgerRules.payable(originalAmount, discount)

    companion object {
        /**
         * 返现：独立 income 交易，不挂在原订单上。
         * 借：到账账户 / 贷：返现收入。到账账户可与原付款账户不同（跨平台）。
         */
        fun forCashback(
            amount: Money,
            accountId: Long,
            categoryId: Long,
            occurredAt: Long,
            note: String? = null,
        ): TxDraft = TxDraft(
            type = Transaction.Type.INCOME,
            originalAmount = amount,
            discount = Money.ZERO,
            categoryId = categoryId,
            accountId = accountId,
            note = note ?: "返现",
            occurredAt = occurredAt,
        )
    }
}
