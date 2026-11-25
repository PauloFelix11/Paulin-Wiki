package com.paulinwiki.domain

/** Campos dos pets guardados em `Article.extras` (nome = título, apelidos = `nicknames`, apresentação = `description`). */
object PetFields {
    /** A galeria dos pets é o carrossel do topo. */
    const val MAX_PHOTOS = 15

    val species = OwnerField("especie", "Espécie")
    val age = OwnerField("idade", "Idade aproximada")

    val story = OwnerField("historia", "História")
    val likes = OwnerField("gostos", "Gostos")
    val quirks = OwnerField("manias", "Manias e particularidades")

    /** Textos longos, na ordem da página (depois da apresentação). */
    val texts = listOf(story, likes, quirks)
}
