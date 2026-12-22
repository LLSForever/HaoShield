package com.haoshield.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.practice.ProtectedTimeNote
import com.haoshield.domain.ScreenRest
import com.haoshield.domain.practice.describeLength
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoSecondaryButton
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.rest.RestHint
import com.haoshield.ui.rest.RestingBrightness
import com.haoshield.ui.rest.ScreenRestOverlay
import com.haoshield.ui.theme.HaoTheme
import kotlinx.coroutines.delay

/**
 * The practice under way. The sound carries on with the screen off or the app in the background;
 * this screen is only where it's shown and steered. A tap on empty paper rests the screen, the
 * same way protected time and the gong page do; the exercise keeps playing in the dark.
 */
@Composable
fun PracticeSessionScreen(
    onNavigateBack: () -> Unit,
    onOpenProtected: () -> Unit,
    viewModel: PracticeSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val protectedRunning by viewModel.protectedTimeRunning.collectAsStateWithLifecycle()
    val hasQuietAccess by viewModel.hasQuietAccess.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var resting by rememberSaveable { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshQuietAccess() }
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
            Spacer(Modifier.height(HaoTheme.spacing.xl))

            val session = state
            if (session == null) {
                Text("No practice is under way.", style = HaoTheme.type.heading, color = HaoTheme.colors.ink)
                RestHint(
                    visible = showRestHint,
                    modifier = Modifier.padding(top = HaoTheme.spacing.md),
                )
                return@Column
            }

            Text(session.routine.name, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
            Spacer(Modifier.height(HaoTheme.spacing.sm))

            if (session.finished) {
                Text("Your practice is complete.", style = HaoTheme.type.display, color = HaoTheme.colors.ink)
                Spacer(Modifier.height(HaoTheme.spacing.md))
                Text(
                    if (protectedRunning) {
                        "Protected time is still running. End it the usual way when you're ready."
                    } else {
                        "Do Not Disturb is back as it was."
                    },
                    style = HaoTheme.type.body,
                    color = HaoTheme.colors.inkSoft,
                )
                RestHint(
                    visible = showRestHint,
                    modifier = Modifier.padding(top = HaoTheme.spacing.md),
                )
                Spacer(Modifier.height(HaoTheme.spacing.xl))
                if (protectedRunning) {
                    HaoPrimaryButton("Return to protected time", onClick = onOpenProtected, modifier = Modifier.fillMaxWidth())
                } else {
                    HaoPrimaryButton("Done", onClick = onNavigateBack, modifier = Modifier.fillMaxWidth())
                }
                return@Column
            }

            val progress = playback.progress
            val step = progress?.let { session.routine.steps.getOrNull(it.stepIndex) }
            Text(step?.label ?: "Starting…", style = HaoTheme.type.display, color = HaoTheme.colors.ink)
            if (progress != null) {
                Spacer(Modifier.height(HaoTheme.spacing.sm))
                Text(
                    "Step ${progress.stepIndex + 1} of ${progress.stepCount}",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                )
                Spacer(Modifier.height(HaoTheme.spacing.md))
                LinearProgressIndicator(
                    progress = { progress.stepFraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = HaoTheme.colors.ink,
                    trackColor = HaoTheme.colors.stone,
                )
                Spacer(Modifier.height(HaoTheme.spacing.sm))
                Text(
                    "${describeLength(progress.remainingMillis)} left in all",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                )
            }
            if (playback.isLoading) {
                Text("Loading the recording…", style = HaoTheme.type.caption, color = HaoTheme.colors.inkFaint)
            }
            session.error?.let {
                Spacer(Modifier.height(HaoTheme.spacing.sm))
                Text(it, style = HaoTheme.type.caption, color = HaoTheme.colors.seal)
            }

            RestHint(
                visible = showRestHint,
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
            )

            Spacer(Modifier.height(HaoTheme.spacing.xl))
            HaoPrimaryButton(
                text = if (playback.isPlaying) "Pause" else "Play",
                onClick = viewModel::playOrPause,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(HaoTheme.spacing.md))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                HaoTextLink("Previous", onClick = viewModel::previous)
                if (progress?.isLastStep == false) HaoTextLink("Next step", onClick = viewModel::next, alignEnd = true)
            }
            Spacer(Modifier.height(HaoTheme.spacing.lg))
            HaoSecondaryButton("End practice", onClick = viewModel::end, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(HaoTheme.spacing.xl))
            StatusLines(
                beganProtectedTime = session.beganProtectedTime,
                protectedRunning = protectedRunning,
                note = session.protectedTimeNote,
                wantsQuiet = session.routine.quietPhone,
                quietened = session.quietened,
                hasQuietAccess = hasQuietAccess,
                onAllowQuiet = { context.startActivity(viewModel.quietAccessIntent()) },
            )
            Spacer(Modifier.height(HaoTheme.spacing.xxl))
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
private fun StatusLines(
    beganProtectedTime: Boolean,
    protectedRunning: Boolean,
    note: ProtectedTimeNote?,
    wantsQuiet: Boolean,
    quietened: Boolean,
    hasQuietAccess: Boolean,
    onAllowQuiet: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(HaoTheme.spacing.xs)) {
        val protectedLine = when {
            beganProtectedTime || protectedRunning -> "Protected time is on. Your blocked apps stay closed."
            note == ProtectedTimeNote.NEEDS_SHIELD -> "Protected time begins with your Shield. Scan it if you'd like this time protected."
            note == ProtectedTimeNote.NEEDS_PERMISSIONS -> "Protected time needs the app's permissions first. You can give them in Settings."
            else -> null
        }
        protectedLine?.let { Text(it, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft) }
        when {
            !wantsQuiet -> Unit
            quietened -> Text(
                "Do Not Disturb is on until the practice ends.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            !hasQuietAccess -> {
                Text(
                    "The phone isn't quietened. Allow Do Not Disturb access and it will be next time.",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                )
                HaoTextLink("Allow Do Not Disturb access", onClick = onAllowQuiet)
            }
            else -> Text(
                "Do Not Disturb was already set, so it's left as you had it.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
    }
}
