package com.paulinwiki.covers

import java.io.IOException

fun fixture(name: String): String =
    requireNotNull(object {}.javaClass.getResource("/covers/$name")) { "fixture $name" }.readText()

/** Fetcher falso: devolve o fixture da primeira regra cujo trecho aparece na URL. */
class FakeFetcher(
    private val rules: List<Pair<String, String?>>,
    private val error: (String) -> Throwable = { IOException("falha simulada: $it") },
) : HttpFetcher {
    val requests = mutableListOf<CoverRequest>()
    override suspend fun get(request: CoverRequest): String {
        requests += request
        val rule = rules.firstOrNull { it.first in request.url } ?: throw error(request.url)
        return rule.second?.let(::fixture) ?: throw error(request.url)
    }
}

/** Responde com uma sequência por URL: cada item é um fixture ou uma exceção a lançar. */
class ScriptedFetcher(private val script: Map<String, MutableList<Any>>) : HttpFetcher {
    val requests = mutableListOf<CoverRequest>()
    override suspend fun get(request: CoverRequest): String {
        requests += request
        val queue = script.entries.firstOrNull { it.key in request.url }?.value ?: throw IOException("sem roteiro")
        return when (val next = if (queue.size > 1) queue.removeAt(0) else queue.first()) {
            is Throwable -> throw next
            is String -> fixture(next)
            else -> error("roteiro inválido")
        }
    }
}

fun detailsFixture(name: String): String =
    requireNotNull(object {}.javaClass.getResource("/details/$name")) { "fixture $name" }.readText()
