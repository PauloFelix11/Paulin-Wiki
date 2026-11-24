package com.paulinwiki.domain

import java.time.DateTimeException
import java.time.LocalDate
import java.time.Period

/** Aniversário em texto: "dd/mm/aaaa" ou "dd/mm" (ano opcional). */
object Birthday {
    private val pattern = Regex("""^(\d{1,2})/(\d{1,2})(?:/(\d{4}))?$""")

    private data class Parts(val day: Int, val month: Int, val year: Int?)

    private fun parse(text: String): Parts? {
        val m = pattern.matchEntire(text.trim()) ?: return null
        val (d, mo, y) = m.destructured
        val parts = Parts(d.toInt(), mo.toInt(), y.toIntOrNull())
        return try {
            // Sem ano, valida num ano bissexto para aceitar 29/02.
            LocalDate.of(parts.year ?: 2000, parts.month, parts.day)
            parts
        } catch (_: DateTimeException) {
            null
        }
    }

    fun isValid(text: String): Boolean = text.isBlank() || parse(text) != null

    fun age(text: String, today: LocalDate): Int? {
        val p = parse(text) ?: return null
        val year = p.year ?: return null
        val birth = LocalDate.of(year, p.month, p.day)
        if (birth.isAfter(today)) return null
        return Period.between(birth, today).years
    }
}
