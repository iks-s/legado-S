package io.legado.app.help.readaloud.plugin

import com.script.rhino.RhinoScriptEngine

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

    fun apply(text: String, engineKey: String, sourceName: String = ""): String {
        var value = text
        scripts.filter { it.isEnabled }.forEach { script ->
            val bindings = script.bindTtsEngines.split(',').map { it.trim() }.filter(String::isNotBlank)
            if (bindings.isNotEmpty() && engineKey !in bindings) return@forEach
            runCatching {
                val result = RhinoScriptEngine.eval(script.code.removePrefix("@js:").trim()) {
                    this["text"] = value
                    this["speakText"] = value
                    this["source"] = SpeechScriptSource(sourceName)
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
