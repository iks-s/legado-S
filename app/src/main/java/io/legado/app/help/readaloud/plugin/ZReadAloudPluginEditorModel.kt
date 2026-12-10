package io.legado.app.help.readaloud.plugin

/** Z·阅读插件编辑页所需的声明式状态，不直接依赖 Compose/View。 */
data class ZReadAloudPluginEditorState(
    val pluginId: String = "",
    val name: String = "",
    val author: String = "",
    val description: String = "",
    val version: String = "",
    val code: String = "",
    val variables: List<ZReadAloudPluginVariable> = emptyList(),
    val loginUrl: String = "",
    val dirty: Boolean = false,
)

data class ZReadAloudPluginVariable(
    val key: String,
    val label: String = key,
    val hint: String = "",
    val defaultValue: String = "",
    val secret: Boolean = false,
    val value: String = "",
)

data class ZReadAloudPluginImportResult(
    val pluginId: String,
    val voiceCount: Int,
    val replaced: Boolean,
)

fun ReadAloudPluginManifest.toEditorState(): ZReadAloudPluginEditorState =
    ZReadAloudPluginEditorState(
        pluginId = id,
        name = name,
        author = author,
        description = description,
        version = version,
        code = code,
        variables = (variables.keys + userVars.keys).distinct().map { key ->
            val definition = variables[key]
            val value = userVars[key] ?: definition?.defaultValue.orEmpty()
            ZReadAloudPluginVariable(
                key = key,
                label = definition?.label?.ifBlank { key } ?: key,
                hint = definition?.hint.orEmpty(),
                defaultValue = definition?.defaultValue.orEmpty(),
                secret = definition?.secret ?: false,
                value = value,
            )
        },
    )

fun ZReadAloudPluginEditorState.toManifest(): ReadAloudPluginManifest =
    ReadAloudPluginManifest(
        id = pluginId.trim(),
        name = name.trim(),
        author = author.trim(),
        description = description.trim(),
        version = version.trim(),
        code = code,
        userVars = variables.associate { it.key.trim() to it.value },
        variableHints = variables.associate { it.key.trim() to it.hint },
        variables = variables.associate { it.key.trim() to ReadAloudPluginVariableSpec(it.label, it.hint, it.defaultValue, it.secret) },
        loginUrl = loginUrl.trim(),
        method = "GET",
    )
