package com.paulinwiki.ui.edit

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.covers.MediaDetails
import com.paulinwiki.domain.MediaStatus
import com.paulinwiki.data.ArticleDraft
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.Article
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.data.images.ImageStore
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.MainDispatcherRule
import com.paulinwiki.testing.inMemoryDb
import java.io.File
import androidx.lifecycle.SavedStateHandle
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditArticleViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: WikiDatabase
    private lateinit var repo: WikiRepository
    private lateinit var images: ImageStore
    private lateinit var filesDir: File

    @Before fun setUp() {
        db = inMemoryDb()
        filesDir = tmp.newFolder("files")
        images = ImageStore(filesDir, ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver)
        repo = WikiRepository(db, images) { 1_000L }
    }

    @After fun tearDown() = db.close()

    private fun vm(id: Long = 0, c: Category? = Category.PESSOA, sub: Subcategory? = null) =
        EditArticleViewModel(repo, images, id, c, sub)

    private suspend fun EditArticleViewModel.loaded() = state.first { it.loaded }

    private fun pngUri(name: String): Uri {
        val f = tmp.newFile("$name.png")
        Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, f.outputStream())
        return Uri.fromFile(f)
    }

    @Test fun newPerson_preselectsInitialSub() = runTest {
        assertEquals(setOf(Subcategory.UFU), vm(sub = Subcategory.UFU).loaded().draft.subcategories)
    }

    @Test fun toggleSub_person_allowsMultiple() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.toggleSub(Subcategory.UFU)
        assertEquals(setOf(Subcategory.IFTM, Subcategory.UFU), v.state.value.draft.subcategories)
        v.toggleSub(Subcategory.IFTM)
        assertEquals(setOf(Subcategory.UFU), v.state.value.draft.subcategories)
    }

    @Test fun toggleSub_media_isSingle() = runTest {
        val v = vm(c = Category.MIDIA, sub = Subcategory.FILME)
        v.loaded()
        v.toggleSub(Subcategory.SERIE)
        assertEquals(setOf(Subcategory.SERIE), v.state.value.draft.subcategories)
    }

    @Test fun save_requiresTitle() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        assertNull(v.save())
        assertEquals("Dê um título à página", v.state.value.errors["title"])
    }

    @Test fun save_personRequiresGroup() = runTest {
        val v = vm()
        v.loaded()
        v.update { it.copy(title = "Ana") }
        assertNull(v.save())
        assertEquals("Escolha pelo menos um grupo", v.state.value.errors["subcategories"])
    }

    @Test fun save_placeRequiresType() = runTest {
        val v = vm(c = Category.LUGAR)
        v.loaded()
        v.update { it.copy(title = "Uberaba") }
        assertNull(v.save())
        assertEquals("Escolha o tipo", v.state.value.errors["subcategories"])
    }

    @Test fun save_invalidBirthday() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.update { it.copy(title = "Ana", birthday = "32/13/2001") }
        assertNull(v.save())
        assertEquals("Use dd/mm/aaaa ou dd/mm", v.state.value.errors["birthday"])
    }

    @Test fun save_invalidGooglePhotosLink() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.update { it.copy(title = "Ana", googlePhotosUrl = "meu album") }
        assertNull(v.save())
        assertNotNull(v.state.value.errors["googlePhotosUrl"])
    }

    @Test fun save_validPersistsAndReturnsId() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.update { it.copy(title = "Ana") }
        val id = v.save()!!
        assertEquals("Ana", repo.loadDraft(id)!!.article.title)
        assertFalse(v.state.value.dirty)
    }

    @Test fun dirty_falseUntilChange_trueAfterUpdate() = runTest {
        val id = repo.save(ArticleDraft(Article(category = Category.PESSOA, title = "Ana"), setOf(Subcategory.IFTM), emptyList(), emptyList()))
        val v = vm(id = id, c = null)
        assertFalse(v.loaded().dirty)
        assertEquals("Ana", v.state.value.draft.article.title)
        v.update { it.copy(nicknames = "Aninha") }
        assertTrue(v.state.value.dirty)
    }

    @Test fun excludedParentIds_containsSelfAndDescendants() = runTest {
        suspend fun place(t: String, parent: Long?) =
            repo.save(ArticleDraft(Article(category = Category.LUGAR, title = t, parentId = parent), setOf(Subcategory.CIDADE), emptyList(), emptyList()))
        val br = place("Brasil", null)
        val mg = place("MG", br)
        val ub = place("Uberaba", mg)
        place("Outro", null)
        assertEquals(setOf(br, mg, ub), vm(id = br, c = null).loaded().excludedParentIds)
    }

    @Test fun applyCover_fillsOnlyEmptyFields() = runTest {
        val v = vm(c = Category.MIDIA, sub = Subcategory.FILME)
        v.loaded()
        v.update { it.copy(title = "Cidade de Deus", year = "2003") }
        v.applyCover(CoverResult("u", "Cidade de Deus", "2002", "Cidade de Deus", "Fernando Meirelles", "TMDB", 598), "images/c.jpg")
        val a = v.state.value.draft.article
        assertEquals("2003", a.year)
        assertEquals("Cidade de Deus", a.originalTitle)
        assertEquals("Fernando Meirelles", a.creator)
        assertEquals("images/c.jpg", a.imagePath)
        assertEquals(598L, a.tmdbId)
    }

    @Test fun setProfileImage_replacingUnsavedImageDeletesIt() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.setProfileImage(pngUri("a"))
        val first = v.state.first { it.draft.article.imagePath != null && !it.busy }.draft.article.imagePath!!
        v.setProfileImage(pngUri("b"))
        val second = v.state.first { it.draft.article.imagePath != first && !it.busy }.draft.article.imagePath!!
        assertFalse(File(filesDir, first).exists())
        assertTrue(File(filesDir, second).exists())
    }

    @Test fun discard_deletesUnsavedImports() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.addGallery(listOf(pngUri("g1"), pngUri("g2")))
        val paths = v.state.first { it.draft.gallery.size == 2 && !it.busy }.draft.gallery
        v.discard()
        assertTrue(paths.none { File(filesDir, it).exists() })
    }

    @Test fun removeGallery_removesFromDraft() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.addGallery(listOf(pngUri("g1"), pngUri("g2")))
        val paths = v.state.first { it.draft.gallery.size == 2 && !it.busy }.draft.gallery
        v.removeGallery(0)
        assertEquals(listOf(paths[1]), v.state.value.draft.gallery)
        assertFalse(File(filesDir, paths[0]).exists())
    }

    @Test fun draftSurvivesProcessDeath() = runTest {
        val handle = SavedStateHandle()
        val v1 = EditArticleViewModel(repo, images, 0, Category.PESSOA, Subcategory.IFTM, handle)
        v1.loaded()
        v1.update { it.copy(title = "Ana", description = "um texto longo") }
        v1.addGallery(listOf(pngUri("g1")))
        val path = v1.state.first { it.draft.gallery.size == 1 && !it.busy }.draft.gallery.single()

        val v2 = EditArticleViewModel(repo, images, 0, Category.PESSOA, Subcategory.IFTM, handle)
        val s = v2.loaded()
        assertEquals("um texto longo", s.draft.article.description)
        assertEquals(listOf(path), s.draft.gallery)
        assertTrue(s.dirty)
        v2.discard()
        assertFalse(File(filesDir, path).exists())
    }

    @Test fun existingArticleDraft_restoredInsteadOfDatabase() = runTest {
        val id = repo.save(ArticleDraft(Article(category = Category.PESSOA, title = "Ana"), setOf(Subcategory.IFTM), emptyList(), emptyList()))
        val handle = SavedStateHandle()
        val v1 = EditArticleViewModel(repo, images, id, null, null, handle)
        v1.loaded()
        v1.update { it.copy(nicknames = "Aninha") }
        val v2 = EditArticleViewModel(repo, images, id, null, null, handle)
        assertEquals("Aninha", v2.loaded().draft.article.nicknames)
    }

    @Test fun save_concurrentCalls_createOnlyOne() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.update { it.copy(title = "Ana") }
        val ids = listOf(async { v.save() }, async { v.save() }).awaitAll()
        assertEquals(1, ids.count { it != null })
        assertEquals(1, db.articles().allArticles().size)
    }

    @Test fun save_failure_showsMessageAndKeepsDraft() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.update { it.copy(title = "Ana") }
        db.close()
        assertNull(v.save())
        val s = v.state.value
        assertFalse(s.busy)
        assertTrue(s.dirty)
        assertTrue(s.message!!, s.message!!.startsWith("Não foi possível salvar"))
    }

    @Test fun uiState_isSnapshotState_updatedSynchronously() = runTest {
        val v = vm(sub = Subcategory.IFTM)
        v.loaded()
        v.update { it.copy(title = "Ação") }
        assertEquals("Ação", v.ui.draft.article.title)
        var reads = 0
        Snapshot.observe(readObserver = { reads++ }) { v.ui }
        assertTrue(reads > 0)
    }

    private val film = CoverResult("u", "Cidade de Deus", "2002", "Cidade de Deus", "Fernando Meirelles", "TMDB", 598)

    @Test fun applyChoice_fillsOnlyEmptyPublicFields() = runTest {
        val v = vm(c = Category.MIDIA, sub = Subcategory.FILME)
        v.loaded()
        v.update { it.copy(title = "Cidade de Deus", year = "2003", feelings = "x", ratingTenths = 87, status = MediaStatus.CONCLUIDO) }
        v.applyChoice(film, "images/c.jpg", MediaDetails(description = "Sinopse", genre = "Drama", creator = "F. Meirelles", year = "2002"))
        val a = v.state.value.draft.article
        assertEquals("2003", a.year)
        assertEquals("Drama", a.genre)
        assertEquals("F. Meirelles", a.creator)
        assertEquals("Sinopse", a.description)
        assertEquals("Cidade de Deus", a.originalTitle)
        assertEquals("x", a.feelings)
        assertEquals(87, a.ratingTenths)
        assertEquals(MediaStatus.CONCLUIDO, a.status)
        assertEquals(598L, a.tmdbId)
        assertEquals("images/c.jpg", a.imagePath)
    }

    @Test fun applyChoice_withoutImage_keepsCurrentImage() = runTest {
        val v = vm(c = Category.MIDIA, sub = Subcategory.FILME)
        v.loaded()
        v.update { it.copy(title = "X", imagePath = "images/old.jpg") }
        v.applyChoice(film, null, MediaDetails(genre = "Drama"))
        assertEquals("images/old.jpg", v.state.value.draft.article.imagePath)
        assertEquals("Drama", v.state.value.draft.article.genre)
    }

    @Test fun applyChoice_platformOnlyForGames() = runTest {
        val f = vm(c = Category.MIDIA, sub = Subcategory.FILME)
        f.loaded()
        f.applyChoice(film, null, MediaDetails(platform = "Windows"))
        assertEquals("", f.state.value.draft.article.platform)
        val g = vm(c = Category.MIDIA, sub = Subcategory.JOGO)
        g.loaded()
        g.applyChoice(film.copy(source = "Steam"), null, MediaDetails(platform = "Windows, Mac"))
        assertEquals("Windows, Mac", g.state.value.draft.article.platform)
    }

    @Test fun applyChoice_fillsTheArticleName() = runTest {
        val v = vm(c = Category.MIDIA, sub = Subcategory.FILME)
        v.loaded()
        v.update { it.copy(title = "cidade de deus") }
        v.applyChoice(film, null, null)
        assertEquals("Cidade de Deus", v.state.value.draft.article.title)
    }

    @Test fun applyChoice_blankName_isFilled_andBlankResultKeepsName() = runTest {
        val v = vm(c = Category.MIDIA, sub = Subcategory.FILME)
        v.loaded()
        v.applyChoice(film, null, null)
        assertEquals("Cidade de Deus", v.state.value.draft.article.title)
        v.applyChoice(film.copy(title = "  "), null, null)
        assertEquals("Cidade de Deus", v.state.value.draft.article.title)
    }

    @Test fun captions_setAndRemoveWithThePhoto() = runTest {
        val v = vm(c = Category.PESSOA, sub = Subcategory.IFTM)
        v.loaded()
        v.update { it.copy(title = "Ana") }
        val d = v.state.value.draft
        v.setCaption("images/x.jpg", "Formatura")
        assertEquals(mapOf("images/x.jpg" to "Formatura"), v.state.value.draft.captions)
        v.setCaption("images/x.jpg", "")
        assertEquals(emptyMap<String, String>(), v.state.value.draft.captions)
        assertEquals(d.gallery, v.state.value.draft.gallery)
    }

    @Test fun newOwnerPage_isNamedPaulo_andSavesWithoutGroup() = runTest {
        val v = EditArticleViewModel(repo, images, 0, Category.PESSOA, null, owner = true)
        assertEquals("Paulo", v.state.value.draft.article.title)
        assertTrue(v.state.value.draft.article.isOwner)
        v.update { it.copy(extras = it.extras + ("qualidades" to "Calmo")) }
        val id = v.save()!!
        val saved = repo.loadDraft(id)!!.article
        assertTrue(saved.isOwner)
        assertEquals("Calmo", saved.extras["qualidades"])
    }

    @Test fun pet_savesWithoutType() = runTest {
        val v = vm(c = Category.PET)
        v.loaded()
        v.update { it.copy(title = "Mel", extras = mapOf("especie" to "Cachorro")) }
        val id = v.save()!!
        assertEquals("Cachorro", repo.loadDraft(id)!!.article.extras["especie"])
    }

    @Test fun pet_carouselIsLimitedTo15Photos() = runTest {
        val v = vm(c = Category.PET)
        v.loaded()
        v.addGalleryPaths((1..20).map { "images/f$it.jpg" })
        assertEquals(15, v.state.value.draft.gallery.size)
        assertEquals("Limite de 15 fotos no carrossel: 5 ficaram de fora", v.state.value.message)
    }

    @Test fun story_characters_addEditRemove_andSaveWithoutType() = runTest {
        val v = vm(c = Category.STORY)
        v.loaded()
        v.update { it.copy(title = "Crônicas", extras = mapOf("publicada" to "Não")) }
        v.addCharacter()
        val id = v.state.value.draft.article.characters.single().id
        v.updateCharacter(id) { it.copy(name = "Lia", description = "Ladra") }
        v.addCharacter()
        v.removeCharacter(v.state.value.draft.article.characters[1].id)
        val saved = repo.loadDraft(v.save()!!)!!.article
        assertEquals(listOf("Lia"), saved.characters.map { it.name })
        assertEquals("Não", saved.extras["publicada"])
    }
}
