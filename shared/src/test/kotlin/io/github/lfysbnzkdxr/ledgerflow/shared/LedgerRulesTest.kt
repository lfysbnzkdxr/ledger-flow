package io.github.lfysbnzkdxr.ledgerflow.shared

import io.github.lfysbnzkdxr.ledgerflow.shared.domain.LedgerRules
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LedgerRulesTest {

    @Test
    fun `减免后应付金额正确`() {
        val payable = LedgerRules.payable(Money.fromYuan("100.00"), Money.fromYuan("5.00"))
        assertEquals(Money.fromYuan("95.00"), payable)
    }

    @Test
    fun `减免不得超过原价`() {
        assertFailsWith<IllegalArgumentException> {
            LedgerRules.payable(Money.fromYuan("5.00"), Money.fromYuan("10.00"))
        }
    }

    @Test
    fun `组合支付平衡校验通过`() {
        // 拼多多 15.99 支付宝付款 + 微信返现 1.67（两笔独立，互不影响）
        LedgerRules.requireBalanced(
            Money.fromYuan("95.00"),
            listOf(Money.fromYuan("30.00"), Money.fromYuan("65.00")),
        )
    }

    @Test
    fun `组合支付不平衡时拒绝`() {
        // 「30+70 再减 5」这类错误输入
        assertFailsWith<IllegalArgumentException> {
            LedgerRules.requireBalanced(
                Money.fromYuan("95.00"),
                listOf(Money.fromYuan("30.00"), Money.fromYuan("70.00")),
            )
        }
    }

    @Test
    fun `净资产 = 总资产 - 总负债`() {
        assertEquals(
            Money.fromYuan("19200.00"),
            LedgerRules.netWorth(Money.fromYuan("20000.00"), Money.fromYuan("800.00")),
        )
    }
}
