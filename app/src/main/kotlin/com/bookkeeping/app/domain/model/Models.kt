package com.bookkeeping.app.domain.model

import com.bookkeeping.shared.money.Money

/**
 * 领域模型（app 层）：使用 shared.Money 值对象，不使用裸 Long。
 * data 层负责 Entity ↔ Domain 映射。
 */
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

data class Account(
    val id: Long = 0,
    val name: String,
    val type: Type,
    val groupCode: String,
    val balance: Money,
) {
    enum class Type { ASSET, LIABILITY }
}
