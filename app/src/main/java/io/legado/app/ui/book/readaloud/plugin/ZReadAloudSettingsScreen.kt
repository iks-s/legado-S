package io.legado.app.ui.book.readaloud.plugin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.widget.components.AppScaffold
import io.legado.app.ui.widget.components.SplicedColumnGroup
import io.legado.app.ui.widget.components.settingItem.ClickableSettingItem
import io.legado.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.legado.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.legado.app.ui.widget.components.topbar.TopBarNavigationButton

@Composable
fun ZReadAloudSettingsScreen(
    modifier: Modifier = Modifier,
    enabled: Boolean,
    onBack: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onManagePlugins: () -> Unit,
) {
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    AppScaffold(
        modifier = modifier,
        contentColor = LegadoTheme.colorScheme.onSurface,
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = "Z·阅读朗读",
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarNavigationButton(onClick = onBack) },
            )
        },
    ) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
        ) {
            item {
                SplicedColumnGroup {
                    ClickableSettingItem(
                        title = if (enabled) "当前使用：Z·阅读引擎" else "当前使用：MD3 朗读引擎",
                        description = if (enabled) "独立插件、脚本、音色和 Z 播放队列" else "使用 MD3 原有系统/HTTP 朗读链路",
                        onClick = { onToggle(!enabled) },
                    )
                    ClickableSettingItem(
                        title = if (enabled) "切换到 MD3 朗读" else "切换到 Z·阅读朗读",
                        description = "切换后新启动的朗读会话使用对应引擎",
                        onClick = { onToggle(!enabled) },
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.z_tts_plugins),
                        description = "管理 Z 插件、朗读脚本、音色分组和插件绑定",
                        onClick = onManagePlugins,
                    )
                }
            }
        }
    }
}
