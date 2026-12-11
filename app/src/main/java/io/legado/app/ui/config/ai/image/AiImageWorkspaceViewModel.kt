package io.legado.app.ui.config.ai.image

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.domain.gateway.AiImageGateway
import io.legado.app.domain.gateway.AiProfileGateway
import io.legado.app.domain.model.AiCapability
import io.legado.app.domain.model.AiImageModels
import io.legado.app.domain.model.AiImagePromptBuilder
import io.legado.app.domain.model.AiImageRequest
import io.legado.app.domain.model.AiImageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AiImageWorkspaceViewModel(
    private val gateway: AiImageGateway,
    private val aiProfileGateway: AiProfileGateway,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AiImageWorkspaceUiState())
    val uiState = _uiState.asStateFlow()
    private var requestJob: Job? = null

    fun onIntent(intent: AiImageWorkspaceIntent) {
        when (intent) {
            AiImageWorkspaceIntent.PreviewPrompt -> preview()
            AiImageWorkspaceIntent.Generate -> generate()
            AiImageWorkspaceIntent.Cancel -> requestJob?.cancel()
            AiImageWorkspaceIntent.Retry -> generate()
            AiImageWorkspaceIntent.DismissError -> _uiState.update { it.copy(error = null) }
            is AiImageWorkspaceIntent.SetAction -> _uiState.update { it.copy(brief = it.brief.copy(action = intent.value)) }
            is AiImageWorkspaceIntent.SetWardrobe -> _uiState.update { it.copy(brief = it.brief.copy(wardrobeOverride = intent.value)) }
            is AiImageWorkspaceIntent.SetComposition -> _uiState.update { it.copy(brief = it.brief.copy(composition = intent.value)) }
        }
    }

    private fun preview() {
        _uiState.update { state ->
            state.copy(
                status = AiImageGenerationStatus.Previewing,
                promptPreview = AiImagePromptBuilder.build(state.character, state.scene, state.style, state.brief),
                error = null,
            )
        }
    }

    private fun generate() {
        requestJob?.cancel()
        requestJob = viewModelScope.launch {
            val state = _uiState.value
            val preview = state.promptPreview ?: AiImagePromptBuilder.build(
                state.character, state.scene, state.style, state.brief,
            )
            _uiState.update { it.copy(status = AiImageGenerationStatus.Generating, promptPreview = preview, error = null) }
            runCatching {
                val model = aiProfileGateway.getModelConfig("default-image")
                    ?: aiProfileGateway.getModelConfig("default")
                    ?: error("请先在 AI 设置中配置生图模型")
                require(AiCapability.IMAGE_GENERATION in AiImageModels.capabilities(model.modelId, model.capabilities.joinToString())) {
                    "当前模型未声明生图能力"
                }
                gateway.generate(AiImageRequest(model = model, prompt = preview.positivePrompt))
            }.onSuccess { result ->
                _uiState.update { it.copy(status = AiImageGenerationStatus.Succeeded, error = null) }
                result
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        status = AiImageGenerationStatus.Failed,
                        error = AiImageGenerationError(
                            stage = AiImageGenerationErrorStage.Request,
                            message = error.message ?: "生图请求失败",
                            retryable = true,
                        ),
                    )
                }
            }
        }
    }
}
