package io.github.lfysbnzkdxr.ledgerflow.app.data.repository

import androidx.room.withTransaction
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.CategoryAggRow
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.RawTrendRow
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.TopExpenseRow
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.EntryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.TransactionEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.mapper.toDomain
import io.github.lfysbnzkdxr.ledgerflow.app.domain.LedgerKernel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.CategoryTotal
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TopExpense
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendGranularity
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendPoint
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TxDraft
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.TransactionRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * 交易仓储实现：Entry 事实源的写入链路全部在 db.withTransaction 内完成。
 *
 * 写入顺序：校验前置 → insert transaction → insertAll entries。
 * 余额不再双写到 accounts.balanceMinor，而是由 account_balances 视图从 entries 派生。
 * 编辑/删除只软删交易并保留分录，任一步失败即回滚，保证 F2 与 F5。
 */
class TransactionRepositoryImpl(
    private val db: AppDatabase,
) : TransactionRepository {

    private val txDao = db.transactionDao()
    private val entryDao = db.entryDao()

    override fun observeRecent(limit: Int): Flow<List<Transaction>> =
        txDao.page(limit, 0).map { list -> list.map { it.toDomain() } }

    override suspend fun findById(id: Long): Transaction? = txDao.findById(id)?.toDomain()

    override fun observeBetween(from: Long, to: Long): Flow<List<Transaction>> =
        txDao.between(from, to).map { list -> list.map { it.toDomain() } }

    override fun observeTrend(
        from: Long,
        to: Long,
        granularity: TrendGranularity,
    ): Flow<List<TrendPoint>> =
        txDao.trendRows(from, to).map { rows -> bucketTrend(rows, granularity) }

    override fun observeCategoryTotals(from: Long, to: Long): Flow<List<CategoryTotal>> =
        txDao.categoryRows(from, to).map { list -> list.map { it.toDomain() } }

    override fun observeTopExpenses(from: Long, to: Long, limit: Int): Flow<List<TopExpense>> =
        txDao.topExpenseRows(from, to, limit).map { list -> list.map { it.toDomain() } }

    override suspend fun createDraft(draft: TxDraft): Long = db.withTransaction {
        // 1) 内核校验（payable + balanced）在插入前执行，失败即回滚
        val entries = LedgerKernel.buildEntries(draft, txId = 0)

        // 2) 插入交易（先拿 id）
        val now = System.currentTimeMillis()
        val entity = TransactionEntity(
            type = draft.type.name,
            amountMinor = draft.payable().minor,
            channelId = draft.channelId,
            deductionToolId = draft.deductionToolId,
            categoryId = draft.categoryId,
            accountId = draft.accountId,
            discountMinor = draft.discount.minor,
            note = draft.note,
            occurredAt = draft.occurredAt,
            createdAt = now,
            updatedAt = now,
        )
        val txId = txDao.insert(entity)

        // 3) 落分录（用真实 txId 重写）
        entryDao.insertAll(
            entries.map { e ->
                EntryEntity(
                    txId = txId,
                    accountId = e.accountId,
                    side = e.side.name,
                    amountMinor = e.amount.minor,
                    lineNo = e.lineNo,
                )
            }
        )

        // 4) 不再手动调整 accounts.balanceMinor：余额由 account_balances 视图从 entries 派生

        txId
    }

    override suspend fun create(tx: Transaction): Long = createDraft(
        TxDraft(
            type = tx.type,
            originalAmount = tx.amount + tx.discount, // 还原原价 = 实付 + 减免
            discount = tx.discount,
            channelId = tx.channelId,
            deductionToolId = tx.deductionToolId,
            categoryId = tx.categoryId,
            accountId = tx.accountId,
            note = tx.note,
            occurredAt = tx.occurredAt,
        )
    )

    override suspend fun update(tx: Transaction) = db.withTransaction {
        val now = System.currentTimeMillis()
        // 必须存在且未软删，避免编辑已删除交易（saved back-stack 回退时可能遇到）
        if (txDao.findById(tx.id) == null) return@withTransaction

        // 原地 UPDATE 保留 tx.id：路由 EditTransaction(oldId) 回到编辑页后再次提交仍指向同一行
        txDao.updateEntity(
            id = tx.id,
            type = tx.type.name,
            amountMinor = tx.amount.minor,
            channelId = tx.channelId,
            deductionToolId = tx.deductionToolId,
            categoryId = tx.categoryId,
            accountId = tx.accountId,
            discountMinor = tx.discount.minor,
            note = tx.note,
            occurredAt = tx.occurredAt,
            updatedAt = now,
        )

        // 分录重建：物理删除旧分录后按新草稿重算，派生视图自动反映新余额
        entryDao.deleteByTxId(tx.id)
        val newEntries = LedgerKernel.buildEntries(
            TxDraft(
                type = tx.type,
                originalAmount = tx.amount + tx.discount,
                discount = tx.discount,
                channelId = tx.channelId,
                deductionToolId = tx.deductionToolId,
                categoryId = tx.categoryId,
                accountId = tx.accountId,
                note = tx.note,
                occurredAt = tx.occurredAt,
            ),
            txId = tx.id,
        )
        entryDao.insertAll(newEntries.map { it.toEntity() })
        Unit
    }

    override suspend fun delete(id: Long) = db.withTransaction {
        val now = System.currentTimeMillis()
        val old = txDao.findById(id) ?: return@withTransaction
        // 只软删交易；分录留痕，派生视图自动排除其影响，无需反向分录
        txDao.softDelete(id, now)
        Unit
    }
}

