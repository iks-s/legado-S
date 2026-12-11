package io.legado.app.help.readaloud.plugin

import java.io.File

/**
 * Z·阅读独立朗读引擎 facade。
 *
 * MD3 只把正文、音色和输出文件交给这里；脚本预处理、插件执行、WebSocket、音频字节
 * 归一化全部属于 Z 引擎。播放器可以继续复用 Android/ExoPlayer 基础设施。
 */
class ZReadAloudEngine(
    private val runtime: ZReadAloudPluginRuntime = ZReadAloudPluginRuntime(),
) {
    suspend fun synthesizeAudio(
        voice: ReadAloudPluginVoice,
        text: String,
        userVars: Map<String, String> = emptyMap(),
    ): ReadAloudPluginAudio {
        val manifest = ZReadAloudPluginRegistry.manifest(voice.pluginId)
            ?: throw IllegalStateException("Z 插件不存在: ${voice.pluginId}")
        return runtime.synthesize(manifest, voice, text, userVars)
    }

    suspend fun synthesize(
        voice: ReadAloudPluginVoice,
        text: String,
        output: File,
        userVars: Map<String, String> = emptyMap(),
    ): Boolean {
        val audio = synthesizeAudio(voice, preprocessForVoice(text, voice), userVars)
        output.parentFile?.mkdirs()
        output.writeBytes(audio.bytes)
        return output.length() > 0L
    }

    fun preprocess(text: String, engineId: String, sourceName: String = ""): String =
        ZReadAloudSpeechScriptRegistry.apply(text, engineId, sourceName)

    fun preprocessForVoice(text: String, voice: ReadAloudPluginVoice): String {
        val keys = buildSet {
            add(voice.pluginId)
            add("plugin:${voice.pluginId}")
            add("http:${voice.pluginId}")
            runCatching { com.google.gson.JsonParser.parseString(voice.dataJson).asJsonObject }
                .getOrNull()?.get("engineId")?.asString?.takeIf(String::isNotBlank)?.let { add("http:$it") }
        }
        return ZReadAloudSpeechScriptRegistry.applyForEngines(text, keys, voice.displayName)
    }

    fun isAvailable(pluginId: String, voiceTag: String): Boolean =
        ZReadAloudPluginRegistry.isExecutable(pluginId, voiceTag)
}
