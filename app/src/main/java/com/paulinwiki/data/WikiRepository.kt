package com.paulinwiki.data

import androidx.room.withTransaction
import com.paulinwiki.data.db.ArticleFull
import com.paulinwiki.data.db.ArticleLink
import com.paulinwiki.data.db.ArticleSubcategory
import com.paulinwiki.data.db.GalleryImage
import com.paulinwiki.data.db.GroupIntro
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.data.db.toSummary
import com.paulinwiki.data.images.ImageDeleter
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.LinkKind
import com.paulinwiki.domain.Mentions
import com.paulinwiki.domain.folded
import com.paulinwiki.domain.Subcategory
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

    /** ★: não muda a data de edição. */
    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun ownerId(): Long? = dao.ownerId()

    fun observeGroupIntro(sub: Subcategory): Flow<GroupIntro?> = dao.observeGroupIntro(sub)

    /** Salva a apresentação do grupo; a foto antiga (se trocada) é apagada. */
    suspend fun saveGroupIntro(intro: GroupIntro) {
        val old = dao.groupIntro(intro.subcategory)
        dao.upsertGroupIntro(intro.copy(description = intro.description.trim(), updatedAt = clock()))
        old?.imagePath?.let { if (it != intro.imagePath) images.delete(it) }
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

    /** Artigos citados com @ no texto deste. */
    fun observeMentionTargets(id: Long): Flow<List<ArticleSummary>> = dao.observeLinkTargets(id, LinkKind.MENCIONA).summaries()

    /** Artigos que citam este com @ ("Mencionado em"). */
    fun observeMentionedIn(id: Long): Flow<List<ArticleSummary>> = dao.observeLinkSources(id, LinkKind.MENCIONA).summaries()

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
            captions = full.orderedGallery.filter { it.caption.isNotBlank() }.associate { it.path to it.caption },
            linkedPeople = dao.linkTargetIds(id, LinkKind.LEMBRA_PESSOA),
        )
    }

    suspend fun save(draft: ArticleDraft): Long {
        val now = clock()
        val obsoleteFiles = mutableListOf<String>()
        val id = db.withTransaction {
            // Pets: a capa (cartões, buscas) é a primeira foto do carrossel.
            val a = if (draft.article.category == Category.PET) draft.article.copy(imagePath = draft.gallery.firstOrNull()) else draft.article
            if (a.isOwner && a.id == 0L && dao.ownerId() != null) throw IllegalStateException("Sua página já existe")
            var renamedFrom: String? = null
            val id = if (a.id == 0L) {
                dao.insert(a.copy(createdAt = now, updatedAt = now))
            } else {
                val old = dao.getArticle(a.id)
                if (old != null && old.title.trim() != a.title.trim()) renamedFrom = old.title
                old?.imagePath?.let { if (it != a.imagePath) obsoleteFiles += it }
                // Fotos de personagens que saíram ou foram trocadas.
                val keptCharacterPhotos = a.characters.mapNotNull { it.imagePath }.toSet()
                obsoleteFiles += old?.characters.orEmpty().mapNotNull { it.imagePath }.filter { it !in keptCharacterPhotos }
                dao.update(a.copy(createdAt = old?.createdAt ?: now, updatedAt = now))
                a.id
            }
            dao.clearSubcategories(id)
            dao.insertSubcategories(draft.subcategories.map { ArticleSubcategory(id, it) })

            val kept = draft.gallery.toSet() + listOfNotNull(a.imagePath) + a.characters.mapNotNull { it.imagePath }
            obsoleteFiles += dao.gallery(id).map { it.path }.filter { it !in kept }
            // Uma foto que continua em uso (ex.: capa do pet que só mudou de posição) nunca é apagada.
            obsoleteFiles.removeAll { it in kept }
            dao.clearGallery(id)
            dao.insertGallery(draft.gallery.mapIndexed { i, path -> GalleryImage(articleId = id, path = path, position = i, caption = draft.captions[path]?.trim().orEmpty()) })

            dao.clearLinks(id, LinkKind.LEMBRA_PESSOA)
            dao.insertLinks(
                draft.linkedPeople.distinct().filter { it != id }
                    .map { ArticleLink(id, it, LinkKind.LEMBRA_PESSOA) },
            )

            renamedFrom?.let { old -> renameMentions(id, old, a.title) }
            val byTitle = dao.idTitles().groupBy({ it.title.folded() }, { it.id })
            val captions = draft.gallery.mapNotNull { draft.captions[it] }
            val mentioned = (mentionText(a) + captions).flatMap(Mentions::titles)
                .mapNotNull { byTitle[it.folded()]?.firstOrNull() }
                .filter { it != id }
                .distinct()
            dao.clearLinks(id, LinkKind.MENCIONA)
            dao.insertLinks(mentioned.map { ArticleLink(id, it, LinkKind.MENCIONA) })
            id
        }
        obsoleteFiles.distinct().forEach(images::delete)
        return id
    }

    /** Quem menciona este artigo passa a mencionar o título novo. A data de edição deles não muda. */
    private suspend fun renameMentions(id: Long, old: String, new: String) {
        for (sourceId in dao.linkSourceIds(id, LinkKind.MENCIONA)) {
            val src = dao.getArticle(sourceId) ?: continue
            val fix = { t: String -> Mentions.rename(t, old, new) }
            dao.update(
                src.copy(
                    description = fix(src.description),
                    feelings = fix(src.feelings),
                    trivia = fix(src.trivia),
                    favorites = fix(src.favorites),
                    favoriteMoment = fix(src.favoriteMoment),
                    extras = src.extras.mapValues { (_, v) -> fix(v) },
                    characters = src.characters.map { it.copy(description = fix(it.description)) },
                ),
            )
            val gallery = dao.gallery(sourceId)
            val renamed = gallery.map { it.copy(caption = fix(it.caption)) }
            if (renamed != gallery) {
                dao.clearGallery(sourceId)
                dao.insertGallery(renamed)
            }
        }
    }

    suspend fun delete(id: Long) {
        val full = dao.getFull(id) ?: return
        val files = listOfNotNull(full.article.imagePath) + full.gallery.map { it.path } + full.article.characters.mapNotNull { it.imagePath }
        dao.delete(id)
        files.forEach(images::delete)
    }

    companion object {
        fun normalize(text: String): String = text.folded()

        /** Campos em que dá para mencionar artigos com @. */
        fun mentionText(a: com.paulinwiki.data.db.Article): List<String> =
            listOf(a.description, a.feelings, a.trivia, a.favorites, a.favoriteMoment) + a.extras.values +
                a.characters.map { it.description }
    }
}
