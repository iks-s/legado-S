package io.legado.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AiDynamicModelCatalogTest {
    @Test
    fun `remote catalog wins over stale cache and manual duplicate`() {
        val result = AiDynamicModelCatalog.effective(
            remote = listOf(AiDynamicModelEntry("agnes-v2", source = AiModelCatalogSource.Provider)),
            cached = listOf(AiDynamicModelEntry("agnes-v2", displayName = "旧模型", source = AiModelCatalogSource.Cache)),
            manual = listOf(AiDynamicModelEntry("manual", source = AiModelCatalogSource.Manual)),
        )
        assertEquals(listOf("agnes-v2", "manual"), result.map { it.id })
        assertEquals(AiModelCatalogSource.Provider, result.first().source)
    }
}
