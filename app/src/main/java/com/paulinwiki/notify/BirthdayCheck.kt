package com.paulinwiki.notify

import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.BirthdayEntry
import com.paulinwiki.domain.Birthdays
import java.time.LocalDate

/** Quem já recebeu o aviso hoje (para não avisar duas vezes no mesmo dia). */
interface NotifiedStore {
    suspend fun notified(date: LocalDate): Set<Long>
    suspend fun markNotified(date: LocalDate, ids: Set<Long>)
}

/** Mostra os avisos. Devolve false quando não deu para avisar (ex.: notificações desligadas). */
interface BirthdayNotifications {
    fun person(entry: BirthdayEntry): Boolean
    fun owner(entry: BirthdayEntry): Boolean
}

/**
 * A checagem do dia: avisa de cada aniversário de hoje uma vez só. O de Paulo (dono da wiki)
 * ganha o aviso extraespecial. Roda no agendamento diário e quando o app abre.
 */
class BirthdayCheck(
    private val people: suspend () -> List<ArticleSummary>,
    private val store: NotifiedStore,
    private val notifications: BirthdayNotifications,
    private val today: () -> LocalDate = LocalDate::now,
) {
    suspend fun run(): List<BirthdayEntry> {
        val date = today()
        val already = store.notified(date)
        val todays = Birthdays.upcoming(people(), date).filter { it.upcoming.daysUntil == 0 && it.person.id !in already }
        val sent = todays.filter { e -> if (e.person.isOwner) notifications.owner(e) else notifications.person(e) }
        if (sent.isNotEmpty()) store.markNotified(date, already + sent.map { it.person.id })
        return sent
    }
}
