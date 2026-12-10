package io.legado.app.help.readaloud.plugin

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

/**
 * Z 插件配置的私有目录存储与 JSON 导入/导出。
 *
 * 第一阶段不新增 Room 表：插件脚本和用户变量属于平台能力配置，落在应用私有目录；
 * 音色仍由现有 read_aloud_voices 表保存和绑定。后续管理页可通过这个 store 做原子导入。
 */
class ZReadAloudPluginStore(
    private val context: Context,
    private val registry: ZReadAloudPluginRegistry = ZReadAloudPluginRegistry,
    private val gson: Gson = Gson(),
) {
    private val file: File
        get() = File(context.filesDir, "read_aloud/z_plugins.json")

    fun load() {
        val source = file.takeIf(File::exists)?.readText() ?: return
        val bundle = runCatching { gson.fromJson(source, Bundle::class.java) }.getOrNull() ?: return
        registry.clear()
        bundle.plugins.forEach { plugin ->
            registry.register(plugin, bundle.voices.filter { it.pluginId == plugin.id })
        }
    }

    fun save() {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.part")
        tmp.writeText(registry.exportJson())
        check(tmp.renameTo(file) || tmp.copyTo(file, overwrite = true).let { true })
        tmp.delete()
    }

    fun importJson(json: String): List<ReadAloudPluginManifest> {
        val bundle = gson.fromJson(json, Bundle::class.java)
        require(bundle.plugins.all { it.id.isNotBlank() && it.name.isNotBlank() && it.code.isNotBlank() }) {
            "插件清单缺少 id、name 或 code"
        }
        require(bundle.voices.all { it.pluginId in bundle.plugins.mapTo(hashSetOf()) { plugin -> plugin.id } }) {
            "音色引用了不存在的插件"
        }
        bundle.plugins.forEach { plugin ->
            registry.register(plugin, bundle.voices.filter { it.pluginId == plugin.id })
        }
        save()
        return bundle.plugins
    }

    fun delete(pluginId: String) {
        val retainedPlugins = registry.manifests().filterNot { it.id == pluginId }
        val retainedVoices = registry.voices().filter { it.pluginId != pluginId }
        registry.clear()
        retainedPlugins.forEach { plugin ->
            registry.register(plugin, retainedVoices.filter { it.pluginId == plugin.id })
        }
        save()
    }

    fun exportJson(): String = registry.exportJson()

    private data class Bundle(
        val plugins: List<ReadAloudPluginManifest> = emptyList(),
        val voices: List<ReadAloudPluginVoice> = emptyList(),
    )
}
