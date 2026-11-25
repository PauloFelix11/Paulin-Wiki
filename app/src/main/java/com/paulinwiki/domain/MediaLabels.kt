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
        if (s == Subcategory.LIVRO) "Trecho favorito" else "Momento favorito"

    fun hasPlatform(s: Subcategory): Boolean = s == Subcategory.JOGO

    fun hasFavorites(s: Subcategory): Boolean = s.category == Category.MIDIA

    /** Álbuns não têm sinopse. */
    fun hasSynopsis(s: Subcategory?): Boolean = s != Subcategory.ALBUM

    /** Álbuns não têm trecho/momento favorito (só faixas favoritas). */
    fun hasMoment(s: Subcategory?): Boolean = s != Subcategory.ALBUM
}
