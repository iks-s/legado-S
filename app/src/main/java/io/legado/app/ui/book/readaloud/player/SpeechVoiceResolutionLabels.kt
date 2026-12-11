package io.legado.app.ui.book.readaloud.player

import io.legado.app.domain.model.readaloud.SpeechVoiceResolutionReason

internal fun SpeechVoiceResolutionReason.displayLabel(): String = when (this) {
    SpeechVoiceResolutionReason.ExplicitCharacter -> "角色专属音色"
    SpeechVoiceResolutionReason.RoleBinding -> "角色类型音色"
    SpeechVoiceResolutionReason.GenderFallback -> "性别兜底音色"
    SpeechVoiceResolutionReason.UnknownFallback -> "未知角色兜底"
    SpeechVoiceResolutionReason.NarratorBinding -> "旁白专属音色"
    SpeechVoiceResolutionReason.DefaultEngine -> "默认引擎音色"
    SpeechVoiceResolutionReason.NarrationFallback -> "旁白兜底音色"
    SpeechVoiceResolutionReason.MultiSpeakerDisabled -> "多角色朗读已关闭"
    SpeechVoiceResolutionReason.NoVoiceAvailable -> "没有可用音色"
}
