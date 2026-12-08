package io.github.lfysbnzkdxr.ledgerflow.app.data.seed

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.room.withTransaction
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.AccountEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.CategoryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.ChannelToolSupportEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.DeductionToolEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.PaymentChannelEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * 首次启动种子（决议6）：渠道内置、工具绑定账户、分类预置、关联表标记默认工具。
 * 种子数据来自 assets/default_catalog.json；解析失败时回退到 [DefaultCatalog.DEFAULT]。
 *
 * 幂等 + 增量：以业务键（账户 name+groupCode、渠道 name+kind、工具 name+accountId、
 * 分类 name+type、关联 channelId+toolId）判断行是否已存在，只补齐缺失行。因此即使
 * SharedPreferences 丢失（prefs 被清除但 DB 行仍在）重新灌种子不会重复数据；目录新增
 * 条目也会在已有安装上下一次启动时补入。版本号仅作为「再跑一次增量种子」的触发条件，
 * 不再是数据完整性的唯一依据。
 *
 * 事务：全部插入在单个 [db.withTransaction] 内完成；只有事务成功提交后才写版本标记。
 * 任何异常都被捕获并记录（仅记录异常类型/消息，不记录任何财务数据），由下一次启动重试。
 */
class DatabaseSeeder(
    private val context: Context,
    private val db: AppDatabase,
) {
    private val prefs = context.getSharedPreferences("ledgerflow_seed", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun seedIfNeeded() = mutex.withLock {
        if (prefs.getInt(KEY_SEED_VERSION, 0) >= SEED_VERSION) return@withLock
        val catalog = loadCatalog()
        try {
            db.withTransaction {
                val now = System.currentTimeMillis()

                val accountDao = db.accountDao()
                val existingAccounts = accountDao.getAll()
                val accountIds = mutableMapOf<String, Long>()
                // 账户：资产 + 负债（负债余额为负，见财富口径）；按 name+groupCode 识别已有行
                catalog.accounts.forEachIndexed { index, account ->
                    val existing = existingAccounts.firstOrNull {
                        it.name == account.name && it.groupCode == account.groupCode
                    }
                    val id = existing?.id ?: accountDao.insert(
                        AccountEntity(
                            name = account.name,
                            type = account.type,
                            groupCode = account.groupCode,
                            balanceMinor = 0,
                            sortOrder = index,
                            updatedAt = now,
                        )
                    )
                    accountIds[account.accountKey] = id
                }

                // 渠道；DAO 无 findByName，读取全表后在内存中按 name+kind 去重
                val channelDao = db.paymentChannelDao()
                val existingChannels = channelDao.getAll()
                val channelIds = mutableMapOf<String, Long>()
                catalog.channels.forEach { channel ->
                    val existing = existingChannels.firstOrNull {
                        it.name == channel.name && it.kind == channel.kind
                    }
                    val id = existing?.id ?: channelDao.insert(
                        PaymentChannelEntity(name = channel.name, kind = channel.kind)
                    )
                    channelIds[channel.channelKey] = id
                }

                // 工具（通过 accountKey 绑定到已有或新插入的账户 id）
                val toolDao = db.deductionToolDao()
                val existingTools = toolDao.observeAll().first()
                val toolIds = mutableMapOf<String, Long>()
                catalog.tools.forEach { tool ->
                    val accountId = accountIds[tool.accountKey]
                        ?: throw IllegalStateException("Unknown accountKey in seed catalog: ${tool.accountKey}")
                    val existing = existingTools.firstOrNull {
                        it.name == tool.name && it.accountId == accountId
                    }
                    val id = existing?.id ?: toolDao.insert(
                        DeductionToolEntity(name = tool.name, accountId = accountId, kind = tool.kind)
                    )
                    toolIds[tool.toolKey] = id
                }

                // 关联（默认工具）：按 channelId+toolId 补缺；不覆写用户已修改的 isDefault
                val supportDao = db.channelToolSupportDao()
                val existingLinks = supportDao.observeAll().first().toSet()
                val missingLinks = catalog.linkages.mapNotNull { link ->
                    val channelId = channelIds[link.channelKey]
                        ?: throw IllegalStateException("Unknown channelKey in seed catalog: ${link.channelKey}")
                    val toolId = toolIds[link.toolKey]
                        ?: throw IllegalStateException("Unknown toolKey in seed catalog: ${link.toolKey}")
                    val row = ChannelToolSupportEntity(
                        channelId = channelId,
                        toolId = toolId,
                        isDefault = link.isDefault,
                    )
                    if (row in existingLinks) null else row
                }
                if (missingLinks.isNotEmpty()) supportDao.insertAll(missingLinks)

                // 分类（含返现）；仅补缺失行，保留用户自建/改名的分类
                val categoryDao = db.categoryDao()
                val existingCategories = categoryDao.getAll()
                val missingCategories = catalog.categories.mapIndexedNotNull { index, category ->
                    if (existingCategories.any {
                            it.name == category.name && it.type == category.type
                        }
                    ) {
                        null
                    } else {
                        CategoryEntity(name = category.name, type = category.type, sortOrder = index)
                    }
                }
                if (missingCategories.isNotEmpty()) categoryDao.insertAll(missingCategories)
            }
            // 事务完全成功后才写标记；失败则保留旧值，下次启动自动重试。
            prefs.edit { putInt(KEY_SEED_VERSION, SEED_VERSION) }
        } catch (t: Throwable) {
            // 只记录异常类型与非财务的概要消息，绝不输出账户名/余额/交易数据。
            Log.w(TAG, "Seed failed (will retry next launch): ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    /** 从 assets 读取种子配置；任何异常（缺失/格式错误/非法引用）均回退到内置目录。 */
    private fun loadCatalog(): DefaultCatalog = try {
        context.assets.open(ASSET_NAME).bufferedReader().use { reader ->
            json.decodeFromString<DefaultCatalog>(reader.readText())
        }.also { it.validate() }
    } catch (t: Throwable) {
        DefaultCatalog.DEFAULT
    }

    private companion object {
        const val TAG = "DatabaseSeeder"
        const val KEY_SEED_VERSION = "seededVersion"
        const val SEED_VERSION = 2
        const val ASSET_NAME = "default_catalog.json"
    }
}
