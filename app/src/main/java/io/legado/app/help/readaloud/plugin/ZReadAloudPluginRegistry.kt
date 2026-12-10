package io.legado.app.help.readaloud.plugin

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.concurrent.ConcurrentHashMap

/**
 * 进程内的 Z·阅读插件目录。
 *
 * 后续 Room/Compose 管理页只需要把导入后的 manifest/voice 注册到这里；朗读服务不直接依赖 UI。
 */
object ZReadAloudPluginRegistry {
    private val manifests = ConcurrentHashMap<String, ReadAloudPluginManifest>()
    private val voices = ConcurrentHashMap<String, ReadAloudPluginVoice>()
    private val gson = Gson()

    fun register(manifest: ReadAloudPluginManifest, pluginVoices: Collection<ReadAloudPluginVoice>) {
        manifests[manifest.id] = manifest
        if (pluginVoices.isNotEmpty()) {
            voices.entries.removeIf { it.value.pluginId == manifest.id }
        }
        pluginVoices.filter { it.pluginId == manifest.id }.forEach { voices[it.id] = it }
    }

    /** 音色 bundle 可以先于插件代码导入；保留音色但在没有 manifest 时不可执行。 */
    fun registerVoices(pluginVoices: Collection<ReadAloudPluginVoice>) {
        pluginVoices.forEach { voices[it.id] = it }
    }

    fun registerJson(manifestJson: String, voicesJson: String? = null) {
        val manifest = gson.fromJson(manifestJson, ReadAloudPluginManifest::class.java)
        val type = object : TypeToken<List<ReadAloudPluginVoice>>() {}.type
        val pluginVoices = voicesJson?.let { gson.fromJson<List<ReadAloudPluginVoice>>(it, type) }.orEmpty()
        register(manifest, pluginVoices)
    }

    fun manifests(): List<ReadAloudPluginManifest> = manifests.values.toList()
    fun voices(): List<ReadAloudPluginVoice> = voices.values.toList()
    fun manifest(id: String): ReadAloudPluginManifest? = manifests[id]
    fun voice(id: String): ReadAloudPluginVoice? = voices[id]
    fun voice(pluginId: String, voiceTag: String): ReadAloudPluginVoice? =
        voices.values.firstOrNull { it.pluginId == pluginId && it.voiceTag == voiceTag }

    fun isExecutable(engineId: String, speakerId: String? = null): Boolean {
        val manifest = manifests[engineId] ?: return false
        if (!manifest.enabled) return false
        return speakerId.isNullOrBlank() || voices.values.any {
            it.pluginId == engineId && it.enabled && (it.id == speakerId || it.voiceTag == speakerId)
        }
    }

    fun clear() {
        manifests.clear()
        voices.clear()
    }

    fun exportJson(): String = gson.toJson(
        mapOf("plugins" to manifests.values.toList(), "voices" to voices.values.toList())
    )
}
