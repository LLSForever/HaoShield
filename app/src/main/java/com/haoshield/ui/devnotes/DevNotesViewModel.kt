package com.haoshield.ui.devnotes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.devnotes.DevNote
import com.haoshield.data.devnotes.DevNotesRepository
import com.haoshield.data.devnotes.DevNotesSendOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DevNotesUiState(
    val ready: Boolean = false,
    val enabled: Boolean = false,
    val configured: Boolean = false,
    val url: String = "",
    val key: String = "",
    val keyStored: Boolean = false,
    val draft: String = "",
    val notes: List<DevNote> = emptyList(),
    val setupMessage: String? = null,
    val testMessage: String? = null,
    val testing: Boolean = false,
)

@HiltViewModel
class DevNotesViewModel @Inject constructor(
    private val repository: DevNotesRepository,
) : ViewModel() {

    private val urlField = MutableStateFlow("")
    private val keyField = MutableStateFlow("")
    private val keyStored = MutableStateFlow(false)
    private val setupMessage = MutableStateFlow<String?>(null)
    private val testMessage = MutableStateFlow<String?>(null)
    private val testing = MutableStateFlow(false)
    private val loadedSetup = MutableStateFlow(false)

    val uiState: StateFlow<DevNotesUiState> = combine(
        combine(repository.ready, repository.enabled, repository.configured, repository.notes, repository.draft) {
                ready, enabled, configured, notes, draft ->
            Quint(ready, enabled, configured, notes, draft)
        },
        combine(urlField, keyField, keyStored, setupMessage, testMessage) { url, key, stored, setup, test ->
            SetupBits(url, key, stored, setup, test)
        },
        testing,
        loadedSetup,
    ) { notes, setup, testingNow, _ ->
        DevNotesUiState(
            ready = notes.ready,
            enabled = notes.enabled,
            configured = notes.configured,
            url = setup.url,
            key = setup.key,
            keyStored = setup.stored,
            draft = notes.draft,
            notes = notes.notes,
            setupMessage = setup.setup,
            testMessage = setup.test,
            testing = testingNow,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DevNotesUiState())

    init {
        viewModelScope.launch {
            repository.ready.collect { ready ->
                if (!ready) return@collect
                urlField.value = repository.storedUrl()
                keyStored.value = repository.hasStoredKey()
                loadedSetup.value = true
            }
        }
    }

    fun onUrlChange(value: String) {
        urlField.value = value
        setupMessage.value = null
    }

    fun onKeyChange(value: String) {
        keyField.value = value
        setupMessage.value = null
    }

    fun onSaveSetup() {
        viewModelScope.launch {
            val saved = repository.saveSetup(urlField.value, keyField.value)
            if (saved) {
                keyField.value = ""
                keyStored.value = true
                urlField.value = repository.storedUrl()
                setupMessage.value = "Saved on this phone."
            } else {
                setupMessage.value = "Use an https address and a key."
            }
        }
    }

    fun onClearSetup() {
        viewModelScope.launch {
            repository.clearSetup()
            urlField.value = ""
            keyField.value = ""
            keyStored.value = false
            setupMessage.value = "The address and key are gone from this phone."
            testMessage.value = null
        }
    }

    fun onDraftChange(value: String) {
        viewModelScope.launch { repository.saveDraft(value) }
    }

    fun onSend() {
        viewModelScope.launch { repository.submitDraft(screen = "Dev notes") }
    }

    fun onRetry(id: String) {
        viewModelScope.launch { repository.retry(id) }
    }

    fun onTest() {
        viewModelScope.launch {
            testing.value = true
            testMessage.value = when (repository.testConnection()) {
                DevNotesSendOutcome.SENT -> "The webhook answered."
                DevNotesSendOutcome.RETRY_LATER -> "No connection just now."
                DevNotesSendOutcome.FAILED -> "The webhook did not accept it."
            }
            testing.value = false
        }
    }

    fun onTurnOff() {
        viewModelScope.launch { repository.turnOff() }
    }
}

private data class Quint(
    val ready: Boolean,
    val enabled: Boolean,
    val configured: Boolean,
    val notes: List<DevNote>,
    val draft: String,
)

private data class SetupBits(
    val url: String,
    val key: String,
    val stored: Boolean,
    val setup: String?,
    val test: String?,
)
