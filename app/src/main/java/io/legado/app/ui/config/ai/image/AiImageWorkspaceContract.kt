package io.legado.app.ui.config.ai.image

import androidx.compose.runtime.Stable
import io.legado.app.domain.model.AiCharacterProfile
import io.legado.app.domain.model.AiImageGenerationBrief
import io.legado.app.domain.model.AiImagePromptPreview
import io.legado.app.domain.model.AiSceneProfile
import io.legado.app.domain.model.AiStyleProfile
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class AiImageWorkspaceUiState(
    val character: AiCharacterProfile = AiCharacterProfile(id = "new-character", name = ""),
    val scene: AiSceneProfile = AiSceneProfile(id = "new-scene", name = ""),
    val style: AiStyleProfile = AiStyleProfile(id = "new-style", name = ""),
    val brief: AiImageGenerationBrief = AiImageGenerationBrief(action = ""),
    val promptPreview: AiImagePromptPreview? = null,
    val status: AiImageGenerationStatus = AiImageGenerationStatus.Idle,
    val error: AiImageGenerationError? = null,
    val recentResults: ImmutableList<AiImageResultUi> = persistentListOf(),
)

@Stable
data class AiImageResultUi(
    val id: String,
    val previewPath: String? = null,
    val createdAt: Long,
    val modelName: String,
    val promptHash: String,
)

enum class AiImageGenerationStatus { Idle, Previewing, Generating, Succeeded, Failed }

enum class AiImageGenerationErrorStage { Prepare, Request, Download, Save, Cancelled }

@Stable
data class AiImageGenerationError(
    val stage: AiImageGenerationErrorStage,
    val message: String,
    val retryable: Boolean,
    val quotaMayBeCharged: Boolean = false,
)

sealed interface AiImageWorkspaceIntent {
    data object PreviewPrompt : AiImageWorkspaceIntent
    data object Generate : AiImageWorkspaceIntent
    data object Cancel : AiImageWorkspaceIntent
    data object Retry : AiImageWorkspaceIntent
    data object DismissError : AiImageWorkspaceIntent
    data class SetAction(val value: String) : AiImageWorkspaceIntent
    data class SetWardrobe(val value: String) : AiImageWorkspaceIntent
    data class SetComposition(val value: String) : AiImageWorkspaceIntent
}
