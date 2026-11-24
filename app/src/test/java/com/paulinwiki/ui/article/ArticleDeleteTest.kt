package com.paulinwiki.ui.article

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.PaulinWikiApp
import com.paulinwiki.data.ArticleDraft
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.theme.PaulinWikiTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ArticleDeleteTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<PaulinWikiApp>()

    @Test fun delete_finishesBeforeNavigatingBack() {
        val repo = app.container.repository
        val id = runBlocking {
            repo.save(ArticleDraft(Article(category = Category.PESSOA, title = "Temporária"), setOf(Subcategory.IFTM), emptyList(), emptyList()))
        }
        var deletedWhenBack: Boolean? = null
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                ArticleRouteScreen(
                    id = id,
                    onBack = {
                        app.container.database.openHelper.readableDatabase
                            .query("SELECT COUNT(*) FROM articles WHERE id = ?", arrayOf<Any>(id))
                            .use { c -> c.moveToFirst(); deletedWhenBack = c.getInt(0) == 0 }
                    },
                    onEdit = {}, onOpenArticle = {}, onOpenCategory = { _, _ -> },
                )
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Temporária").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Mais opções").performClick()
        compose.onNodeWithText("Apagar página").performClick()
        compose.onNodeWithText("Apagar").performClick()
        compose.waitUntil(5_000) { deletedWhenBack != null }
        assertEquals(true, deletedWhenBack)
    }

    @Test fun missingArticle_showsNotFound() {
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                ArticleRouteScreen(id = 987_654, onBack = {}, onEdit = {}, onOpenArticle = {}, onOpenCategory = { _, _ -> })
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Página não encontrada").fetchSemanticsNodes().isNotEmpty() }
    }
}
