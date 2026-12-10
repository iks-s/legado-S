package io.legado.app.help.readaloud.plugin

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.mozilla.javascript.Function
import org.mozilla.javascript.Context
import org.mozilla.javascript.NativeObject
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Scriptable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Z·阅读插件可见的 WebSocket 状态和事件桥。 */
class ZReadAloudPluginWebSocketFactory(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
) {
    private val sockets = ConcurrentHashMap.newKeySet<ZReadAloudPluginWebSocket>()

    fun create(url: String, headers: Any? = null): ZReadAloudPluginWebSocket =
        ZReadAloudPluginWebSocket(client, url, headers.toHeaders()).also(sockets::add)

    private fun Any?.toHeaders(): Map<String, String> = when (this) {
        is Map<*, *> -> entries.mapNotNull { (key, value) ->
            if (key == null || value == null) null else key.toString() to value.toString()
        }.toMap()
        is NativeObject -> ids.mapNotNull { key ->
            val value = get(key.toString(), this)
            if (value == null) null else key.toString() to value.toString()
        }.toMap()
        else -> emptyMap()
    }

    fun cancelAll() {
        sockets.forEach { it.cancel() }
        sockets.clear()
    }
}

class ZReadAloudPluginWebSocket(
    client: OkHttpClient,
    private val url: String,
    headers: Map<String, String>,
) {
    companion object {
        const val CONNECTING = 0
        const val OPEN = 1
        const val CLOSING = 2
        const val CLOSED = 3
        const val FAILURE = 4
    }

    private val callbacks = ConcurrentHashMap<String, MutableList<Any?>>()
    @Volatile private var state = CONNECTING
    private var socket: WebSocket? = null

    init {
        val request = Request.Builder().url(url).apply {
            headers.forEach { (key, value) -> header(key, value) }
        }.build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                state = OPEN
                emit("open", response.code)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                emit("text", text)
                emit("message", text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val value = bytes.toByteArray()
                emit("binary", value)
                emit("bytes", value)
                emit("message", value)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                state = CLOSING
                emit("closing", code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                state = CLOSED
                emit("close", code, reason)
                emit("closed", code, reason)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                state = FAILURE
                emit("error", t.message.orEmpty())
                emit("failure", t.message.orEmpty())
            }
        })
    }

    fun on(event: String, callback: Any?) {
        callbacks.getOrPut(event.lowercase()) { mutableListOf() }.add(callback)
    }

    fun send(data: Any?): Boolean {
        val ws = socket ?: return false
        return when (data) {
            is String -> ws.send(data)
            is ByteArray -> ws.send(ByteString.of(*data))
            is Scriptable -> runCatching {
                val length = (ScriptableObject.getProperty(data, "length") as Number).toInt()
                val payload = ByteArray(length) { index ->
                    (ScriptableObject.getProperty(data, index) as Number).toInt().toByte()
                }
                ws.send(ByteString.of(*payload))
            }.getOrDefault(false)
            else -> false
        }
    }

    fun close(code: Int = 1000, reason: String = "client close"): Boolean {
        state = CLOSING
        return socket?.close(code, reason) ?: false
    }

    fun cancel() {
        state = CLOSED
        socket?.cancel()
    }

    fun getReadyState(): Int = state

    private fun emit(event: String, vararg args: Any?) {
        callbacks[event.lowercase()].orEmpty().toList().forEach { callback ->
            when (callback) {
                is Function -> runCatching {
                    val cx = Context.enter()
                    try {
                        callback.call(cx, callback.parentScope, callback, args)
                    } finally {
                        Context.exit()
                    }
                }
            }
        }
    }
}
