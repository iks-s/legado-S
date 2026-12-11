package io.legado.app.help.readaloud.plugin

import android.util.Base64
import com.script.rhino.RhinoScriptEngine
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okio.ByteString
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.NativeObject
import splitties.init.appCtx
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.io.ByteArrayOutputStream

/**
 * Z·阅读插件的同步 PluginJS.getAudio 运行时。
 *
 * 这是插件进入 MD3 播放链路的边界：插件代码在 Rhino 中执行，插件可见对象只有
 * ttsrv/fs/http，结果被归一化成音频字节，再交给现有 ExoPlayer 缓存层。
 */
class ZReadAloudPluginRuntime(
    private val httpClient: OkHttpClient = OkHttpClient(),
) {
    suspend fun synthesize(
        plugin: ReadAloudPluginManifest,
        voice: ReadAloudPluginVoice,
        text: String,
        userVars: Map<String, String> = emptyMap(),
    ): ReadAloudPluginAudio = withContext(Dispatchers.IO) {
        require(plugin.enabled) { "TTS 插件已禁用: ${plugin.id}" }
        require(voice.enabled) { "TTS 音色已禁用: ${voice.voiceTag}" }
        val websocketFactory = ZReadAloudPluginWebSocketFactory(httpClient)
        val processedText = text
        val bridge = PluginRuntimeBridge(
            httpClient = httpClient,
            plugin = plugin,
            voice = voice,
            text = processedText,
            userVars = plugin.variables.mapValues { (_, spec) -> spec.defaultValue } + plugin.userVars + userVars,
            loginUrl = plugin.loginUrl,
            websocketFactory = websocketFactory,
        )
        val code = plugin.code.removePrefix("@js:").trimIndent()
        val script = """
            ${webSocketCompatShim()}
            $code
            ;(function(){
              if (typeof PluginJS === 'undefined') throw new Error('PluginJS missing');
              if (typeof PluginJS.onLoad === 'function') PluginJS.onLoad();
              if (typeof PluginJS.getAudio === 'function') {
                return PluginJS.getAudio(ttsrv.tts.text, ttsrv.tts.locale, ttsrv.tts.voice,
                  ttsrv.tts.rate, ttsrv.tts.volume, ttsrv.tts.pitch);
              }
              if (typeof PluginJS.getAudioV2 === 'function') {
                return PluginJS.getAudioV2({text: ttsrv.tts.text, locale: ttsrv.tts.locale,
                  voice: ttsrv.tts.voice, rate: ttsrv.tts.rate, speed: ttsrv.tts.rate,
                  volume: ttsrv.tts.volume, pitch: ttsrv.tts.pitch, data: ttsrv.tts.data},
                  __jreadAudioCallback);
              }
              throw new Error('PluginJS.getAudio/getAudioV2 missing');
            })()
        """.trimIndent()
        val result = RhinoScriptEngine.eval(script) {
            this["ttsrv"] = bridge
            this["fs"] = bridge.fs
            this["http"] = bridge.http
            this["__jreadCtx"] = bridge
            this["console"] = bridge.logger
            this["logger"] = bridge.logger
            this["Buffer"] = bridge.buffer
            this["__jreadAudioCallback"] = bridge.audioCallback
            this["__jreadWebsocketFactory"] = websocketFactory
        }
        val bytes = toBytes(result, bridge) ?: bridge.audioCallback.awaitBytes()
            ?: throw IllegalStateException("插件未返回可播放音频: ${plugin.name}/${voice.voiceTag}")
        ReadAloudPluginAudio(
            bytes = bytes,
            sampleRate = bridge.tts.sampleRate,
            format = bridge.tts.format,
            postProcessed = false,
        )
    }

    private fun toBytes(value: Any?, bridge: PluginRuntimeBridge): ByteArray? = when (value) {
        null -> null
        is ByteArray -> value
        is String -> if (value.startsWith("http://") || value.startsWith("https://")) {
            bridge.http.getBytes(value)
        } else {
            runCatching { Base64.decode(value, Base64.DEFAULT) }.getOrNull()
        }
        else -> runCatching { bridge.buffer.toBytes(value) }.getOrNull()
    }

    private fun webSocketCompatShim(): String = """
        (function(root) {
          if (typeof root.WebSocket !== 'undefined' || !root.__jreadWebsocketFactory) return;
          function ZWebSocket(url, protocolsOrHeaders) {
            var self = this;
            var headers = protocolsOrHeaders && typeof protocolsOrHeaders === 'object' && !Array.isArray(protocolsOrHeaders)
              ? protocolsOrHeaders : null;
            this.CONNECTING = 0; this.OPEN = 1; this.CLOSING = 2; this.CLOSED = 3;
            this.readyState = this.CONNECTING;
            this.binaryType = 'arraybuffer';
            this.onopen = this.onmessage = this.onerror = this.onclose = null;
            this._listeners = {};
            this._native = root.__jreadWebsocketFactory.create(String(url), headers);
            function dispatch(name, data) {
              self.readyState = self._native.getReadyState();
              var event = {type:name, data:data, target:self, currentTarget:self};
              var handler = self['on' + name];
              if (typeof handler === 'function') handler(event);
              (self._listeners[name] || []).slice().forEach(function(listener) { listener(event); });
            }
            ['open','message','text','binary','bytes','closing','close','closed','error','failure'].forEach(function(name) {
              self._native.on(name, function(data, reason) {
                if (name === 'text' || name === 'binary' || name === 'bytes') return;
                if (name === 'closed' || name === 'failure') return;
                dispatch(name, name === 'message' ? data : {data:data, reason:reason});
              });
            });
            this.send = function(value) { return this._native.send(value); };
            this.close = function(code, reason) { this.readyState=this.CLOSING; return this._native.close(code || 1000, reason || 'client close'); };
            this.addEventListener = function(name, listener) {
              name=String(name).toLowerCase(); (this._listeners[name] || (this._listeners[name]=[])).push(listener);
            };
            this.removeEventListener = function(name, listener) {
              var list=this._listeners[String(name).toLowerCase()] || []; var index=list.indexOf(listener); if(index>=0) list.splice(index,1);
            };
          }
          ZWebSocket.CONNECTING=0; ZWebSocket.OPEN=1; ZWebSocket.CLOSING=2; ZWebSocket.CLOSED=3;
          root.WebSocket=ZWebSocket;
        })(typeof globalThis !== 'undefined' ? globalThis : this);
    """.trimIndent()

}

