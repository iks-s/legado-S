package io.legado.app.ui.book.readaloud.plugin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.legado.app.help.readaloud.plugin.ReadAloudPluginManifest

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
        Text("TTS 插件")
        Button(onClick = onBack) { Text("返回") }
        Button(onClick = { onIntent(ZPluginManagerIntent.NewPlugin) }) { Text("新建插件") }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.plugins, key = { it.id }) { plugin: ReadAloudPluginManifest ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(plugin.name.ifBlank { plugin.id })
                    Text(plugin.description)
                    Button(onClick = { onIntent(ZPluginManagerIntent.EditPlugin(plugin.id)) }) {
                        Text("编辑")
                    }
                    Button(onClick = { onIntent(ZPluginManagerIntent.DeletePlugin(plugin.id)) }) {
                        Text("删除")
                    }
                }
            }
        }
    }
}
