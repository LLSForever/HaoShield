package com.haoshield.ui.devnotes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.devnotes.DevNote
import com.haoshield.data.devnotes.DevNoteStatus
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.components.GrowingNoteField
import com.haoshield.ui.theme.HaoTheme

@Composable
fun DevNotesScreen(
    onNavigateBack: () -> Unit,
    viewModel: DevNotesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.ready, uiState.enabled) {
        if (uiState.ready && !uiState.enabled) onNavigateBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onNavigateBack)

        Text(
            text = "Dev notes",
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )
        Text(
            text = "Notes stay on this phone until they can be sent. Only the note, the screen " +
                "name, the app version, and the time leave.",
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(top = HaoTheme.spacing.xs, bottom = HaoTheme.spacing.md),
        )

        HaoSectionLabel("WEBHOOK", topDivider = true)
        SetupField(
            value = uiState.url,
            onValueChange = viewModel::onUrlChange,
            placeholder = "https://",
            keyboardType = KeyboardType.Uri,
        )
        var showKey by rememberSaveable { mutableStateOf(false) }
        SetupField(
            value = uiState.key,
            onValueChange = viewModel::onKeyChange,
            placeholder = if (uiState.keyStored) "Key saved — paste a new one to replace it" else "Secret key",
            keyboardType = KeyboardType.Password,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HaoTextLink(
                text = if (showKey) "Hide key" else "Show key",
                onClick = { showKey = !showKey },
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
        HaoPrimaryButton(
            text = "Save",
            onClick = viewModel::onSaveSetup,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )
        uiState.setupMessage?.let { message ->
            Text(
                text = message,
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            )
        }
        if (uiState.configured) {
            HaoTextLink(
                text = "Test connection",
                onClick = viewModel::onTest,
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            )
            HaoTextLink(
                text = "Clear address and key",
                onClick = viewModel::onClearSetup,
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
        uiState.testMessage?.let { message ->
            Text(
                text = message,
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
                modifier = Modifier.padding(top = HaoTheme.spacing.xs),
            )
        }

        HaoSectionLabel("NOTE", topDivider = true)
        GrowingNoteField(
            value = uiState.draft,
            onValueChange = viewModel::onDraftChange,
            placeholder = "A change to make.",
            modifier = Modifier.fillMaxWidth(),
        )
        HaoPrimaryButton(
            text = "Send",
            onClick = viewModel::onSend,
            enabled = uiState.draft.isNotBlank(),
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
        )

        HaoSectionLabel("PAST NOTES", topDivider = true)
        if (uiState.notes.isEmpty()) {
            Text(
                text = "None yet.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkFaint,
                modifier = Modifier.padding(bottom = HaoTheme.spacing.md),
            )
        } else {
            uiState.notes.forEach { note ->
                PastNoteRow(note = note, onRetry = { viewModel.onRetry(note.id) })
            }
        }

        HaoTextLink(
            text = "Turn off Dev notes",
            onClick = {
                viewModel.onTurnOff()
                onNavigateBack()
            },
            modifier = Modifier.padding(top = HaoTheme.spacing.xl, bottom = HaoTheme.spacing.xxl),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
        )
    }
}

@Composable
private fun SetupField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(text = placeholder, style = HaoTheme.type.body, color = HaoTheme.colors.inkFaint)
        },
        textStyle = HaoTheme.type.body,
        singleLine = true,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = keyboardType,
        ),
        shape = HaoTheme.shapes.card,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = HaoTheme.colors.ink,
            unfocusedBorderColor = HaoTheme.colors.stone,
            cursorColor = HaoTheme.colors.ink,
            focusedTextColor = HaoTheme.colors.ink,
            unfocusedTextColor = HaoTheme.colors.ink,
        ),
    )
}

@Composable
private fun PastNoteRow(note: DevNote, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = HaoTheme.spacing.sm),
    ) {
        Text(text = note.text, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = HaoTheme.spacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${note.screen} · ${statusLabel(note.status)}",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            if (note.status == DevNoteStatus.FAILED) {
                Text(
                    text = "Retry",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.ink,
                    modifier = Modifier.clickable(onClick = onRetry),
                )
            }
        }
    }
}

private fun statusLabel(status: DevNoteStatus): String = when (status) {
    DevNoteStatus.QUEUED -> "Queued"
    DevNoteStatus.SENT -> "Sent"
    DevNoteStatus.FAILED -> "Failed"
}
