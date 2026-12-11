package io.legado.app.ui.config.ai.image

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.legado.app.domain.model.AiImageGenerationErrorStage

/** Stateless image workspace surface; host wires the ViewModel and provider-specific navigation. */
@Composable
fun AiImageWorkspaceScreen(
    state: AiImageWorkspaceUiState,
    onIntent: (AiImageWorkspaceIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("人物档案、场景和画风会作为固定条件复用。")
        OutlinedTextField(
            value = state.brief.action,
            onValueChange = { onIntent(AiImageWorkspaceIntent.SetAction(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("本次动作") },
        )
        OutlinedTextField(
            value = state.brief.wardrobeOverride,
            onValueChange = { onIntent(AiImageWorkspaceIntent.SetWardrobe(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("本次服装变化（可选）") },
        )
        OutlinedTextField(
            value = state.brief.composition,
            onValueChange = { onIntent(AiImageWorkspaceIntent.SetComposition(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("本次构图") },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onIntent(AiImageWorkspaceIntent.PreviewPrompt) }) {
                Text("预览提示词")
            }
            Button(onClick = { onIntent(AiImageWorkspaceIntent.Generate) }) {
                Text(if (state.status == AiImageGenerationStatus.Generating) "生成中…" else "生成插图")
            }
        }
        state.promptPreview?.let { preview ->
            Text("固定元素")
            preview.fixedElements.forEach { Text("• $it") }
            Text("本次变化")
            preview.variableElements.forEach { Text("• $it") }
            Text("正向提示词：${preview.positivePrompt}")
            Text("负面提示词：${preview.negativePrompt}")
            if (preview.referenceImageIds.isNotEmpty()) {
                Text("参考图：${preview.referenceImageIds.joinToString()}")
            }
        }
        state.error?.let { error ->
            Text("${stageLabel(error.stage)}：${error.message}")
            if (error.retryable) {
                OutlinedButton(onClick = { onIntent(AiImageWorkspaceIntent.Retry) }) { Text("重试") }
            }
        }
    }
}

private fun stageLabel(stage: AiImageGenerationErrorStage): String = when (stage) {
    AiImageGenerationErrorStage.Prepare -> "准备失败"
    AiImageGenerationErrorStage.Request -> "请求失败"
    AiImageGenerationErrorStage.Download -> "下载失败"
    AiImageGenerationErrorStage.Save -> "保存失败"
    AiImageGenerationErrorStage.Cancelled -> "已取消"
}
