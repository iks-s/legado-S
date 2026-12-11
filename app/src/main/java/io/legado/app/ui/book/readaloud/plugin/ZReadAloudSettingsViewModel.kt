package io.legado.app.ui.book.readaloud.plugin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.domain.gateway.ReadAloudSettingsGateway
import io.legado.app.domain.model.readaloud.ReadAloudEngineSelection
import io.legado.app.domain.model.readaloud.ReadAloudVoice
import io.legado.app.help.readaloud.plugin.ZReadAloudPluginRegistry
import io.legado.app.utils.GSON
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ZReadAloudSettingsViewModel(
    private val settings: ReadAloudSettingsGateway,
) : ViewModel() {
    private val _enabled = MutableStateFlow(isZEngine(settings.currentSettings.ttsEngine))
    val enabled = _enabled.asStateFlow()

    fun toggle(enabled: Boolean) {
        viewModelScope.launch {
            val value = if (enabled) {
                val plugin = ZReadAloudPluginRegistry.manifests().firstOrNull { manifest ->
                    manifest.enabled && ZReadAloudPluginRegistry.voices().any { it.pluginId == manifest.id && it.enabled }
                }
                val voice = plugin?.let { p -> ZReadAloudPluginRegistry.voices().firstOrNull { it.pluginId == p.id && it.enabled } }
                if (plugin != null && voice != null) {
                    GSON.toJson(ReadAloudEngineSelection(ReadAloudVoice.ENGINE_PLUGIN, plugin.id, voice.voiceTag, plugin.name))
                } else {
                    _enabled.value = false
                    return@launch
                }
            } else null
            settings.update { it.copy(ttsEngine = value) }
            _enabled.update { enabled }
        }
    }

    private fun isZEngine(value: String?): Boolean =
        runCatching { GSON.fromJson(value, ReadAloudEngineSelection::class.java) }
            .getOrNull()?.engineType == ReadAloudVoice.ENGINE_PLUGIN
}
