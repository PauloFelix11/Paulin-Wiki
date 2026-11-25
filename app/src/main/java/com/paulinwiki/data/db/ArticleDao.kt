package com.paulinwiki.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.LinkKind
import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.flow.Flow

data class CategoryCount(val category: Category, val count: Int)

data class IdTitle(val id: Long, val title: String)

@Dao
interface ArticleDao {
    @Transaction @Query("SELECT * FROM articles WHERE id = :id")
    fun observeFull(id: Long): Flow<ArticleFull?>

    @Transaction @Query("SELECT * FROM articles WHERE id = :id")
    suspend fun getFull(id: Long): ArticleFull?

    @Transaction @Query("SELECT * FROM articles")
    fun observeAllFull(): Flow<List<ArticleFull>>

    @Transaction @Query("SELECT * FROM articles")
    suspend fun getAllFull(): List<ArticleFull>

    @Transaction @Query("SELECT * FROM articles WHERE category = :category")
    fun observeCategoryFull(category: Category): Flow<List<ArticleFull>>

    @Transaction @Query("SELECT * FROM articles ORDER BY updatedAt DESC, id DESC LIMIT :limit")
    fun observeRecentFull(limit: Int): Flow<List<ArticleFull>>

    @Query("SELECT category, COUNT(*) AS count FROM articles GROUP BY category")
    fun observeCounts(): Flow<List<CategoryCount>>

    @Transaction
    @Query(
        "SELECT a.* FROM articles a JOIN article_links l ON l.toId = a.id " +
            "WHERE l.fromId = :fromId AND l.kind = :kind ORDER BY a.title COLLATE NOCASE",
    )
    fun observeLinkTargets(fromId: Long, kind: LinkKind): Flow<List<ArticleFull>>

    @Transaction
    @Query(
        "SELECT a.* FROM articles a JOIN article_links l ON l.fromId = a.id " +
            "WHERE l.toId = :toId AND l.kind = :kind ORDER BY a.title COLLATE NOCASE",
    )
    fun observeLinkSources(toId: Long, kind: LinkKind): Flow<List<ArticleFull>>

    @Transaction @Query("SELECT * FROM articles WHERE parentId = :parentId ORDER BY title COLLATE NOCASE")
    fun observeChildren(parentId: Long): Flow<List<ArticleFull>>

    @Query("SELECT * FROM articles WHERE id = :id")
    suspend fun getArticle(id: Long): Article?

    @Query("SELECT id FROM articles WHERE parentId = :id")
    suspend fun childIds(id: Long): List<Long>

    @Query("UPDATE articles SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("SELECT id FROM articles WHERE isOwner = 1 ORDER BY id LIMIT 1")
    suspend fun ownerId(): Long?

    @Query("SELECT * FROM group_intros WHERE subcategory = :sub")
    fun observeGroupIntro(sub: Subcategory): Flow<GroupIntro?>

    @Query("SELECT * FROM group_intros WHERE subcategory = :sub")
    suspend fun groupIntro(sub: Subcategory): GroupIntro?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroupIntro(intro: GroupIntro)

    @Query("SELECT * FROM group_intros ORDER BY subcategory") suspend fun allGroupIntros(): List<GroupIntro>
    @Query("DELETE FROM group_intros") suspend fun deleteAllGroupIntros()
    @Insert suspend fun insertAllGroupIntros(items: List<GroupIntro>)

    @Insert suspend fun insert(article: Article): Long
    @Update suspend fun update(article: Article)

    @Query("DELETE FROM articles WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM article_subcategories WHERE articleId = :id")
    suspend fun clearSubcategories(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubcategories(items: List<ArticleSubcategory>)

    @Query("SELECT * FROM gallery_images WHERE articleId = :id ORDER BY position")
    suspend fun gallery(id: Long): List<GalleryImage>

    @Query("DELETE FROM gallery_images WHERE articleId = :id")
    suspend fun clearGallery(id: Long)

    @Insert suspend fun insertGallery(items: List<GalleryImage>)

    @Query("SELECT id, title FROM articles")
    suspend fun idTitles(): List<IdTitle>

    @Query("SELECT fromId FROM article_links WHERE toId = :id AND kind = :kind")
    suspend fun linkSourceIds(id: Long, kind: LinkKind): List<Long>

    @Query("SELECT toId FROM article_links WHERE fromId = :id AND kind = :kind")
    suspend fun linkTargetIds(id: Long, kind: LinkKind): List<Long>

    @Query("DELETE FROM article_links WHERE fromId = :id AND kind = :kind")
    suspend fun clearLinks(id: Long, kind: LinkKind)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLinks(items: List<ArticleLink>)

    // Backup
    @Query("SELECT * FROM articles ORDER BY id") suspend fun allArticles(): List<Article>
    @Query("SELECT * FROM article_subcategories") suspend fun allSubcategories(): List<ArticleSubcategory>
    @Query("SELECT * FROM gallery_images ORDER BY articleId, position") suspend fun allGallery(): List<GalleryImage>
    @Query("SELECT * FROM article_links") suspend fun allLinks(): List<ArticleLink>
    @Query("DELETE FROM articles") suspend fun deleteAllArticles()
    @Insert suspend fun insertArticles(items: List<Article>)
    @Insert suspend fun insertAllSubcategories(items: List<ArticleSubcategory>)
    @Insert suspend fun insertAllGallery(items: List<GalleryImage>)
    @Insert suspend fun insertAllLinks(items: List<ArticleLink>)
}
