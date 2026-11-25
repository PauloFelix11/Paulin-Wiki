package com.paulinwiki.ai

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ClaudeAssistantTest {
    private lateinit var server: MockWebServer
    private var model = AiModel.HAIKU_5_5
    private var key: String? = "test-key"

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() = server.close()

    private fun fixture(name: String) = requireNotNull(javaClass.getResource("/claude/$name")).readText()
    private fun ok(name: String) = server.enqueue(MockResponse.Builder().code(200).addHeader("Content-Type", "application/json").body(fixture(name)).build())
    private fun status(code: Int, name: String) = server.enqueue(MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(fixture(name)).build())

    private fun assistant() = ClaudeAssistant(
        settings = { AiSettings(key, model) },
        clientFactory = { k, canceller ->
            AnthropicOkHttpClient.builder().apiKey(k).baseUrl(server.url("/").toString()).maxRetries(0).addInterceptor(canceller).build()
        },
    )

    private val ana = Article(category = Category.PESSOA, title = "Ana", nicknames = "Aninha")
    private val filme = Article(category = Category.MIDIA, title = "Cidade de Deus")

    private fun body(): String = server.takeRequest().body!!.utf8()

    private inline fun <reified E : AiError> expect(block: () -> Unit) {
        try { block(); fail("esperava ${E::class.simpleName}") } catch (e: AiError) { assertTrue("${e::class.simpleName}: ${e.message}", e is E) }
    }

    @Test fun pessoa_requestHasNoWebSearch_andStrictTool() = runTest {
        ok("tool_use_pessoa.json")
        assistant().fill(ana, Subcategory.IFTM, "conheci no IFTM, é engenheira", emptyList())
        val request = server.takeRequest()
        assertEquals("Bearer test-key", request.headers["authorization"])
        val b = request.body!!.utf8()
        assertTrue(b, "\"model\":\"claude-haiku-5-5\"" in b)
        assertTrue(b, "\"name\":\"preencher_campos\"" in b && "\"strict\":true" in b)
        assertFalse(b, "web_search" in b)
        assertFalse(b, "budget_tokens" in b || "fallbacks" in b || "temperature" in b)
        assertTrue(b, "conheci no IFTM" in b)
    }

    @Test fun pessoa_returnsValues_andCost() = runTest {
        ok("tool_use_pessoa.json")
        val r = assistant().fill(ana, Subcategory.IFTM, "notas", emptyList())
        assertEquals("Engenheira civil", r.values["ocupacao"])
        assertEquals("Uberaba (MG)", r.values["cidade_natal"])
        assertNull(r.values["nome_completo"])
        assertEquals(1200 * 0.10 / 1e6 + 300 * 0.50 / 1e6, r.costUsd, 1e-12)
    }

    @Test fun unknownKeysIgnored() = runTest {
        ok("tool_use_pessoa.json")
        assertFalse("campo_x" in assistant().fill(ana, Subcategory.IFTM, "notas", emptyList()).values)
    }

    @Test fun pessoa_blankNotes_throwsMissingNotes_withoutRequest() = runTest {
        expect<AiError.MissingNotes> { assistant().fill(ana, Subcategory.IFTM, "   ", emptyList()) }
        assertEquals(0, server.requestCount)
    }

    @Test fun midia_haiku_usesBasicWebSearch() = runTest {
        ok("tool_use_midia.json")
        val r = assistant().fill(filme, Subcategory.FILME, "", emptyList())
        val b = body()
        assertTrue(b, "\"type\":\"web_search_20250305\"" in b && "\"max_uses\":3" in b)
        assertFalse(b, "fallbacks" in b)
        assertEquals("Fernando Meirelles", r.values["criador"])
        assertEquals(5000 * 0.10 / 1e6 + 800 * 0.50 / 1e6 + 2 * 0.01, r.costUsd, 1e-12)
    }

    @Test fun midia_opus_usesDynamicWebSearch_andFallbacks() = runTest {
        model = AiModel.OPUS_5_5
        ok("tool_use_midia.json")
        assistant().fill(filme, Subcategory.FILME, "", emptyList())
        val req = server.takeRequest()
        val b = req.body!!.utf8()
        assertTrue(b, "\"model\":\"claude-opus-5-5\"" in b && "\"type\":\"web_search_20260209\"" in b)
        assertTrue(b, "\"fallbacks\":\"default\"" in b)
        assertTrue(req.headers["anthropic-beta"].orEmpty(), "server-side-fallback-2026-07-01" in req.headers["anthropic-beta"].orEmpty())
    }

    @Test fun pauseTurn_continuesWithAssistantContent() = runTest {
        ok("pause_turn.json")
        ok("tool_use_midia.json")
        val r = assistant().fill(filme, Subcategory.FILME, "", emptyList())
        server.takeRequest()
        val second = body()
        assertTrue(second, "srvtoolu_01" in second)
        assertEquals("2002", r.values["ano"])
        assertEquals(2, server.requestCount)
    }

    @Test fun refusal_throwsRefused() = runTest {
        ok("refusal.json")
        expect<AiError.Refused> { assistant().fill(filme, Subcategory.FILME, "", emptyList()) }
    }

    @Test fun noToolCall_retriesOnceThenNoAnswer() = runTest {
        repeat(3) { ok("end_turn_sem_tool.json") }
        expect<AiError.NoAnswer> { assistant().fill(filme, Subcategory.FILME, "", emptyList()) }
        assertEquals(2, server.requestCount)
    }

    @Test fun http401_throwsInvalidKey() = runTest {
        status(401, "error_401.json")
        expect<AiError.InvalidKey> { assistant().fill(filme, Subcategory.FILME, "", emptyList()) }
    }

    @Test fun http429_throwsRateLimited() = runTest {
        status(429, "error_429.json")
        expect<AiError.RateLimited> { assistant().fill(filme, Subcategory.FILME, "", emptyList()) }
    }

    @Test fun lowCredits_throwsNoCredits() = runTest {
        status(400, "error_400_credits.json")
        expect<AiError.NoCredits> { assistant().fill(filme, Subcategory.FILME, "", emptyList()) }
    }

    @Test fun noKey_throwsNoKey() = runTest {
        key = null
        expect<AiError.NoKey> { assistant().fill(filme, Subcategory.FILME, "", emptyList()) }
        assertEquals(0, server.requestCount)
    }

    @Test fun network_throwsNetwork() = runTest {
        server.close()
        expect<AiError.Network> { assistant().fill(filme, Subcategory.FILME, "", emptyList()) }
    }

    @Test fun findCovers_parsesCovers() = runTest {
        ok("covers.json")
        val r = assistant().findCovers(Subcategory.FILME, "Interestelar")
        assertEquals(2, r.covers.size)
        assertTrue(r.covers.all { it.source == "IA" })
        assertEquals("https://upload.wikimedia.org/wikipedia/en/b/bc/Interstellar_film_poster.jpg", r.covers[0].imageUrl)
        assertEquals("Interstellar", r.covers[0].title)
        assertEquals("2014", r.covers[0].year)
        assertNull(r.covers[1].year)
        assertTrue("web_search" in body())
    }

    @Test fun statusField_listsAllowedValues() = runTest {
        ok("tool_use_midia.json")
        assistant().fill(filme, Subcategory.FILME, "", emptyList())
        val b = body()
        assertTrue(b, "Quero ver" in b && "Em andamento" in b && "Abandonado" in b)
    }

    @Test fun cancel_closesTheConnection_withoutWaitingForTheAnswer() = runBlocking {
        server.enqueue(
            MockResponse.Builder().code(200).addHeader("Content-Type", "application/json")
                .body(fixture("tool_use_midia.json")).headersDelay(8, TimeUnit.SECONDS).build(),
        )
        val job = launch(Dispatchers.Default) { assistant().fill(filme, Subcategory.FILME, "", emptyList()) }
        assertNotNull("o pedido não chegou", server.takeRequest(5, TimeUnit.SECONDS))
        val start = System.nanoTime()
        withTimeout(4_000) { job.cancelAndJoin() }
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue("cancelar levou $ms ms", ms < 2_000)
    }

    @Test fun cancelledCanceller_refusesNewRequests() = runTest {
        val canceller = CallCanceller("test-key")
        canceller.cancel()
        ok("tool_use_midia.json")
        val a = ClaudeAssistant(
            settings = { AiSettings(key, model) },
            clientFactory = { k, _ ->
                AnthropicOkHttpClient.builder().apiKey(k).baseUrl(server.url("/").toString()).maxRetries(0).addInterceptor(canceller).build()
            },
        )
        expect<AiError.Network> { a.fill(filme, Subcategory.FILME, "", emptyList()) }
        assertEquals(0, server.requestCount)
    }

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3)

    @Test fun caption_withPhoto_sendsImage_instruction_andMentionTitles() = runTest {
        ok("tool_use_legenda.json")
        val r = assistant().caption(CaptionRequest(ana, jpeg, "foi na formatura", listOf("Ana Souza", "Uberaba"), otherCaptions = listOf("Festa junina")))
        assertEquals("Formatura no IFTM com @[Ana Souza]", r.caption)
        assertTrue(r.costUsd > 0)
        val b = body()
        assertTrue(b, "\"type\":\"image\"" in b && "\"media_type\":\"image/jpeg\"" in b)
        assertTrue(b, java.util.Base64.getEncoder().encodeToString(jpeg) in b)
        assertTrue(b, "foi na formatura" in b && "@[Uberaba]" in b && "Festa junina" in b)
        assertTrue(b, "\"name\":\"propor_legenda\"" in b)
        assertFalse(b, "web_search" in b)
    }

    @Test fun caption_promptOnly_hasNoImage() = runTest {
        ok("tool_use_legenda.json")
        assistant().caption(CaptionRequest(ana, null, "nós dois no show", emptyList()))
        val b = body()
        assertFalse(b, "\"type\":\"image\"" in b)
        assertTrue(b, "nós dois no show" in b)
    }

    @Test fun caption_withoutPhotoNorInstruction_failsWithoutRequest() = runTest {
        expect<AiError.MissingCaptionInput> { assistant().caption(CaptionRequest(ana, null, "  ", emptyList())) }
        assertEquals(0, server.requestCount)
    }

    @Test fun owner_fill_usesOwnerFieldsRules_andMentionTitles() = runTest {
        ok("tool_use_pessoa.json")
        val owner = Article(category = Category.PESSOA, title = "Paulo", isOwner = true)
        assistant().fill(owner, null, "gosto de Zelda e da Ana", listOf("Ana Souza", "Zelda"))
        val b = body()
        assertTrue(b, "\"qualidades\"" in b && "\"jogos_favoritos\"" in b && "\"anotacoes\"" in b)
        assertFalse(b, "\"relacao\"" in b)
        assertTrue(b, "página do próprio Paulin" in b && "@[Zelda]" in b)
        assertFalse(b, "web_search" in b)
    }

    /** Regressão: a página de Paulo tinha 18 campos "texto ou nulo" e a API recusava (limite 16). */
    @Test fun fillSchema_hasNoUnionTypes_inAnyCategory() = runTest {
        val pages = listOf(
            Article(category = Category.PESSOA, title = "Paulo", isOwner = true) to null,
            ana to Subcategory.IFTM,
            filme to Subcategory.FILME,
            Article(category = Category.LUGAR, title = "Uberaba") to Subcategory.CIDADE,
            Article(category = Category.PET, title = "Mel") to null,
            Article(category = Category.STORY, title = "Crônicas") to null,
        )
        for ((page, sub) in pages) {
            ok("tool_use_pessoa.json")
            assistant().fill(page, sub, "notas", emptyList())
            val b = body()
            assertFalse("${page.category}: $b", "anyOf" in b)
            assertTrue(b, "string vazia" in b)
        }
    }

    @Test fun emptyStringAnswers_areIgnored() = runTest {
        server.enqueue(
            MockResponse.Builder().code(200).addHeader("Content-Type", "application/json").body(
                """{"id":"m","type":"message","role":"assistant","model":"claude-haiku-5-5","content":[{"type":"tool_use","id":"t","name":"preencher_campos","input":{"ocupacao":"","cidade_natal":"Uberaba (MG)"}}],"stop_reason":"tool_use","usage":{"input_tokens":10,"output_tokens":5}}""",
            ).build(),
        )
        val r = assistant().fill(ana, Subcategory.IFTM, "notas", emptyList())
        assertEquals(mapOf("cidade_natal" to "Uberaba (MG)"), r.values)
    }
}
