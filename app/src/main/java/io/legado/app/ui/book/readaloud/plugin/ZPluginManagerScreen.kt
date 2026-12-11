package io.legado.app.ui.book.readaloud.plugin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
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
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                state.editor?.let { editor ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(editor.id, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(id = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_id)) })
                        OutlinedTextField(editor.name, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(name = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_name)) })
                        OutlinedTextField(editor.author, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(author = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_author)) })
                        OutlinedTextField(editor.version, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(version = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_version)) })
                        OutlinedTextField(editor.description, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(description = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_description)) })
                        OutlinedTextField(editor.loginUrl, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(loginUrl = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_login_url)) })
                        (editor.variables.keys + editor.userVars.keys).distinct().forEach { key ->
                            val spec = editor.variables[key]
                            val value = editor.userVars[key] ?: spec?.defaultValue.orEmpty()
                            OutlinedTextField(value, { updated -> onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(userVars = editor.userVars + (key to updated)))) }, label = { Text(stringResource(R.string.z_tts_plugin_var, spec?.label?.ifBlank { key } ?: key)) }, supportingText = { spec?.hint?.takeIf(String::isNotBlank)?.let { Text(it) } }, visualTransformation = if (spec?.secret == true) PasswordVisualTransformation() else VisualTransformation.None)
                        }
                        OutlinedTextField(editor.code, { onIntent(ZPluginManagerIntent.UpdateEditor(editor.copy(code = it))) }, label = { Text(stringResource(R.string.z_tts_plugin_code)) }, modifier = Modifier.fillMaxWidth(), minLines = 8)
                        Button(onClick = { onIntent(ZPluginManagerIntent.SavePlugin(editor)) }) { Text(stringResource(R.string.z_tts_plugin_save)) }
                        Button(onClick = { onIntent(ZPluginManagerIntent.DismissEditor) }) { Text(stringResource(R.string.z_tts_plugin_cancel)) }
                    }
                }
            }
            item { Text("Z·阅读朗读脚本插件") }
            item { Button(onClick = { onIntent(ZPluginManagerIntent.NewScript) }) { Text("新建脚本") } }
            items(state.scripts, key = { "script:${it.id}" }) { script ->
                Column(modifier = Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(script.name)
                    Text("顺序：${script.order}，绑定：${script.bindTtsEngines.ifBlank { "全部引擎" }}")
                    Text(if (script.isEnabled) "已启用" else "已停用")
                    Button(onClick = { onIntent(ZPluginManagerIntent.ToggleScript(script.id)) }) { Text(if (script.isEnabled) "停用" else "启用") }
                    Button(onClick = { onIntent(ZPluginManagerIntent.EditScript(script.id)) }) { Text("编辑脚本") }
                    Button(onClick = { onIntent(ZPluginManagerIntent.DeleteScript(script.id)) }) { Text("删除脚本") }
                }
            }
            item {
                state.scriptEditor?.let { script ->
                    OutlinedTextField(script.name, { onIntent(ZPluginManagerIntent.UpdateScript(script.copy(name = it))) }, label = { Text("脚本名称") })
                    OutlinedTextField(script.bindTtsEngines, { onIntent(ZPluginManagerIntent.UpdateScript(script.copy(bindTtsEngines = it))) }, label = { Text("绑定引擎") })
                    OutlinedTextField(script.code, { onIntent(ZPluginManagerIntent.UpdateScript(script.copy(code = it))) }, label = { Text("脚本代码") }, modifier = Modifier.fillMaxWidth(), minLines = 10)
                    Button(onClick = { onIntent(ZPluginManagerIntent.SaveScript(script)) }) { Text("保存脚本") }
                    Button(onClick = { onIntent(ZPluginManagerIntent.DismissScriptEditor) }) { Text("取消") }
                }
            }
            item { Text("插件") }
            items(state.plugins, key = { "plugin:${it.id}" }) { plugin: ReadAloudPluginManifest ->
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
                    Button(onClick = { onIntent(ZPluginManagerIntent.TogglePlugin(plugin.id)) }) {
                        Text(if (plugin.enabled) "停用插件" else "启用插件")
                    }
                    Button(onClick = { onIntent(ZPluginManagerIntent.DeletePlugin(plugin.id)) }) {
                        Text(stringResource(R.string.z_tts_plugin_delete))
                    }
                }
            }
            item { Text("音色分组") }
            state.voiceGroups.entries.forEach { (group, voices) ->
                item(key = "group:$group") {
                    Button(onClick = { onIntent(ZPluginManagerIntent.ToggleVoiceGroup(group)) }) {
                        Text("$group（${voices.size}）")
                    }
                }
                if (group in state.expandedVoiceGroups) {
                    voices.groupBy { it.subGroupName.ifBlank { "未分子组" } }.forEach { (subGroup, subVoices) ->
                        item(key = "subgroup:$group/$subGroup") {
                            Button(onClick = { onIntent(ZPluginManagerIntent.ToggleVoiceSubGroup(group, subGroup)) }) {
                                Text("  $subGroup（${subVoices.size}）")
                            }
                        }
                        if ("$group/$subGroup" in state.expandedVoiceSubGroups) {
                            subVoices.groupBy { it.thirdGroupName.ifBlank { "未分三级组" } }.forEach { (thirdGroup, thirdVoices) ->
                                item(key = "thirdgroup:$group/$subGroup/$thirdGroup") {
                                    Button(onClick = { onIntent(ZPluginManagerIntent.ToggleVoiceThirdGroup(group, subGroup, thirdGroup)) }) {
                                        Text("    $thirdGroup（${thirdVoices.size}）")
                                    }
                                }
                                if ("$group/$subGroup/$thirdGroup" in state.expandedVoiceThirdGroups) {
                                    items(thirdVoices, key = { "voice:${it.id}" }) { voice ->
                                        Column(modifier = Modifier.padding(start = 28.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(voice.displayName.ifBlank { voice.voiceTag })
                                            Text(stringResource(R.string.z_tts_voice_bind, voice.pluginId))
                                            if (!state.plugins.any { it.id == voice.pluginId }) {
                                                Text(stringResource(R.string.z_tts_voice_unavailable))
                                            } else {
                                                Button(onClick = { onIntent(ZPluginManagerIntent.OpenVoiceBinding(voice.id)) }) {
                                                    Text(stringResource(R.string.z_tts_voice_rebind))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        state.bindingVoiceId?.let { voiceId ->
            Text(stringResource(R.string.z_tts_voice_rebind))
            state.plugins.forEach { plugin ->
                Button(onClick = { onIntent(ZPluginManagerIntent.RebindVoice(voiceId, plugin.id)) }) {
                    Text(plugin.name.ifBlank { plugin.id })
                }
            }
        }
    }
}
