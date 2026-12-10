package io.legado.app.help.readaloud.plugin

import android.util.Base64
import com.google.gson.Gson
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Z·阅读插件 WebSocket 音频传输层。
 *
 * 插件脚本决定 wsUrl 和 payload；这一层只负责连接、分段收集、TaskFinished 完成判定、
 * 超时、取消和资源释放。音频后处理与 ExoPlayer 播放由上层负责。
 */
class ZReadAloudWebSocketSynthesizer(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
    private val gson: Gson = Gson(),
) {
    suspend fun synthesize(
        wsUrl: String,
        voice: ReadAloudPluginVoice,
        text: String,
        sampleRate: Int = ReadAloudPluginAudio.DEFAULT_SAMPLE_RATE,
        format: String = "audio/wav",
        appKey: String = "",
        extraPayload: String? = null,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    ): ReadAloudPluginAudio = withContext(Dispatchers.IO) {
        require(wsUrl.isNotBlank()) { "插件 WebSocket 地址为空" }
        require(text.isNotBlank()) { "朗读文本为空" }
        val request = Request.Builder().url(wsUrl).build()
        val payload = linkedMapOf<String, Any?>(
            "voice" to voice.voice,
            "voiceTag" to voice.voiceTag,
            "text" to text,
            "format" to format,
            "sampleRate" to sampleRate,
            "speechRateFactor" to voice.speed,
            "pitchValue" to voice.pitch,
            "appkey" to appKey,
        )
        if (!extraPayload.isNullOrBlank()) payload["extraPayload"] = extraPayload
        val bytes = ByteArrayOutputStream()
        val result = withTimeout(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                var finished = false
                val socket = client.newWebSocket(request, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        webSocket.send(gson.toJson(payload))
                    }

                    override fun onMessage(webSocket: WebSocket, bytesPart: okio.ByteString) {
                        bytes.write(bytesPart.toByteArray())
                    }

                    override fun onMessage(webSocket: WebSocket, textMessage: String) {
                        val lower = textMessage.lowercase()
                        if (lower.contains("taskfinished") || lower.contains("task_finished") ||
                            lower.contains("audiofinished") || lower.contains("audio_finished")) {
                            finished = true
                            complete(webSocket, continuation, bytes, format, sampleRate)
                            return
                        }
                        if (lower.contains("error") &&
                            (lower.contains("failed") || lower.contains("failure"))) {
                            fail(webSocket, continuation, IllegalStateException(textMessage))
                            return
                        }
                        // 一些插件把音频分段放在 data/base64 字段中；兼容这一常见形式。
                        val encoded = Regex("\\\"(?:data|audio|chunk)\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"")
                            .find(textMessage)?.groupValues?.getOrNull(1)
                        if (!encoded.isNullOrBlank()) {
                            runCatching { bytes.write(Base64.decode(encoded, Base64.DEFAULT)) }
                        }
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (!finished && continuation.isActive) continuation.resumeWithException(t)
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        if (!finished && continuation.isActive) {
                            fail(webSocket, continuation, IllegalStateException("插件连接提前关闭: $reason"))
                        }
                    }
                })
                continuation.invokeOnCancellation { socket.cancel() }
            }
        }
        result
    }

    private fun complete(
        socket: WebSocket,
        continuation: CancellableContinuation<ReadAloudPluginAudio>,
        bytes: ByteArrayOutputStream,
        format: String,
        sampleRate: Int,
    ) {
        runCatching { socket.close(1000, "client close") }
        if (!continuation.isActive) return
        val data = bytes.toByteArray()
        if (data.isEmpty()) {
            continuation.resumeWithException(IllegalStateException("插件未返回音频"))
        } else {
            continuation.resume(ReadAloudPluginAudio(data, sampleRate, format))
        }
    }

    private fun fail(
        socket: WebSocket,
        continuation: CancellableContinuation<ReadAloudPluginAudio>,
        error: Throwable,
    ) {
        runCatching { socket.cancel() }
        if (continuation.isActive) continuation.resumeWithException(error)
    }
}
