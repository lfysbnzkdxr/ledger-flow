package io.github.lfysbnzkdxr.ledgerflow.app.presentation.wealth

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 资产总览口径单测。
 *
 * 重点验证「按 Account.type 分支」而不是「按余额符号归组」：
 * 这是资产页最容易写错、也最容易在重构中被改坏的地方。
 */
class WealthViewModelTest {

    private fun account(
        id: Long,
        name: String,
        type: Account.Type,
        balanceMinor: Long,
        groupCode: String = "BANK",
    ) = Account(id = id, name = name, type = type, groupCode = groupCode, balance = Money(balanceMinor))

    @Test
    fun `资产计入总资产且负债展示为正`() {
        val state = WealthViewModel.buildState(
            listOf(
                account(1, "储蓄卡", Account.Type.ASSET, 1000_00),
                account(2, "花呗", Account.Type.LIABILITY, -200_00),
            ),
        )

        assertEquals(Money(1000_00), state.totalAssets)
        assertEquals(Money(200_00), state.totalLiabilities)
        assertEquals(Money(800_00), state.netWorth)
    }

    @Test
    fun `负余额资产被归入负债侧`() {
        // PRD 口径：余额为负的账户进负债区，不管 type 是 ASSET 还是 LIABILITY。
        val state = WealthViewModel.buildState(
            listOf(
                account(1, "透支储蓄卡", Account.Type.ASSET, -50_00),
                account(2, "花呗", Account.Type.LIABILITY, -100_00),
            ),
        )

        assertTrue("负余额资产不进资产列表", state.assetAccounts.none { it.id == 1L })
        assertTrue("负余额资产进负债列表", state.liabilityAccounts.any { it.id == 1L })
        assertEquals(Money(150_00), state.totalLiabilities)
    }

    @Test
    fun `按 groupCode 聚合且保持键升序`() {
        val state = WealthViewModel.buildState(
            listOf(
                account(1, "微信", Account.Type.ASSET, 100_00, groupCode = "WECHAT"),
                account(2, "支付宝", Account.Type.ASSET, 200_00, groupCode = "ALIPAY"),
                account(3, "支付宝2", Account.Type.ASSET, 50_00, groupCode = "ALIPAY"),
            ),
        )

        assertEquals(listOf("ALIPAY", "WECHAT"), state.assetGroups.map { it.groupCode })
        assertEquals(Money(250_00), state.assetGroups.first { it.groupCode == "ALIPAY" }.total)
        assertEquals(Money(350_00), state.totalAssets)
    }

    @Test
    fun `无账户时为空态`() {
        val state = WealthViewModel.buildState(emptyList())
        assertTrue(state.isEmpty)
        assertEquals(Money.ZERO, state.netWorth)
        assertTrue(state.assetGroups.isEmpty())
    }

    // ---- 回归：负债账户出现正余额（多还/溢缴）----

    @Test
    fun `负债账户正余额不会让总负债变成负数`() {
        // 花呗多还了 100：balance = +100.00，type = LIABILITY。
        // 旧实现用 `acc - a.balance` 会得到 -100.00，界面显示「总负债 ¥-100」且净资产虚增。
        val state = WealthViewModel.buildState(
            listOf(
                account(1, "储蓄卡", Account.Type.ASSET, 1000_00),
                account(2, "花呗溢缴", Account.Type.LIABILITY, 100_00),
            ),
        )

        assertEquals("负债贡献应为 0 而不是负数", Money.ZERO, state.totalLiabilities)
        assertEquals(Money(1000_00), state.netWorth)
        assertEquals("负资产不应被虚增", Money(1000_00), state.totalAssets)
    }

    @Test
    fun `负债账户正负混合时只累计欠款部分`() {
        val state = WealthViewModel.buildState(
            listOf(
                account(1, "花呗欠款", Account.Type.LIABILITY, -300_00),
                account(2, "白条溢缴", Account.Type.LIABILITY, 50_00),
            ),
        )

        assertEquals(Money(300_00), state.totalLiabilities)
        assertEquals(Money(-300_00), state.netWorth)
    }
}
