package io.legado.app.ui.book.readaloud.plugin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.readaloud.plugin.ReadAloudPluginManifest
import androidx.compose.ui.res.stringResource

/** Z 插件管理的最小 Compose 页面：目录、删除和代码编辑入口由宿主继续接入文件选择器。 */
@Composable
fun ZPluginManagerScreen(
    state: ZPluginManagerUiState,
    onIntent: (ZPluginManagerIntent) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.z_tts_plugins))
        Button(onClick = onBack) { Text(stringResource(R.string.cancel)) }
        Button(onClick = { onIntent(ZPluginManagerIntent.NewPlugin) }) { Text(stringResource(R.string.z_tts_plugin_new)) }
        Button(onClick = { onIntent(ZPluginManagerIntent.ImportFile) }) { Text(stringResource(R.string.z_tts_plugin_import)) }
        Button(onClick = { onIntent(ZPluginManagerIntent.ExportJson) }) { Text(stringResource(R.string.z_tts_plugin_export)) }
        state.error?.let { Text(stringResource(R.string.z_tts_plugin_error, it)) }
        state.editor?.let { editor ->
            OutlinedTextField(editor.id, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(id = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_id)) })
            OutlinedTextField(editor.name, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(name = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_name)) })
            OutlinedTextField(editor.author, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(author = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_author)) })
            OutlinedTextField(editor.version, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(version = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_version)) })
            OutlinedTextField(editor.description, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(description = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_description)) })
            OutlinedTextField(editor.loginUrl, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(loginUrl = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_login_url)) })
            (editor.variables.keys + editor.userVars.keys).distinct().forEach { key ->
                val spec = editor.variables[key]
                val value = editor.userVars[key] ?: spec?.defaultValue.orEmpty()
                OutlinedTextField(
                    value = value,
                    onValueChange = { updated ->
                        onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(userVars = editor.userVars + (key to updated))))
                    },
                    label = { Text(stringResource(R.string.z_tts_plugin_var, spec?.label?.ifBlank { key } ?: key)) },
                    supportingText = { spec?.hint?.takeIf(String::isNotBlank)?.let { Text(it) } },
                    visualTransformation = if (spec?.secret == true) PasswordVisualTransformation() else VisualTransformation.None,
                )
            }
            OutlinedTextField(editor.code, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(code = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_code)) }, modifier = Modifier.fillMaxWidth(), minLines = 8)
            Button(onClick = { onIntent(ZPluginManagerIntent.SavePlugin(editor)) }) { Text(stringResource(R.string.z_tts_plugin_save)) }
            Button(onClick = { onIntent(ZPluginManagerIntent.DismissEditor) }) { Text(stringResource(R.string.z_tts_plugin_cancel)) }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.plugins, key = { it.id }) { plugin: ReadAloudPluginManifest ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(plugin.name.ifBlank { plugin.id })
                    Text(plugin.description)
                    Button(onClick = { onIntent(ZPluginManagerIntent.EditPlugin(plugin.id)) }) {
                        Text(stringResource(R.string.z_tts_plugin_edit))
                    }
                    if (plugin.loginUrl.isNotBlank()) {
                        Button(onClick = { onIntent(ZPluginManagerIntent.OpenLogin(plugin.id)) }) {
                            Text(stringResource(R.string.z_tts_plugin_login_url))
                        }
                    }
                    Button(onClick = { onIntent(ZPluginManagerIntent.DeletePlugin(plugin.id)) }) {
                        Text(stringResource(R.string.z_tts_plugin_delete))
                    }
                }
            }
        }
    }
}
