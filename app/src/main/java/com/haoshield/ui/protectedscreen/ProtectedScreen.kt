package com.haoshield.ui.protectedscreen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.R
import com.haoshield.domain.ScreenRest
import com.haoshield.domain.model.SessionMode
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoSecondaryButton
import com.haoshield.ui.components.HaoTextField
import com.haoshield.ui.rest.RestHint
import com.haoshield.ui.rest.RestingBrightness
import com.haoshield.ui.rest.ScreenRestOverlay
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import kotlinx.coroutines.delay

@Composable
fun ProtectedScreen(
    openEmergencyExit: Boolean = false,
    onNavigateHome: () -> Unit,
    onNavigateToReflection: () -> Unit,
    onNavigateToScanner: () -> Unit,
    onNavigateToReader: () -> Unit,
    onNavigateToGong: () -> Unit,
    onNavigateToPractice: () -> Unit,
    onNavigateToJournal: () -> Unit,
    viewModel: ProtectedScreenViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Arrived through the door at the foot of Settings.
    LaunchedEffect(openEmergencyExit) {
        if (openEmergencyExit) viewModel.onRequestEmergencyExit()
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ProtectedScreenEvent.NavigateHome -> onNavigateHome()
                ProtectedScreenEvent.NavigateToReflection -> onNavigateToReflection()
                ProtectedScreenEvent.OpenReader -> onNavigateToReader()
            }
        }
    }

    // Tapping empty space rests the screen — the session keeps running in the dark. Ephemeral view
    // state on purpose: nothing outside this screen needs to know, it just has to survive rotation.
    var resting by rememberSaveable { mutableStateOf(false) }
    // True while the intention is being written, so the rest of the screen can withdraw.
    var writingIntention by remember { mutableStateOf(false) }
    // The intention field is out of sight until a swipe up brings it; a swipe down or Not now
    // puts it away again. Nothing asks for an intention: the time is the person's own.
    var intentionOpen by rememberSaveable { mutableStateOf(false) }
    val showIntentionField = intentionOpen && uiState.canSetIntention
    val swipeEnabled = uiState.emergencyStep == null && !resting && uiState.canSetIntention
    val focusManager = LocalFocusManager.current

    RestingBrightness(resting)

    // Insets sit on the children rather than the root, so the resting surface can cover the status
    // and navigation bars too. (EmergencyExitPanel already applies its own.)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // A swipe up opens the intention field, a swipe down puts it away. Before the tap
            // below, so a drag is never also read as a tap that rests the screen.
            .pointerInput(swipeEnabled) {
                if (!swipeEnabled) return@pointerInput
                val threshold = SWIPE_THRESHOLD.toPx()
                var travel = 0f
                detectVerticalDragGestures(
                    onDragStart = { travel = 0f },
                    onDragEnd = {
                        when {
                            travel < -threshold -> intentionOpen = true
                            travel > threshold && !writingIntention -> intentionOpen = false
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        travel += dragAmount
                    },
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                // Not during the emergency countdown — you shouldn't be able to black that out.
                enabled = ScreenRest.canEnter(
                    resting = resting,
                    blocked = uiState.emergencyStep != null,
                ),
                onClickLabel = ScreenRest.REST_LABEL,
            ) {
                // While writing, a tap away puts the words down rather than darkening the screen.
                if (writingIntention) focusManager.clearFocus() else resting = true
            },
    ) {
        // Naming an intention is its own moment. While the words are being written the rest of
        // the screen withdraws — no clock counting at you, no ways out in view. Tapping away
        // returns it. The fade stays in place: collapsing the still centre's height is what
        // used to shove the incense upward when the keyboard arrived.
        val stillness by animateFloatAsState(
            targetValue = if (writingIntention) 0f else 1f,
            animationSpec = tween(HaoMotion.STANDARD),
            label = "stillness",
        )
        val intentionChrome by animateFloatAsState(
            targetValue = if (showIntentionField) 0f else 1f,
            animationSpec = tween(HaoMotion.STANDARD),
            label = "intentionChrome",
        )

        // Shown once, early, then gone. The gesture only needs teaching the first time.
        var showRestHint by rememberSaveable { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(ScreenRest.HINT_MILLIS)
            showRestHint = false
        }

        // On a short or narrow phone the burner comes back toward its drawn 120×180 size, and
        // the still centre sits a little higher, so the names under the incense, End, and the
        // music mark each keep their own paper.
        val compact = maxWidth < 400.dp || maxHeight < 740.dp
        val incenseWidth = if (compact) 120.dp else 156.dp
        val incenseHeight = if (compact) 180.dp else 234.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                // Navigation bars only. The keyboard must not pad this column: that inset used
                // to shrink the whole page the instant the IME opened, and the incense jumped.
                .navigationBarsPadding()
                .padding(horizontal = HaoTheme.spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Weighted so the still centre sits a little above the middle, leaving the lower
            // half room for the intention field to fade in without moving the incense.
            Spacer(modifier = Modifier.weight(if (compact) 0.28f else 0.35f))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer { alpha = stillness },
            ) {
                Text(
                    text = "好",
                    modifier = Modifier.padding(bottom = HaoTheme.spacing.lg),
                    style = HaoTheme.type.glyphMark,
                    color = HaoTheme.colors.inkFaint,
                )

                Text(
                    text = uiState.formattedElapsedTime,
                    style = HaoTheme.type.clock,
                    color = HaoTheme.colors.ink,
                    // Never let a long duration wrap onto a second line.
                    maxLines = 1,
                    softWrap = false,
                )

                Text(
                    text = uiState.protectionMessage,
                    modifier = Modifier.padding(top = HaoTheme.spacing.lg),
                    style = HaoTheme.type.body,
                    color = HaoTheme.colors.inkSoft,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                // Incense below the clock — time passing without being counted. Faint, and it
                // withdraws with the rest of the still centre while an intention is written.
                // The burner is the screen's one picture. On a short or narrow phone it sits
                // nearer its drawn 120×180 size, so the names below it and the bottom controls
                // keep a clear margin of paper around it.
                Image(
                    painter = painterResource(R.drawable.ill_session_incense),
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = if (compact) HaoTheme.spacing.md else HaoTheme.spacing.lg)
                        .size(width = incenseWidth, height = incenseHeight),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(HaoTheme.colors.inkFaint),
                )

                RestHint(
                    visible = showRestHint,
                    modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                )

                PracticeDock(
                    onRead = onNavigateToReader,
                    onGong = onNavigateToGong,
                    onPractice = onNavigateToPractice,
                    onJournal = onNavigateToJournal,
                    showsPracticeTools = uiState.showsPracticeTools,
                    enabled = uiState.emergencyStep == null &&
                        !writingIntention &&
                        !showIntentionField &&
                        stillness > 0.99f,
                    modifier = Modifier
                        .padding(top = HaoTheme.spacing.sm)
                        // Home's ways in sit on screenH; this page is inset by xl. Widen the
                        // row to that same track so SpaceEvenly keeps Home's spacing.
                        .homeNavTrack(HaoTheme.spacing.xl - HaoTheme.spacing.screenH)
                        .graphicsLayer { alpha = intentionChrome },
                )
            }

            // Open water below the still centre. The intention field fades in over this room
            // rather than growing the column and lifting the incense.
            Spacer(modifier = Modifier.weight(if (compact) 0.48f else 0.35f))

            // Shield sessions still say how they end, low on the page. Software sessions keep
            // that ending in the top-left corner, out of the thumb's way.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HaoTheme.spacing.md)
                    .graphicsLayer { alpha = stillness },
            ) {
                uiState.endSessionHint?.let { hint ->
                    Text(
                        text = hint,
                        modifier = Modifier.padding(bottom = HaoTheme.spacing.sm),
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                        textAlign = TextAlign.Center,
                    )
                }

                when {
                    uiState.sessionMode == SessionMode.SHIELD && uiState.hasNfcToken -> Text(
                        text = "Tap your Shield to end.",
                        style = HaoTheme.type.body,
                        color = HaoTheme.colors.inkSoft,
                        textAlign = TextAlign.Center,
                    )
                    uiState.sessionMode == SessionMode.SHIELD && uiState.hasQrToken -> HaoSecondaryButton(
                        text = "Scan your Shield",
                        onClick = onNavigateToScanner,
                    )
                    else -> Unit
                }
            }

            // The way to the intention: low key, below everything, never full ink. A tap opens
            // it too, for anyone who doesn't swipe.
            val swipeHintAlpha by animateFloatAsState(
                targetValue = if (uiState.canSetIntention && !showIntentionField) SWIPE_HINT_ALPHA else 0f,
                animationSpec = tween(durationMillis = HaoMotion.STANDARD),
                label = "swipeHint",
            )
            Text(
                text = "Swipe up to set intention",
                modifier = Modifier
                    .padding(top = HaoTheme.spacing.lg, bottom = HaoTheme.spacing.md)
                    .graphicsLayer { alpha = swipeHintAlpha * stillness }
                    .clickable(
                        enabled = swipeEnabled && !showIntentionField,
                        onClickLabel = "Set an intention",
                    ) { intentionOpen = true },
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkFaint,
                textAlign = TextAlign.Center,
            )
        }

        if (uiState.sessionMode != SessionMode.SHIELD) {
            EndSessionLink(
                ending = uiState.isEndingSession,
                enabled = uiState.emergencyStep == null &&
                    !uiState.isEndingSession &&
                    !writingIntention,
                onClick = viewModel::onEndSessionClick,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = HaoTheme.spacing.sm, top = HaoTheme.spacing.xs)
                    .graphicsLayer { alpha = stillness },
            )
        }

        SessionMusicToggle(
            isPlaying = uiState.isAmbientMusicPlaying,
            onToggle = viewModel::onToggleAmbientMusic,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = HaoTheme.spacing.sm, bottom = HaoTheme.spacing.sm)
                .graphicsLayer { alpha = stillness * intentionChrome },
        )

        // The field to name the time, faded up from below by a swipe. It sits on its own layer,
        // padded for the keyboard, so opening it never reflows the incense above.
        AnimatedVisibility(
            visible = showIntentionField,
            enter = fadeIn(animationSpec = tween(durationMillis = HaoMotion.STANDARD)) +
                slideInVertically(animationSpec = tween(HaoMotion.STANDARD)) { it / 5 },
            exit = fadeOut(animationSpec = tween(durationMillis = HaoMotion.STANDARD)) +
                slideOutVertically(animationSpec = tween(HaoMotion.STANDARD)) { it / 5 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = HaoTheme.spacing.xl)
                .padding(bottom = HaoTheme.spacing.md),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "What is this time for?",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkFaint,
                )
                HaoTextField(
                    value = uiState.intentionDraft,
                    onValueChange = viewModel::onIntentionDraftChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HaoTheme.spacing.sm)
                        .onFocusChanged { writingIntention = it.isFocused },
                    placeholder = "A few words, if you like",
                    minLines = 1,
                )
                Row(
                    modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md),
                ) {
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            intentionOpen = false
                        },
                    ) {
                        Text(
                            text = "Not now",
                            style = HaoTheme.type.caption,
                            color = HaoTheme.colors.inkFaint,
                        )
                    }
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            intentionOpen = false
                            viewModel.onSubmitIntention()
                        },
                    ) {
                        Text(
                            text = "Set intention",
                            style = HaoTheme.type.caption,
                            color = HaoTheme.colors.ink,
                        )
                    }
                }
            }
        }

        // Fade the emergency panel in and out; remember the last step so the exit fade has content.
        var lastEmergencyStep by remember { mutableStateOf(EmergencyExitStep.WRITING_NOTE) }
        uiState.emergencyStep?.let { lastEmergencyStep = it }
        AnimatedVisibility(
            visible = uiState.emergencyStep != null,
            enter = fadeIn(animationSpec = tween(HaoMotion.STANDARD)),
            exit = fadeOut(animationSpec = tween(HaoMotion.STANDARD)),
            modifier = Modifier.matchParentSize(),
        ) {
            EmergencyExitPanel(
                step = uiState.emergencyStep ?: lastEmergencyStep,
                note = uiState.emergencyNote,
                countdownSeconds = uiState.emergencyCountdownSeconds,
                onNoteChange = viewModel::onEmergencyNoteChange,
                onStartCountdown = viewModel::onStartEmergencyCountdown,
                onCancel = viewModel::onCancelEmergencyExit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        ScreenRestOverlay(
            resting = resting,
            onWake = { resting = false },
            wakeLabel = ScreenRest.WAKE_SESSION,
            modifier = Modifier.matchParentSize(),
        )
    }
}

