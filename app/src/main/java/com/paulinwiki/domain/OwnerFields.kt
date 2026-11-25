package com.paulinwiki.domain

/** Um campo extra da página de Paulo, guardado em `Article.extras[key]`. */
data class OwnerField(val key: String, val label: String, val sub: Subcategory? = null)

/** Os campos que só a página de Paulo tem (autoavaliação, favoritos e anotações). */
object OwnerFields {
    const val DEFAULT_TITLE = "Paulo"

    val selfAssessment = listOf(
        OwnerField("qualidades", "Qualidades"),
        OwnerField("pontos_a_melhorar", "Pontos a melhorar"),
        OwnerField("sonhos", "Sonhos e objetivos"),
        OwnerField("fase_atual", "Fase atual"),
    )

    val favoritePeople = OwnerField("pessoas_favoritas", "Pessoas favoritas")

    val favoriteMedia = listOf(
        OwnerField("filmes_favoritos", "Filmes", Subcategory.FILME),
        OwnerField("series_favoritas", "Séries", Subcategory.SERIE),
        OwnerField("jogos_favoritos", "Jogos", Subcategory.JOGO),
        OwnerField("albuns_favoritos", "Álbuns musicais", Subcategory.ALBUM),
        OwnerField("livros_favoritos", "Livros", Subcategory.LIVRO),
    )

    val notes = OwnerField("anotacoes", "Anotações")

    val all: List<OwnerField> = selfAssessment + favoritePeople + favoriteMedia + notes
}
