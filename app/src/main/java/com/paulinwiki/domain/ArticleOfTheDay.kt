package com.paulinwiki.domain

import java.time.LocalDate
import kotlin.random.Random

/** O artigo escolhido num dia, guardado para não mudar até o dia seguinte. */
data class DailyPick(val date: LocalDate, val articleId: Long)

/** Guarda o artigo do dia (no app: DataStore; nos testes: memória). */
interface DailyPickStore {
    suspend fun load(): DailyPick?
    suspend fun save(pick: DailyPick)
}

class MemoryDailyPickStore : DailyPickStore {
    @Volatile private var pick: DailyPick? = null
    override suspend fun load() = pick
    override suspend fun save(pick: DailyPick) { this.pick = pick }
}

/** Sorteia uma categoria e, nela, um artigo. O sorteio fica guardado o dia todo. */
object ArticleOfTheDay {
    /**
     * O artigo do dia: o já sorteado hoje, se ainda existir (criar páginas novas não muda);
     * senão, um sorteio novo.
     */
    fun resolve(articles: List<ArticleSummary>, date: LocalDate, saved: DailyPick?): ArticleSummary? {
        if (saved != null && saved.date == date) articles.firstOrNull { it.id == saved.articleId }?.let { return it }
        return pick(articles, date)
    }

    fun pick(articles: List<ArticleSummary>, date: LocalDate): ArticleSummary? {
        if (articles.isEmpty()) return null
        val random = Random(date.toEpochDay())
        val categories = articles.map { it.category }.distinct().sortedBy { it.ordinal }
        val category = categories[random.nextInt(categories.size)]
        val pool = articles.filter { it.category == category }.sortedBy { it.id }
        return pool[random.nextInt(pool.size)]
    }
}
