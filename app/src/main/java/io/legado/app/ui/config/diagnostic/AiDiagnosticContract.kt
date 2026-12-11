package io.legado.app.ui.config.diagnostic

import androidx.compose.runtime.Stable
import io.legado.app.domain.model.DiagnosticChangePlan
import io.legado.app.domain.model.DiagnosticSnapshot
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class AiDiagnosticUiState(
    val authorizedSections: ImmutableList<String> = persistentListOf(),
    val snapshot: DiagnosticSnapshot? = null,
    val plan: DiagnosticChangePlan? = null,
    val status: AiDiagnosticStatus = AiDiagnosticStatus.Idle,
    val error: String? = null,
    val confirmationRequired: Boolean = false,
)

enum class AiDiagnosticStatus { Idle, Reading, Analyzing, AwaitingConfirmation, Applying, Applied, RolledBack, Failed }

sealed interface AiDiagnosticIntent {
    data object ReadAllAuthorized : AiDiagnosticIntent
    data object Analyze : AiDiagnosticIntent
    data object ConfirmApply : AiDiagnosticIntent
    data object Rollback : AiDiagnosticIntent
    data object DismissError : AiDiagnosticIntent
}
