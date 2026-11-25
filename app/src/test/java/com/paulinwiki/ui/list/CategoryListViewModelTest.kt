package com.paulinwiki.ui.list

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CategoryListViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private lateinit var db: WikiDatabase
    private lateinit var repo: WikiRepository
    private var now = 1_000L

    @Before fun setUp() {
        db = inMemoryDb()
        repo = testRepository(db, ApplicationProvider.getApplicationContext<android.app.Application>().filesDir) { now }
    }

    @After fun tearDown() = db.close()

    private suspend fun person(title: String, sub: Subcategory) =
        repo.save(ArticleDraft(Article(category = Category.PESSOA, title = title), setOf(sub), emptyList(), emptyList()))

    private suspend fun media(title: String, rating: Int?) =
        repo.save(ArticleDraft(Article(category = Category.MIDIA, title = title, ratingTenths = rating), setOf(Subcategory.FILME), emptyList(), emptyList()))

    private suspend fun CategoryListViewModel.titles(n: Int) = state.first { it.items.size == n }.items.map { it.title }

    @Test fun sortAZ_isAccentInsensitive() = runTest {
        person("Bruno", Subcategory.IFTM)
        person("Ágata", Subcategory.IFTM)
        person("carla", Subcategory.UFU)
        val vm = CategoryListViewModel(repo, Category.PESSOA, null)
        assertEquals(listOf("Ágata", "Bruno", "carla"), vm.titles(3))
    }

    @Test fun sortByRating_putsUnratedLast() = runTest {
        media("Sem nota", null)
        media("Bom", 70)
        media("Ótimo", 95)
        val vm = CategoryListViewModel(repo, Category.MIDIA, null)
        vm.setSort(SortOrder.NOTA)
        assertEquals(listOf("Ótimo", "Bom", "Sem nota"), vm.state.first { it.sort == SortOrder.NOTA && it.items.size == 3 }.items.map { it.title })
    }

    @Test fun sortRecent_newestFirst() = runTest {
        media("Velho", 50)
        now = 9_000L
        media("Novo", 50)
        val vm = CategoryListViewModel(repo, Category.MIDIA, null)
        vm.setSort(SortOrder.RECENTES)
        assertEquals(listOf("Novo", "Velho"), vm.state.first { it.sort == SortOrder.RECENTES && it.items.size == 2 }.items.map { it.title })
    }

    @Test fun sortOptions_onlyMediaHasRating() {
        assertEquals(listOf(SortOrder.AZ), CategoryListViewModel(repo, Category.PESSOA, null).state.value.sortOptions)
        assertEquals(listOf(SortOrder.AZ, SortOrder.NOTA, SortOrder.RECENTES), CategoryListViewModel(repo, Category.MIDIA, null).state.value.sortOptions)
    }

    @Test fun selectSub_filters() = runTest {
        person("Ana", Subcategory.IFTM)
        person("Bia", Subcategory.UFU)
        val vm = CategoryListViewModel(repo, Category.PESSOA, Subcategory.IFTM)
        assertEquals(listOf("Ana"), vm.titles(1))
        vm.selectSub(Subcategory.UFU)
        assertEquals(listOf("Bia"), vm.state.first { it.sub == Subcategory.UFU && it.items.size == 1 }.items.map { it.title })
        vm.selectSub(null)
        assertEquals(listOf("Ana", "Bia"), vm.titles(2))
    }

    private suspend fun game(title: String, genre: String, sub: Subcategory = Subcategory.JOGO) =
        repo.save(ArticleDraft(Article(category = Category.MIDIA, title = title, genre = genre), setOf(sub), emptyList(), emptyList()))

    @Test fun genres_listedOnlyForGamesAndAlbums_andFilter() = runTest {
        game("Zelda", "Aventura, RPG")
        game("Doom", "Tiro")
        game("Abbey Road", "Rock", Subcategory.ALBUM)
        game("Matrix", "Ação", Subcategory.FILME)
        val vm = CategoryListViewModel(repo, Category.MIDIA, Subcategory.JOGO, initialGenre = null)
        val s = vm.state.first { it.items.size == 2 }
        assertEquals(listOf("Aventura", "RPG", "Tiro"), s.genres)
        vm.selectGenre("rpg")
        assertEquals(listOf("Zelda"), vm.state.first { it.genre == "rpg" && it.items.size == 1 }.items.map { it.title })
        vm.selectSub(Subcategory.FILME)
        val f = vm.state.first { it.sub == Subcategory.FILME && it.items.isNotEmpty() }
        assertEquals(emptyList<String>(), f.genres)
        assertEquals(null, f.genre)
        assertEquals(listOf("Matrix"), f.items.map { it.title })
    }

    @Test fun initialGenre_fromRoute() = runTest {
        game("Zelda", "RPG")
        game("Doom", "Tiro")
        val vm = CategoryListViewModel(repo, Category.MIDIA, Subcategory.JOGO, initialGenre = "Tiro")
        assertEquals(listOf("Doom"), vm.titles(1))
    }

    @Test fun favoritesFilter_worksWithSub() = runTest {
        val ana = person("Ana", Subcategory.IFTM)
        person("Bia", Subcategory.IFTM)
        val caio = person("Caio", Subcategory.UFU)
        repo.setFavorite(ana, true)
        repo.setFavorite(caio, true)
        val vm = CategoryListViewModel(repo, Category.PESSOA, null)
        vm.setFavoritesOnly(true)
        assertEquals(listOf("Ana", "Caio"), vm.state.first { it.favoritesOnly && it.items.size == 2 }.items.map { it.title })
        vm.selectSub(Subcategory.IFTM)
        assertEquals(listOf("Ana"), vm.state.first { it.sub == Subcategory.IFTM && it.items.size == 1 }.items.map { it.title })
    }

    @Test fun ownerPage_isNotInTheGrid_butInTheState() = runTest {
        person("Ana", Subcategory.IFTM)
        val owner = repo.save(ArticleDraft(Article(category = Category.PESSOA, title = "Paulo", isOwner = true), emptySet(), emptyList(), emptyList()))
        val vm = CategoryListViewModel(repo, Category.PESSOA, null)
        val s = vm.state.first { it.items.isNotEmpty() && it.owner != null }
        assertEquals(listOf("Ana"), s.items.map { it.title })
        assertEquals(owner, s.owner!!.id)
        assertEquals(null, CategoryListViewModel(repo, Category.MIDIA, null).state.first { it.loaded }.owner)
    }

    @Test fun groupIntro_onlyForGroupsWithIntro() = runTest {
        repo.saveGroupIntro(com.paulinwiki.data.db.GroupIntro(Subcategory.IFTM, null, "Instituto"))
        val vm = CategoryListViewModel(repo, Category.PESSOA, Subcategory.IFTM)
        assertEquals("Instituto", vm.state.first { it.intro != null }.intro!!.description)
        assertEquals(true, vm.state.value.introAvailable)
        vm.selectSub(Subcategory.FAMILIA)
        val f = vm.state.first { it.sub == Subcategory.FAMILIA }
        assertEquals(false, f.introAvailable)
        assertEquals(null, f.intro)
    }
}
