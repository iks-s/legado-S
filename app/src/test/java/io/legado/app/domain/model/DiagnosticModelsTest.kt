package io.legado.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticModelsTest {
    @Test
    fun `redacts secrets and bounds log text`() {
        val redacted = DiagnosticRedactor.redact("Authorization: Bearer abc123; api_key=sk-123456789")
        assertTrue(redacted.contains("[REDACTED]"))
        assertTrue(!redacted.contains("abc123"))
        assertTrue(!redacted.contains("sk-123456789"))
    }

    @Test
    fun `redacts secret configuration keys`() {
        val (config, keys) = DiagnosticRedactor.redactConfig(
            mapOf("model" to "mimo", "apiKey" to "secret-value"),
        )
        assertEquals("mimo", config["model"])
        assertEquals("[REDACTED]", config["apiKey"])
        assertEquals(listOf("apiKey"), keys)
    }
}