/**
 * Quiet ink in the top-left corner: no plate, no border, lower opacity, and a full thumb of
 * room to hit. Far from the resting thumb so a session is not ended by accident.
 */
@Composable
private fun EndSessionLink(
    ending: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = "End session",
                onClick = onClick,
            )
            .padding(horizontal = HaoTheme.spacing.sm, vertical = HaoTheme.spacing.sm),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = if (ending) "Ending…" else "End session",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkFaint,
            modifier = Modifier.graphicsLayer { alpha = END_SESSION_ALPHA },
        )
    }
}

/**
 * Stretch a child past this page's xl inset so it occupies the same horizontal track as Home's
 * navigation row, which is padded by screenH.
 */
private fun Modifier.homeNavTrack(outset: Dp): Modifier = this.layout { measurable, constraints ->
    val extra = outset.roundToPx()
    val width = (constraints.maxWidth + extra * 2).coerceAtLeast(0)
    val placeable = measurable.measure(
        Constraints(
            minWidth = width,
            maxWidth = width,
            minHeight = constraints.minHeight,
            maxHeight = constraints.maxHeight,
        ),
    )
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-extra, 0)
    }
}

/** How far a finger travels up (or down) before it counts as a swipe for the intention. */
private val SWIPE_THRESHOLD = 48.dp

