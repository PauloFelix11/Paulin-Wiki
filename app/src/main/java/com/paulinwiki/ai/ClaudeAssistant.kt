package com.paulinwiki.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.BadRequestException
import com.anthropic.errors.InternalServerException
import com.anthropic.errors.OverloadedException
import com.anthropic.errors.PaymentRequiredException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.ServiceUnavailableException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.messages.BetaBase64ImageSource
import com.anthropic.models.beta.messages.BetaContentBlockParam
import com.anthropic.models.beta.messages.BetaMessage
import com.anthropic.models.beta.messages.BetaMessageContentParam
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.BetaTool
import com.anthropic.models.beta.messages.BetaWebSearchTool20250305
import com.anthropic.models.beta.messages.BetaWebSearchTool20260209
import com.anthropic.models.beta.messages.MessageCreateParams
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import java.io.IOException
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class AiFillResult(val values: Map<String, String>, val costUsd: Double)
data class AiCoverResult(val covers: List<CoverResult>, val costUsd: Double)
data class AiCaptionResult(val caption: String, val costUsd: Double)

/**
 * Pedido de legenda para uma foto da galeria. `image` (JPEG reduzido) vai só quando a pessoa
 * deixa a IA ver a foto. `mentionTitles`: artigos que a legenda pode citar com @[Título].
 */
class CaptionRequest(
    val article: Article,
    val image: ByteArray?,
    val instruction: String,
    val mentionTitles: List<String>,
    val otherCaptions: List<String> = emptyList(),
)

sealed class AiError(message: String) : Exception(message) {
    class NoKey : AiError("Configure a chave da Anthropic em Configurações")
    class InvalidKey : AiError("Chave da Anthropic inválida")
    class NoCredits : AiError("Sem créditos na sua conta Anthropic. Compre créditos no Console (Cobrança)")
    class RateLimited : AiError("Limite de uso da sua conta Anthropic. Confira seus créditos")
    class Overloaded : AiError("O serviço está sobrecarregado; tente de novo")
    class Network : AiError("Sem conexão com a internet")
    class Refused : AiError("A IA recusou este pedido")
    class NoAnswer : AiError("A IA não devolveu os campos; tente de novo")
    class MissingNotes : AiError("Escreva suas anotações (a IA usa só o que você escrever)")
    class MissingCaptionInput : AiError("Escreva uma instrução ou deixe a IA ver a foto")
    class Api(detail: String) : AiError("Erro da API da Anthropic: $detail")
}

fun interface AiFiller {
    /** `mentionTitles`: artigos que a IA pode citar com @[Título] nos textos. */
    suspend fun fill(article: Article, sub: Subcategory?, notes: String, mentionTitles: List<String>): AiFillResult
}

fun interface AiCaptioner {
    suspend fun caption(request: CaptionRequest): AiCaptionResult
}

/** Apresentação de um grupo (IFTM, UFU…): fotos largas do lugar e descrição breve, com busca na web. */
interface AiGroupWriter {
    suspend fun findPlacePhotos(group: String, instruction: String): AiCoverResult
    suspend fun describeGroup(group: String, instruction: String, mentionTitles: List<String>): AiCaptionResult
}

fun interface AiCoverFinder {
    suspend fun findCovers(sub: Subcategory, title: String): AiCoverResult
}

