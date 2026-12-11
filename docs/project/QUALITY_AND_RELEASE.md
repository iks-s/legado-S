# 阅读S质量门禁与发布流程

## 本地允许的检查

由于本机禁止 Android/Gradle 编译，只做不需要 Android SDK 的检查：

- `git diff --check`
- XML/JSON/Markdown 结构检查
- 资源键和引用的静态盘点
- 变更审查、许可证审查、敏感信息扫描

禁止在本机运行 `gradlew`、Gradle daemon、Android assemble 或打包任务。

## GitHub Actions 门禁

### G0：所有 PR

- JDK 21 环境准备
- submodule 与 UI fork 准备
- unit test
- lint
- `verifyConfigArchitecture`
- core/comic debug assemble
- `git diff --check`
- 测试报告和 lint 报告 artifact

### G1：高风险功能

朗读、规则、服务、阅读器和数据迁移变更必须额外提供：

- 行为基线或契约测试
- 错误、取消、重试和并发语义说明
- 真机/设备验证计划
- 回滚点和数据兼容说明

### G2：发布

- main 上验证通过
- 手动触发 release workflow
- 生成 core/comic 双包和 mapping/日志 artifact
- 发布说明包含改动职责、验证结果、未验证风险和外部服务依赖
- 不提交 APK、build、`.gradle`、签名文件、API key 或用户数据

## 当前云端构建记录

- `48805081746`（提交 `edaf6bb`）：失败于 JitPack `zxing-lite:3.4.1` HTTP 401。
- `48810748120`（提交 `a047bd6`）：已越过 zxing 依赖解析，失败日志没有业务编译错误；运行在 Miuix/KMP 依赖检查与资源处理阶段被 runner action 中止，需下一次单独复核。
- 以上失败不能作为本机编译证据；本机仍禁止 Gradle/Android 编译。

## GitHub Flow

1. 从 `main` 创建短生命周期分支：`feat/ai-image-profile`、`fix/read-aloud-narration`。
2. 一个 PR 只做一个垂直切片；需求 ID 写入 PR 标题或正文。
3. PR 必须包含行为变化、测试证据、风险和回滚说明。
4. CI 通过并完成审查后合并 main。
5. 发布只从 main 手动触发；失败先分析日志，不自动重复提交或重跑。

## 版本与回滚

- 数据迁移使用可回退的增量版本。
- 关键配置写入前创建备份；AI 诊断修改保留变更记录。
- 发布失败保留上一版本可下载，问题修复通过新 PR 进入。
- 任何无法证明兼容的能力以“不可用/需配置”呈现，不用静默空实现伪造成功。
