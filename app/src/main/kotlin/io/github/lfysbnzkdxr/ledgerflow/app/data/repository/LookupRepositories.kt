package io.github.lfysbnzkdxr.ledgerflow.app.data.repository

import android.content.Context
import androidx.core.content.edit
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.mapper.toDomain
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.PaymentChannel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.CategoryRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.PaymentChannelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 渠道仓储：支撑 PRD §3.3 两级联动（渠道 → 工具）与最小记忆。 */
class PaymentChannelRepositoryImpl(
    private val db: AppDatabase,
    context: Context,
) : PaymentChannelRepository {

    private val channelDao = db.paymentChannelDao()
    private val toolDao = db.deductionToolDao()
    private val supportDao = db.channelToolSupportDao()
    private val prefs = context.applicationContext.getSharedPreferences("ledgerflow_payment", Context.MODE_PRIVATE)

    override fun observeAll(): Flow<List<PaymentChannel>> =
        channelDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<PaymentChannel> = channelDao.getAll().map { it.toDomain() }

    override suspend fun toolsForChannel(channelId: Long): List<DeductionTool> =
        supportDao.toolsForChannel(channelId).map { it.toDomain() }

    override fun observeAllTools(): Flow<List<DeductionTool>> =
        toolDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun createTool(tool: DeductionTool): Long = toolDao.insert(
        io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.DeductionToolEntity(
            name = tool.name, accountId = tool.accountId, kind = tool.kind.name,
        )
    )

    override suspend fun updateTool(tool: DeductionTool) {
        toolDao.update(
            io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.DeductionToolEntity(
                id = tool.id, name = tool.name, accountId = tool.accountId, kind = tool.kind.name,
            )
        )
    }

    override suspend fun saveLastUsed(channelId: Long, toolId: Long) {
        prefs.edit {
            putLong(KEY_LAST_CHANNEL, channelId)
            putLong(KEY_LAST_TOOL, toolId)
        }
    }

    override suspend fun lastUsed(): Pair<Long, Long>? {
        if (!prefs.contains(KEY_LAST_CHANNEL) || !prefs.contains(KEY_LAST_TOOL)) return null
        return prefs.getLong(KEY_LAST_CHANNEL, 0) to prefs.getLong(KEY_LAST_TOOL, 0)
    }

    private companion object {
        const val KEY_LAST_CHANNEL = "lastChannelId"
        const val KEY_LAST_TOOL = "lastToolId"
    }
}

class CategoryRepositoryImpl(
    private val db: AppDatabase,
) : CategoryRepository {

    private val categoryDao = db.categoryDao()

    override fun observeAll(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<Category> = categoryDao.getAll().map { it.toDomain() }
}
