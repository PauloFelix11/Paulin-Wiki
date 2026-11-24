package com.paulinwiki.ui.article

import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.data.ArticleDraft
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.Article
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.MainDispatcherRule
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.testRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ArticleViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private lateinit var db: WikiDatabase
    private lateinit var repo: WikiRepository

    @Before fun setUp() {
        db = inMemoryDb()
        repo = testRepository(db, ApplicationProvider.getApplicationContext<android.app.Application>().filesDir)
    }

    @After fun tearDown() = db.close()

    private suspend fun save(a: Article, sub: Subcategory, gallery: List<String> = emptyList(), people: List<Long> = emptyList()) =
        repo.save(ArticleDraft(a, setOf(sub), gallery, people))

    private suspend fun sections(id: Long) =
        ArticleViewModel(repo, id) { LocalDate.of(2026, 11, 24) }.state.first { it != null }!!.sections

    @Test fun sections_skipEmpty() = runTest {
        val id = save(Article(category = Category.PESSOA, title = "Ana", description = "d", trivia = "t"), Subcategory.IFTM)
        assertEquals(listOf("Descrição", "Curiosidades"), sections(id))
    }

    @Test fun sections_personWithGalleryAndAppearances() = runTest {
        val id = save(Article(category = Category.PESSOA, title = "Ana", description = "d"), Subcategory.IFTM, gallery = listOf("images/a.jpg"))
        save(Article(category = Category.MIDIA, title = "Filme"), Subcategory.FILME, people = listOf(id))
        assertEquals(listOf("Descrição", "Galeria", "Aparições"), sections(id))
    }

    @Test fun sections_googlePhotosAloneShowsGallery() = runTest {
        val id = save(Article(category = Category.PESSOA, title = "Ana", googlePhotosUrl = "https://photos.app.goo.gl/x"), Subcategory.IFTM)
        assertEquals(listOf("Galeria"), sections(id))
    }

    @Test fun sections_media() = runTest {
        val p = save(Article(category = Category.PESSOA, title = "Ana"), Subcategory.IFTM)
        val id = save(Article(category = Category.MIDIA, title = "Filme", ratingTenths = 87, favorites = "X"), Subcategory.FILME, people = listOf(p))
        val s = sections(id)
        assertTrue(s.toString(), "Minha experiência" in s && "Saiba mais" in s)
        val bare = save(Article(category = Category.MIDIA, title = "Vazio"), Subcategory.LIVRO)
        assertEquals(listOf("Saiba mais"), sections(bare))
    }

    @Test fun sections_place() = runTest {
        val br = save(Article(category = Category.LUGAR, title = "Brasil", description = "País"), Subcategory.PAIS)
        save(Article(category = Category.LUGAR, title = "MG", parentId = br), Subcategory.ESTADO)
        assertEquals(listOf("Descrição geral", "Lugares aqui"), sections(br))
    }

    @Test fun trailAndChildrenLoaded() = runTest {
        val br = save(Article(category = Category.LUGAR, title = "Brasil"), Subcategory.PAIS)
        val mg = save(Article(category = Category.LUGAR, title = "MG", parentId = br), Subcategory.ESTADO)
        val ub = save(Article(category = Category.LUGAR, title = "Uberaba", parentId = mg), Subcategory.CIDADE)
        val s = ArticleViewModel(repo, ub) { LocalDate.now() }.state.first { it != null }!!
        assertEquals(listOf("Brasil", "MG"), s.trail.map { it.title })
    }

    @Test fun delete_removesArticle() = runTest {
        val id = save(Article(category = Category.PESSOA, title = "Ana"), Subcategory.IFTM)
        val vm = ArticleViewModel(repo, id) { LocalDate.now() }
        vm.state.first { it != null }
        vm.delete()
        assertNull(repo.observeArticle(id).first())
    }
}
