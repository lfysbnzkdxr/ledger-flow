package io.github.lfysbnzkdxr.ledgerflow.app.domain

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import org.junit.Assert.assertEquals
import org.junit.Test

/** 资产口径唯一事实源 [summarizeWealth] 的回归测试（PRD：负债看余额符号，资产看 type+非负）。 */
class WealthSummaryTest {

    @Test
    fun `负债正数显示且净资产恒等`() {
        val accounts = listOf(
            account("银行卡", "BANK", "20000.00", Account.Type.ASSET),
            account("微信零钱", "WECHAT", "350.00", Account.Type.ASSET),
            account("支付宝", "ALIPAY", "7650.00", Account.Type.ASSET),
            account("花呗待还", "HUABEI", "-800.00", Account.Type.LIABILITY),
        )
        val s = summarizeWealth(accounts)
        assertEquals(Money.fromYuan("28000.00"), s.assets)
        assertEquals(Money.fromYuan("800.00"), s.liabilities)
        assertEquals(Money.fromYuan("27200.00"), s.netWorth)
        assertEquals(1, s.liabilityAccounts.size)
        assertEquals(Money.fromYuan("800.00"), s.liabilityAccounts[0].second)
        assertEquals(Money.fromYuan("20000.00"), s.assetGroups["BANK"])
    }

    @Test
    fun `负余额资产账户进负债组`() {
        // PRD 口径：余额为负的账户进负债区，不管 type 是 ASSET 还是 LIABILITY。
        val accounts = listOf(
            account("现金", "CASH", "100.00", Account.Type.ASSET),
            account("透支储蓄卡", "BANK", "-30.00", Account.Type.ASSET),
        )
        val s = summarizeWealth(accounts)
        assertEquals(Money.fromYuan("100.00"), s.assets)
        assertEquals(Money.fromYuan("30.00"), s.liabilities)
        assertEquals(Money.fromYuan("70.00"), s.netWorth)
        assertEquals(1, s.liabilityAccounts.size)
        assertEquals(Money.fromYuan("30.00"), s.liabilityAccounts[0].second)
        assertEquals(null, s.assetGroups["BANK"])
    }

    @Test
    fun `负债账户正余额既不计资产也不计负债`() {
        val accounts = listOf(
            account("现金", "CASH", "100.00", Account.Type.ASSET),
            account("花呗已还清", "HUABEI", "20.00", Account.Type.LIABILITY),
        )
        val s = summarizeWealth(accounts)
        assertEquals(Money.fromYuan("100.00"), s.assets)
        assertEquals(Money.ZERO, s.liabilities)
        assertEquals(Money.fromYuan("100.00"), s.netWorth)
        assertEquals(0, s.liabilityAccounts.size)
    }

    @Test
    fun `空账户列表净资产为零`() {
        val s = summarizeWealth(emptyList())
        assertEquals(Money.ZERO, s.assets)
        assertEquals(Money.ZERO, s.liabilities)
        assertEquals(Money.ZERO, s.netWorth)
    }

    @Test
    fun `净资产为正时负债区照常显示`() {
        val accounts = listOf(
            account("银行卡", "BANK", "20000.00", Account.Type.ASSET),
            account("花呗待还", "HUABEI", "-50.00", Account.Type.LIABILITY),
        )
        val s = summarizeWealth(accounts)
        assertEquals(Money.fromYuan("19950.00"), s.netWorth)
        assertEquals(1, s.liabilityAccounts.size)
    }

    @Test
    fun `资产按groupCode分组且各组合计等于总资产`() {
        val accounts = listOf(
            account("银行卡A", "BANK", "100.00", Account.Type.ASSET),
            account("银行卡B", "BANK", "200.00", Account.Type.ASSET),
            account("微信零钱", "WECHAT", "50.00", Account.Type.ASSET),
            account("支付宝", "ALIPAY", "30.00", Account.Type.ASSET),
        )
        val s = summarizeWealth(accounts)
        assertEquals(3, s.assetGroups.size)
        assertEquals(Money.fromYuan("300.00"), s.assetGroups["BANK"])
        assertEquals(Money.fromYuan("50.00"), s.assetGroups["WECHAT"])
        assertEquals(Money.fromYuan("30.00"), s.assetGroups["ALIPAY"])
        assertEquals(null, s.assetGroups["CASH"])
        assertEquals(Money.fromYuan("380.00"), s.assets)
        assertEquals(s.assetGroups.values.fold(Money.ZERO) { acc, m -> acc + m }, s.assets)
        assertEquals(Money.ZERO, s.liabilities)
        assertEquals(s.assets, s.netWorth)
        assertEquals(0, s.liabilityAccounts.size)
    }

    @Test
    fun `零余额资产账户不改变净资产`() {
        val accounts = listOf(
            account("闲置账户", "BANK", "0.00", Account.Type.ASSET),
            account("活期", "CASH", "25.00", Account.Type.ASSET),
        )
        val s = summarizeWealth(accounts)
        assertEquals(Money.fromYuan("25.00"), s.assets)
        assertEquals(Money.fromYuan("25.00"), s.assetGroups.getValue("BANK") + s.assetGroups.getValue("CASH"))
        assertEquals(Money.ZERO, s.liabilities)
        assertEquals(Money.fromYuan("25.00"), s.netWorth)
        assertEquals(0, s.liabilityAccounts.size)
    }

    private fun account(name: String, group: String, balance: String, type: Account.Type) =
        Account(name = name, type = type, groupCode = group, balance = Money.fromYuan(balance))
}