class PluginRuntimeBridge(
    private val httpClient: OkHttpClient,
    val plugin: ReadAloudPluginManifest,
    voice: ReadAloudPluginVoice,
    text: String,
    userVars: Map<String, String>,
    val loginUrl: String,
    val websocketFactory: ZReadAloudPluginWebSocketFactory,
) {
    val websocket: ZReadAloudPluginWebSocketFactory get() = websocketFactory
    private val voiceData: Map<String, String> = runCatching {
        JsonParser.parseString(voice.dataJson).asJsonObject.entrySet()
            .associate { it.key to it.value.toString() }
    }.getOrDefault(emptyMap())
    val tts = PluginTtsState(
        text = text,
        locale = voice.locale,
        voice = voice.voice,
        pluginId = plugin.id,
        rate = voice.speed,
        volume = voice.volume,
        pitch = voice.pitch,
        userVars = userVars,
        defVars = plugin.defVars,
        data = mapOf(
            "voiceTag" to voice.voiceTag,
            "displayName" to voice.displayName,
            "roleName" to voice.displayName,
            "emotion" to voiceData["emotion"].orEmpty(),
            "sampleRate" to voiceData["sampleRate"].orEmpty(),
            "method" to plugin.method,
            "urlTemplate" to plugin.urlTemplate,
            "headersText" to plugin.headersText,
            "bodyTemplate" to plugin.bodyTemplate,
            "responseAudioPath" to plugin.responseAudioPath,
        ) + voiceData + plugin.defVars.mapKeys { "def:${it.key}" },
    )
    val audioCallback = PluginAudioCallback()
    val fs = PluginFileFacade(plugin.id)
    val http = PluginHttpFacade(httpClient)
    val logger = PluginLogger()
    val buffer = PluginBufferFacade()
    val userVars: Map<String, String> get() = tts.userVars
    val defVars: Map<String, String> get() = tts.defVars
    val context: android.content.Context get() = appCtx

    fun getAudioSampleRate(): Int = ReadAloudPluginAudio.DEFAULT_SAMPLE_RATE
    fun httpGetString(url: String, headers: Map<String, String> = emptyMap()): String = http.getString(url, headers)
    fun httpGetBytes(url: String, headers: Map<String, String> = emptyMap()): ByteArray = http.getBytes(url, headers)
    fun httpPost(url: String, body: String = "", headers: Map<String, String> = emptyMap()): String = http.post(url, body, headers)
    fun httpPostBytes(url: String, body: String = "", headers: Map<String, String> = emptyMap()): ByteArray = http.postBytes(url, body, headers)
    fun randomUUID(): String = UUID.randomUUID().toString()
    fun md5Encode(value: String): String = digest(value, "MD5")
    fun md5Encode16(value: String): String = md5Encode(value).substring(8, 24)
    fun base64Encode(value: String): String = Base64.encodeToString(value.toByteArray(), Base64.NO_WRAP)
    fun base64Decode(value: String): String = String(Base64.decode(value, Base64.DEFAULT))
    fun strToBytes(value: String): ByteArray = value.toByteArray()
    fun bytesToStr(value: ByteArray): String = String(value)

    private fun digest(value: String, algorithm: String): String = MessageDigest.getInstance(algorithm)
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}

