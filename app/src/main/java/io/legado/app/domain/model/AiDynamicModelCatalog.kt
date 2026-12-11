package io.legado.app.domain.model

/** Runtime model entry returned by a provider capability endpoint. */
data class AiDynamicModelEntry(
    val id: String,
    val displayName: String = id,
    val capabilities: Set<String> = emptySet(),
    val source: AiModelCatalogSource = AiModelCatalogSource.Provider,
    val fetchedAt: Long = 0L,
    val available: Boolean = true,
)

enum class AiModelCatalogSource { Provider, Cache, Manual }

/**
 * Keeps online providers dynamic: a server-provided model list wins over stale UI defaults,
 * while the last successful catalog remains available when the provider is temporarily down.
 */
object AiDynamicModelCatalog {
    fun effective(
        remote: List<AiDynamicModelEntry>,
        cached: List<AiDynamicModelEntry>,
        manual: List<AiDynamicModelEntry>,
    ): List<AiDynamicModelEntry> = (remote + cached + manual)
        .filter { it.id.isNotBlank() && it.available }
        .distinctBy { it.id }
        .sortedBy { it.displayName.lowercase() }
}
