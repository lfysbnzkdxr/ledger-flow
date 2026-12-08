package io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao

/**
 * 统计查询口径说明（纯 JVM 单测可锁定文档约定）。
 *
 * 时间过滤统一使用 occurredAt 毫秒时间戳闭区间（BETWEEN :from AND :to）。
 * 分桶（按本地日历日/周/月）完全在 Kotlin 侧完成，SQL 不再使用 strftime，
 * 从根上避免 UTC 与设备本地时区（如 Asia/Shanghai UTC+8）之间的跨日错桶。
 * 所有统计查询都排除软删交易（deleted = 0）。
 *
 * 具体 SQL 语句在 Daos.kt 的 @Query 注解中声明，本 object 仅保留口径说明。
 */
object StatsSql {
    /**
     * 编辑交易的原地 UPDATE：保留 id / createdAt / currency / deleted，
     * 只更新用户可编辑字段。saved back-stack 的 EditTransaction(oldId) 依赖 id 不变。
     */
    const val UPDATE_TRANSACTION_IN_PLACE: String =
        "UPDATE transactions SET type = :type, amountMinor = :amountMinor, " +
            "channelId = :channelId, deductionToolId = :deductionToolId, categoryId = :categoryId, " +
            "accountId = :accountId, discountMinor = :discountMinor, note = :note, " +
            "occurredAt = :occurredAt, updatedAt = :updatedAt WHERE id = :id"

    /** 编辑时删除旧分录，按新草稿在事务内重建。 */
    const val DELETE_ENTRIES_BY_TX: String = "DELETE FROM entries WHERE txId = :txId"
}

/** 原始趋势行：单笔交易的时间、金额与类型，供 Kotlin 侧本地分桶。 */
data class RawTrendRow(
    val occurredAt: Long,
    val amountMinor: Long,
    val type: String,
)

/** 分类聚合行（Room 投影，带分类名）。 */
data class CategoryAggRow(
    val categoryId: Long?,
    val categoryName: String,
    val txType: String,
    val totalMinor: Long,
)

/** 单笔支出行（Room 投影，带分类名/账户名）。 */
data class TopExpenseRow(
    val txId: Long,
    val amountMinor: Long,
    val categoryId: Long?,
    val categoryName: String,
    val accountId: Long,
    val accountName: String,
    val note: String?,
    val occurredAt: Long,
)
