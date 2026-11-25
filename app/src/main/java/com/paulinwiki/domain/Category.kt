package com.paulinwiki.domain

enum class Category(val label: String) {
    PESSOA("Pessoas"),
    LUGAR("Lugares"),
    MIDIA("Mídias"),
    PET("Pets"),
    STORY("Histórias");

    /** Categorias sem grupo/tipo (pets e histórias não se dividem em subcategorias). */
    val hasSubcategories: Boolean get() = this != PET && this != STORY

    /** Categorias pessoais: a IA usa só as anotações (sem busca na web). */
    val aiNotesOnly: Boolean get() = this == PESSOA || this == PET || this == STORY

    /** Só pessoas podem estar em mais de um grupo (ex.: IFTM e UFU). */
    val multipleSubcategories: Boolean get() = this == PESSOA
}

enum class Subcategory(val category: Category, val label: String) {
    IFTM(Category.PESSOA, "IFTM"),
    FAMILIA(Category.PESSOA, "Família"),
    UFU(Category.PESSOA, "UFU"),
    BAND(Category.PESSOA, "Band"),
    OBRAMAX(Category.PESSOA, "Obramax"),
    OUTROS(Category.PESSOA, "Outros"),

    LOCAL(Category.LUGAR, "Lugar"),
    BAIRRO(Category.LUGAR, "Bairro"),
    CIDADE(Category.LUGAR, "Cidade"),
    ESTADO(Category.LUGAR, "Estado"),
    PAIS(Category.LUGAR, "País"),

    FILME(Category.MIDIA, "Filmes"),
    SERIE(Category.MIDIA, "Séries"),
    JOGO(Category.MIDIA, "Jogos"),
    ALBUM(Category.MIDIA, "Álbuns musicais"),
    LIVRO(Category.MIDIA, "Livros");

    /** Grupos com apresentação (foto larga do lugar e descrição breve) no topo da lista. */
    val hasIntro: Boolean get() = this == IFTM || this == UFU || this == OBRAMAX || this == BAND

    companion object {
        fun of(category: Category): List<Subcategory> = entries.filter { it.category == category }
    }
}

enum class MediaStatus(val label: String) {
    QUERO_VER("Quero ver"),
    EM_ANDAMENTO("Em andamento"),
    CONCLUIDO("Concluído"),
    ABANDONADO("Abandonado"),
}

/** LEMBRA_PESSOA: "Pessoas que me lembram" (mídia → pessoa). MENCIONA: `@[Título]` no texto. */
enum class LinkKind { LEMBRA_PESSOA, MENCIONA }
