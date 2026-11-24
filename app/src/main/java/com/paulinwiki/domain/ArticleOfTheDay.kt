package com.paulinwiki.domain

import java.time.LocalDate
import kotlin.random.Random

/** Sorteia uma categoria e, nela, um artigo — o mesmo o dia todo. */
object ArticleOfTheDay {
    fun pick(articles: List<ArticleSummary>, date: LocalDate): ArticleSummary? {
        if (articles.isEmpty()) return null
        val random = Random(date.toEpochDay())
        val categories = articles.map { it.category }.distinct().sortedBy { it.ordinal }
        val category = categories[random.nextInt(categories.size)]
        val pool = articles.filter { it.category == category }.sortedBy { it.id }
        return pool[random.nextInt(pool.size)]
    }
}
