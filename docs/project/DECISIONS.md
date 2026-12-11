# 阅读S架构决策记录

## ADR-001：沿用现有 legado-S 仓库

- 状态：Accepted
- 决策：在 `iks-s/legado-S` 继续演进，不创建重复仓库。
- 原因：现有仓库已经有 MD3 基线、云端构建和 `core/comic` 发布形态；另起仓库会丢失历史和 CI。

## ADR-002：本机不编译，GitHub Actions 编译

- 状态：Accepted
- 决策：本机只做静态检查和审查，Android 构建统一使用 GitHub-hosted runner。
- 原因：仓库约束明确说明本机约 2 GiB 内存，Gradle/Android 编译可能造成 OOM 和连接中断。

## ADR-003：AI 能力使用 provider adapter

- 状态：Proposed
- 决策：AI 生图、诊断和 TTS 在线引擎通过窄领域契约接入，网络/密钥/缓存留平台侧。
- 原因：服务接口会变化，且需要统一错误、取消、脱敏和可测试行为。

## ADR-004：AI 诊断修改必须 diff/备份/确认

- 状态：Proposed
- 决策：模型只能生成修改计划，用户确认后由 Settings Gateway 原子写入，并保留撤销记录。
- 原因：避免自然语言误解直接破坏全部配置，也便于问题定位和回滚。

## ADR-005：参考无许可证项目只做概念研究

- 状态：Accepted
- 决策：tavern-phone 只用于理解用户体验和提示词组织，不复制实现或资源。
- 原因：仓库未显示明确许可证，版权边界不足以支持代码复用。
