package io.github.lfysbnzkdxr.ledgerflow.app.domain

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import org.junit.Assert.assertEquals
import org.junit.Test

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
        assertEquals(Money.fromYuan("800.00"), s.liabilityAccounts[0].second) // 正数显示
        assertEquals(Money.fromYuan("20000.00"), s.assetGroups["BANK"])
    }

    @Test
    fun `资产账户余额为负也进负债组`() {
        val accounts = listOf(
            account("现金", "CASH", "100.00", Account.Type.ASSET),
            account("误操作资产", "BANK", "-30.00", Account.Type.ASSET),
        )
        val s = summarizeWealth(accounts)
        assertEquals(Money.fromYuan("100.00"), s.assets)
        assertEquals(Money.fromYuan("30.00"), s.liabilities)
        assertEquals(Money.fromYuan("70.00"), s.netWorth)
        assertEquals(1, s.liabilityAccounts.size)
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
        assertEquals(1, s.liabilityAccounts.size) // 不因净资产为正而隐藏
    }

    private fun account(name: String, group: String, balance: String, type: Account.Type) =
        Account(name = name, type = type, groupCode = group, balance = Money.fromYuan(balance))
}
