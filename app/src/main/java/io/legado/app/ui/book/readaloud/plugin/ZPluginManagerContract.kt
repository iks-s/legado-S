package io.legado.app.ui.book.readaloud.plugin

import androidx.compose.runtime.Stable
import io.legado.app.help.readaloud.plugin.ReadAloudPluginManifest
import io.legado.app.help.readaloud.plugin.ReadAloudPluginVoice
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class ZPluginManagerUiState(
    val loading: Boolean = false,
    val plugins: ImmutableList<ReadAloudPluginManifest> = persistentListOf(),
    val voices: ImmutableList<ReadAloudPluginVoice> = persistentListOf(),
    val voiceGroups: ImmutableMap<String, ImmutableList<ReadAloudPluginVoice>> = persistentMapOf(),
    val expandedVoiceGroups: ImmutableList<String> = persistentListOf(),
    val scripts: ImmutableList<io.legado.app.help.readaloud.plugin.ZReadAloudSpeechScript> = persistentListOf(),
    val selectedPluginId: String? = null,
    val editor: ReadAloudPluginManifest? = null,
    val scriptEditor: io.legado.app.help.readaloud.plugin.ZReadAloudSpeechScript? = null,
    val error: String? = null,
)

sealed interface ZPluginManagerIntent {
    data class SelectPlugin(val id: String?) : ZPluginManagerIntent
    data object NewPlugin : ZPluginManagerIntent
    data class EditPlugin(val id: String) : ZPluginManagerIntent
    data class OpenLogin(val id: String) : ZPluginManagerIntent
    data class DeletePlugin(val id: String) : ZPluginManagerIntent
    data class RebindVoice(val voiceId: String, val pluginId: String) : ZPluginManagerIntent
    data class ToggleVoiceGroup(val group: String) : ZPluginManagerIntent
    data class EditScript(val id: Long) : ZPluginManagerIntent
    data class UpdateScript(val value: io.legado.app.help.readaloud.plugin.ZReadAloudSpeechScript) : ZPluginManagerIntent
    data class SaveScript(val value: io.legado.app.help.readaloud.plugin.ZReadAloudSpeechScript) : ZPluginManagerIntent
    data object DismissScriptEditor : ZPluginManagerIntent
    data class ImportJson(val json: String) : ZPluginManagerIntent
    data object ExportJson : ZPluginManagerIntent
    data object ImportFile : ZPluginManagerIntent
    data class ImportFileSelected(val uri: android.net.Uri) : ZPluginManagerIntent
    data class ExportFileSelected(val uri: android.net.Uri) : ZPluginManagerIntent
    data class SavePlugin(val value: ReadAloudPluginManifest) : ZPluginManagerIntent
    data class UpdateEditor(val value: ReadAloudPluginManifest) : ZPluginManagerIntent
    data object DismissEditor : ZPluginManagerIntent
    data object ClearError : ZPluginManagerIntent
}

sealed interface ZPluginManagerEffect {
    data class OpenLogin(val url: String) : ZPluginManagerEffect
    data class ExportJson(val json: String) : ZPluginManagerEffect
    data object OpenImportPicker : ZPluginManagerEffect
    data class OpenExportPicker(val suggestedName: String) : ZPluginManagerEffect
    data class ShowMessage(val message: String) : ZPluginManagerEffect
}
