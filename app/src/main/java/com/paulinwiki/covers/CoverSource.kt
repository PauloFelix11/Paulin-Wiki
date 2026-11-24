package com.paulinwiki.covers

import java.net.URLEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Uma capa encontrada, com os dados que dá para aproveitar no artigo. */
data class CoverResult(
    val imageUrl: String,
    val title: String,
    val year: String?,
    val originalTitle: String?,
    val creator: String?,
    val source: String,
    val tmdbId: Long? = null,
    /** Identificador do item na fonte, para buscar os detalhes depois (ver DetailsFetcher). */
    val sourceId: String? = null,
)

data class CoverRequest(val url: String, val headers: Map<String, String> = emptyMap())

fun interface HttpFetcher {
    suspend fun get(request: CoverRequest): String
}

interface CoverSource {
    val name: String
    suspend fun search(query: String, fetcher: HttpFetcher): List<CoverResult>
}

/** Fonte que resolve a busca com uma única requisição. */
abstract class SingleRequestSource : CoverSource {
    abstract fun request(query: String): CoverRequest
    abstract fun parse(body: String): List<CoverResult>
    override suspend fun search(query: String, fetcher: HttpFetcher): List<CoverResult> =
        parse(fetcher.get(request(query)))
}

internal val json = Json { ignoreUnknownKeys = true }

internal fun enc(text: String): String = URLEncoder.encode(text.trim(), Charsets.UTF_8)

internal fun parseJson(body: String): JsonElement = json.parseToJsonElement(body)

internal operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)

internal fun JsonElement?.str(): String? =
    (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull?.takeIf { it.isNotBlank() }

internal fun JsonElement?.long(): Long? = str()?.toLongOrNull()

internal fun JsonElement?.array(): List<JsonElement> = (this as? JsonArray)?.toList() ?: emptyList()

internal fun yearOf(date: String?): String? = date?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }
