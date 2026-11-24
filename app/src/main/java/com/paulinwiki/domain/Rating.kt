package com.paulinwiki.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Nota de 0,0 a 10,0 guardada em décimos inteiros (0..100). */
object Rating {
    const val MAX_TENTHS = 100

    fun format(tenths: Int): String = "${tenths / 10},${tenths % 10}"

    fun parse(text: String): Int? {
        val number = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
        val tenths = number.multiply(BigDecimal.TEN).setScale(0, RoundingMode.HALF_UP).toInt()
        return tenths.takeIf { it in 0..MAX_TENTHS }
    }

    fun clamp(tenths: Int): Int = tenths.coerceIn(0, MAX_TENTHS)
}
