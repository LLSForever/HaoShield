package com.haoshield.ui.devnotes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.BuildConfig
import com.haoshield.data.devnotes.DevNotesRepository
import com.haoshield.ui.theme.HaoTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class DevNotesSettingsViewModel @Inject constructor(
    private val repository: DevNotesRepository,
) : ViewModel() {
    val enabled: StateFlow<Boolean> = repository.enabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun onVersionTap() {
        viewModelScope.launch { repository.onVersionTap() }
    }
}

@Composable
fun DevNotesVersionLine(
    viewModel: DevNotesSettingsViewModel = hiltViewModel(),
) {
    Text(
        text = "Version ${BuildConfig.VERSION_NAME}",
        style = HaoTheme.type.caption,
        color = HaoTheme.colors.inkFaint,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = viewModel::onVersionTap,
            )
            .padding(vertical = HaoTheme.spacing.sm),
    )
}

@Composable
fun DevNotesSettingsLink(
    onOpen: () -> Unit,
    viewModel: DevNotesSettingsViewModel = hiltViewModel(),
) {
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    if (!enabled) return
    Text(
        text = "Dev notes",
        style = HaoTheme.type.body,
        color = HaoTheme.colors.ink,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onOpen)
            .padding(vertical = HaoTheme.spacing.sm),
    )
}
