# 阅读S架构与边界

## 1. 现状

工程是 Android-first 的单 `:app` 渐进迁移项目，已有 `:modules:book`、`:modules:rhino`、`:baselineprofile` 和独立 Vue 3 `modules/web`。新页面默认使用 Compose/MVI，阅读器渲染、TTS 服务、Rhino 规则、Room 和 WebService 继续作为平台能力保留。

## 2. 新功能边界

```text
app host / navigation / DI
        |
feature/ai-image     feature/read-aloud     feature/voice-library
        |                     |                    |
       domain contracts / repositories / gateways
        |
platform adapters (Android storage, media, network, AI provider, TTS engine)
```

- Screen 只接收 UiState、Intent 和 Effect，不直接访问 DAO、网络或文件。
- ViewModel 通过 Gateway/Repository/UseCase 操作数据。
- AI provider 只接收领域请求，密钥、HTTP、文件和缓存留在平台 adapter。
- TTS 决策输出结构化的 `speakerId`、`reason`、`isNarration` 和错误原因，UI 不自行猜测。
- AI 诊断通过分区授权的 `DiagnosticSnapshot` 读取本软件全部配置/日志域；敏感字段先脱敏，不向模型暴露任意文件系统或任意命令执行能力。通过 `SettingsMutationPlan` 写入，修改前必须展示 diff。

## 3. AI 生图领域模型方向

人物档案应至少分为：身份、外观、服装、道具、性格/姿态、禁用特征、参考图、版本元数据。场景档案分为地点、时间、天气、光照、构图和连续性约束。画风档案单独管理，避免把风格写死在角色文本中。

每次生成保存：档案版本、结构化字段、最终正/负提示词、provider、模型、种子/参考图摘要、尺寸、时间、结果哈希和错误信息。生成前 UI 必须展示固定元素、可变元素、正向提示词、负面提示词和参考图列表；允许复制提示词，但不得默认把正文或密钥外发。新生成失败不得覆盖最后一次成功结果。

## 4. 隐私和安全

- 诊断默认本地处理；外发前显示脱敏后的字段和日志片段。
- API key、Cookie、Authorization、完整书名/正文和本地路径进入模型前必须过滤或由用户明确选择。
- 修改配置必须显示 diff，写入前备份，失败自动回滚。
- 日志按功能、时间和级别查询，避免把整份日志直接塞入上下文。

## 5. 兼容策略

数据结构优先增加可选字段，读取旧配置时使用稳定默认值；导入导出保留旧格式。高风险行为先建立兼容测试，再做内部替换。不得为了新 UI 直接改变阅读进度、书源脚本或 TTS 插件的公开语义。
