package com.paulinwiki.covers

import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException

enum class FailureKind(val label: String) {
    OFFLINE("sem conexão"),
    LIMITE("limite de acesso"),
    DEMOROU("demorou demais"),
    ERRO("erro"),
}

/** Por que uma fonte de capas falhou. */
data class SourceFailure(val source: String, val kind: FailureKind, val retryAfterSeconds: Long? = null)

/** Resposta HTTP fora de 2xx, com o Retry-After (em segundos) quando o servidor mandar. */
class HttpStatusException(val code: Int, val retryAfterSeconds: Long?) : IOException("HTTP $code")

fun classify(source: String, e: Throwable): SourceFailure = when (e) {
    is UnknownHostException, is ConnectException, is NoRouteToHostException -> SourceFailure(source, FailureKind.OFFLINE)
    is HttpStatusException ->
        if (e.code == 429 || e.code == 403) SourceFailure(source, FailureKind.LIMITE, e.retryAfterSeconds)
        else SourceFailure(source, FailureKind.ERRO)
    is InterruptedIOException -> SourceFailure(source, FailureKind.DEMOROU)
    else -> SourceFailure(source, FailureKind.ERRO)
}

/** "Wikipédia (limite de acesso), Google Books (demorou demais)" */
fun failureSummary(failures: List<SourceFailure>): String =
    failures.joinToString(", ") { "${it.source} (${it.kind.label})" }
