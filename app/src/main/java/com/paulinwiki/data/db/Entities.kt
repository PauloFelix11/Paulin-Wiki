package com.paulinwiki.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.LinkKind
import com.paulinwiki.domain.MediaStatus
import com.paulinwiki.domain.Subcategory
import kotlinx.serialization.Serializable

/**
 * Um artigo da wiki. Campos específicos de cada categoria ficam vazios nas outras.
 * Caminhos de imagem são relativos a filesDir (ex.: "images/<uuid>.jpg").
 */
@Serializable
@Entity(
    tableName = "articles",
    indices = [Index("category"), Index("parentId")],
    foreignKeys = [
        ForeignKey(
            entity = Article::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.SET_NULL,
            deferred = true,
        ),
    ],
)
data class Article(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: Category,
    val title: String,
    val imagePath: String? = null,
    val description: String = "",
    val feelings: String = "",
    val trivia: String = "",
    val googlePhotosUrl: String? = null,
    // Pessoas
    val fullName: String = "",
    val nicknames: String = "",
    val birthday: String = "",
    val hometown: String = "",
    val occupation: String = "",
    val relationship: String = "",
    val firstAppearance: String = "",
    // Lugares
    val parentId: Long? = null,
    val address: String = "",
    val firstVisit: String = "",
    // Mídias
    val originalTitle: String = "",
    val year: String = "",
    val genre: String = "",
    val creator: String = "",
    val platform: String = "",
    val status: MediaStatus? = null,
    val consumedAt: String = "",
    val ratingTenths: Int? = null,
    val favorites: String = "",
    val favoriteMoment: String = "",
    val tmdbId: Long? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    /** Marcado com ★ (filtro "Favoritos"). */
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
    /** A página do próprio Paulo (só uma). */
    @ColumnInfo(defaultValue = "0") val isOwner: Boolean = false,
    /** Campos extras por chave (página de Paulo: autoavaliação, favoritos, anotações). */
    @ColumnInfo(defaultValue = "{}") val extras: Map<String, String> = emptyMap(),
    /** Personagens (Histórias): nome, descrição com @ e foto. */
    @ColumnInfo(defaultValue = "[]") val characters: List<StoryCharacter> = emptyList(),
)

/** Um personagem de uma história. `id` é estável (para editar e trocar a foto sem confundir). */
@Serializable
data class StoryCharacter(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "",
    val description: String = "",
    val imagePath: String? = null,
)

@Serializable
@Entity(
    tableName = "article_subcategories",
    primaryKeys = ["articleId", "subcategory"],
    foreignKeys = [
        ForeignKey(Article::class, ["id"], ["articleId"], onDelete = ForeignKey.CASCADE, deferred = true),
    ],
)
data class ArticleSubcategory(val articleId: Long, val subcategory: Subcategory)

@Serializable
@Entity(
    tableName = "gallery_images",
    indices = [Index("articleId")],
    foreignKeys = [
        ForeignKey(Article::class, ["id"], ["articleId"], onDelete = ForeignKey.CASCADE, deferred = true),
    ],
)
data class GalleryImage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articleId: Long,
    val path: String,
    val position: Int,
    /** Legenda da foto (opcional). */
    @ColumnInfo(defaultValue = "") val caption: String = "",
)

@Serializable
@Entity(
    tableName = "article_links",
    primaryKeys = ["fromId", "toId", "kind"],
    indices = [Index("toId")],
    foreignKeys = [
        ForeignKey(Article::class, ["id"], ["fromId"], onDelete = ForeignKey.CASCADE, deferred = true),
        ForeignKey(Article::class, ["id"], ["toId"], onDelete = ForeignKey.CASCADE, deferred = true),
    ],
)
data class ArticleLink(val fromId: Long, val toId: Long, val kind: LinkKind)

/** Apresentação de um grupo de pessoas (IFTM, UFU, Obramax, Band): foto larga e descrição breve. */
@Serializable
@Entity(tableName = "group_intros")
data class GroupIntro(
    @PrimaryKey val subcategory: Subcategory,
    val imagePath: String? = null,
    @ColumnInfo(defaultValue = "") val description: String = "",
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
)
