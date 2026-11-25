package com.paulinwiki.ui.list

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.capture
import com.paulinwiki.testing.chip
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.installSyncImageLoader
import com.paulinwiki.testing.testRepository
import com.paulinwiki.ui.theme.PaulinWikiTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CategoryListScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun state(category: Category, sort: SortOrder) = runBlocking {
        val db = inMemoryDb()
        val repo = testRepository(db, app.filesDir)
        SampleData.seed(repo, app.filesDir)
        val items = repo.observeCategory(category, null).first().sortedBy { it.title }
        ListState(category, null, sort, items, SortOrder.optionsFor(category), loaded = true).also { db.close() }
    }

    @Test fun list_people() {
        installSyncImageLoader(app)
        val s = state(Category.PESSOA, SortOrder.AZ)
        var selected: Subcategory? = Subcategory.LIVRO
        var created = false
        compose.setContent {
            PaulinWikiTheme {
                CategoryListScreen(s, onSelectSub = { selected = it }, onSort = {}, onOpen = {}, onCreate = { created = true })
            }
        }
        compose.onNodeWithText("Todos").assertExists()
        compose.capture("list_people")
        compose.chip("Família").performClick()
        assertEquals(Subcategory.FAMILIA, selected)
        compose.onNodeWithContentDescription("Nova página").performClick()
        assertEquals(true, created)
    }

    @Test fun list_media() {
        installSyncImageLoader(app)
        compose.setContent {
            PaulinWikiTheme {
                CategoryListScreen(state(Category.MIDIA, SortOrder.NOTA), onSelectSub = {}, onSort = {}, onOpen = {}, onCreate = {})
            }
        }
        compose.onNodeWithText("Maior nota").assertExists()
        compose.onNodeWithText("10,0").assertExists()
        compose.capture("list_media")
    }

    @Test fun list_empty() {
        compose.setContent {
            PaulinWikiTheme {
                CategoryListScreen(
                    ListState(Category.LUGAR, Subcategory.BAIRRO, SortOrder.AZ, emptyList(), SortOrder.optionsFor(Category.LUGAR), loaded = true),
                    onSelectSub = {}, onSort = {}, onOpen = {}, onCreate = {},
                )
            }
        }
        compose.onNodeWithText("Nenhuma página aqui ainda").assertExists()
    }

    @Test fun list_games_genreRow() {
        installSyncImageLoader(app)
        val base = state(Category.MIDIA, SortOrder.AZ)
        val s = base.copy(sub = Subcategory.ALBUM, items = base.items.filter { Subcategory.ALBUM in it.subcategories }, genres = listOf("MPB", "Rock"), genre = "MPB")
        var picked: String? = "nada"
        compose.setContent {
            PaulinWikiTheme {
                CategoryListScreen(s, onSelectSub = {}, onSort = {}, onOpen = {}, onSelectGenre = { picked = it }, onCreate = {})
            }
        }
        compose.onNodeWithText("Gênero:").assertExists()
        compose.capture("list_album_genres")
        compose.chip("Rock").performClick()
        assertEquals("Rock", picked)
    }

    @Test fun people_ownerCard_favoritesChip_andGroupIntro() {
        installSyncImageLoader(app)
        val base = state(Category.PESSOA, SortOrder.AZ)
        val owner = com.paulinwiki.domain.ArticleSummary(99, Category.PESSOA, "Paulo", null, emptyList(), null, "", 0, isOwner = true)
        var s by androidx.compose.runtime.mutableStateOf(base.copy(owner = owner))
        var openedOwner: Long? = -1
        var favs: Boolean? = null
        var edit: Subcategory? = null
        compose.setContent {
            PaulinWikiTheme {
                CategoryListScreen(
                    s, onSelectSub = {}, onSort = {}, onOpen = {}, onCreate = {},
                    onFavoritesOnly = { favs = it }, onOpenOwner = { openedOwner = it }, onEditIntro = { edit = it },
                )
            }
        }
        compose.onNodeWithText("★ SUA PÁGINA").assertExists()
        compose.capture("list_people_owner")
        compose.onNodeWithText("Paulo").performClick()
        assertEquals(99L, openedOwner)
        compose.chip("★ Favoritos").performClick()
        assertEquals(true, favs)

        s = base.copy(sub = Subcategory.IFTM, introAvailable = true, intro = com.paulinwiki.data.db.GroupIntro(Subcategory.IFTM, null, "Instituto federal em Uberaba."))
        compose.onNodeWithText("Instituto federal em Uberaba.").assertExists()
        compose.onNodeWithText("★ SUA PÁGINA").assertDoesNotExist()
        compose.capture("list_iftm_intro")
        compose.onNodeWithText("Editar apresentação").performClick()
        assertEquals(Subcategory.IFTM, edit)
    }

    @Test fun people_withoutOwner_invitesToCreate() {
        var opened: Long? = -1
        compose.setContent {
            PaulinWikiTheme {
                CategoryListScreen(state(Category.PESSOA, SortOrder.AZ), onSelectSub = {}, onSort = {}, onOpen = {}, onCreate = {}, onOpenOwner = { opened = it })
            }
        }
        compose.onNodeWithText("Criar sua página").performClick()
        assertEquals(null, opened)
    }
}