/** Entry 领域对象 → Entity（仓储内部使用）。 */
private fun io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Entry.toEntity(): EntryEntity = EntryEntity(
    txId = txId,
    accountId = accountId,
    side = side.name,
    amountMinor = amount.minor,
    lineNo = lineNo,
)

/** 统计投影行 → 领域对象（仓储内部使用）。 */
private val DayBucketFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
private val MonthBucketFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM", Locale.US)

/**
 * 把原始交易行按设备本地日历日/周/月分桶。
 *
 * 使用 [ZoneId.systemDefault] 把毫秒时间戳还原为本地日期，避免 SQL UTC 分桶在
 * UTC+8 等时区把本地 00:00–08:00 归到前一天；周桶固定以周一为起点（Monday–Sunday），
 * bucket 字符串保持 yyyy-MM-dd / yyyy-MM 以兼容图表标签。
 */
private fun bucketTrend(
    rows: List<RawTrendRow>,
    granularity: TrendGranularity,
): List<TrendPoint> {
    val zone = ZoneId.systemDefault()
    val accumulator = LinkedHashMap<String, Pair<Long, Long>>()
    rows.forEach { row ->
        val localDate = LocalDateTime.ofInstant(Instant.ofEpochMilli(row.occurredAt), zone).toLocalDate()
        val bucket = when (granularity) {
            TrendGranularity.DAY -> localDate.format(DayBucketFormatter)
            TrendGranularity.WEEK -> localDate
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .format(DayBucketFormatter)

            TrendGranularity.MONTH -> localDate.format(MonthBucketFormatter)
        }
        val (expense, income) = accumulator[bucket] ?: 0L to 0L
        accumulator[bucket] = when (row.type) {
            "EXPENSE" -> (expense + row.amountMinor) to income
            "INCOME" -> expense to (income + row.amountMinor)
            else -> expense to income
        }
    }
    return accumulator.toSortedMap().map { (bucket, amounts) ->
        TrendPoint(bucket, Money(amounts.first), Money(amounts.second))
    }
}

private fun CategoryAggRow.toDomain() = CategoryTotal(
    categoryId = categoryId,
    categoryName = categoryName,
    type = when (txType) {
        "INCOME" -> Transaction.Type.INCOME
        else -> Transaction.Type.EXPENSE
    },
    total = Money(totalMinor),
)

private fun TopExpenseRow.toDomain() = TopExpense(
    txId = txId,
    amount = Money(amountMinor),
    categoryId = categoryId,
    categoryName = categoryName,
    accountId = accountId,
    accountName = accountName,
    note = note,
    occurredAt = occurredAt,
)
