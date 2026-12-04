package io.github.lfysbnzkdxr.ledgerflow.shared.money

/**
 * 金额值对象：以最小货币单位（分）存储，避免浮点误差。
 * 纯 Kotlin，app 与 hook 共用。
 */
@JvmInline
value class Money(val minor: Long) {

    operator fun plus(other: Money): Money = Money(minor + other.minor)
    operator fun minus(other: Money): Money = Money(minor - other.minor)
    operator fun unaryMinus(): Money = Money(-minor)

    /** 按数量比例分摊，尾差由调用方处理。 */
    fun allocate(ratio: Int, totalRatio: Int): Money =
        Money(Math.round(minor.toDouble() * ratio / totalRatio))

    companion object {
        val ZERO = Money(0)

        /** 从「元」字符串解析为分，使用 BigDecimal 避免精度丢失。 */
        fun fromYuan(input: String): Money {
            val decimal = input.trim().toBigDecimalOrNull()
                ?: throw IllegalArgumentException("非法金额: $input")
            return Money(decimal.movePointRight(2).toLong())
        }
    }

    override fun toString(): String {
        val sign = if (minor < 0) "-" else ""
        val abs = kotlin.math.abs(minor)
        return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }
}
