package io.legado.app.ui.book.readaloud.plugin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.help.readaloud.plugin.ReadAloudPluginManifest
import io.legado.app.help.readaloud.plugin.ZReadAloudPluginRegistry
import io.legado.app.help.readaloud.plugin.ZReadAloudPluginStore
import io.legado.app.help.readaloud.plugin.ZReadAloudPluginVoiceSync
import io.legado.app.help.readaloud.plugin.ZReadAloudSpeechScriptRegistry
import io.legado.app.help.readaloud.plugin.ZReadAloudSpeechScript
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ZPluginManagerViewModel(
    application: Application,
    private val voiceSync: ZReadAloudPluginVoiceSync,
) : AndroidViewModel(application) {
    private val store = ZReadAloudPluginStore(application)
    private val _uiState = MutableStateFlow(ZPluginManagerUiState())
    val uiState = _uiState.asStateFlow()
    private val _effects = MutableSharedFlow<ZPluginManagerEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    init { refresh() }

    fun onIntent(intent: ZPluginManagerIntent) {
        when (intent) {
            is ZPluginManagerIntent.SelectPlugin -> _uiState.update { it.copy(selectedPluginId = intent.id) }
            ZPluginManagerIntent.NewPlugin -> _uiState.update { it.copy(editor = ReadAloudPluginManifest("", "", code = "")) }
            is ZPluginManagerIntent.EditPlugin -> _uiState.update { it.copy(editor = ZReadAloudPluginRegistry.manifest(intent.id)) }
            is ZPluginManagerIntent.OpenLogin -> ZReadAloudPluginRegistry.manifest(intent.id)?.loginUrl?.takeIf(String::isNotBlank)?.let {
                _effects.tryEmit(ZPluginManagerEffect.OpenLogin(it))
            }
            is ZPluginManagerIntent.DeletePlugin -> runCatching { store.delete(intent.id) }
                .onSuccess { syncVoices(); refresh() }.onFailure(::error)
            is ZPluginManagerIntent.TogglePlugin -> ZReadAloudPluginRegistry.manifest(intent.id)?.let { plugin ->
                onIntent(ZPluginManagerIntent.SavePlugin(plugin.copy(enabled = !plugin.enabled)))
            }
            is ZPluginManagerIntent.OpenVoiceBinding -> _uiState.update { it.copy(bindingVoiceId = intent.voiceId) }
            is ZPluginManagerIntent.RebindVoice -> runCatching { store.rebindVoice(intent.voiceId, intent.pluginId) }
                .onSuccess { _uiState.update { it.copy(bindingVoiceId = null) }; syncVoices(); refresh() }.onFailure(::error)
            is ZPluginManagerIntent.ToggleVoiceGroup -> _uiState.update { state ->
                val groups = state.expandedVoiceGroups.toMutableSet()
                if (!groups.add(intent.group)) groups.remove(intent.group)
                state.copy(expandedVoiceGroups = groups.toImmutableList())
            }
            is ZPluginManagerIntent.ToggleVoiceSubGroup -> _uiState.update { state ->
                val key = "${intent.group}/${intent.subGroup}"
                val groups = state.expandedVoiceSubGroups.toMutableSet()
                if (!groups.add(key)) groups.remove(key)
                state.copy(expandedVoiceSubGroups = groups.toImmutableList())
            }
            is ZPluginManagerIntent.ToggleVoiceThirdGroup -> _uiState.update { state ->
                val key = "${intent.group}/${intent.subGroup}/${intent.thirdGroup}"
                val groups = state.expandedVoiceThirdGroups.toMutableSet()
                if (!groups.add(key)) groups.remove(key)
                state.copy(expandedVoiceThirdGroups = groups.toImmutableList())
            }
            ZPluginManagerIntent.NewScript -> _uiState.update {
                it.copy(scriptEditor = ZReadAloudSpeechScript(0L, "", "", isEnabled = true))
            }
            is ZPluginManagerIntent.EditScript -> _uiState.update { it.copy(scriptEditor = ZReadAloudSpeechScriptRegistry.find(intent.id)) }
            is ZPluginManagerIntent.UpdateScript -> _uiState.update { it.copy(scriptEditor = intent.value) }
            is ZPluginManagerIntent.SaveScript -> runCatching {
                require(intent.value.name.isNotBlank() && intent.value.code.isNotBlank())
                val current = ZReadAloudSpeechScriptRegistry.all()
                val value = intent.value.copy(id = intent.value.id.takeIf { it != 0L } ?: System.currentTimeMillis())
                store.saveSpeechScripts(current.filterNot { it.id == value.id } + value)
            }.onSuccess { _uiState.update { it.copy(scriptEditor = null) }; refresh() }.onFailure(::error)
            is ZPluginManagerIntent.ToggleScript -> ZReadAloudSpeechScriptRegistry.find(intent.id)?.let {
                store.saveSpeechScripts(ZReadAloudSpeechScriptRegistry.all().map { script -> if (script.id == it.id) script.copy(isEnabled = !script.isEnabled) else script })
                refresh()
            }
            is ZPluginManagerIntent.DeleteScript -> {
                ZReadAloudSpeechScriptRegistry.remove(intent.id)
                store.saveSpeechScripts(ZReadAloudSpeechScriptRegistry.all())
                refresh()
            }
            ZPluginManagerIntent.DismissScriptEditor -> _uiState.update { it.copy(scriptEditor = null) }
            is ZPluginManagerIntent.ImportJson -> runCatching { store.importJson(intent.json) }.onSuccess { refresh() }.onFailure(::error)
            ZPluginManagerIntent.ExportJson -> _effects.tryEmit(ZPluginManagerEffect.OpenExportPicker("ttsPlugins.json"))
            ZPluginManagerIntent.ImportFile -> _effects.tryEmit(ZPluginManagerEffect.OpenImportPicker)
            is ZPluginManagerIntent.ImportFileSelected -> viewModelScope.launch {
                runCatching {
                    getApplication<android.app.Application>().contentResolver.openInputStream(intent.uri)
                        ?.use { it.readBytes() } ?: error("无法读取插件文件")
                }.onSuccess { bytes ->
                    runCatching { store.importBytes(bytes) }.onSuccess { syncVoices(); refresh() }.onFailure(::error)
                }.onFailure(::error)
            }
            is ZPluginManagerIntent.ExportFileSelected -> viewModelScope.launch {
                runCatching {
                    getApplication<android.app.Application>().contentResolver.openOutputStream(intent.uri)
                        ?.bufferedWriter()?.use { it.write(store.exportJson()) } ?: error("无法写入插件文件")
                }.onFailure(::error)
            }
            is ZPluginManagerIntent.UpdateEditor -> _uiState.update { it.copy(editor = intent.value) }
            is ZPluginManagerIntent.SavePlugin -> runCatching {
                require(intent.value.id.isNotBlank() && intent.value.name.isNotBlank() && intent.value.code.isNotBlank())
                val retainedVoices = ZReadAloudPluginRegistry.voices().filter { it.pluginId == intent.value.id }
                ZReadAloudPluginRegistry.register(intent.value, retainedVoices)
                store.save()
            }.onSuccess { _uiState.update { it.copy(editor = null) }; syncVoices(); refresh() }.onFailure(::error)
            ZPluginManagerIntent.DismissEditor -> _uiState.update { it.copy(editor = null) }
            ZPluginManagerIntent.ClearError -> _uiState.update { it.copy(error = null) }
        }
    }

    private fun syncVoices() = viewModelScope.launch {
        runCatching { voiceSync.sync() }.onFailure(::error)
    }

    private fun refresh() {
        _uiState.update {
            it.copy(
                loading = false,
                plugins = ZReadAloudPluginRegistry.manifests().toImmutableList(),
                voices = ZReadAloudPluginRegistry.voices().toImmutableList(),
                voiceGroups = ZReadAloudPluginRegistry.voices()
                    .groupBy { voice -> voice.groupName.ifBlank { "未分组" } }
                    .mapValues { (_, values) -> values.toImmutableList() }
                    .toImmutableMap(),
                scripts = ZReadAloudSpeechScriptRegistry.all().toImmutableList(),
            )
        }
    }

    private fun error(error: Throwable) {
        _uiState.update { it.copy(error = error.message ?: "插件操作失败") }
    }
}
