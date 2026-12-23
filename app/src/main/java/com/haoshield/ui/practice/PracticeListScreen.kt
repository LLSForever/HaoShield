package com.haoshield.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.domain.ScreenRest
import com.haoshield.domain.practice.PracticeRoutine
import com.haoshield.domain.practice.describeLength
import com.haoshield.R
import com.haoshield.ui.art.ChapterHead
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.rest.RestHint
import com.haoshield.ui.rest.RestingBrightness
import com.haoshield.ui.rest.ScreenRestOverlay
import com.haoshield.ui.theme.HaoTheme
import kotlinx.coroutines.delay

/** Practise: the routines kept on this phone, and the presets to add more from. */
@Composable
fun PracticeListScreen(
    onNavigateBack: () -> Unit,
    onOpenSession: () -> Unit,
    onOpenEditor: (String) -> Unit,
    onOpenGong: () -> Unit,
    viewModel: PracticeListViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val practising by viewModel.practising.collectAsStateWithLifecycle()
    var showPresets by remember { mutableStateOf(false) }
    // Ephemeral view state, like the session and gong screens: nothing outside this page needs
    // to know, and it has to survive rotation.
    var resting by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                PracticeListEvent.OpenSession -> onOpenSession()
                is PracticeListEvent.OpenEditor -> onOpenEditor(event.routineId)
            }
        }
    }

    BackHandler(enabled = resting) { resting = false }
    RestingBrightness(resting)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = ScreenRest.canEnter(resting = resting, blocked = false),
                onClickLabel = ScreenRest.REST_LABEL,
            ) { resting = true },
    ) {
        var showRestHint by rememberSaveable { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(ScreenRest.HINT_MILLIS)
            showRestHint = false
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

            ChapterHead(
                title = "Practise",
                motif = R.drawable.ill_branch_pine_ink,
                modifier = Modifier.padding(bottom = HaoTheme.spacing.sm),
            )
            Text(
                text = "A practice plays here, step by step, under protected time with the phone " +
                    "kept quiet. It keeps playing with the screen off.",
                modifier = Modifier.padding(bottom = HaoTheme.spacing.sm),
                style = HaoTheme.type.body,
                color = HaoTheme.colors.inkSoft,
            )
            RestHint(
                visible = showRestHint,
                modifier = Modifier.padding(bottom = HaoTheme.spacing.lg),
            )

            if (practising) {
                HaoTextLink(
                    text = "Return to the practice under way",
                    onClick = viewModel::returnToPractice,
                    modifier = Modifier.padding(bottom = HaoTheme.spacing.lg),
                )
            }

            // The gong timer for sending righteous thoughts, or any timed sitting, sits with the
            // practices rather than in Settings, since it is something you do, not something you set.
            GongEntry(onOpen = onOpenGong)
            HorizontalDivider(
                modifier = Modifier.padding(vertical = HaoTheme.spacing.lg),
                color = HaoTheme.colors.stone,
            )

            rows.forEach { row ->
                RoutineEntry(
                    row = row,
                    onBegin = { viewModel.begin(row.routine) },
                    onEdit = { viewModel.edit(row.routine) },
                    onKeepOffline = { viewModel.keepOffline(row.routine) },
                    onRemoveOffline = { viewModel.removeOffline(row.routine) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = HaoTheme.spacing.lg),
                    color = HaoTheme.colors.stone,
                )
            }

            HaoSectionLabel(text = "ADD A PRACTICE")
            if (showPresets) {
                viewModel.presets.forEach { preset ->
                    Column(modifier = Modifier.padding(top = HaoTheme.spacing.md)) {
                        Text(text = preset.title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
                        Text(
                            text = preset.description,
                            modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                            style = HaoTheme.type.caption,
                            color = HaoTheme.colors.inkSoft,
                        )
                        HaoTextLink(
                            text = "Add",
                            onClick = {
                                viewModel.addPreset(preset)
                                showPresets = false
                            },
                            modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                            style = HaoTheme.type.caption,
                        )
                    }
                }
            } else {
                HaoTextLink(
                    text = "From the presets",
                    onClick = { showPresets = true },
                    modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                )
            }
            HaoTextLink(
                text = "Make your own, with your recordings or a guide",
                onClick = viewModel::makeOwn,
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            )

            // Plainly said, because the app otherwise touches the network only for the books.
            Text(
                text = "The exercise music is loaded from falundafa.org's media server when you play " +
                    "or save it, and the copy is kept only on this phone. A link you add yourself is " +
                    "loaded from where it points. Nothing about you is sent.",
                modifier = Modifier.padding(top = HaoTheme.spacing.xl, bottom = HaoTheme.spacing.lg),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkFaint,
            )
        }

        ScreenRestOverlay(
            resting = resting,
            onWake = { resting = false },
            wakeLabel = ScreenRest.WAKE_PRACTICE,
            modifier = Modifier.matchParentSize(),
        )
    }
}

@Composable
private fun GongEntry(onOpen: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = "Gong timer", style = HaoTheme.type.heading, color = HaoTheme.colors.ink)
        Text(
            text = "Sending righteous thoughts, or any sitting timed by the gong.",
            modifier = Modifier.padding(top = HaoTheme.spacing.xs),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
        )
        HaoPrimaryButton(
            text = "Open",
            onClick = onOpen,
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
        )
    }
}

@Composable
private fun RoutineEntry(
    row: RoutineRow,
    onBegin: () -> Unit,
    onEdit: () -> Unit,
    onKeepOffline: () -> Unit,
    onRemoveOffline: () -> Unit,
) {
    val routine = row.routine
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = routine.name, style = HaoTheme.type.heading, color = HaoTheme.colors.ink)
        Text(
            text = summaryOf(routine),
            modifier = Modifier.padding(top = HaoTheme.spacing.xs),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
        )

        val offline = row.offline
        when {
            offline == null -> Unit
            offline.savingPercent != null -> Text(
                text = "Saving to this phone · ${offline.savingPercent}%",
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            offline.complete -> Row(
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md),
            ) {
                Text(
                    text = "Kept on this phone · ${offline.keptMegabytes} MB",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                )
                HaoTextLink(
                    text = "Remove",
                    onClick = onRemoveOffline,
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                )
            }
            else -> HaoTextLink(
                text = if (offline.failed) {
                    "The recordings couldn't be reached. Try saving again"
                } else {
                    "Keep on this phone, for practising offline"
                },
                onClick = onKeepOffline,
                modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                style = HaoTheme.type.caption,
            )
        }

        Row(
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.lg),
        ) {
            HaoPrimaryButton(
                text = "Begin",
                onClick = onBegin,
                enabled = routine.steps.isNotEmpty(),
            )
            HaoTextLink(text = "Change", onClick = onEdit, modifier = Modifier.padding(top = HaoTheme.spacing.sm))
        }
    }
}

private fun summaryOf(routine: PracticeRoutine): String {
    val steps = routine.steps.size
    if (steps == 0) return "No steps yet"
    val count = if (steps == 1) "1 step" else "$steps steps"
    return "$count · about ${describeLength(routine.totalMinutes * 60_000L).lowercase()}"
}
