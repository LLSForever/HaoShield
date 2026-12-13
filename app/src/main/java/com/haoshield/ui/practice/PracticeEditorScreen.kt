package com.haoshield.ui.practice

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.domain.practice.PracticeAudio
import com.haoshield.domain.practice.PracticeLinks
import com.haoshield.domain.practice.PracticeRoutine
import com.haoshield.domain.practice.PracticeStep
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.components.HaoTextField
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.theme.HaoTheme

private enum class Adding { NONE, LINK, QUIET }

/** One routine's name, its steps in order, and whether it protects time and quietens the phone. */
@Composable
fun PracticeEditorScreen(
    onNavigateBack: () -> Unit,
    viewModel: PracticeEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(Adding.NONE) }
    var confirmDelete by remember { mutableStateOf(false) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.addFile(uri)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                PracticeEditorEvent.Close -> onNavigateBack()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onNavigateBack)
        Spacer(Modifier.height(HaoTheme.spacing.lg))

        val routine = state.routine
        if (routine == null) {
            if (state.missing) {
                Text("This practice isn't on the phone any more.", style = HaoTheme.type.body, color = HaoTheme.colors.inkSoft)
            }
            return@Column
        }

        Text("Change practice", style = HaoTheme.type.display, color = HaoTheme.colors.ink)
        Spacer(Modifier.height(HaoTheme.spacing.lg))

        HaoSectionLabel("NAME")
        HaoTextField(value = routine.name, onValueChange = viewModel::rename, placeholder = "My practice")

        Spacer(Modifier.height(HaoTheme.spacing.lg))
        HaoSectionLabel("DURING THE PRACTICE", topDivider = true)
        PracticeToggleRow(
            title = "Protect the time",
            description = "Starts protected time, so your blocked apps stay closed.",
            checked = routine.protectTime,
            onCheckedChange = viewModel::setProtectTime,
        )
        PracticeToggleRow(
            title = "Quieten the phone",
            description = "Turns on Do Not Disturb, and turns it off again at the end.",
            checked = routine.quietPhone,
            onCheckedChange = viewModel::setQuietPhone,
        )

        Spacer(Modifier.height(HaoTheme.spacing.lg))
        HaoSectionLabel("STEPS, IN ORDER", topDivider = true)
        if (routine.steps.isEmpty()) {
            Text(
                "No steps yet. Add a recording or a quiet stretch below.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
        routine.steps.forEachIndexed { index, step ->
            StepEditor(
                step = step,
                isFirst = index == 0,
                isLast = index == routine.steps.lastIndex,
                onLabel = { viewModel.relabel(step.id, it) },
                onMinutes = { viewModel.setMinutes(step.id, it) },
                onUp = { viewModel.move(step.id, -1) },
                onDown = { viewModel.move(step.id, 1) },
                onRemove = { viewModel.remove(step.id) },
            )
            HorizontalDivider(color = HaoTheme.colors.stone)
        }

        if (routine.steps.size < PracticeRoutine.MAX_STEPS) {
            Spacer(Modifier.height(HaoTheme.spacing.md))
            when (adding) {
                Adding.NONE -> {
                    HaoTextLink("Add a recording from this phone", onClick = { pickFile.launch(arrayOf("audio/*")) })
                    HaoTextLink("Add a recording from a link", onClick = { adding = Adding.LINK })
                    HaoTextLink("Add a quiet stretch", onClick = { adding = Adding.QUIET })
                }
                Adding.LINK -> AddLink(
                    error = state.linkError,
                    onAdd = { url, label, minutes -> if (viewModel.addLink(url, label, minutes)) adding = Adding.NONE },
                    onCancel = {
                        viewModel.clearLinkError()
                        adding = Adding.NONE
                    },
                )
                Adding.QUIET -> AddQuiet(
                    onAdd = { minutes ->
                        viewModel.addSilence(minutes)
                        adding = Adding.NONE
                    },
                    onCancel = { adding = Adding.NONE },
                )
            }
        }

        Spacer(Modifier.height(HaoTheme.spacing.xl))
        HaoPrimaryButton(text = "Save", onClick = viewModel::save, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(HaoTheme.spacing.md))
        if (confirmDelete) {
            Text(
                "Remove “${routine.name.ifBlank { "this practice" }}” from the phone? You can add a preset again later.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md)) {
                HaoTextLink("Remove it", onClick = viewModel::delete, color = HaoTheme.colors.seal)
                HaoTextLink("Keep it", onClick = { confirmDelete = false })
            }
        } else {
            HaoTextLink("Remove this practice", onClick = { confirmDelete = true }, color = HaoTheme.colors.inkSoft)
        }
        Spacer(Modifier.height(HaoTheme.spacing.xxl))
    }
}