data class PluginTtsState(
    val text: String,
    val locale: String,
    val voice: String,
    val pluginId: String,
    val rate: Float,
    val volume: Float,
    val pitch: Int,
    val userVars: Map<String, String>,
    val defVars: Map<String, String>,
    val data: Map<String, String>,
    val sampleRate: Int = ReadAloudPluginAudio.DEFAULT_SAMPLE_RATE,
    val format: String = "audio/wav",
)

class PluginHttpFacade(private val client: OkHttpClient) {
    fun getString(url: String, headers: Map<String, String> = emptyMap()): String =
        get(url, headers).use { it.body?.string().orEmpty() }

    fun getBytes(url: String, headers: Map<String, String> = emptyMap()): ByteArray =
        get(url, headers).use { it.body?.bytes() ?: ByteArray(0) }

    fun postBytes(url: String, body: String, headers: Map<String, String> = emptyMap()): ByteArray {
        val requestBody = body.toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(url).post(requestBody).apply {
            headers.forEach { (key, value) -> header(key, value) }
        }.build()
        return client.newCall(request).execute().use { it.body?.bytes() ?: ByteArray(0) }
    }

    fun post(url: String, body: String, headers: Map<String, String> = emptyMap()): String {
        val requestBody = body.toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(url).post(requestBody).apply {
            headers.forEach { (key, value) -> header(key, value) }
        }.build()
        return client.newCall(request).execute().use { it.body?.string().orEmpty() }
    }

    fun get(url: String, headers: Map<String, String> = emptyMap()): okhttp3.Response =
        client.newCall(Request.Builder().url(url).apply {
            headers.forEach { (key, value) -> header(key, value) }
        }.build()).execute()
}

class PluginFileFacade(pluginId: String = "default") {
    private val root = File(appCtx.filesDir, "jread_voice_engine/plugin_files/${pluginId.replace(Regex("[^A-Za-z0-9._-]"), "_")}")
        .apply { mkdirs() }

    fun exists(name: String): Boolean = safe(name).exists()
    fun fileExist(name: String): Boolean = exists(name)
    fun readText(name: String): String = safe(name).takeIf(File::exists)?.readText().orEmpty()
    fun readTxtFile(name: String): String = readText(name)
    fun writeFile(name: String, value: String): Boolean = safe(name).apply {
        parentFile?.mkdirs(); writeText(value)
    }.exists()
    fun writeTxtFile(name: String, value: String): Boolean = writeFile(name, value)
    fun deleteFile(name: String): Boolean = safe(name).delete()

    private fun safe(name: String): File {
        val target = File(root, name.replace("..", "_")).canonicalFile
        require(target.path.startsWith(root.canonicalPath + File.separator)) { "插件文件路径非法" }
        return target
    }
}

class PluginAudioCallback {
    private val latch = CountDownLatch(1)
    private val buffer = ByteArrayOutputStream()
    @Volatile private var error: Throwable? = null
    @Volatile private var closed = false

    fun write(value: Any?) {
        runCatching { PluginBufferFacade().toBytes(value) }
            .onSuccess { buffer.write(it) }
            .onFailure { error = it; latch.countDown() }
    }
    fun close() { closed = true; latch.countDown() }
    fun error(value: Any?) { error = IllegalStateException(value?.toString()); latch.countDown() }
    fun isClosed(): Boolean = closed
    fun hasBytes(): Boolean = buffer.size() > 0
    fun awaitClose(timeoutMs: Long = 60_000L): Boolean = latch.await(timeoutMs, TimeUnit.MILLISECONDS)
    fun awaitBytes(): ByteArray? {
        awaitClose()
        error?.let { throw it }
        return buffer.toByteArray().takeIf { it.isNotEmpty() }
    }
}

class PluginLogger {
    fun i(value: Any?) = android.util.Log.i("ReadAloudPlugin", value.toString())
    fun d(value: Any?) = android.util.Log.d("ReadAloudPlugin", value.toString())
    fun w(value: Any?) = android.util.Log.w("ReadAloudPlugin", value.toString())
    fun e(value: Any?) = android.util.Log.e("ReadAloudPlugin", value.toString())
}

class PluginBufferFacade {
    fun from(value: Any?, encoding: String = "utf-8"): ByteArray = if (value is String && encoding.equals("base64", true)) {
        android.util.Base64.decode(value, android.util.Base64.DEFAULT)
    } else toBytes(value)
    fun toBytes(value: Any?): ByteArray = when (value) {
        is ByteArray -> value
        is ByteString -> value.toByteArray()
        is String -> value.toByteArray(Charsets.UTF_8)
        is java.io.InputStream -> value.use { it.readBytes() }
        is Scriptable -> {
            val length = (ScriptableObject.getProperty(value, "length") as? Number)?.toInt()
                ?: error("插件音频数组没有 length")
            ByteArray(length) { index ->
                ((ScriptableObject.getProperty(value, index) as? Number)?.toInt() ?: 0).toByte()
            }
        }
        else -> error("不支持的插件音频结果类型: ${value?.javaClass?.name}")
    }
}
