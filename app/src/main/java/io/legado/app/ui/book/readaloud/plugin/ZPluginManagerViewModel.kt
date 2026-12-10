package io.legado.app.ui.book.readaloud.plugin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.help.readaloud.plugin.ReadAloudPluginManifest
import io.legado.app.help.readaloud.plugin.ZReadAloudPluginRegistry
import io.legado.app.help.readaloud.plugin.ZReadAloudPluginStore
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ZPluginManagerViewModel(application: Application) : AndroidViewModel(application) {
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
            is ZPluginManagerIntent.DeletePlugin -> runCatching { store.delete(intent.id) }.onSuccess { refresh() }.onFailure(::error)
            is ZPluginManagerIntent.ImportJson -> runCatching { store.importJson(intent.json) }.onSuccess { refresh() }.onFailure(::error)
            ZPluginManagerIntent.ExportJson -> _effects.tryEmit(ZPluginManagerEffect.ExportJson(store.exportJson()))
            is ZPluginManagerIntent.SavePlugin -> runCatching {
                require(intent.value.id.isNotBlank() && intent.value.name.isNotBlank() && intent.value.code.isNotBlank())
                ZReadAloudPluginRegistry.register(intent.value, emptyList())
                store.save()
            }.onSuccess { _uiState.update { it.copy(editor = null) }; refresh() }.onFailure(::error)
            ZPluginManagerIntent.DismissEditor -> _uiState.update { it.copy(editor = null) }
            ZPluginManagerIntent.ClearError -> _uiState.update { it.copy(error = null) }
        }
    }

    private fun refresh() {
        _uiState.update {
            it.copy(
                loading = false,
                plugins = ZReadAloudPluginRegistry.manifests().toImmutableList(),
                voices = ZReadAloudPluginRegistry.voices().toImmutableList(),
            )
        }
    }

    private fun error(error: Throwable) {
        _uiState.update { it.copy(error = error.message ?: "插件操作失败") }
    }
}
