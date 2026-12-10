# APK 听书能力到 MD3 的移植边界

本文根据 `/root/Z·阅读 [3.26.120421].apk.1` 的离线 JADX 定向反编译结果，与当前 MD3 分支源码对照整理。APK 没有被安装或运行。

## 当前结论

MD3 已经覆盖 APK 朗读主体的大部分能力：

- 系统 TTS：`TTSReadAloudService`、系统引擎/音色目录、语速/音高、章节与段落队列。
- HTTP TTS：`HttpReadAloudService`、`HttpTTS`、JS URL 规则、登录检查、Cookie、源级并发、缓存、预合成和流式播放。
- 音频输出：ExoPlayer、MediaSession、音频焦点、媒体按键、通知、定时停止、后台服务。
- 角色朗读：声音池、角色分配、正则分段、情绪/音效/BGM、音色试听和缓存管理。
- 云端 TTS：多个云端 provider、凭据管理、音色和角色路由。
- MD3 现有 UI 已经使用 Compose/Navigation 3 管理朗读设置、HTTP TTS、声音池、角色配音和缓存页面。

因此，直接把 APK 的 `TTSReadAloudService`、`HttpReadAloudService`、`AudioPlayService` 或 `ReadAloudFloatService` 反编译伪源码覆盖到 MD3 会造成回退：MD3 的实现已经加入了更完整的播放队列、角色路由、音效时钟和媒体控制。

## APK 中尚未在 MD3 发现的能力

APK 3.26.120421 新增的主要缺口是 JReadVoice TTS 插件协议：

| APK 组件 | 作用 | MD3 状态 |
|---|---|---|
| `JReadVoicePluginRuntime` | 运行插件 JS；插件变量、文件、HTTP、WebSocket、日志、音频回调、音色目录和编辑器 UI bridge | 未发现对应实现 |
| `TtsPluginJsBridge` | `listTags`、`listConfigs`、按音色/配置 ID 合成、纯符号切片静音、音频转 WAV、失败重试和合成记录 | 未发现对应实现 |
| `TtsWebSocketHelper` | OkHttp WebSocket 合成、分段音频合并、TaskFinished 完成判定、超时/取消清理 | 未发现对应实现 |
| `JsWebSocketConnection` | 面向插件 JS 的 WebSocket 事件/回调包装 | 未发现对应实现 |
| `PluginEditorSession` | 运行 `EditorJS`、列出 locale/voice、自绘 UI 和音色切换回调 | 未发现对应实现 |
| `TtsPluginActivity` / `TtsConfigEditorActivity` | 插件日志、插件编辑、变量配置、音色配置管理 | MD3 有 HTTP/云 TTS 管理页，但没有插件页 |
| `TtsScriptActivity` / `TtsScriptEditActivity` | 旧版朗读脚本/音效脚本管理 | MD3 有角色/音效/规则管理，但数据模型不同 |
| `jread_voice_system_configs.json` | 113 个内置音色配置，8 个分组 | MD3 没有该格式 |
| `jread_voice_plugins_12.zip` | 14 个插件脚本包 | MD3 没有该格式 |

## 已确认的插件协议行为

`TtsPluginJsBridge.synthesize(voiceTag, text)` 的行为是：

1. 标记本次合成已调用并记录当前音色。
2. 空音色或空文本返回空结果。
3. 去掉标点后没有可朗读字符时返回约 0.2 秒静音，并记录一条合成记录。
4. 通过音色标签查找已启用配置。
5. 调用插件运行时的合成入口。
6. 按配置执行后处理，目标通常是 WAV/可播放字节。
7. 后处理失败时重新合成一次；仍失败则回退原始字节。
8. 记录音色、配置 ID、后处理状态、字节数和文本摘要。

`TtsWebSocketHelper.maoxiang(...)` 的行为是：

1. 使用 URL、voice、format、sampleRate、speechRateFactor、pitch、appkey 和额外 payload 建立 OkHttp WebSocket。
2. 收集二进制音频分段到缓冲区。
3. 等待插件协议发出 `TaskFinished`。
4. 超时后优雅关闭、等待、取消 WebSocket 并关闭 dispatcher。
5. 未收到完成事件时丢弃不完整结果并抛出错误。
6. 收到完成事件且有字节时返回合并音频。

`JReadVoicePluginRuntime` 暴露的插件侧能力包括：

- `ttsrv.userVars` 用户变量与声明式变量 UI。
- HTTP GET/POST/stream。
- 私有目录文件读写、存在检查、删除。
- MD5、Base64、UUID、日志。
- WebSocket 连接与事件回调。
- 插件音频回调、分段缓冲和音色目录。
- 编辑器 `EditorJS`：采样率、是否需要解码、locale、voice、加载数据和自绘 UI。

