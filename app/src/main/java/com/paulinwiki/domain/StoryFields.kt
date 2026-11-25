package com.paulinwiki.domain

/**
 * Campos das Histórias guardados em `Article.extras` (título = título do artigo, gênero = `genre`,
 * resumo = `description`, personagens = `characters`).
 */
object StoryFields {
    val since = OwnerField("desde", "Desde quando")
    val published = OwnerField("publicada", "Já foi publicada?")
    val publishedOptions = listOf("Sim", "Não")

    val seasons = OwnerField("temporadas", "Temporadas ou livros")
    val plans = OwnerField("planos", "Planos futuros")

    /** Textos longos depois do resumo e dos personagens. */
    val texts = listOf(seasons, plans)
}
