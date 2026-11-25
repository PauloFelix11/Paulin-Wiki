package com.paulinwiki.domain

/** O mínimo de um artigo para listas, cards e o artigo do dia. */
data class ArticleSummary(
    val id: Long,
    val category: Category,
    val title: String,
    val imagePath: String?,
    val subcategories: List<Subcategory>,
    val ratingTenths: Int?,
    val excerpt: String,
    val updatedAt: Long,
    /** Gêneros (só usados como categoria em Jogos e Álbuns). */
    val genres: List<String> = emptyList(),
    val favorite: Boolean = false,
    val isOwner: Boolean = false,
    /** Só pessoas: "dd/mm/aaaa" ou "dd/mm" (vazio = sem data). */
    val birthday: String = "",
)
