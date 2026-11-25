package com.paulinwiki.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.data.db.Article
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.data.images.ImageDeleter
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WikiRepositoryTest {
    private class FakeDeleter : ImageDeleter {
        val deleted = mutableListOf<String>()
        override fun delete(path: String) { deleted += path }
    }

    private lateinit var db: WikiDatabase
    private lateinit var repo: WikiRepository
    private val deleter = FakeDeleter()
    private var now = 1_000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), WikiDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = WikiRepository(db, deleter) { now }
    }

    @After fun tearDown() = db.close()

    private fun person(title: String, vararg subs: Subcategory, image: String? = null, gallery: List<String> = emptyList()) =
        ArticleDraft(Article(category = Category.PESSOA, title = title, imagePath = image), subs.toSet(), gallery, emptyList())

    private fun place(title: String, parentId: Long? = null) =
        ArticleDraft(Article(category = Category.LUGAR, title = title, parentId = parentId), setOf(Subcategory.CIDADE), emptyList(), emptyList())

    private fun media(title: String, people: List<Long> = emptyList()) =
        ArticleDraft(Article(category = Category.MIDIA, title = title), setOf(Subcategory.FILME), emptyList(), people)

    @Test fun save_insertsAndSetsTimestamps() = runTest {
        val id = repo.save(person("Ana", Subcategory.IFTM))
        assertTrue(id > 0)
        val a1 = repo.observeArticle(id).first()!!.article
        assertEquals(1_000L, a1.createdAt)
        assertEquals(1_000L, a1.updatedAt)
        now = 2_000L
        repo.save(repo.loadDraft(id)!!.let { it.copy(article = it.article.copy(title = "Ana Maria")) })
        val a2 = repo.observeArticle(id).first()!!.article
        assertEquals(1_000L, a2.createdAt)
        assertEquals(2_000L, a2.updatedAt)
        assertEquals("Ana Maria", a2.title)
    }

    @Test fun save_personWithTwoGroups_appearsInBothFilters() = runTest {
        repo.save(person("Bia", Subcategory.IFTM, Subcategory.UFU))
        assertEquals(listOf("Bia"), repo.observeCategory(Category.PESSOA, Subcategory.IFTM).first().map { it.title })
        assertEquals(listOf("Bia"), repo.observeCategory(Category.PESSOA, Subcategory.UFU).first().map { it.title })
        assertTrue(repo.observeCategory(Category.PESSOA, Subcategory.FAMILIA).first().isEmpty())
        assertEquals(1, repo.observeCategory(Category.PESSOA, null).first().size)
    }

    @Test fun save_replacesGallery_andDeletesRemovedFiles() = runTest {
        val id = repo.save(person("Caio", Subcategory.UFU, gallery = listOf("images/a.jpg", "images/b.jpg")))
        val draft = repo.loadDraft(id)!!
        repo.save(draft.copy(gallery = listOf("images/b.jpg", "images/c.jpg")))
        assertEquals(listOf("images/a.jpg"), deleter.deleted)
        assertEquals(listOf("images/b.jpg", "images/c.jpg"), repo.observeArticle(id).first()!!.orderedGallery.map { it.path })
    }

    @Test fun save_changingProfileImage_deletesOldFile() = runTest {
        val id = repo.save(person("Duda", Subcategory.OUTROS, image = "images/old.jpg"))
        val draft = repo.loadDraft(id)!!
        repo.save(draft.copy(article = draft.article.copy(imagePath = "images/new.jpg")))
        assertEquals(listOf("images/old.jpg"), deleter.deleted)
    }

    @Test fun delete_person_removesLinksAndFiles() = runTest {
        val p = repo.save(person("Eva", Subcategory.FAMILIA, image = "images/p.jpg", gallery = listOf("images/g1.jpg")))
        val m = repo.save(media("Filme", listOf(p)))
        assertEquals(listOf(p), repo.observeLinkedPeople(m).first().map { it.id })
        repo.delete(p)
        assertTrue(repo.observeLinkedPeople(m).first().isEmpty())
        assertNull(repo.observeArticle(p).first())
        assertEquals(setOf("images/p.jpg", "images/g1.jpg"), deleter.deleted.toSet())
        assertEquals(emptyList<Long>(), repo.loadDraft(m)!!.linkedPeople)
    }

    @Test fun delete_parentPlace_keepsChildrenWithNullParent() = runTest {
        val br = repo.save(place("Brasil"))
        val mg = repo.save(place("Minas Gerais", br))
        repo.delete(br)
        val child = repo.observeArticle(mg).first()!!.article
        assertNull(child.parentId)
    }

    @Test fun appearances_returnsMediaLinkingPerson() = runTest {
        val p = repo.save(person("Fabi", Subcategory.UFU))
        val m1 = repo.save(media("Livro X", listOf(p)))
        repo.save(media("Outro"))
        assertEquals(listOf(m1), repo.observeAppearances(p).first().map { it.id })
    }

    @Test fun placeTrail_returnsRootFirst() = runTest {
        val br = repo.save(place("Brasil"))
        val mg = repo.save(place("Minas Gerais", br))
        val ub = repo.save(place("Uberaba", mg))
        assertEquals(listOf("Brasil", "Minas Gerais"), repo.placeTrail(ub).map { it.title })
        assertEquals(listOf("Uberaba"), repo.observeChildPlaces(mg).first().map { it.title })
    }

    @Test fun placeTrail_terminatesOnCycle() = runTest {
        val a = repo.save(place("A"))
        val b = repo.save(place("B", a))
        val draftA = repo.loadDraft(a)!!
        repo.save(draftA.copy(article = draftA.article.copy(parentId = b)))
        val trail = repo.placeTrail(a)
        assertTrue(trail.size <= 2)
    }

    @Test fun descendantPlaceIds_includesGrandchildren() = runTest {
        val br = repo.save(place("Brasil"))
        val mg = repo.save(place("Minas Gerais", br))
        val ub = repo.save(place("Uberaba", mg))
        repo.save(place("Outro"))
        assertEquals(setOf(mg, ub), repo.descendantPlaceIds(br))
    }

    @Test fun search_matchesTitleNicknamesOriginalTitleDescription_caseAndAccentInsensitive() = runTest {
        repo.save(person("João Pedro", Subcategory.IFTM))
        val nick = person("Gabriel", Subcategory.UFU)
        repo.save(nick.copy(article = nick.article.copy(nicknames = "Gabs, Biel")))
        val film = media("Cidade de Deus")
        repo.save(film.copy(article = film.article.copy(originalTitle = "City of God")))
        val desc = place("Uberaba")
        repo.save(desc.copy(article = desc.article.copy(description = "Terra do zebu e do Ônibus")))
        assertEquals(listOf("João Pedro"), repo.search("joao").map { it.title })
        assertEquals(listOf("Gabriel"), repo.search("BIEL").map { it.title })
        assertEquals(listOf("Cidade de Deus"), repo.search("city of").map { it.title })
        assertEquals(listOf("Uberaba"), repo.search("onibus").map { it.title })
        assertTrue(repo.search("   ").isEmpty())
    }

    @Test fun counts_perCategory() = runTest {
        repo.save(person("A", Subcategory.IFTM))
        repo.save(person("B", Subcategory.IFTM))
        repo.save(place("C"))
        assertEquals(mapOf(Category.PESSOA to 2, Category.LUGAR to 1, Category.MIDIA to 0, Category.PET to 0, Category.STORY to 0), repo.observeCounts().first())
    }

    @Test fun recent_ordersByUpdatedAtDesc() = runTest {
        repo.save(person("Velho", Subcategory.IFTM))
        now = 5_000L
        repo.save(place("Novo"))
        assertEquals(listOf("Novo", "Velho"), repo.observeRecent(10).first().map { it.title })
    }

    @Test fun summary_excerptCutsAtWord() = runTest {
        val long = "palavra ".repeat(40).trim()
        val d = person("H", Subcategory.IFTM)
        val id = repo.save(d.copy(article = d.article.copy(description = long)))
        val excerpt = repo.observeAll().first().single { it.id == id }.excerpt
        assertTrue(excerpt.length <= 161)
        assertTrue(excerpt.endsWith("…"))
        assertTrue(excerpt.removeSuffix("…").split(" ").all { it == "palavra" })
    }

    private fun midia(title: String, sub: Subcategory, description: String = "", genre: String = "") =
        ArticleDraft(Article(category = Category.MIDIA, title = title, description = description, genre = genre), setOf(sub), emptyList(), emptyList())

    @Test fun save_recordsMentions_andTargetSeesMentionedIn() = runTest {
        val ana = repo.save(person("Ana Souza", Subcategory.IFTM))
        val city = repo.save(place("Uberaba"))
        val game = repo.save(midia("Zelda", Subcategory.JOGO, description = "Joguei com @[ana souza] em @[Uberaba] e @[Ninguém]"))
        assertEquals(setOf(ana, city), repo.observeMentionTargets(game).first().map { it.id }.toSet())
        assertEquals(listOf(game), repo.observeMentionedIn(ana).first().map { it.id })
    }

    @Test fun mentionsInEveryLongField_andNotOfItself() = runTest {
        val ana = repo.save(person("Ana", Subcategory.IFTM))
        val bia = repo.save(person("Bia", Subcategory.IFTM))
        val draft = midia("Filme", Subcategory.FILME)
        val id = repo.save(draft.copy(article = draft.article.copy(feelings = "@[Ana]", favorites = "@[Bia]", trivia = "@[Filme]")))
        assertEquals(setOf(ana, bia), repo.observeMentionTargets(id).first().map { it.id }.toSet())
    }

    @Test fun renaming_updatesMentionsInOtherArticles() = runTest {
        val ana = repo.save(person("Ana", Subcategory.IFTM))
        val game = repo.save(midia("Zelda", Subcategory.JOGO, description = "Com @[Ana]."))
        val draft = repo.loadDraft(ana)!!
        repo.save(draft.copy(article = draft.article.copy(title = "Ana Souza")))
        assertEquals("Com @[Ana Souza].", repo.loadDraft(game)!!.article.description)
        assertEquals(listOf(ana), repo.observeMentionTargets(game).first().map { it.id })
    }

    @Test fun summaries_carryGenres_andExcerptWithoutMarkers() = runTest {
        repo.save(person("Ana", Subcategory.IFTM))
        val g = repo.save(midia("Zelda", Subcategory.JOGO, description = "Com @[Ana].", genre = "RPG, Ação"))
        val s = repo.observeAll().first().first { it.id == g }
        assertEquals(listOf("RPG", "Ação"), s.genres)
        assertEquals("Com Ana.", s.excerpt)
    }

    @Test fun galleryCaptions_saveLoadAndFollowTheirPhoto() = runTest {
        val id = repo.save(person("Ana", Subcategory.IFTM, gallery = listOf("images/a.jpg", "images/b.jpg")).copy(captions = mapOf("images/b.jpg" to "  Na praia  ", "images/x.jpg" to "sobra")))
        val d = repo.loadDraft(id)!!
        assertEquals(mapOf("images/b.jpg" to "Na praia"), d.captions)
        repo.save(d.copy(gallery = listOf("images/b.jpg", "images/a.jpg")))
        assertEquals(listOf("Na praia", ""), db.articles().getFull(id)!!.orderedGallery.map { it.caption })
    }

    @Test fun mentionsInCaptions_areLinks_andFollowRenames() = runTest {
        val ana = repo.save(person("Ana", Subcategory.IFTM))
        val trip = repo.save(place("Viagem").copy(gallery = listOf("images/v.jpg"), captions = mapOf("images/v.jpg" to "Com @[Ana] na praia")))
        assertEquals(listOf(ana), repo.observeMentionTargets(trip).first().map { it.id })
        val d = repo.loadDraft(ana)!!
        repo.save(d.copy(article = d.article.copy(title = "Ana Souza")))
        assertEquals(mapOf("images/v.jpg" to "Com @[Ana Souza] na praia"), repo.loadDraft(trip)!!.captions)
    }

    @Test fun favorite_toggle_doesNotTouchUpdatedAt() = runTest {
        val id = repo.save(person("Ana", Subcategory.IFTM))
        now = 9_999L
        repo.setFavorite(id, true)
        val s = repo.observeAll().first().single()
        assertTrue(s.favorite)
        assertEquals(1_000L, s.updatedAt)
        repo.setFavorite(id, false)
        assertEquals(false, repo.observeAll().first().single().favorite)
    }

    @Test fun owner_isUnique_andExtrasMentionsAreLinked() = runTest {
        val ana = repo.save(person("Ana", Subcategory.IFTM))
        val owner = repo.save(ArticleDraft(Article(category = Category.PESSOA, title = "Paulo", isOwner = true, extras = mapOf("pessoas_favoritas" to "@[Ana], claro")), emptySet(), emptyList(), emptyList()))
        assertEquals(owner, repo.ownerId())
        assertEquals(listOf(ana), repo.observeMentionTargets(owner).first().map { it.id })
        val d = repo.loadDraft(ana)!!
        repo.save(d.copy(article = d.article.copy(title = "Ana Souza")))
        assertEquals("@[Ana Souza], claro", repo.loadDraft(owner)!!.article.extras["pessoas_favoritas"])
    }

    @Test fun groupIntro_saveReplaceImage_andDescriptionMentions() = runTest {
        repo.saveGroupIntro(com.paulinwiki.data.db.GroupIntro(Subcategory.IFTM, "images/old.jpg", "Campus"))
        repo.saveGroupIntro(com.paulinwiki.data.db.GroupIntro(Subcategory.IFTM, "images/new.jpg", "Campus de Uberaba"))
        val intro = repo.observeGroupIntro(Subcategory.IFTM).first()!!
        assertEquals("images/new.jpg", intro.imagePath)
        assertEquals("Campus de Uberaba", intro.description)
        assertEquals(1_000L, intro.updatedAt)
        assertTrue("images/old.jpg" in deleter.deleted)
        assertNull(repo.observeGroupIntro(Subcategory.UFU).first())
    }

    @Test fun deletingAPage_neverDeletesTheGroupIntroImage() = runTest {
        repo.saveGroupIntro(com.paulinwiki.data.db.GroupIntro(Subcategory.UFU, "images/ufu.jpg", ""))
        val id = repo.save(person("Bia", Subcategory.UFU))
        repo.delete(id)
        assertEquals(false, "images/ufu.jpg" in deleter.deleted)
    }

    @Test fun pet_coverIsTheFirstCarouselPhoto_andReorderingDeletesNothing() = runTest {
        val draft = ArticleDraft(Article(category = Category.PET, title = "Mel"), emptySet(), listOf("images/p1.jpg", "images/p2.jpg"), emptyList())
        val id = repo.save(draft)
        assertEquals("images/p1.jpg", repo.loadDraft(id)!!.article.imagePath)
        repo.save(repo.loadDraft(id)!!.let { it.copy(gallery = listOf("images/p2.jpg", "images/p1.jpg")) })
        assertEquals("images/p2.jpg", repo.loadDraft(id)!!.article.imagePath)
        assertEquals(emptyList<String>(), deleter.deleted)
        repo.save(repo.loadDraft(id)!!.let { it.copy(gallery = listOf("images/p1.jpg")) })
        assertEquals(listOf("images/p2.jpg"), deleter.deleted)
    }

    @Test fun story_characterPhotos_mentions_andRenames() = runTest {
        val ana = repo.save(person("Ana", Subcategory.IFTM))
        val c1 = com.paulinwiki.data.db.StoryCharacter("c1", "Lia", "Inspirada em @[Ana]", "images/lia.jpg")
        val c2 = com.paulinwiki.data.db.StoryCharacter("c2", "Tom", "", "images/tom.jpg")
        val id = repo.save(ArticleDraft(Article(category = Category.STORY, title = "Crônicas", imagePath = "images/capa.jpg", characters = listOf(c1, c2)), emptySet(), emptyList(), emptyList()))
        assertEquals(listOf(ana), repo.observeMentionTargets(id).first().map { it.id })
        val d = repo.loadDraft(id)!!
        repo.save(d.copy(article = d.article.copy(characters = listOf(c1))))
        assertEquals(listOf("images/tom.jpg"), deleter.deleted)
        val anaDraft = repo.loadDraft(ana)!!
        repo.save(anaDraft.copy(article = anaDraft.article.copy(title = "Ana Souza")))
        assertEquals("Inspirada em @[Ana Souza]", repo.loadDraft(id)!!.article.characters.single().description)
        repo.delete(id)
        assertTrue("images/lia.jpg" in deleter.deleted && "images/capa.jpg" in deleter.deleted)
    }
}