/** Cliente do Claude (SDK oficial, endpoint beta para permitir o fallback do Opus). */
class ClaudeAssistant(
    private val settings: suspend () -> AiSettings,
    private val clientFactory: (key: String, canceller: CallCanceller) -> AnthropicClient = { key, canceller ->
        AnthropicOkHttpClient.builder().apiKey(key).addInterceptor(canceller).build()
    },
) : AiFiller, AiCoverFinder, AiCaptioner, AiGroupWriter {

    override suspend fun fill(article: Article, sub: Subcategory?, notes: String, mentionTitles: List<String>): AiFillResult {
        val s = settings()
        val key = s.apiKey?.takeIf { it.isNotBlank() } ?: throw AiError.NoKey()
        if (article.category.aiNotesOnly && notes.isBlank()) throw AiError.MissingNotes()
        val fields = AiFields.forArticle(article, sub)
        val tool = stringsTool(
            name = FILL_TOOL,
            description = "Devolve os valores propostos para os campos da página (null quando não houver).",
            fields = fields.associate { it.key to it.hint },
        )
        val (input, cost) = cancellable(key) { client ->
            run(
                client = client,
                model = s.model,
                system = Prompts.fill(article.category, fields, owner = article.isOwner),
                user = BetaMessageContentParam.ofString(Prompts.fillUser(article, sub, notes, fields, mentionTitles)),
                tool = tool,
                webSearch = !article.category.aiNotesOnly && !article.isOwner,
            )
        }
        val allowed = fields.map { it.key }.toSet()
        val values = input.filterKeys { it in allowed }
            .mapNotNull { (k, v) -> (v as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { k to it } }
            .toMap()
        return AiFillResult(values, cost)
    }

    override suspend fun findCovers(sub: Subcategory, title: String): AiCoverResult {
        val s = settings()
        val key = s.apiKey?.takeIf { it.isNotBlank() } ?: throw AiError.NoKey()
        val (input, cost) = cancellable(key) { client ->
            run(
                client = client,
                model = s.model,
                system = Prompts.covers(),
                user = BetaMessageContentParam.ofString(Prompts.coversUser(sub, title)),
                tool = coversTool(),
                webSearch = true,
            )
        }
        val covers = parseCovers(input, title)
        return AiCoverResult(covers, cost)
    }

    override suspend fun caption(request: CaptionRequest): AiCaptionResult {
        val s = settings()
        val key = s.apiKey?.takeIf { it.isNotBlank() } ?: throw AiError.NoKey()
        if (request.image == null && request.instruction.isBlank()) throw AiError.MissingCaptionInput()
        val blocks = buildList {
            request.image?.let { bytes ->
                add(
                    BetaContentBlockParam.ofImage(
                        BetaBase64ImageSource.builder()
                            .data(Base64.getEncoder().encodeToString(bytes))
                            .mediaType(BetaBase64ImageSource.MediaType.IMAGE_JPEG)
                            .build(),
                    ),
                )
            }
            add(BetaContentBlockParam.ofText(Prompts.captionUser(request)))
        }
        val (input, cost) = cancellable(key) { client ->
            run(
                client = client,
                model = s.model,
                system = Prompts.caption(withPhoto = request.image != null),
                user = BetaMessageContentParam.ofContentBlockParams(blocks),
                tool = stringsTool(CAPTION_TOOL, "Devolve a legenda da foto.", mapOf("legenda" to "A legenda, em uma ou duas frases curtas")),
                webSearch = false,
            )
        }
        val caption = (input["legenda"] as? String)?.trim().orEmpty()
        if (caption.isEmpty()) throw AiError.NoAnswer()
        return AiCaptionResult(caption, cost)
    }

    override suspend fun findPlacePhotos(group: String, instruction: String): AiCoverResult {
        val s = settings()
        val key = s.apiKey?.takeIf { it.isNotBlank() } ?: throw AiError.NoKey()
        val (input, cost) = cancellable(key) { client ->
            run(
                client = client,
                model = s.model,
                system = Prompts.placePhotos(),
                user = BetaMessageContentParam.ofString(Prompts.groupUser(group, instruction, emptyList())),
                tool = coversTool(),
                webSearch = true,
            )
        }
        return AiCoverResult(parseCovers(input, group), cost)
    }

    override suspend fun describeGroup(group: String, instruction: String, mentionTitles: List<String>): AiCaptionResult {
        val s = settings()
        val key = s.apiKey?.takeIf { it.isNotBlank() } ?: throw AiError.NoKey()
        val (input, cost) = cancellable(key) { client ->
            run(
                client = client,
                model = s.model,
                system = Prompts.groupDescription(),
                user = BetaMessageContentParam.ofString(Prompts.groupUser(group, instruction, mentionTitles)),
                tool = stringsTool(DESCRIBE_TOOL, "Devolve a descrição breve do lugar.", mapOf("descricao" to "Descrição breve do lugar, de 2 a 4 frases")),
                webSearch = true,
            )
        }
        val text = (input["descricao"] as? String)?.trim().orEmpty()
        if (text.isEmpty()) throw AiError.NoAnswer()
        return AiCaptionResult(text, cost)
    }

    /**
     * Roda a conversa (bloqueante) numa thread de IO. Se a coroutine for cancelada (botão
     * Cancelar), fecha a conexão em andamento na hora, em vez de esperar a resposta chegar.
     * O cliente é sempre fechado no fim.
     */
    private suspend fun <T> cancellable(key: String, block: (AnthropicClient) -> T): T = coroutineScope {
        val canceller = CallCanceller(key)
        val work = async(Dispatchers.IO) {
            val client = clientFactory(key, canceller)
            try {
                block(client)
            } catch (e: Exception) {
                // A conexão fechada pelo Cancelar vira erro de rede lá dentro; aqui é cancelamento.
                if (canceller.isCancelled) throw CancellationException("Chamada cancelada").apply { initCause(e) }
                throw e
            } finally {
                client.close()
            }
        }
        try {
            work.await()
        } catch (e: CancellationException) {
            canceller.cancel()
            throw e
        }
    }

    /** Uma conversa: trata pause_turn, recusa e a falta da chamada da ferramenta (uma nova tentativa). */
    private fun run(
        client: AnthropicClient,
        model: AiModel,
        system: String,
        user: BetaMessageContentParam,
        tool: BetaTool,
        webSearch: Boolean,
    ): Pair<Map<String, Any?>, Double> {
        var cost = 0.0
        repeat(2) {
            val history = mutableListOf<BetaMessage>()
            var pauses = 0
            while (true) {
                val params = MessageCreateParams.builder()
                    .model(model.id)
                    .maxTokens(MAX_TOKENS)
                    .system(system)
                    .addTool(tool)
                    .apply {
                        if (webSearch) {
                            if (model == AiModel.OPUS_5_5) {
                                addTool(BetaWebSearchTool20260209.builder().maxUses(MAX_SEARCHES).build())
                            } else {
                                addTool(BetaWebSearchTool20250305.builder().maxUses(MAX_SEARCHES).build())
                            }
                        }
                        if (model == AiModel.OPUS_5_5) {
                            addBeta(FALLBACK_BETA)
                            fallbacksDefault()
                        }
                    }
                    .addUserMessage(user)
                    .apply { history.forEach { addMessage(it) } }
                    .build()
                val response = call { client.beta().messages().create(params) }
                val usage = response.usage()
                cost += costUsd(
                    model, usage.inputTokens(), usage.outputTokens(),
                    usage.serverToolUse().map { it.webSearchRequests() }.orElse(0L),
                )
                when (response.stopReason().orElse(null)) {
                    BetaStopReason.REFUSAL -> throw AiError.Refused()
                    BetaStopReason.PAUSE_TURN -> {
                        if (++pauses > MAX_PAUSES) break
                        history += response
                        continue
                    }
                    else -> Unit
                }
                val use = response.content().firstNotNullOfOrNull { block ->
                    block.toolUse().orElse(null)?.takeIf { it.name() == tool.name() }
                }
                if (use != null) {
                    @Suppress("UNCHECKED_CAST")
                    return (use._input().convert(Map::class.java) as Map<String, Any?>) to cost
                }
                break
            }
        }
        throw AiError.NoAnswer()
    }

    private fun <T> call(block: () -> T): T = try {
        block()
    } catch (e: UnauthorizedException) {
        throw AiError.InvalidKey()
    } catch (e: PermissionDeniedException) {
        throw AiError.InvalidKey()
    } catch (e: PaymentRequiredException) {
        throw AiError.NoCredits()
    } catch (e: RateLimitException) {
        throw AiError.RateLimited()
    } catch (e: OverloadedException) {
        throw AiError.Overloaded()
    } catch (e: InternalServerException) {
        throw AiError.Overloaded()
    } catch (e: ServiceUnavailableException) {
        throw AiError.Overloaded()
    } catch (e: BadRequestException) {
        if ("credit balance" in (e.message ?: "")) throw AiError.NoCredits() else throw AiError.Api(e.message ?: "400")
    } catch (e: AnthropicServiceException) {
        if (e.statusCode() == 529) throw AiError.Overloaded() else throw AiError.Api(e.message ?: e.statusCode().toString())
    } catch (e: AnthropicIoException) {
        throw AiError.Network()
    } catch (e: IOException) {
        throw AiError.Network()
    }

    private fun parseCovers(input: Map<String, Any?>, fallbackTitle: String): List<CoverResult> =
        (input["capas"] as? List<*>).orEmpty().mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val url = (m["url_imagem"] as? String)?.trim()?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
            CoverResult(
                imageUrl = url,
                title = (m["titulo"] as? String)?.trim().orEmpty().ifEmpty { fallbackTitle },
                year = (m["ano"] as? String)?.trim()?.ifEmpty { null },
                originalTitle = null,
                creator = null,
                source = AI_SOURCE,
            )
        }.distinctBy { it.imageUrl }.take(6)

    private fun stringsTool(name: String, description: String, fields: Map<String, String>): BetaTool {
        // Só "string" (vazia = sem informação). "Texto ou nulo" (anyOf) conta como tipo união, e a API
        // recusa esquemas com mais de 16 deles: a página de Paulo tem 18 campos.
        val plainString = { label: String ->
            JsonValue.from(mapOf("type" to "string", "description" to "$label (string vazia se não houver informação)"))
        }
        val props = BetaTool.InputSchema.Properties.builder().apply {
            fields.forEach { (key, label) -> putAdditionalProperty(key, plainString(label)) }
        }.build()
        return BetaTool.builder()
            .name(name)
            .description(description)
            .strict(true)
            .inputSchema(
                BetaTool.InputSchema.builder()
                    .properties(props)
                    .required(fields.keys.toList())
                    .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                    .build(),
            )
            .build()
    }

    private fun coversTool(): BetaTool {
        val nullable = mapOf("type" to "string", "description" to "string vazia se não souber")
        val item = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "url_imagem" to mapOf("type" to "string", "description" to "URL direta do arquivo de imagem"),
                "titulo" to mapOf("type" to "string"),
                "ano" to nullable,
                "pagina" to nullable,
            ),
            "required" to listOf("url_imagem", "titulo", "ano", "pagina"),
            "additionalProperties" to false,
        )
        return BetaTool.builder()
            .name(COVERS_TOOL)
            .description("Devolve até 6 imagens de capa encontradas.")
            .strict(true)
            .inputSchema(
                BetaTool.InputSchema.builder()
                    .properties(
                        BetaTool.InputSchema.Properties.builder()
                            .putAdditionalProperty("capas", JsonValue.from(mapOf("type" to "array", "items" to item)))
                            .build(),
                    )
                    .required(listOf("capas"))
                    .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                    .build(),
            )
            .build()
    }

    companion object {
        const val FILL_TOOL = "preencher_campos"
        const val COVERS_TOOL = "propor_capas"
        const val CAPTION_TOOL = "propor_legenda"
        const val DESCRIBE_TOOL = "propor_descricao"
        const val AI_SOURCE = "IA"
        const val FALLBACK_BETA = "server-side-fallback-2026-07-01"
        private const val MAX_TOKENS = 16_000L
        private const val MAX_SEARCHES = 3L
        private const val MAX_PAUSES = 3
    }
}
