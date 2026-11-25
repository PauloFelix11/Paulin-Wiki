package com.paulinwiki.data.db

import com.paulinwiki.domain.Genres
import com.paulinwiki.domain.Mentions

import androidx.room.Embedded
import androidx.room.Relation
import com.paulinwiki.domain.ArticleSummary

data class ArticleFull(
    @Embedded val article: Article,
    @Relation(parentColumn = "id", entityColumn = "articleId")
    val subcategories: List<ArticleSubcategory>,
    @Relation(parentColumn = "id", entityColumn = "articleId")
    val gallery: List<GalleryImage>,
) {
    val orderedGallery: List<GalleryImage> get() = gallery.sortedBy { it.position }
    val subcategoryList get() = subcategories.map { it.subcategory }.sortedBy { it.ordinal }
}

private const val EXCERPT_MAX = 160

fun excerptOf(text: String): String {
    val clean = text.replace(Regex("\\s+"), " ").trim()
    if (clean.length <= EXCERPT_MAX) return clean
    val cut = clean.take(EXCERPT_MAX)
    val lastSpace = cut.lastIndexOf(' ')
    return (if (lastSpace > 0) cut.take(lastSpace) else cut).trimEnd() + "…"
}

fun ArticleFull.toSummary(): ArticleSummary = ArticleSummary(
    id = article.id,
    category = article.category,
    title = article.title,
    imagePath = article.imagePath,
    subcategories = subcategoryList,
    ratingTenths = article.ratingTenths,
    excerpt = excerptOf(Mentions.plain(article.description)),
    updatedAt = article.updatedAt,
    genres = Genres.split(article.genre),
    favorite = article.favorite,
    isOwner = article.isOwner,
    birthday = if (article.category == com.paulinwiki.domain.Category.PESSOA) article.birthday else "",
)
