package com.haoshield.ui.devnotes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.devnotes.DevNotesRepository
import com.haoshield.ui.components.GrowingNoteField
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.theme.HaoTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DevNotesCaptureState(
    val enabled: Boolean = false,
    val open: Boolean = false,
    val draft: String = "",
    val screen: String = "",
)

@HiltViewModel
class DevNotesCaptureViewModel @Inject constructor(
    private val repository: DevNotesRepository,
) : ViewModel() {
    val state: StateFlow<DevNotesCaptureState> = combine(
        repository.enabled,
        repository.captureOpen,
        repository.draft,
        repository.captureScreen,
    ) { enabled, open, draft, screen ->
        DevNotesCaptureState(enabled, open, draft, screen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DevNotesCaptureState())

    fun open() = repository.openCapture()

    fun close() = repository.closeCapture()

    fun onDraftChange(value: String) {
        viewModelScope.launch { repository.saveDraft(value) }
    }

    fun onSend() {
        viewModelScope.launch {
            repository.submitDraft(screen = repository.captureScreen.value)
            repository.closeCapture()
        }
    }
}

/**
 * A faint tick on the left edge, only while Dev notes is enabled. Left-centre avoids Back,
 * the reader's padlock, the Settings door, tap-to-rest, and the intention swipe.
 */
@Composable
fun DevNotesCaptureHost(
    viewModel: DevNotesCaptureViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.enabled) return

    BackHandler(enabled = state.open, onBack = viewModel::close)

    Box(modifier = Modifier.fillMaxSize()) {
        if (!state.open) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(width = 28.dp, height = 48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Write a note",
                        onClick = viewModel::open,
                    )
                    .semantics { contentDescription = "Write a note" },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .width(2.dp)
                        .size(width = 2.dp, height = 18.dp)
                        .background(HaoTheme.colors.inkFaint),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(HaoTheme.colors.paper)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = HaoTheme.spacing.screenH),
            ) {
                HaoTextLink(
                    text = "Not now",
                    onClick = viewModel::close,
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                )
                Text(
                    text = "Dev notes",
                    style = HaoTheme.type.display,
                    color = HaoTheme.colors.ink,
                    modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                )
                Text(
                    text = state.screen,
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkFaint,
                    modifier = Modifier.padding(top = HaoTheme.spacing.xs, bottom = HaoTheme.spacing.md),
                )
                GrowingNoteField(
                    value = state.draft,
                    onValueChange = viewModel::onDraftChange,
                    placeholder = "A change to make.",
                    modifier = Modifier.fillMaxWidth(),
                    fill = true,
                )
                HaoPrimaryButton(
                    text = "Send",
                    onClick = viewModel::onSend,
                    enabled = state.draft.isNotBlank(),
                    modifier = Modifier.padding(top = HaoTheme.spacing.md),
                )
            }
        }
    }
}
