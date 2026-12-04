package io.github.lfysbnzkdxr.ledgerflow.app.domain

import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import org.junit.Assert.assertEquals
import org.junit.Test

class AmountCalculatorTest {

    @Test
    fun `简单加法`() {
        val c = AmountCalculator()
        c.input("3"); c.input("5")
        c.operator('+')
        c.input("2"); c.input("0")
        c.equals()
        assertEquals(Money.fromYuan("55.00"), c.result())
    }

    @Test
    fun `减法与结果为负`() {
        val c = AmountCalculator()
        c.input("1"); c.input("0")
        c.operator('−')
        c.input("2"); c.input("0")
        c.equals()
        assertEquals(Money.fromYuan("-10.00"), c.result())
    }

    @Test
    fun `乘法`() {
        val c = AmountCalculator()
        c.input("3"); c.input("5")
        c.operator('×')
        c.input("2")
        c.equals()
        assertEquals(Money.fromYuan("70.00"), c.result())
    }

    @Test
    fun `除法四舍五入到分`() {
        val c = AmountCalculator()
        c.input("1"); c.input("0")
        c.operator('÷')
        c.input("3")
        c.equals()
        assertEquals(Money.fromYuan("3.33"), c.result())
    }

    @Test
    fun `除零不崩溃且保持左值`() {
        val c = AmountCalculator()
        c.input("5")
        c.operator('÷')
        c.input("0")
        c.equals()
        assertEquals(Money.fromYuan("5.00"), c.result())
    }

    @Test
    fun `小数输入与退格`() {
        val c = AmountCalculator()
        c.input("1"); c.input("."); c.input("2"); c.input("5")
        assertEquals(Money.fromYuan("1.25"), c.result())
        c.backspace()
        assertEquals(Money.fromYuan("1.20"), c.result())
    }

    @Test
    fun `连续运算左结合`() {
        val c = AmountCalculator()
        c.input("1"); c.input("0")
        c.operator('+')
        c.input("5")
        c.operator('×')
        c.input("2")
        c.equals()
        // (10 + 5) × 2 = 30（左结合，无优先级）
        assertEquals(Money.fromYuan("30.00"), c.result())
    }

    @Test
    fun `无等号键时result自动结算待决运算`() {
        val c = AmountCalculator()
        // 模拟键盘 10 + 5 × 2，不按「=」
        c.input("1"); c.input("0")
        c.operator('+')
        c.input("5")
        c.operator('×')
        c.input("2")
        // 键盘无等号键：result() 必须自动结算 (10+5)×2 = 30
        assertEquals(Money.fromYuan("30.00"), c.result())
        assertEquals("30.00", c.displayText())
    }

    @Test
    fun `刚按运算符未输右操作数时result取左值`() {
        val c = AmountCalculator()
        c.input("8")
        c.operator('+')
        assertEquals(Money.fromYuan("8.00"), c.result())
    }

    @Test
    fun `清空与回填`() {
        val c = AmountCalculator()
        c.input("9"); c.operator('+'); c.input("3")
        c.clear()
        assertEquals(null, c.result())
        c.load(12345)
        assertEquals(Money.fromYuan("123.45"), c.result())
    }
}
