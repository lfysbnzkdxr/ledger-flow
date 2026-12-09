package io.github.lfysbnzkdxr.ledgerflow.app.presentation.budget

import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 预算数字键盘的表达式状态。
 *
 * - [committed]：已提交的算式前缀，以运算符结尾或为空，如 "300+" / "300+100-" / ""
 * - [input]：当前正在输入的操作数
 * - 完整算式 = committed + input（第二行显示）
 * - 第一行显示 evaluateMinor(完整算式) 的实时结果
 */
data class KeypadState(
    val committed: String = "",
    val input: String = "",
) {
    val expression: String get() = committed + input
}

/** 预算键盘的纯逻辑（无 Compose 依赖，便于 JVM 单测）。 */
object BudgetKeypad {

    /** 输入数字；小数最多两位，整数无前导 0。 */
    fun digit(state: KeypadState, d: Char): KeypadState {
        var input = state.input
        val dot = input.indexOf('.')
        if (dot >= 0 && input.length - dot - 1 >= 2) return state
        input = if (input == "0") d.toString() else input + d
        return state.copy(input = input)
    }

    fun dot(state: KeypadState): KeypadState {
        if (state.input.contains('.')) return state
        return state.copy(input = if (state.input.isEmpty()) "0." else state.input + ".")
    }

    /**
     * 按 + / −：把当前输入段连同运算符提交进算式，开始新的输入段。
     * 若当前无输入且算式以运算符结尾，则替换末尾运算符（允许改主意）。
     */
    fun operator(state: KeypadState, op: Char): KeypadState {
        if (state.input.isEmpty()) {
            val c = state.committed
            if (c.isEmpty()) return state
            if (c.last() == '+' || c.last() == '-') return state.copy(committed = c.dropLast(1) + op)
            return state
        }
        return state.copy(committed = state.committed + state.input + op, input = "")
    }

    /** 退格：先删当前输入的最后一位；输入为空时删算式末尾的运算符。 */
    fun backspace(state: KeypadState): KeypadState {
        if (state.input.isNotEmpty()) return state.copy(input = state.input.dropLast(1))
        val c = state.committed
        if (c.isEmpty()) return state
        return state.copy(committed = c.dropLast(1))
    }

    fun clear(): KeypadState = KeypadState()

    /** 从金额字符串初始化（如 "400.00" → input "400"），用于打开面板时预填。 */
    fun fromAmount(amount: String): KeypadState {
        val normalized = amount.trim().ifEmpty { "0" }
        val minor = runCatching { Money.fromYuan(normalized).minor }.getOrDefault(0L)
        return KeypadState(input = if (minor == 0L) "" else displayResult(minor))
    }

    /** 解析仅含 + - 与数字/小数点的算式，返回「分」，四舍五入到整数分。 */
    fun evaluateMinor(expr: String): Long {
        if (expr.isBlank()) return 0L
        var total = BigDecimal.ZERO
        var sign = 1
        val sb = StringBuilder()
        fun flush() {
            if (sb.isNotEmpty()) {
                val value = BigDecimal(sb.toString()).multiply(BigDecimal("100"))
                total = if (sign > 0) total.add(value) else total.subtract(value)
                sb.setLength(0)
            }
        }
        for (ch in expr) {
            when (ch) {
                '+' -> { flush(); sign = 1 }
                '-' -> { flush(); sign = -1 }
                in '0'..'9', '.' -> sb.append(ch)
            }
        }
        flush()
        return total.setScale(0, RoundingMode.HALF_UP).toLong()
    }

    /** 第一行显示：整数金额省略小数（如 400），非整数保留两位（如 400.50）。 */
    fun displayResult(minor: Long): String {
        val abs = kotlin.math.abs(minor)
        val sign = if (minor < 0) "-" else ""
        return if (abs % 100 == 0L) "$sign${abs / 100}" else "$sign${Money(abs)}"
    }
}
