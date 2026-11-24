package com.paulinwiki.domain

/** Rótulos que mudam conforme o tipo de mídia. */
object MediaLabels {
    fun creator(s: Subcategory): String = when (s) {
        Subcategory.FILME -> "Direção"
        Subcategory.SERIE -> "Criação"
        Subcategory.JOGO -> "Desenvolvedora"
        Subcategory.ALBUM -> "Artista"
        Subcategory.LIVRO -> "Autor(a)"
        else -> "Criador"
    }

    fun favorites(s: Subcategory): String =
        if (s == Subcategory.ALBUM) "Faixas favoritas" else "Personagens favoritos"

    fun moment(s: Subcategory): String =
        if (s == Subcategory.LIVRO || s == Subcategory.ALBUM) "Trecho favorito" else "Momento favorito"

    fun hasPlatform(s: Subcategory): Boolean = s == Subcategory.JOGO

    fun hasFavorites(s: Subcategory): Boolean = s.category == Category.MIDIA
}
