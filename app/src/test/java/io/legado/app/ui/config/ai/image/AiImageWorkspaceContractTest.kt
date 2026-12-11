package io.legado.app.ui.config.ai.image

import io.legado.app.domain.model.AiImageGenerationBrief
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiImageWorkspaceContractTest {
    @Test
    fun `generation errors expose stage retry and quota state`() {
        val error = AiImageGenerationError(
            stage = AiImageGenerationErrorStage.Request,
            message = "服务拒绝请求",
            retryable = true,
            quotaMayBeCharged = true,
        )
        assertEquals(AiImageGenerationErrorStage.Request, error.stage)
        assertTrue(error.retryable)
        assertTrue(error.quotaMayBeCharged)
    }

    @Test
    fun `workspace defaults to idle with empty action`() {
        val state = AiImageWorkspaceUiState()
        assertEquals(AiImageGenerationStatus.Idle, state.status)
        assertEquals("", state.brief.action)
    }
}
