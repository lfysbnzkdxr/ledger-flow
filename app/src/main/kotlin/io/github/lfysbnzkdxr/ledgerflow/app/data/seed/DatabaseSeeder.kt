package io.github.lfysbnzkdxr.ledgerflow.app.data.seed

import android.content.Context
import androidx.core.content.edit
import androidx.room.withTransaction
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.AppDatabase
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.AccountEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.CategoryEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.ChannelToolSupportEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.DeductionToolEntity
import io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.PaymentChannelEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 首次启动种子（决议6）：渠道内置、工具绑定账户、分类预置、关联表标记默认工具。
 * 用 SharedPreferences 的 seededVersion 保证只灌一次；用户在账户管理中可增改账户/工具。
 */
class DatabaseSeeder(
    private val context: Context,
    private val db: AppDatabase,
) {
    private val prefs = context.getSharedPreferences("ledgerflow_seed", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    suspend fun seedIfNeeded() = mutex.withLock {
        if (prefs.getInt(KEY_SEED_VERSION, 0) >= SEED_VERSION) return@withLock
        db.withTransaction {
            val now = System.currentTimeMillis()

            // 账户：资产 + 负债（负债余额为负，见财富口径）
            val wechat = AccountEntity(name = "微信零钱", type = "ASSET", groupCode = "WECHAT", balanceMinor = 0, sortOrder = 0, updatedAt = now)
            val alipay = AccountEntity(name = "支付宝余额", type = "ASSET", groupCode = "ALIPAY", balanceMinor = 0, sortOrder = 1, updatedAt = now)
            val bank = AccountEntity(name = "招行银行卡", type = "ASSET", groupCode = "BANK", balanceMinor = 0, sortOrder = 2, updatedAt = now)
            val huabei = AccountEntity(name = "花呗待还", type = "LIABILITY", groupCode = "HUABEI", balanceMinor = 0, sortOrder = 3, updatedAt = now)
            val cash = AccountEntity(name = "现金", type = "ASSET", groupCode = "CASH", balanceMinor = 0, sortOrder = 4, updatedAt = now)

            val accountDao = db.accountDao()
            val wechatId = accountDao.insert(wechat)
            val alipayId = accountDao.insert(alipay)
            val bankId = accountDao.insert(bank)
            val huabeiId = accountDao.insert(huabei)
            val cashId = accountDao.insert(cash)

            // 渠道
            val channelDao = db.paymentChannelDao()
            val wechatPayId = channelDao.insert(PaymentChannelEntity(name = "微信支付", kind = "GATEWAY"))
            val alipayPayId = channelDao.insert(PaymentChannelEntity(name = "支付宝", kind = "GATEWAY"))
            val unionPayId = channelDao.insert(PaymentChannelEntity(name = "云闪付", kind = "GATEWAY"))
            val pddId = channelDao.insert(PaymentChannelEntity(name = "拼多多", kind = "PLATFORM"))
            val cashChannelId = channelDao.insert(PaymentChannelEntity(name = "现金", kind = "OFFLINE"))

            // 工具（绑定到账户）
            val toolWechatId = db.deductionToolDao().insert(DeductionToolEntity(name = "微信零钱", accountId = wechatId, kind = "ASSET"))
            val toolAlipayId = db.deductionToolDao().insert(DeductionToolEntity(name = "支付宝余额", accountId = alipayId, kind = "ASSET"))
            val toolHuabeiId = db.deductionToolDao().insert(DeductionToolEntity(name = "花呗", accountId = huabeiId, kind = "CREDIT"))
            val toolBankId = db.deductionToolDao().insert(DeductionToolEntity(name = "招行银行卡", accountId = bankId, kind = "ASSET"))
            val toolCashId = db.deductionToolDao().insert(DeductionToolEntity(name = "现金", accountId = cashId, kind = "ASSET"))

            // 关联（默认工具）
            db.channelToolSupportDao().insertAll(
                listOf(
                    ChannelToolSupportEntity(channelId = wechatPayId, toolId = toolWechatId, isDefault = true),
                    ChannelToolSupportEntity(channelId = alipayPayId, toolId = toolAlipayId, isDefault = true),
                    ChannelToolSupportEntity(channelId = alipayPayId, toolId = toolHuabeiId, isDefault = false),
                    ChannelToolSupportEntity(channelId = unionPayId, toolId = toolBankId, isDefault = true),
                    ChannelToolSupportEntity(channelId = pddId, toolId = toolAlipayId, isDefault = true),
                    ChannelToolSupportEntity(channelId = cashChannelId, toolId = toolCashId, isDefault = true),
                )
            )

            // 分类（含返现）
            db.categoryDao().insertAll(
                listOf(
                    CategoryEntity(name = "餐饮", type = "EXPENSE", sortOrder = 0),
                    CategoryEntity(name = "购物", type = "EXPENSE", sortOrder = 1),
                    CategoryEntity(name = "交通", type = "EXPENSE", sortOrder = 2),
                    CategoryEntity(name = "工资", type = "INCOME", sortOrder = 10),
                    CategoryEntity(name = "返现", type = "INCOME", sortOrder = 11),
                )
            )
        }
        prefs.edit { putInt(KEY_SEED_VERSION, SEED_VERSION) }
    }

    private companion object {
        const val KEY_SEED_VERSION = "seededVersion"
        const val SEED_VERSION = 1
    }
}
