package com.paulinwiki.data

import androidx.room.withTransaction
import com.paulinwiki.data.db.ArticleFull
import com.paulinwiki.data.db.ArticleLink
import com.paulinwiki.data.db.ArticleSubcategory
import com.paulinwiki.data.db.GalleryImage
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.data.db.toSummary
import com.paulinwiki.data.images.ImageDeleter
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.LinkKind
import com.paulinwiki.domain.Subcategory
import java.text.Normalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WikiRepository(
    private val db: WikiDatabase,
    private val images: ImageDeleter,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.articles()

    private fun Flow<List<ArticleFull>>.summaries() = map { list -> list.map { it.toSummary() } }

    fun observeArticle(id: Long): Flow<ArticleFull?> = dao.observeFull(id)

    fun observeAll(): Flow<List<ArticleSummary>> = dao.observeAllFull().summaries()

    fun observeCategory(c: Category, sub: Subcategory?): Flow<List<ArticleSummary>> =
        dao.observeCategoryFull(c).summaries().map { list ->
            if (sub == null) list else list.filter { sub in it.subcategories }
        }

    fun observeRecent(limit: Int): Flow<List<ArticleSummary>> = dao.observeRecentFull(limit).summaries()

    fun observeCounts(): Flow<Map<Category, Int>> = dao.observeCounts().map { rows ->
        val byCategory = rows.associate { it.category to it.count }
        Category.entries.associateWith { byCategory[it] ?: 0 }
    }

    fun observeLinkedPeople(mediaId: Long): Flow<List<ArticleSummary>> =
        dao.observeLinkTargets(mediaId, LinkKind.LEMBRA_PESSOA).summaries()

    fun observeAppearances(personId: Long): Flow<List<ArticleSummary>> =
        dao.observeLinkSources(personId, LinkKind.LEMBRA_PESSOA).summaries()

    fun observeChildPlaces(placeId: Long): Flow<List<ArticleSummary>> = dao.observeChildren(placeId).summaries()

    /** Lugares acima deste, da raiz até o pai (sem incluir o próprio). Seguro contra ciclos. */
    suspend fun placeTrail(placeId: Long): List<ArticleSummary> {
        val trail = mutableListOf<ArticleSummary>()
        val seen = mutableSetOf(placeId)
        var parentId = dao.getArticle(placeId)?.parentId
        while (parentId != null && seen.add(parentId)) {
            val parent = dao.getFull(parentId) ?: break
            trail += parent.toSummary()
            parentId = parent.article.parentId
        }
        return trail.reversed()
    }

    suspend fun descendantPlaceIds(placeId: Long): Set<Long> {
        val result = mutableSetOf<Long>()
        val queue = ArrayDeque(listOf(placeId))
        while (queue.isNotEmpty()) {
            for (child in dao.childIds(queue.removeFirst())) {
                if (child != placeId && result.add(child)) queue += child
            }
        }
        return result
    }

    suspend fun search(query: String): List<ArticleSummary> {
        val q = normalize(query)
        if (q.isBlank()) return emptyList()
        return dao.getAllFull()
            .filter { full ->
                val a = full.article
                listOf(a.title, a.nicknames, a.fullName, a.originalTitle, a.description)
                    .any { normalize(it).contains(q) }
            }
            .map { it.toSummary() }
            .sortedWith(compareBy({ it.category.ordinal }, { normalize(it.title) }))
    }

    suspend fun loadDraft(id: Long): ArticleDraft? {
        val full = dao.getFull(id) ?: return null
        return ArticleDraft(
            article = full.article,
            subcategories = full.subcategoryList.toSet(),
            gallery = full.orderedGallery.map { it.path },
            linkedPeople = dao.linkTargetIds(id, LinkKind.LEMBRA_PESSOA),
        )
    }

    suspend fun save(draft: ArticleDraft): Long {
        val now = clock()
        val obsoleteFiles = mutableListOf<String>()
        val id = db.withTransaction {
            val a = draft.article
            val id = if (a.id == 0L) {
                dao.insert(a.copy(createdAt = now, updatedAt = now))
            } else {
                val old = dao.getArticle(a.id)
                old?.imagePath?.let { if (it != a.imagePath) obsoleteFiles += it }
                dao.update(a.copy(createdAt = old?.createdAt ?: now, updatedAt = now))
                a.id
            }
            dao.clearSubcategories(id)
            dao.insertSubcategories(draft.subcategories.map { ArticleSubcategory(id, it) })

            val kept = draft.gallery.toSet()
            obsoleteFiles += dao.gallery(id).map { it.path }.filter { it !in kept }
            dao.clearGallery(id)
            dao.insertGallery(draft.gallery.mapIndexed { i, path -> GalleryImage(articleId = id, path = path, position = i) })

            dao.clearLinks(id, LinkKind.LEMBRA_PESSOA)
            dao.insertLinks(
                draft.linkedPeople.distinct().filter { it != id }
                    .map { ArticleLink(id, it, LinkKind.LEMBRA_PESSOA) },
            )
            id
        }
        obsoleteFiles.forEach(images::delete)
        return id
    }

    suspend fun delete(id: Long) {
        val full = dao.getFull(id) ?: return
        val files = listOfNotNull(full.article.imagePath) + full.gallery.map { it.path }
        dao.delete(id)
        files.forEach(images::delete)
    }

    companion object {
        fun normalize(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .lowercase()
                .trim()
    }
}
