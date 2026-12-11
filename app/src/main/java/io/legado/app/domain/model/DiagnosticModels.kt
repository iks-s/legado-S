package io.legado.app.domain.model

/** A redacted, user-approved snapshot that can be sent to the built-in diagnostic assistant. */
data class DiagnosticSnapshot(
    val capturedAt: Long,
    val appVersion: String,
    val feature: String,
    val configuration: Map<String, String>,
    val logEntries: List<DiagnosticLogEntry>,
    val redactionSummary: List<String>,
)

data class DiagnosticLogEntry(
    val timestamp: Long,
    val level: String,
    val message: String,
)

data class DiagnosticChange(
    val key: String,
    val oldValue: String,
    val newValue: String,
    val reason: String,
)

data class DiagnosticChangePlan(
    val summary: String,
    val evidence: List<String>,
    val changes: List<DiagnosticChange>,
    val requiresConfirmation: Boolean = true,
)

/**
 * Redaction is deliberately conservative and deterministic. It is used before a snapshot is
 * rendered to the user or passed to an AI provider.
 */
object DiagnosticRedactor {
    private val secretKey = Regex("(?i)(api[-_ ]?key|authorization|token|cookie|password|secret|private[-_ ]?key)")
    private val bearer = Regex("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+")
    private val keyValue = Regex("(?i)(api[-_ ]?key|token|cookie|password|secret)\\s*[:=]\\s*[^,;\\s]+")

    fun redact(value: String): String = value
        .replace(bearer, "Bearer [REDACTED]")
        .replace(keyValue) { "${it.value.substringBefore(':').substringBefore('=').trim()}=[REDACTED]" }
        .replace(Regex("(?i)sk-[A-Za-z0-9_-]{8,}"), "[REDACTED_KEY]")
        .take(2_000)

    fun redactConfig(configuration: Map<String, String>): Pair<Map<String, String>, List<String>> {
        val redactions = mutableListOf<String>()
        val result = configuration.mapValues { (key, value) ->
            if (secretKey.containsMatchIn(key)) {
                redactions += key
                "[REDACTED]"
            } else {
                redact(value)
            }
        }
        return result to redactions.distinct()
    }
}
