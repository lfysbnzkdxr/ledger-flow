package io.github.lfysbnzkdxr.ledgerflow.app.data.repository

import androidx.room.withTransaction
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.EntryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.TransactionEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.mapper.toDomain
import io.github.lfysbnzkdxr.ledgerflow.app.domain.LedgerKernel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TxDraft
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.TransactionRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 交易仓储实现：Entry 事实源的写入链路全部在 db.withTransaction 内完成。
 *
 * 写入顺序（决议2）：校验前置 → insert transaction → insertAll entries → 更新 accounts.balance。
 * 任一步失败即回滚，保证 F2（组合支付校验）与 F5（余额回滚）。
 */
class TransactionRepositoryImpl(
    private val db: AppDatabase,
) : TransactionRepository {

    private val txDao = db.transactionDao()
    private val entryDao = db.entryDao()
    private val accountDao = db.accountDao()

    override fun observeRecent(limit: Int): Flow<List<Transaction>> =
        txDao.page(limit, 0).map { list -> list.map { it.toDomain() } }

    override suspend fun findById(id: Long): Transaction? = txDao.findById(id)?.toDomain()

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

        // 4) 更新余额缓存：按账户汇总分录的带符号影响
        applyEntryDeltas(entries)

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
        val old = txDao.findById(tx.id) ?: return@withTransaction
        val oldEntries = entryDao.findByTxId(tx.id)

        // 软删旧交易 + 反向分录冲销余额
        txDao.softDelete(tx.id, now)
        val reversed = LedgerKernel.reverseEntries(oldEntries.map { it.toDomain() }, newTxId = tx.id)
        entryDao.insertAll(reversed.map { it.toEntity() })
        applyEntryDeltas(reversed)

        // 插入新交易 + 新分录 + 余额
        val entity = TransactionEntity(
            type = tx.type.name,
            amountMinor = tx.amount.minor,
            channelId = tx.channelId,
            deductionToolId = tx.deductionToolId,
            categoryId = tx.categoryId,
            accountId = tx.accountId,
            discountMinor = tx.discount.minor,
            note = tx.note,
            occurredAt = tx.occurredAt,
            createdAt = old.createdAt,
            updatedAt = now,
        )
        val newId = txDao.insert(entity)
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
            txId = newId,
        )
        entryDao.insertAll(newEntries.map { it.toEntity() })
        applyEntryDeltas(newEntries)
        Unit
    }

    override suspend fun delete(id: Long) = db.withTransaction {
        val now = System.currentTimeMillis()
        val old = txDao.findById(id) ?: return@withTransaction
        val oldEntries = entryDao.findByTxId(id)
        txDao.softDelete(id, now)
        val reversed = LedgerKernel.reverseEntries(oldEntries.map { it.toDomain() }, newTxId = id)
        entryDao.insertAll(reversed.map { it.toEntity() })
        applyEntryDeltas(reversed)
        Unit
    }

    /** 按账户聚合分录带符号影响并写入缓存（只更新真实存在的账户）。 */
    private suspend fun applyEntryDeltas(entries: List<io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Entry>) {
        val deltas = entries.groupBy { it.accountId }
            .mapValues { (_, list) -> list.fold(Money.ZERO) { acc, e -> acc + e.signedDelta() } }
        val now = System.currentTimeMillis()
        deltas.forEach { (accountId, delta) -> accountDao.adjustBalance(accountId, delta.minor, now) }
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
