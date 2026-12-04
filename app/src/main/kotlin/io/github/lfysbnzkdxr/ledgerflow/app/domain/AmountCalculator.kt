package io.github.lfysbnzkdxr.ledgerflow.app.domain

import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import java.math.BigDecimal

/**
 * 金额计算器（纯函数，无 Android 依赖，可单测）。
 * 支撑 PRD §3.1 常驻键盘的 ±×÷ 运算，输入按「元」字符串处理，结果四舍五入到分。
 *
 * 采用两操作数模型（类似简易计算器）：left [op] right，按运算符/等号时结算。
 * 例如 35 + 20 × ... 依次左结合，符合记账场景的心算习惯（不做优先级，避免歧义）。
 */
class AmountCalculator {

    private var display: String = ""
    private var left: BigDecimal? = null
    private var pendingOp: Char? = null
    private var replaceDisplay: Boolean = false

    val displayValue: String get() = display

    /** 数字键与小数点。 */
    fun input(key: String) {
        when (key) {
            "." -> {
                if (replaceDisplay) { display = "0."; replaceDisplay = false }
                else if (!display.contains('.')) display = if (display.isEmpty()) "0." else "$display."
            }
            in "0".."9" -> {
                if (replaceDisplay || display == "0") {
                    display = key
                    replaceDisplay = false
                } else {
                    display += key
                }
            }
        }
    }

    /** 退格。 */
    fun backspace() {
        if (replaceDisplay) return
        display = when {
            display.length <= 1 -> ""
            else -> display.dropLast(1)
        }
    }

    /** 运算符键：+ − × ÷。 */
    fun operator(op: Char) {
        require(op in listOf('+', '−', '×', '÷')) { "不支持的运算符: $op" }
        val current = display.toBigDecimalOrNull() ?: return
        if (left != null && pendingOp != null && !replaceDisplay) {
            left = apply(left!!, current, pendingOp!!)
            display = format(left!!)
        } else {
            left = current
        }
        pendingOp = op
        replaceDisplay = true
    }

    /** 等号：结算并清空运算符状态。 */
    fun equals() {
        val current = display.toBigDecimalOrNull() ?: return
        if (left != null && pendingOp != null) {
            val result = apply(left!!, current, pendingOp!!)
            display = format(result)
            left = null
            pendingOp = null
            replaceDisplay = true
        }
    }

    /**
     * 当前表达式对应的金额（分）；非法输入返回 null。
     * 键盘布局无「=」键（PRD §3.1），因此保存时自动结算未决运算：
     * 若存在 pendingOp 且已输入右操作数，返回 left op display；
     * 若刚按下运算符还没输入右操作数，返回 left；否则返回 display。
     * 本方法不修改内部状态，可安全多次调用。
     */
    fun result(): Money? {
        val current = display.toBigDecimalOrNull() ?: return null
        val final = when {
            left != null && pendingOp != null && !replaceDisplay -> apply(left!!, current, pendingOp!!)
            left != null && pendingOp != null && replaceDisplay -> left!!
            else -> current
        }
        return Money(final.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).toLong())
    }

    /** 是否有待结算的运算符（用于 UI 显示结算预览）。 */
    fun hasPendingOperation(): Boolean = pendingOp != null

    /**
     * UI 显示文本：有待决运算时显示结算预览（如 10+5×2 显示 30），
     * 否则显示原始输入（保留小数点等中间态）。
     */
    fun displayText(): String = result()?.let {
        val abs = kotlin.math.abs(it.minor)
        val sign = if (it.minor < 0) "-" else ""
        val raw = if (hasPendingOperation()) "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
                  else display
        raw
    } ?: display

    /** 清空全部状态。 */
    fun clear() {
        display = ""
        left = null
        pendingOp = null
        replaceDisplay = false
    }

    /** 从既有金额（分）回填显示，用于编辑模式。 */
    fun load(minor: Long) {
        display = format(BigDecimal(minor).movePointLeft(2))
        left = null
        pendingOp = null
        replaceDisplay = false
    }

    companion object {
        private fun apply(a: BigDecimal, b: BigDecimal, op: Char): BigDecimal = when (op) {
            '+' -> a + b
            '−' -> a - b
            '×' -> a * b
            '÷' -> if (b.compareTo(BigDecimal.ZERO) == 0) a else a.divide(b, 4, java.math.RoundingMode.HALF_UP)
            else -> a
        }

        private fun format(v: BigDecimal): String =
            v.setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                .let { if (it.contains('.')) it else it }
    }
}
