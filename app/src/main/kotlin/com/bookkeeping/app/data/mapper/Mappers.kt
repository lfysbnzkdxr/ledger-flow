package com.bookkeeping.app.data.mapper

import com.bookkeeping.app.data.db.entity.AccountEntity
import com.bookkeeping.app.data.db.entity.CategoryEntity
import com.bookkeeping.app.data.db.entity.ChannelToolSupportEntity
import com.bookkeeping.app.data.db.entity.DeductionToolEntity
import com.bookkeeping.app.data.db.entity.EntryEntity
import com.bookkeeping.app.data.db.entity.PaymentChannelEntity
import com.bookkeeping.app.data.db.entity.TransactionEntity
import com.bookkeeping.app.domain.model.Account
import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.domain.model.DeductionTool
import com.bookkeeping.app.domain.model.Entry
import com.bookkeeping.app.domain.model.PaymentChannel
import com.bookkeeping.app.domain.model.Transaction
import com.bookkeeping.shared.money.Money

/** Entity ↔ Domain 映射（统一放 data/mapper，领域层不感知 Room）。 */

fun AccountEntity.toDomain(): Account = Account(
    id = id,
    name = name,
    type = when (type) {
        "LIABILITY" -> Account.Type.LIABILITY
        else -> Account.Type.ASSET
    },
    groupCode = groupCode,
    balance = Money(balanceMinor),
)

fun Account.toEntity(): AccountEntity = AccountEntity(
    id = id,
    name = name,
    type = type.name,
    groupCode = groupCode,
    balanceMinor = balance.minor,
    sortOrder = 0,
    updatedAt = System.currentTimeMillis(),
)

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    type = when (type) {
        "INCOME" -> Transaction.Type.INCOME
        else -> Transaction.Type.EXPENSE
    },
    amount = Money(amountMinor),
    channelId = channelId,
    deductionToolId = deductionToolId,
    categoryId = categoryId,
    accountId = accountId,
    discount = Money(discountMinor),
    note = note,
    occurredAt = occurredAt,
)

fun EntryEntity.toDomain(): Entry = Entry(
    id = id,
    txId = txId,
    accountId = accountId,
    side = when (side) {
        "CREDIT" -> Entry.Side.CREDIT
        else -> Entry.Side.DEBIT
    },
    amount = Money(amountMinor),
    lineNo = lineNo,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    type = when (type) {
        "INCOME" -> Category.Type.INCOME
        else -> Category.Type.EXPENSE
    },
    sortOrder = sortOrder,
)

fun PaymentChannelEntity.toDomain(): PaymentChannel = PaymentChannel(
    id = id,
    name = name,
    kind = when (kind) {
        "PLATFORM" -> PaymentChannel.Kind.PLATFORM
        "OFFLINE" -> PaymentChannel.Kind.OFFLINE
        else -> PaymentChannel.Kind.GATEWAY
    },
    parentId = parentId,
)

fun DeductionToolEntity.toDomain(): DeductionTool = DeductionTool(
    id = id,
    name = name,
    accountId = accountId,
    kind = when (kind) {
        "CREDIT" -> DeductionTool.Kind.CREDIT
        else -> DeductionTool.Kind.ASSET
    },
)