## 推荐移植顺序

### 阶段 1：纯领域/协议模型

新增独立模型，不修改 `HttpTTS` Room 表：

- `ReadAloudPluginManifest`：id、name、author、version、description、vars、代码和默认后处理参数。
- `ReadAloudPluginVoiceConfig`：configId、voiceTag、displayName、pluginId、locale、voice、speed、volume、pitch、分组和启用状态。
- `ReadAloudPluginAudio`：字节、采样率、是否已解码、后处理状态。
- `ReadAloudPluginRecord`：日志和合成记录。

先给 JSON 解析、空文本静音和配置/音色查询写 JVM 单元测试。这个阶段不接 Android Service，也不改变现有朗读路径。

### 阶段 2：WebSocket 适配器

在 `help/readaloud/playback` 新增一个窄接口：

```kotlin
interface ReadAloudPluginTransport {
    suspend fun synthesize(request: ReadAloudPluginRequest): ReadAloudPluginAudio
}
```

Android 实现使用现有 OkHttp 依赖，复刻 APK 的超时、取消、TaskFinished 和分段合并语义。测试使用 fake transport，不需要联网。

### 阶段 3：Rhino 插件运行时

复用 MD3 已有 `modules:rhino` 和 `RhinoScriptEngine`，但为插件单独创建受限 scope：

- 只注入 `ttsrv` bridge。
- 不直接暴露应用 Context、Room、任意 File 或任意 Java 包。
- 插件 HTTP、文件和 WebSocket 访问通过显式接口完成。
- 每次合成绑定 Coroutine Job，取消时中止请求和脚本执行。

不能直接把书源 `AnalyzeUrl` 的全量 bindings 复用于 TTS 插件；两者权限边界不同。

### 阶段 4：持久化与导入

新增 Room 表和 DAO 后再接 UI：

- `read_aloud_plugins`。
- `read_aloud_plugin_vars` 或序列化变量字段。
- `read_aloud_plugin_voice_configs`。
- `read_aloud_plugin_logs`（可按数量裁剪）。

导入/导出使用独立格式，不能把插件脚本伪装成 `httpTTS.json`，否则现有 HTTP TTS 导入器会丢失插件字段。

### 阶段 5：播放路由

扩展 `ReadAloudVoice.engineType`，例如增加 `ENGINE_PLUGIN`；在 `HttpReadAloudService` 的合成边界加入插件分支：

- plugin voice → 插件 runtime → `ReadAloudAudioStore` → 现有 ExoPlayer。
- 系统 TTS、HTTP TTS、云 TTS 的现有分支保持不变。
- 插件输出统一为可播放音频文件后再进入现有缓存、预合成、重试和媒体时钟。

不要在 `TTSReadAloudService` 里直接混入 WebSocket；APK 的插件音频本质上属于文件合成/播放器链路。

### 阶段 6：Compose 管理界面

按 MD3 的 MVI/Compose 约束增加：

- 插件列表/启停/删除。
- 配置列表/音色标签/分组。
- 变量设置与登录页入口。
- 插件日志。
- 插件编辑器和试听。
- 导入/导出插件与配置。

`EditorJS.onLoadUI` 的自绘 Android View 能力需要单独设计 Compose bridge；第一版可以只支持声明式 vars，明确标注自绘 UI 尚未支持。

## 当前未做的代码修改

本轮没有把反编译伪源码直接复制进 MD3，也没有新增半成品插件类。原因是插件能力需要新数据模型、权限边界和播放路由；仅添加 WebSocket helper 会产生无调用方代码，违反仓库的最小垂直切片约束。

下一步应从阶段 1 的纯模型与 fake transport 测试开始，再逐步接入 Android runtime。这样每一步都能独立构建和回滚，也不会影响 MD3 当前稳定的系统/HTTP/云端听书功能。

## 验证记录

- APK 只做过 ZIP、Manifest、DEX 和 JADX 静态分析，没有安装或运行。
- MD3 仓库：`main`，基线提交 `86d69ca`，工作树干净。
- 已确认 MD3 当前包含系统 TTS、HTTP TTS、云 TTS、ExoPlayer、角色配音、音效、缓存和悬浮朗读相关实现。
- 当前构建环境此前缺少 `java` 命令；可复用 `/root/.cache/dsh-jadx-tts-review/temurin21/jdk-21.0.13.1+2-jre` 作为 JDK 21。插件移植代码尚未提交，因此本轮没有可报告的构建变更。
