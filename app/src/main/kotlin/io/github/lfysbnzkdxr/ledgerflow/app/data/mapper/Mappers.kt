package io.github.lfysbnzkdxr.ledgerflow.app.data.mapper

import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.AccountWithBalanceRow
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.AccountEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.CategoryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.ChannelToolSupportEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.DeductionToolEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.EntryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.PaymentChannelEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.TransactionEntity
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Entry
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.PaymentChannel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money

/** Entity ↔ Domain 映射（统一放 data/mapper，领域层不感知 Room）。 */

fun AccountEntity.toDomain(): Account = toDomainWithBalance(balanceMinor)

/**
 * 用派生视图余额（而非 accounts.balanceMinor 历史缓存列）构造领域账户。
 * 写入链路不再维护缓存列，读取一律走这条路径。
 */
fun AccountEntity.toDomainWithBalance(derivedBalanceMinor: Long): Account = Account(
    id = id,
    name = name,
    type = when (type) {
        "LIABILITY" -> Account.Type.LIABILITY
        else -> Account.Type.ASSET
    },
    groupCode = groupCode,
    balance = Money(derivedBalanceMinor),
)

/** 单查询投影 → 领域账户（派生余额来自视图）。 */
fun AccountWithBalanceRow.toDomain(): Account = Account(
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
