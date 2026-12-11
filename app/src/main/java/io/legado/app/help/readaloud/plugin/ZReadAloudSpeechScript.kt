package io.legado.app.help.readaloud.plugin

import com.script.rhino.RhinoScriptEngine
import splitties.init.appCtx
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context

/** Z·阅读的朗读前处理脚本格式（脚本与音色配置分离）。 */
data class ZReadAloudSpeechScript(
    val id: Long,
    val name: String,
    val code: String,
    val isEnabled: Boolean = true,
    val order: Int = 0,
    val bindTtsEngines: String = "",
)

object ZReadAloudSpeechScriptRegistry {
    private var scripts: List<ZReadAloudSpeechScript> = emptyList()

    fun replace(values: List<ZReadAloudSpeechScript>) {
        scripts = values.sortedBy { it.order }
    }

    fun all(): List<ZReadAloudSpeechScript> = scripts

    fun find(id: Long): ZReadAloudSpeechScript? = scripts.firstOrNull { it.id == id }

    fun update(value: ZReadAloudSpeechScript) {
        replace(scripts.map { if (it.id == value.id) value else it })
    }

    fun remove(id: Long) {
        replace(scripts.filterNot { it.id == id })
    }

    fun apply(text: String, engineKey: String, sourceName: String = ""): String =
        applyForEngines(text, setOf(engineKey), sourceName)

    fun applyForEngines(text: String, engineKeys: Set<String>, sourceName: String = ""): String {
        var value = text
        scripts.filter { it.isEnabled }.forEach { script ->
            val bindings = script.bindTtsEngines.split(',').map { it.trim() }.filter(String::isNotBlank)
            if (bindings.isNotEmpty() && bindings.none { it in engineKeys }) return@forEach
            runCatching {
                val result = RhinoScriptEngine.eval(script.code.removePrefix("@js:").trim()) {
                    this["text"] = value
                    this["speakText"] = value
                    this["source"] = SpeechScriptSource(sourceName)
                    this["java"] = SpeechScriptJavaBridge()
                    this["log"] = object : BaseFunction() {
                        override fun call(cx: Context, scope: Scriptable, thisObj: Scriptable, args: Array<out Any?>): Any? {
                            android.util.Log.d("ZSpeechScript", args.joinToString(" "))
                            return org.mozilla.javascript.Undefined.instance
                        }
                    }
                }
                if (result is String) value = result
            }
        }
        return value
    }
}

class SpeechScriptSource(private val sourceName: String) {
    val name: String get() = sourceName
}

/** Bridge used by Z speech-script plugins; files stay inside app-private Z script storage. */
class SpeechScriptJavaBridge(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val root: java.io.File = java.io.File(appCtx.filesDir, "read_aloud/z_script_files").apply { mkdirs() },
) {
    fun log(message: Any?) = android.util.Log.d("ZSpeechScript", message?.toString().orEmpty())
    fun ensureDirectory(path: String) { resolve(path).mkdirs() }
    fun readExternalFile(path: String): String = resolve(path).takeIf { it.isFile }?.readText().orEmpty()
    fun writeExternalFile(path: String, value: Any?): Boolean = runCatching {
        resolve(path).apply { parentFile?.mkdirs(); writeText(value?.toString().orEmpty()) }
        true
    }.getOrDefault(false)
    fun deleteExternalFile(path: String): Boolean = resolve(path).delete()
    fun ajaxRaceDelayed(requests: Any?, delayMs: Long = 0L): String = requestList(requests)
    fun ajaxRaceDelayedValidated(requests: Any?, delayMs: Long = 0L): String = requestList(requests)

    private fun requestList(value: Any?): String {
        val items = value as? Scriptable ?: return ""
        val length = (ScriptableObject.getProperty(items, "length") as? Number)?.toInt() ?: return ""
        for (index in 0 until length) {
            val raw = ScriptableObject.getProperty(items, index)?.toString() ?: continue
            runCatching {
                val request = com.google.gson.JsonParser.parseString(raw).asJsonObject
                val url = request.get("url")?.asString ?: return@runCatching
                val body = request.get("body")?.asString.orEmpty()
                val headers = request.getAsJsonObject("headers")?.entrySet()?.associate { it.key to it.value.asString }.orEmpty()
                val rb = body.toRequestBody("application/json; charset=utf-8".toMediaType())
                val http = Request.Builder().url(url).post(rb).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
                OkHttpClient().newCall(http).execute().use { response ->
                    if (response.isSuccessful) return response.body?.string().orEmpty()
                }
            }
        }
        return ""
    }
    private fun resolve(path: String): java.io.File {
        val clean = path.replace("\\\\", "/").substringAfterLast("/storage/emulated/0/")
        val file = java.io.File(root, clean).canonicalFile
        require(file.path.startsWith(root.canonicalPath + java.io.File.separator)) { "脚本路径非法" }
        return file
    }
}
