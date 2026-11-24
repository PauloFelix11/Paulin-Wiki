package com.paulinwiki.ui.edit

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.covers.CoverResult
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
}
