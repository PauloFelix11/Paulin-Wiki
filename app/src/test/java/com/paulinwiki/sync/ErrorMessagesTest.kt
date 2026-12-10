package com.paulinwiki.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorMessagesTest {
    @Test fun loginCanceladoExplicaAConfiguracao() {
        val m = googleErrorMessage(null)
        assertTrue(m.startsWith("Login cancelado"))
        assertTrue(m.contains("com.paulinwiki") && m.contains("D4:14:88"))
    }

    @Test fun erro10EConfiguracao() = assertTrue(googleErrorMessage(10).contains("erro 10"))

    @Test fun cancelamentoDeVerdade() = assertEquals("Login cancelado.", googleErrorMessage(12501))

    @Test fun semInternet() = assertTrue(googleErrorMessage(7).contains("internet"))

    @Test fun apiDoDriveDesligada() {
        val body = """{"error":{"code":403,"message":"Google Drive API has not been used in project 123","errors":[{"reason":"accessNotConfigured"}],"status":"PERMISSION_DENIED"}}"""
        assertTrue(driveErrorMessage(403, body).contains("não está ativada"))
    }

    @Test fun semPermissaoDoDrive() {
        val body = """{"error":{"code":403,"errors":[{"reason":"insufficientPermissions"}],"status":"PERMISSION_DENIED","details":[{"reason":"ACCESS_TOKEN_SCOPE_INSUFFICIENT"}]}}"""
        assertTrue(driveErrorMessage(403, body).contains("marque a permissão"))
    }

    @Test fun outrosErros() {
        assertTrue(driveErrorMessage(503, "").contains("problemas"))
        assertTrue(driveErrorMessage(429, "").contains("pausa"))
        assertEquals("O Drive recusou o pedido (erro 404).", driveErrorMessage(404, "nada"))
    }
}
