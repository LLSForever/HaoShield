package com.haoshield.ui.protectedscreen

import com.haoshield.domain.model.SessionMode

enum class EmergencyExitStep {
    WRITING_NOTE,
    COUNTDOWN,
}

data class ProtectedScreenUiState(
    val formattedElapsedTime: String = "00:00",
    val elapsedMillis: Long = 0L,
    val sessionMode: SessionMode? = null,
    val isSessionActive: Boolean = false,
    val isAmbientMusicPlaying: Boolean = false,
    val endSessionHint: String? = null,
    val isEndingSession: Boolean = false,
    val emergencyStep: EmergencyExitStep? = null,
    val emergencyNote: String = "",
    val emergencyCountdownSeconds: Int = 0,
    val hasQrToken: Boolean = false,
    val hasNfcToken: Boolean = false,
    val intention: String? = null,
    val intentionDraft: String = "",
    /** No intention is set yet, so a swipe up can open the field to name one. */
    val canSetIntention: Boolean = false,
    /** Read, Gong and Practise. Only the practice path opens these. */
    val showsPracticeTools: Boolean = false,
) {
    val protectionMessage: String
        get() = intention?.takeIf { it.isNotBlank() }?.let { "For: $it" }
            ?: when (sessionMode) {
                SessionMode.SOFTWARE -> "You are protecting your attention."
                SessionMode.SHIELD -> "Your Shield is with you."
                null -> "Returning to yourself."
            }

}