/** The swipe line sits under the ink, never at full strength. */
private const val SWIPE_HINT_ALPHA = 0.6f

/** End session is present, and quieter than the names under the incense. */
private const val END_SESSION_ALPHA = 0.55f

@Composable
private fun EmergencyExitPanel(
    step: EmergencyExitStep,
    note: String,
    countdownSeconds: Int,
    onNoteChange: (String) -> Unit,
    onStartCountdown: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(HaoTheme.colors.paper)
            .statusBarsPadding()
            .navigationBarsPadding()
            // The note field raises the keyboard; keep the panel's content above it.
            .imePadding()
            .padding(horizontal = HaoTheme.spacing.xl, vertical = HaoTheme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (step) {
            EmergencyExitStep.WRITING_NOTE -> {
                Text(
                    text = "Ending without your Shield",
                    style = HaoTheme.type.heading,
                    color = HaoTheme.colors.ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Write what brought you here. Your session will end after a " +
                        "minute of stillness.",
                    modifier = Modifier.padding(top = HaoTheme.spacing.md),
                    style = HaoTheme.type.body,
                    color = HaoTheme.colors.inkSoft,
                    textAlign = TextAlign.Center,
                )
                HaoTextField(
                    value = note,
                    onValueChange = onNoteChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HaoTheme.spacing.lg),
                    placeholder = "A short, honest intention…",
                    minLines = 3,
                )
                HaoPrimaryButton(
                    text = "Continue",
                    onClick = onStartCountdown,
                    enabled = note.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HaoTheme.spacing.md),
                )
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HaoTheme.spacing.xs),
                ) {
                    Text(
                        text = "Stay in the session",
                        style = HaoTheme.type.body,
                        color = HaoTheme.colors.inkSoft,
                    )
                }
            }

            EmergencyExitStep.COUNTDOWN -> {
                // The one seal moment of this screen: an irreversible commitment underway.
                Text(
                    text = countdownSeconds.toString(),
                    style = HaoTheme.type.timer,
                    color = HaoTheme.colors.seal,
                )
                Text(
                    text = "Breathe. The session will end on its own.",
                    modifier = Modifier.padding(top = HaoTheme.spacing.lg),
                    style = HaoTheme.type.voice,
                    color = HaoTheme.colors.inkSoft,
                    textAlign = TextAlign.Center,
                )
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.padding(top = HaoTheme.spacing.xl),
                ) {
                    Text(
                        text = "Cancel",
                        style = HaoTheme.type.body,
                        color = HaoTheme.colors.inkSoft,
                    )
                }
            }
        }
    }
}
