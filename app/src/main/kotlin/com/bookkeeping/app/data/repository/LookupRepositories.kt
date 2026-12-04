package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.db.AppDatabase
import com.bookkeeping.app.data.mapper.toDomain
import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.domain.model.DeductionTool
import com.bookkeeping.app.domain.model.PaymentChannel
import com.bookkeeping.app.domain.repository.CategoryRepository
import com.bookkeeping.app.domain.repository.PaymentChannelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 渠道仓储：支撑 PRD §3.3 两级联动（渠道 → 工具）。 */
class PaymentChannelRepositoryImpl(
    private val db: AppDatabase,
) : PaymentChannelRepository {

    private val channelDao = db.paymentChannelDao()
    private val supportDao = db.channelToolSupportDao()

    override fun observeAll(): Flow<List<PaymentChannel>> =
        channelDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<PaymentChannel> = channelDao.getAll().map { it.toDomain() }

    override suspend fun toolsForChannel(channelId: Long): List<DeductionTool> =
        supportDao.toolsForChannel(channelId).map { it.toDomain() }
}

class CategoryRepositoryImpl(
    private val db: AppDatabase,
) : CategoryRepository {

    private val categoryDao = db.categoryDao()

    override fun observeAll(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<Category> = categoryDao.getAll().map { it.toDomain() }
}
