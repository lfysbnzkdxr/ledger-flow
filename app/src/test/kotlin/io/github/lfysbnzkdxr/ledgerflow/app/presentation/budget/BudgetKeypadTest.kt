package io.github.lfysbnzkdxr.ledgerflow.app.presentation.budget

import org.junit.Assert.assertEquals
import org.junit.Test

/** 预算键盘表达式纯逻辑单测。 */
class BudgetKeypadTest {

    @Test
    fun `输入300加100得400并保留算式`() {
        var s = KeypadState()
        "300".forEach { s = BudgetKeypad.digit(s, it) }
        assertEquals("300", s.expression)
        assertEquals(30000L, BudgetKeypad.evaluateMinor(s.expression))

        s = BudgetKeypad.operator(s, '+')
        "100".forEach { s = BudgetKeypad.digit(s, it) }
        assertEquals("300+100", s.expression)
        assertEquals(40000L, BudgetKeypad.evaluateMinor(s.expression))
        assertEquals("400", BudgetKeypad.displayResult(BudgetKeypad.evaluateMinor(s.expression)))
    }

    @Test
    fun `支持多层连算300加100减50`() {
        var s = KeypadState()
        "300".forEach { s = BudgetKeypad.digit(s, it) }
        s = BudgetKeypad.operator(s, '+')
        "100".forEach { s = BudgetKeypad.digit(s, it) }
        s = BudgetKeypad.operator(s, '-')
        "50".forEach { s = BudgetKeypad.digit(s, it) }

        assertEquals("300+100-50", s.expression)
        assertEquals(35000L, BudgetKeypad.evaluateMinor(s.expression))
        assertEquals("350", BudgetKeypad.displayResult(BudgetKeypad.evaluateMinor(s.expression)))
    }

    @Test
    fun `改运算符时替换末尾符号`() {
        var s = KeypadState(committed = "300+", input = "")
        s = BudgetKeypad.operator(s, '-')
        assertEquals("300-", s.expression)
    }

    @Test
    fun `退格先删输入再删运算符`() {
        var s = KeypadState(committed = "300+", input = "100")
        s = BudgetKeypad.backspace(s)
        assertEquals("300+10", s.expression)
        s = KeypadState(committed = "300+", input = "")
        s = BudgetKeypad.backspace(s)
        assertEquals("300", s.expression)
    }

    @Test
    fun `小数最多两位且无前导零`() {
        var s = KeypadState()
        s = BudgetKeypad.dot(s)
        assertEquals("0.", s.input)
        "5".forEach { s = BudgetKeypad.digit(s, it) }
        "9".forEach { s = BudgetKeypad.digit(s, it) }
        assertEquals("0.59", s.input)
        s = BudgetKeypad.digit(s, '9') // 第三位小数应被忽略
        assertEquals("0.59", s.input)

        var z = KeypadState()
        z = BudgetKeypad.digit(z, '0')
        assertEquals("0", z.input)
        z = BudgetKeypad.digit(z, '5')
        assertEquals("5", z.input) // 前导 0 被替换
    }

    @Test
    fun `负数结果如实显示`() {
        assertEquals(-5000L, BudgetKeypad.evaluateMinor("100-150"))
        assertEquals("-50", BudgetKeypad.displayResult(BudgetKeypad.evaluateMinor("100-150")))
    }

    @Test
    fun `从金额字符串预填`() {
        val s = BudgetKeypad.fromAmount("400.00")
        assertEquals("400", s.input)
        assertEquals(40000L, BudgetKeypad.evaluateMinor(s.expression))
        assertEquals("", BudgetKeypad.fromAmount("").input)
    }
}
