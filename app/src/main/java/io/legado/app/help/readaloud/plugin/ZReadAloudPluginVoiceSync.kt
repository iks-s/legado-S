package io.legado.app.help.readaloud.plugin

import io.legado.app.domain.gateway.ReadAloudVoiceGateway
import io.legado.app.domain.model.readaloud.ReadAloudVoice
import io.legado.app.domain.model.readaloud.VoiceCatalogEntry
import io.legado.app.domain.usecase.SyncReadAloudVoicesUseCase

/** 把 Z 插件目录映射到 MD3 既有声音池和角色绑定模型。 */
class ZReadAloudPluginVoiceSync(
    private val syncVoices: SyncReadAloudVoicesUseCase,
    private val voiceGateway: ReadAloudVoiceGateway,
) {
    suspend fun sync(): Unit {
        val entries = ZReadAloudPluginRegistry.voices().map { voice ->
            VoiceCatalogEntry(
                engineType = ReadAloudVoice.ENGINE_PLUGIN,
                engineId = voice.pluginId,
                speakerId = voice.voiceTag,
                displayName = voice.displayName,
                available = ZReadAloudPluginRegistry.isExecutable(voice.pluginId, voice.voiceTag),
                traitsJson = "[{\"locale\":${quote(voice.locale)},\"voice\":${quote(voice.voice)},\"data\":${quote(voice.dataJson)}}]",
                managedBy = "z_plugin:${voice.pluginId}",
            )
        }
        syncVoices(
            entries = entries,
            managedSources = buildSet {
                addAll(ZReadAloudPluginRegistry.manifests().map { "z_plugin:${it.id}" })
                addAll(ZReadAloudPluginRegistry.voices().map { "z_plugin:${it.pluginId}" })
            },
            removeMissingEngineTypes = setOf(ReadAloudVoice.ENGINE_PLUGIN),
            managedScope = { it.engineType == ReadAloudVoice.ENGINE_PLUGIN },
        )
    }

    private fun quote(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
