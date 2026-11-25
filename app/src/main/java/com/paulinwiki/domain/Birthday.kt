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

    /**
     * Formata enquanto a pessoa digita: só números e barras, no máximo "dd/mm/aaaa", e a barra
     * entra sozinha depois do dia e do mês. Apagar não põe a barra de volta.
     */
    fun typed(old: String, new: String): String {
        val clean = new.filter { it.isDigit() || it == '/' }.replace(Regex("/{2,}"), "/").take(10)
        if (clean.length <= old.length) return clean
        if ('/' !in clean) {
            // Só números (digitados ou colados de uma vez): dd/mm/aaaa.
            return buildString {
                clean.take(8).forEachIndexed { i, c -> append(c); if (i == 1 || i == 3) append('/') }
            }
        }
        return if (Regex("""^\d{2}$|^\d{1,2}/\d{2}$""").matches(clean)) "$clean/" else clean
    }

    /** O próximo aniversário (hoje conta) e a idade que a pessoa faz, se o ano for conhecido. */
    data class Upcoming(val date: LocalDate, val daysUntil: Int, val turning: Int?)

    fun upcoming(text: String, today: LocalDate): Upcoming? {
        val p = parse(text) ?: return null
        fun on(year: Int): LocalDate =
            // 29/02 em ano comum: comemora no dia 28.
            if (p.month == 2 && p.day == 29 && !java.time.Year.isLeap(year.toLong())) LocalDate.of(year, 2, 28)
            else LocalDate.of(year, p.month, p.day)
        var date = on(today.year)
        if (date.isBefore(today)) date = on(today.year + 1)
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, date).toInt()
        val turning = p.year?.let { date.year - it }?.takeIf { it > 0 }
        return Upcoming(date, days, turning)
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
