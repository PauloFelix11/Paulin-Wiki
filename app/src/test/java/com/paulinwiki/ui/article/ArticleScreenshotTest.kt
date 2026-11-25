package com.paulinwiki.ui.article

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.capture
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.installSyncImageLoader
import com.paulinwiki.testing.testRepository
import com.paulinwiki.ui.theme.PaulinWikiTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2600dp-xhdpi")
class ArticleScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val today = LocalDate.of(2026, 11, 24)
    private val urls = mutableListOf<String>()
    private val opened = mutableListOf<Long>()
    private val genres = mutableListOf<String>()
    private lateinit var ids: SampleData.Ids

    @Before fun setUp() = installSyncImageLoader(app)

    private val favorites = mutableListOf<Boolean>()

    private fun render(pick: (SampleData.Ids) -> Long, extra: suspend (com.paulinwiki.data.WikiRepository, SampleData.Ids) -> Long? = { _, _ -> null }) {
        val state = runBlocking {
            val db = inMemoryDb()
            val repo = testRepository(db, app.filesDir)
            ids = SampleData.seed(repo, app.filesDir)
            val id = extra(repo, ids) ?: pick(ids)
            articleStateFlow(repo, id).first { it != null }!!.also { db.close() }
        }
        compose.setContent {
            PaulinWikiTheme { Surface {
                ArticleScreen(
                    state = state, today = today, onBack = {}, onEdit = {}, onDelete = {},
                    onOpenArticle = { opened += it }, onOpenCategory = { _, _ -> }, onOpenUrl = { urls += it },
                    onOpenGenre = { _, g -> genres += g },
                    onToggleFavorite = { favorites += it },
                )
            } }
        }
    }

    @Test fun person_full() {
        render({ it.ana })
        compose.onNodeWithText("Aniversário").assertExists()
        compose.onNodeWithText("12/03/2001 (25 anos)").assertExists()
        compose.onNodeWithText("Primeira aparição").assertExists()
        compose.onNodeWithText("Aparições").assertExists()
        compose.onNodeWithText("Categorias:").assertExists()
        compose.capture("article_person")
        compose.onNodeWithText("Abrir álbum no Google Fotos").performClick()
        assertEquals(listOf("https://photos.app.goo.gl/exemplo"), urls)
    }


    @Test fun place_full() {
        render({ it.uberaba })
        compose.onNodeWithText("Brasil › Minas Gerais").assertExists()
        compose.onNodeWithText("Abrir no Maps").performClick()
        assertEquals(listOf("geo:0,0?q=Uberaba%2C+MG"), urls)
        compose.capture("article_place")
    }

    @Test fun place_withChildren() {
        render({ it.mg })
        compose.onNodeWithText("Lugares aqui").assertExists()
        compose.onNodeWithText("Uberaba").performClick()
        assertEquals(1, opened.size)
    }

    @Test fun media_full() {
        render({ it.filme })
        compose.onNodeWithText("Direção").assertExists()
        compose.onNodeWithText("8,7 / 10").assertExists()
        compose.onNodeWithText("Personagens favoritos").assertExists()
        compose.onNodeWithText("Pessoas que me lembram").assertExists()
        compose.onNodeWithText("Filmow").assertExists()
        compose.capture("article_media")
        compose.onNodeWithText("TMDB").performClick()
        assertEquals(listOf("https://www.themoviedb.org/movie/598?language=pt-BR"), urls)
    }

    @Test fun album_labels() {
        render({ it.album })
        compose.onNodeWithText("Artista").assertExists()
        compose.onNodeWithText("Faixas favoritas").assertExists()
        compose.onNodeWithText("Trecho favorito").assertDoesNotExist()
        compose.onNodeWithText("Momento favorito").assertDoesNotExist()
        compose.onNodeWithText("Sinopse").assertDoesNotExist()
        compose.capture("article_album")
    }

    @Test fun mention_showsTitleAsLink_andOpensArticle() {
        render({ it.livro })
        compose.onNodeWithText("Li por indicação de Ana Souza no IFTM.").assertExists().performFirstLinkClick()
        assertEquals(listOf(ids.ana), opened)
    }

    @Test fun mentionedArticle_hasMentionedInSection() {
        render({ it.ana })
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("Mencionado em"))
        compose.onNodeWithText("Dom Casmurro").assertExists()
    }

    @Test fun albumGenres_areCategories() {
        render({ it.album })
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("MPB"))
        compose.onNodeWithText("MPB").performClick()
        assertEquals(listOf("MPB"), genres)
    }

    @Test fun gallery_showsCaptions() {
        render({ it.ana })
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("Formatura do IFTM"))
        compose.onNodeWithText("Festa junina de 2018 em Uberaba").assertExists()
    }

    @Test fun star_togglesFavorite() {
        render({ it.ana })
        compose.onNodeWithContentDescription("Favoritar").performClick()
        assertEquals(listOf(true), favorites)
    }

    @Test fun ownerPage_hasItsOwnSections() {
        render({ it.ana }, extra = { repo, ids ->
            repo.setFavorite(ids.filme, true)
            repo.save(
                com.paulinwiki.data.ArticleDraft(
                    com.paulinwiki.data.db.Article(
                        category = com.paulinwiki.domain.Category.PESSOA, title = "Paulo", isOwner = true,
                        nicknames = "Paulin", description = "Um cara curioso de Uberaba.",
                        extras = mapOf(
                            "qualidades" to "Paciente e criativo",
                            "pontos_a_melhorar" to "Dormir mais cedo",
                            "pessoas_favoritas" to "@[Ana Souza], desde o IFTM",
                            "filmes_favoritos" to "Cidade de Deus e Interestelar",
                            "anotacoes" to "Lembrar de atualizar a galeria.",
                        ),
                    ),
                    emptySet(), emptyList(), emptyList(),
                ),
            )
        })
        compose.onNodeWithText("Autoavaliação").assertExists()
        compose.onNodeWithText("Pontos a melhorar").assertExists()
        compose.onNodeWithText("Relação comigo").assertDoesNotExist()
        compose.capture("article_owner")
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("Mídias favoritas"))
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("★ Cidade de Deus"))
        compose.onNodeWithText("★ Cidade de Deus").performClick()
        assertEquals(listOf(ids.filme), opened)
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("Ana Souza, desde o IFTM"))
    }

    @Test fun pet_carouselAndFields() {
        render({ it.ana }, extra = { repo, _ ->
            val photos = (1..3).map { SampleData.image(app.filesDir, "mel$it", "M$it", 0xFFB45309.toInt(), 0xFF111111.toInt()) }
            repo.save(
                com.paulinwiki.data.ArticleDraft(
                    com.paulinwiki.data.db.Article(
                        category = com.paulinwiki.domain.Category.PET, title = "Mel", nicknames = "Melzinha",
                        description = "Vira-lata caramelo que mora com @[Ana Souza].",
                        extras = mapOf("especie" to "Cachorro", "idade" to "uns 4 anos", "gostos" to "Bolinha e sol da manhã", "manias" to "Gira três vezes antes de deitar"),
                    ),
                    emptySet(), photos, emptyList(),
                    captions = mapOf(photos[0] to "Primeiro dia em casa"),
                ),
            )
        })
        compose.onNodeWithTag("photo_carousel").assertExists()
        compose.onNodeWithText("Primeiro dia em casa").assertExists()
        compose.onNodeWithText("Espécie").assertExists()
        compose.onNodeWithText("Cachorro").assertExists()
        compose.onNodeWithText("Idade aproximada").assertExists()
        compose.onNodeWithText("Galeria").assertDoesNotExist()
        compose.capture("article_pet")
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("Manias e particularidades"))
        compose.onNodeWithText("Gira três vezes antes de deitar").assertExists()
    }

    @Test fun story_infoCharactersAndTexts() {
        render({ it.ana }, extra = { repo, _ ->
            val cover = SampleData.image(app.filesDir, "capa_historia", "CR", 0xFF3730A3.toInt(), 0xFF111111.toInt(), 400, 600)
            val lia = SampleData.image(app.filesDir, "lia", "LI", 0xFF0F766E.toInt(), 0xFF111111.toInt())
            repo.save(
                com.paulinwiki.data.ArticleDraft(
                    com.paulinwiki.data.db.Article(
                        category = com.paulinwiki.domain.Category.STORY, title = "Crônicas de Vidro", imagePath = cover, genre = "Fantasia",
                        description = "Uma ladra descobre que o reino inteiro é feito de vidro.",
                        extras = mapOf("desde" to "2019", "publicada" to "Não", "temporadas" to "Livro 1: O Reflexo\nLivro 2: A Rachadura", "planos" to "Terminar o livro 2 até dezembro"),
                        characters = listOf(
                            com.paulinwiki.data.db.StoryCharacter("c1", "Lia", "Protagonista, inspirada em @[Ana Souza].", lia),
                            com.paulinwiki.data.db.StoryCharacter("c2", "Tom", "Irmão mais novo de Lia.", null),
                        ),
                    ),
                    emptySet(), emptyList(), emptyList(),
                ),
            )
        })
        compose.onNodeWithText("Desde quando").assertExists()
        compose.onNodeWithText("2019").assertExists()
        compose.onNodeWithText("Publicada").assertExists()
        compose.onNodeWithText("Não").assertExists()
        compose.capture("article_story")
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("Personagens"))
        compose.onNodeWithText("Protagonista, inspirada em Ana Souza.").assertExists()
        compose.onNodeWithTag("article_list").performScrollToNode(hasText("Planos futuros"))
        compose.onNodeWithText("Terminar o livro 2 até dezembro").assertExists()
    }
}
