package com.paulinwiki.covers

import java.io.IOException

fun fixture(name: String): String =
    requireNotNull(object {}.javaClass.getResource("/covers/$name")) { "fixture $name" }.readText()

/** Fetcher falso: devolve o fixture da primeira regra cujo trecho aparece na URL. */
class FakeFetcher(private val rules: List<Pair<String, String?>>) : HttpFetcher {
    val requests = mutableListOf<CoverRequest>()
    override suspend fun get(request: CoverRequest): String {
        requests += request
        val rule = rules.firstOrNull { it.first in request.url } ?: throw IOException("sem regra para ${request.url}")
        return rule.second?.let(::fixture) ?: throw IOException("falha simulada")
    }
}
