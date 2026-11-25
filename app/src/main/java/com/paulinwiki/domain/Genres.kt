package com.paulinwiki.domain

/**
 * Gêneros de Jogos e Álbuns como categorias, tirados do campo Gênero (texto livre).
 * "RPG, Ação; Mundo aberto" = três gêneros. Iguais sem acento/maiúsculas contam como um.
 */
object Genres {
    private val SEPARATORS = Regex("[,;/]")

    fun appliesTo(sub: Subcategory?): Boolean = sub == Subcategory.JOGO || sub == Subcategory.ALBUM

    fun split(field: String): List<String> =
        field.split(SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.folded() }

    /** Todos os gêneros de vários campos, em ordem alfabética, com a primeira grafia encontrada. */
    fun collect(fields: List<String>): List<String> =
        fields.flatMap(::split).distinctBy { it.folded() }.sortedBy { it.folded() }

    fun matches(field: String, genre: String): Boolean = split(field).any { it.folded() == genre.folded() }

    /** Acrescenta o gênero ao campo, se ainda não estiver lá. */
    fun add(field: String, genre: String): String {
        if (matches(field, genre)) return field
        val base = field.trim().trimEnd(',', ';', '/', ' ')
        return if (base.isEmpty()) genre else "$base, $genre"
    }
}
