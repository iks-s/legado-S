package io.legado.app.domain.model

/** Transaction boundary for AI suggested configuration edits. */
data class DiagnosticMutationRequest(
    val plan: DiagnosticChangePlan,
    val snapshotVersion: String,
    val backupId: String,
)

data class DiagnosticMutationResult(
    val applied: Boolean,
    val backupId: String,
    val changedKeys: List<String> = emptyList(),
    val rollbackAvailable: Boolean = true,
    val error: String? = null,
)

object DiagnosticMutationGuard {
    fun validate(request: DiagnosticMutationRequest, current: Map<String, String>): Result<Unit> = runCatching {
        require(request.plan.requiresConfirmation) { "诊断修改必须经过用户确认" }
        require(request.backupId.isNotBlank()) { "写入前必须存在配置备份" }
        request.plan.changes.forEach { change ->
            require(change.key.isNotBlank()) { "变更键不能为空" }
            require(current[change.key] == change.oldValue) {
                "配置已发生变化，请重新读取后再应用诊断方案：${change.key}"
            }
        }
    }
}
