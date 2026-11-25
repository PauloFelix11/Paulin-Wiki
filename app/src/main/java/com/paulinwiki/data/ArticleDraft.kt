package com.paulinwiki.data

import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Subcategory

/** Tudo o que a tela de edição salva de uma vez. `gallery` são caminhos relativos, em ordem. */
data class ArticleDraft(
    val article: Article,
    val subcategories: Set<Subcategory>,
    val gallery: List<String>,
    val linkedPeople: List<Long>,
    /** Legenda de cada foto da galeria (caminho → legenda). Fotos sem legenda ficam de fora. */
    val captions: Map<String, String> = emptyMap(),
)
