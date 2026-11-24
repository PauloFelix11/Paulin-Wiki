package com.paulinwiki.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArticleOfTheDayTest {
    private val d = LocalDate.of(2026, 11, 24)

    private fun summary(id: Long, c: Category) =
        ArticleSummary(id, c, "Artigo $id", null, emptyList(), null, "", 0L)

    private val list = listOf(
        summary(1, Category.PESSOA), summary(2, Category.PESSOA), summary(3, Category.PESSOA),
        summary(4, Category.LUGAR), summary(5, Category.LUGAR),
        summary(6, Category.MIDIA), summary(7, Category.MIDIA), summary(8, Category.MIDIA), summary(9, Category.MIDIA),
    )

    @Test fun emptyListGivesNull() = assertNull(ArticleOfTheDay.pick(emptyList(), d))

    @Test fun sameDaySameArticleRegardlessOfOrder() =
        assertEquals(ArticleOfTheDay.pick(list, d), ArticleOfTheDay.pick(list.shuffled(), d))

    @Test fun overAYearEveryCategoryAppears() = assertEquals(
        Category.entries.toSet(),
        (0 until 365).map { ArticleOfTheDay.pick(list, d.plusDays(it.toLong()))!!.category }.toSet(),
    )

    @Test fun singleArticleIsAlwaysPicked() {
        val only = summary(42, Category.LUGAR)
        assertEquals(42L, ArticleOfTheDay.pick(listOf(only), d)!!.id)
    }

    @Test fun changesAcrossDays() {
        val picks = (0 until 30).map { ArticleOfTheDay.pick(list, d.plusDays(it.toLong()))!!.id }.toSet()
        assert(picks.size > 1)
    }
}
