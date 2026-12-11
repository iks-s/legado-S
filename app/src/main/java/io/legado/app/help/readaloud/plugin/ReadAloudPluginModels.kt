package io.legado.app.help.readaloud.plugin

/**
 * Z·阅读 TTS 插件协议的持久化无关模型。
 *
 * 插件本身可以来自 JSON/压缩包；模型不暴露 Context、Room 或 JavaScript 对象，
 * 这样后续可在现有声音池和 Room 之间增加适配，而不改变播放器协议。
 */
data class ReadAloudPluginVariableSpec(
    val label: String = "",
    val hint: String = "",
    val defaultValue: String = "",
    val secret: Boolean = false,
)

data class ReadAloudPluginManifest(
    val id: String,
    val name: String,
    val author: String = "",
    val description: String = "",
    val version: String = "",
    val code: String,
    val userVars: Map<String, String> = emptyMap(),
    val variableHints: Map<String, String> = emptyMap(),
    val variables: Map<String, ReadAloudPluginVariableSpec> = emptyMap(),
    val loginUrl: String = "",
    val enabled: Boolean = true,
    val defaultSpeed: Float = 1f,
    val defaultVolume: Float = 1f,
    val defaultPitch: Int = 0,
    val method: String = "GET",
    val urlTemplate: String = "",
    val headersText: String = "",
    val bodyTemplate: String = "",
    val responseAudioPath: String = "",
    val defVars: Map<String, String> = emptyMap(),
)

data class ReadAloudPluginVoice(
    val id: String,
    val pluginId: String,
    val voiceTag: String,
    val displayName: String = voiceTag,
    val locale: String = "zh-CN",
    val voice: String = voiceTag,
    val enabled: Boolean = true,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val pitch: Int = 0,
    val groupName: String = "",
    val subGroupName: String = "",
    val thirdGroupName: String = "",
    val dataJson: String = "{}",
)

data class ReadAloudPluginRequest(
    val plugin: ReadAloudPluginManifest,
    val voice: ReadAloudPluginVoice,
    val text: String,
    val userVars: Map<String, String> = emptyMap(),
    val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
)

data class ReadAloudPluginAudio(
    val bytes: ByteArray,
    val sampleRate: Int = 24_000,
    val format: String = "audio/wav",
    val postProcessed: Boolean = false,
) {
    init {
        require(bytes.isNotEmpty()) { "插件返回空音频" }
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE = 24_000
    }
}

const val DEFAULT_TIMEOUT_MS: Long = 30_000L

fun ByteArray.concat(other: ByteArray): ByteArray = ByteArray(size + other.size).also {
    copyInto(it)
    other.copyInto(it, size)
}