@Composable
private fun StepEditor(
    step: PracticeStep,
    isFirst: Boolean,
    isLast: Boolean,
    onLabel: (String) -> Unit,
    onMinutes: (Int) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = HaoTheme.spacing.sm)) {
        HaoTextField(value = step.label, onValueChange = onLabel)
        Text(sourceOf(step.audio), style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.sm),
        ) {
            HaoTextLink("−", onClick = { onMinutes(step.minutes - 1) })
            Text("${step.minutes} min", style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            HaoTextLink("+", onClick = { onMinutes(step.minutes + 1) })
            Spacer(Modifier.weight(1f))
            if (!isFirst) HaoTextLink("Up", onClick = onUp)
            if (!isLast) HaoTextLink("Down", onClick = onDown)
            HaoTextLink("Remove", onClick = onRemove, color = HaoTheme.colors.inkSoft)
        }
        if (step.audio !is PracticeAudio.Silence) {
            Text(
                "With a recording, the step lasts as long as the recording. The minutes are a guide.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkFaint,
            )
        }
    }
}

@Composable
private fun AddLink(error: String?, onAdd: (String, String, Int) -> Unit, onCancel: () -> Unit) {
    var url by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("10") }
    Column(verticalArrangement = Arrangement.spacedBy(HaoTheme.spacing.sm)) {
        HaoTextField(value = url, onValueChange = { url = it.take(PracticeRoutine.MAX_LINK_LENGTH) }, placeholder = "https://…/recording.mp3")
        HaoTextField(value = label, onValueChange = { label = it.take(PracticeRoutine.MAX_LABEL_LENGTH) }, placeholder = "What it is, like Evening meditation")
        HaoTextField(value = minutes, onValueChange = { minutes = it.filter(Char::isDigit).take(3) }, placeholder = "Minutes")
        if (error != null) Text(error, style = HaoTheme.type.caption, color = HaoTheme.colors.seal)
        Text(
            "The app plays it from that address and never opens a browser. Saving it for offline use downloads it once.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md)) {
            HaoTextLink("Add", onClick = { onAdd(url, label, minutes.toIntOrNull() ?: 10) })
            HaoTextLink("Cancel", onClick = onCancel, color = HaoTheme.colors.inkSoft)
        }
    }
}

@Composable
private fun AddQuiet(onAdd: (Int) -> Unit, onCancel: () -> Unit) {
    var minutes by remember { mutableStateOf("10") }
    Column(verticalArrangement = Arrangement.spacedBy(HaoTheme.spacing.sm)) {
        HaoTextField(value = minutes, onValueChange = { minutes = it.filter(Char::isDigit).take(3) }, placeholder = "Minutes")
        Row(horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md)) {
            HaoTextLink("Add", onClick = { onAdd(minutes.toIntOrNull() ?: 10) })
            HaoTextLink("Cancel", onClick = onCancel, color = HaoTheme.colors.inkSoft)
        }
    }
}

private fun sourceOf(audio: PracticeAudio): String = when (audio) {
    PracticeAudio.Silence -> "Quiet, no sound"
    is PracticeAudio.DeviceFile -> "From this phone: ${audio.displayName}"
    is PracticeAudio.Link -> if (PracticeLinks.isPresetHost(audio.url)) {
        "From the Falun Dafa site"
    } else {
        "From ${PracticeLinks.hostOf(audio.url) ?: "a link"}"
    }
}

@Composable
internal fun PracticeToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = HaoTheme.spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            Text(text = description, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = HaoTheme.colors.ink,
                checkedThumbColor = HaoTheme.colors.paper,
                uncheckedTrackColor = HaoTheme.colors.stone,
                uncheckedThumbColor = HaoTheme.colors.paperRaised,
                uncheckedBorderColor = HaoTheme.colors.inkSoft,
            ),
        )
    }
}
