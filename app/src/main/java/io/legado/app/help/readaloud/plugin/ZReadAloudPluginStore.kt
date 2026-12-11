package io.legado.app.help.readaloud.plugin

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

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

    fun importSpeechScriptsJson(json: String): List<ZReadAloudSpeechScript> {
        val type = object : com.google.gson.reflect.TypeToken<List<ZReadAloudSpeechScript>>() {}.type
        val scripts = gson.fromJson<List<ZReadAloudSpeechScript>>(json, type)
        require(scripts.all { it.id != 0L && it.name.isNotBlank() && it.code.isNotBlank() }) {
            "朗读脚本缺少 id、name 或 code"
        }
        ZReadAloudSpeechScriptRegistry.replace(scripts)
        File(context.filesDir, "read_aloud/z_speech_scripts.json").apply {
            parentFile?.mkdirs()
            writeText(gson.toJson(scripts))
        }
        return scripts
    }

    fun saveSpeechScripts(values: List<ZReadAloudSpeechScript>) {
        ZReadAloudSpeechScriptRegistry.replace(values)
        File(context.filesDir, "read_aloud/z_speech_scripts.json").apply {
            parentFile?.mkdirs()
            writeText(gson.toJson(values))
        }
    }

    fun loadSpeechScripts() {
        val file = File(context.filesDir, "read_aloud/z_speech_scripts.json")
        if (!file.exists()) return
        runCatching { importSpeechScriptsJson(file.readText()) }
    }

    fun importBytes(bytes: ByteArray): List<ReadAloudPluginManifest> {
        val json = if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte()) {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                var content: String? = null
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && entry.name.endsWith(".json", ignoreCase = true)) {
                        content = zip.readBytes().toString(Charsets.UTF_8)
                        break
                    }
                }
                content ?: error("插件压缩包内没有 JSON 清单")
            }
        } else bytes.toString(Charsets.UTF_8)
        return importJson(json)
    }

    fun importJson(json: String): List<ReadAloudPluginManifest> {
        val parsed = JsonParser.parseString(json)
        if (parsed.isJsonArray) {
            importSpeechScriptsJson(json)
            return emptyList()
        }
        val root = parsed.asJsonObject
        val bundle = when {
            root.has("plugins") && root.get("plugins").isJsonArray -> parseZPluginBundle(root)
            root.has("configs") && root.get("configs").isJsonArray ->
                Bundle(registry.manifests(), parseZVoiceConfigs(root))
            else -> gson.fromJson(json, Bundle::class.java)
        }
        require(bundle.plugins.all { it.id.isNotBlank() && it.name.isNotBlank() && it.code.isNotBlank() }) {
            "插件清单缺少 id、name 或 code"
        }
        // 插件代码和音色 bundle 可以分开导入；未知 pluginId 的音色保留但不可执行，
        // 后续导入对应插件后会自动变为可用。
        bundle.plugins.forEach { plugin ->
            registry.register(plugin, bundle.voices.filter { it.pluginId == plugin.id })
        }
        registry.registerVoices(bundle.voices)
        save()
        return bundle.plugins
    }

    /** 接受 Z APK 的插件包 `plugins[]` 与音色目录 `configs[]` 原始 JSON。 */
    private fun parseZPluginBundle(root: JsonObject): Bundle {
        val plugins = root.getAsJsonArray("plugins").map { element ->
            val item = element.asJsonObject
            val id = item.string("pluginId").ifBlank { item.string("id") }
            ReadAloudPluginManifest(
                id = id,
                name = item.string("name").ifBlank { id },
                author = item.string("author"),
                description = item.string("description"),
                version = item.string("version"),
                code = item.string("code"),
                userVars = item.stringMap("userVars"),
                defVars = item.stringMap("defVars"),
                variableHints = item.stringMap("vars"),
                variables = (item.getAsJsonObject("vars") ?: item.getAsJsonObject("variables"))?.entrySet()?.associate { (key, value) ->
                    val definition = value.takeIf { it.isJsonObject }?.asJsonObject
                    key to ReadAloudPluginVariableSpec(
                        label = definition?.string("label").orEmpty().ifBlank { key },
                        hint = definition?.string("hint").orEmpty(),
                        defaultValue = definition?.string("def").orEmpty(),
                        secret = definition?.string("type")?.contains("password", ignoreCase = true) == true,
                    )
                }.orEmpty(),
                enabled = item.boolean("enabled", true),
                defaultSpeed = item.float("speed", 1f),
                defaultVolume = item.float("volume", 1f),
                defaultPitch = item.float("pitch", 0f).toInt(),
                method = item.string("method").ifBlank { "GET" },
                urlTemplate = item.string("urlTemplate"),
                headersText = item.string("headersText"),
                bodyTemplate = item.string("bodyTemplate"),
                responseAudioPath = item.string("responseAudioPath"),
            )
        }
        return Bundle(plugins, parseZVoiceConfigs(root))
    }

    private fun parseZVoiceConfigs(root: JsonObject): List<ReadAloudPluginVoice> =
        root.getAsJsonArray("configs")?.mapNotNull { element ->
            val item = element.asJsonObject
            val pluginId = item.string("pluginId")
            if (pluginId.isBlank()) return@mapNotNull null
            ReadAloudPluginVoice(
                id = item.string("id").ifBlank { item.string("voiceTag") },
                pluginId = pluginId,
                voiceTag = item.string("voiceTag").ifBlank { item.string("voice") },
                displayName = item.string("displayName").ifBlank { item.string("voiceTag") },
                locale = item.string("locale").ifBlank { "zh-CN" },
                voice = item.string("voice").ifBlank { item.string("voiceTag") },
                enabled = item.boolean("enabled", true),
                speed = item.float("speed", 1f),
                volume = item.float("volume", 1f),
                pitch = item.float("pitch", 0f).toInt(),
                groupName = item.string("groupName"),
                subGroupName = item.string("subGroupName"),
                thirdGroupName = item.string("thirdGroupName"),
                dataJson = item.get("data")?.toString() ?: "{}",
            )
        }.orEmpty()

    private fun JsonObject.string(key: String): String = get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
    private fun JsonObject.boolean(key: String, default: Boolean): Boolean =
        get(key)?.takeUnless { it.isJsonNull }?.asBoolean ?: default
    private fun JsonObject.float(key: String, default: Float): Float =
        get(key)?.takeUnless { it.isJsonNull }?.asFloat ?: default
    private fun JsonObject.stringMap(key: String): Map<String, String> =
        getAsJsonObject(key)?.entrySet()?.associate { it.key to it.value.toString() }.orEmpty()

    fun rebindVoice(voiceId: String, pluginId: String): ReadAloudPluginVoice {
        val voice = registry.rebindVoice(voiceId, pluginId)
        save()
        return voice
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
