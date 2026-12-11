package io.legado.app.domain.model

import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticMutationModelsTest {
    @Test
    fun `rejects applying plan against changed configuration`() {
        val plan = DiagnosticChangePlan(
            summary = "修复",
            evidence = listOf("error"),
            changes = listOf(DiagnosticChange("read.speed", "1", "1.2", "错误")),
        )
        val result = DiagnosticMutationGuard.validate(
            DiagnosticMutationRequest(plan, snapshotVersion = "v1", backupId = "backup-1"),
            current = mapOf("read.speed" to "1.1"),
        )
        assertTrue(result.isFailure)
    }
}
