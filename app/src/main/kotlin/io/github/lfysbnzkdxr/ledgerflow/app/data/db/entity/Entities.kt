package io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 资金/信用账户。余额以分存储；负债账户余额为负。 */
@Entity(
    tableName = "accounts",
    indices = [Index(value = ["archived", "sortOrder"], name = "idx_accounts_archived_sort")],
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,          // ASSET / LIABILITY
    val groupCode: String,     // BANK / WECHAT / ALIPAY / HUABEI / BAITIAO
    val balanceMinor: Long = 0,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val updatedAt: Long,
)

/** 交易。首版 type 仅 expense / income（无 transfer）；返现为 income。 */
@Entity(
    tableName = "transactions",
    indices = [
        Index(
            value = ["deleted", "occurredAt", "id"],
            orders = [Index.Order.ASC, Index.Order.DESC, Index.Order.DESC],
            name = "idx_tx_deleted_occurred_id",
        ),
        Index(
            value = ["deleted", "type", "occurredAt"],
            orders = [Index.Order.ASC, Index.Order.ASC, Index.Order.DESC],
            name = "idx_tx_deleted_type_occurred",
        ),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amountMinor: Long,
    val currency: String = "CNY",
    val channelId: Long? = null,        // 付款项
    val deductionToolId: Long? = null,  // 扣款项
    val categoryId: Long? = null,
    val accountId: Long,                // 入账/出账账户
    val discountMinor: Long = 0,        // 减免（平台补贴口径）
    val note: String? = null,
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** 复式分录：内核记账的最小事实。 */
@Entity(
    tableName = "entries",
    indices = [
        Index(value = ["txId", "lineNo"], name = "idx_entries_tx_line"),
        Index(value = ["accountId", "txId"], name = "idx_entries_account_tx"),
    ],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val txId: Long,
    val accountId: Long,
    val side: String,          // DEBIT / CREDIT
    val amountMinor: Long,
    val lineNo: Int,
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["archived", "sortOrder"], name = "idx_categories_archived_sort")],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,          // EXPENSE / INCOME
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

@Entity(tableName = "payment_channels")
data class PaymentChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,          // GATEWAY / PLATFORM / OFFLINE
    val parentId: Long? = null,
)

@Entity(
    tableName = "deduction_tools",
    indices = [Index(value = ["accountId"], name = "idx_tools_account")],
)
data class DeductionToolEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val accountId: Long,
    val kind: String,          // ASSET / CREDIT
)

@Entity(tableName = "channel_tool_support", primaryKeys = ["channelId", "toolId"])
data class ChannelToolSupportEntity(
    val channelId: Long,
    val toolId: Long,
    val isDefault: Boolean = false,
)
