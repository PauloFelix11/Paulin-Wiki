package com.paulinwiki.covers

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceFailureTest {
    @Test fun unknownHost_isOffline() = assertEquals(FailureKind.OFFLINE, classify("X", UnknownHostException()).kind)
    @Test fun connect_isOffline() = assertEquals(FailureKind.OFFLINE, classify("X", ConnectException()).kind)

    @Test fun http429_isLimit_withRetryAfter() {
        val f = classify("Wikipédia", HttpStatusException(429, 30))
        assertEquals(SourceFailure("Wikipédia", FailureKind.LIMITE, 30), f)
    }

    @Test fun http403_isLimit() = assertEquals(FailureKind.LIMITE, classify("X", HttpStatusException(403, null)).kind)
    @Test fun timeout_isSlow() = assertEquals(FailureKind.DEMOROU, classify("X", SocketTimeoutException()).kind)
    @Test fun http500_isError() = assertEquals(FailureKind.ERRO, classify("X", HttpStatusException(500, null)).kind)
    @Test fun parse_isError() = assertEquals(FailureKind.ERRO, classify("X", SerializationException("x")).kind)

    @Test fun summary() = assertEquals(
        "Wikipédia (limite de acesso), Google Books (demorou demais)",
        failureSummary(listOf(SourceFailure("Wikipédia", FailureKind.LIMITE, 30), SourceFailure("Google Books", FailureKind.DEMOROU))),
    )
}
