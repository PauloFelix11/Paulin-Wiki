package com.paulinwiki.covers

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Implementação real com OkHttp. Status diferente de 2xx vira IOException. */
class OkHttpFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) : HttpFetcher {
    private fun build(url: String, headers: Map<String, String>) = Request.Builder().url(url).apply {
        header("User-Agent", USER_AGENT)
        headers.forEach { (k, v) -> header(k, v) }
    }.build()

    override suspend fun get(request: CoverRequest): String = withContext(Dispatchers.IO) {
        client.newCall(build(request.url, request.headers)).execute().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code, response.header("Retry-After")?.trim()?.toLongOrNull())
            response.body.string()
        }
    }

    suspend fun getBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        client.newCall(build(url, emptyMap())).execute().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code, response.header("Retry-After")?.trim()?.toLongOrNull())
            response.body.bytes()
        }
    }

    companion object {
        const val USER_AGENT = "PaulinWiki/1.10 (Android personal wiki app)"
    }
}
