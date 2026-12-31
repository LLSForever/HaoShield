package com.haoshield.ui.journal

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.blocking.SoftBlockGate
import com.haoshield.data.util.AppLabelProvider
import com.haoshield.data.websites.WebsiteGate
import com.haoshield.domain.model.NoteWriting
import com.haoshield.domain.service.SessionManager
import com.haoshield.domain.usecase.UnblockAppUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UnblockAppUiState(
    val packageName: String = "",
    val appLabel: String = "",
    val intentionNote: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val isCompleted: Boolean = false,
    val hasActiveSession: Boolean = false,
    /** A site rather than an app: it may be passed outside a session too. */
    val isSite: Boolean = false,
    /** A social app resting under the soft block, with no session running. */
    val isSoftBlock: Boolean = false,
    /** What to open once the sentence is written: the app itself, or the browser a site was in. */
    val openPackage: String? = null,
) {
    /** Whether the sentence can be written here at all. */
    val canUnblock: Boolean get() = hasActiveSession || isSite || isSoftBlock
}

@HiltViewModel
class UnblockAppViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionManager: SessionManager,
    private val unblockAppUseCase: UnblockAppUseCase,
    private val websiteGate: WebsiteGate,
    private val softBlockGate: SoftBlockGate,
    appLabelProvider: AppLabelProvider,
) : ViewModel() {

    private val packageName: String = Uri.decode(
        checkNotNull(savedStateHandle.get<String>(PACKAGE_NAME_ARG)),
    )

    private val site: String? = WebsiteGate.siteIn(packageName)

    private val _uiState = MutableStateFlow(
        UnblockAppUiState(
            packageName = packageName,
            appLabel = appLabelProvider.getLabel(packageName),
            isSite = site != null,
            openPackage = if (site != null) websiteGate.lastBrowser else packageName,
        ),
    )
    val uiState: StateFlow<UnblockAppUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val hasSession = sessionManager.getActiveSession() != null
            val soft = !hasSession && site == null && softBlockGate.coversApp(packageName)
            _uiState.update { it.copy(hasActiveSession = hasSession, isSoftBlock = soft) }
            if (!hasSession && site == null && !soft) {
                _uiState.update {
                    it.copy(errorMessage = "Start a protected session before unblocking an app.")
                }
            }
        }
    }

    fun onIntentionNoteChange(note: String) {
        if (NoteWriting.allows(note)) {
            _uiState.update { it.copy(intentionNote = note, errorMessage = null) }
        }
    }

    fun onSubmitUnblock() {
        val current = _uiState.value
        if (current.isSubmitting || current.isCompleted) return

        if (current.intentionNote.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please write a short intention note.") }
            return
        }

        if (site != null) {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            viewModelScope.launch {
                websiteGate.allow(site, current.intentionNote.trim()).fold(
                    onSuccess = { _uiState.update { it.copy(isSubmitting = false, isCompleted = true) } },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                errorMessage = error.message ?: "Unable to unblock this site.",
                            )
                        }
                    },
                )
            }
            return
        }

        viewModelScope.launch {
            val session = sessionManager.getActiveSession()
            if (session == null) {
                if (!_uiState.value.isSoftBlock) {
                    _uiState.update {
                        it.copy(errorMessage = "No active session. Unblocks last only for the current session.")
                    }
                    return@launch
                }
                _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
                softBlockGate.allowApp(packageName, current.intentionNote.trim()).fold(
                    onSuccess = {
                        _uiState.update { it.copy(isSubmitting = false, isCompleted = true) }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                errorMessage = error.message ?: "Unable to unblock app.",
                            )
                        }
                    },
                )
                return@launch
            }

            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

            unblockAppUseCase(
                sessionId = session.id,
                packageName = packageName,
                journalNote = current.intentionNote.trim(),
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false, isCompleted = true) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Unable to unblock app.",
                        )
                    }
                },
            )
        }
    }

    private companion object {
        const val PACKAGE_NAME_ARG = "packageName"
    }
}