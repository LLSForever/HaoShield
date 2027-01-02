package com.haoshield.ui.gong

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.gong.GongTimeFormat
import com.haoshield.domain.Hao
import com.haoshield.domain.ScreenRest
import com.haoshield.domain.gong.GongCountdown
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongSittingProgress
import com.haoshield.domain.gong.GongStrikeMode
import com.haoshield.domain.gong.GongVibrationStrength
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.rest.RestHint
import com.haoshield.ui.rest.RestingBrightness
import com.haoshield.ui.rest.ScreenRestOverlay
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import kotlinx.coroutines.delay

/**
 * The gong page. Empty paper, a faint 好, and a hanging temple gong: press it and a sitting of the
 * chosen schedule starts now, a thin ring closing around the disc as the sitting runs. Opening the
 * page while a sitting is already under way — begun here, or by the timetable — shows that same
 * live clock. Everything else waits behind the mark in the corner. A tap on empty paper rests
 * the screen, the same way protected time does; the sitting and its gongs keep going in the dark.
 */
@Composable
fun GongTimerScreen(
    onNavigateBack: () -> Unit,
    onOpenSchedule: (String) -> Unit,
    onOpenSchedules: () -> Unit,
    viewModel: GongTimerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    // Ephemeral view state, like the session screen: nothing outside this page needs to know,
    // and it has to survive rotation. The countdown and the gongs do not depend on it.
    var resting by rememberSaveable { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermission()
        viewModel.onPageVisible()
    }
    DisposableEffect(Unit) {
        viewModel.onPageVisible()
        onDispose { viewModel.onPageHidden() }
    }
    LaunchedEffect(Unit) {
        while (true) {
            viewModel.onPageVisible()
            delay(1_000)
        }
    }
    BackHandler(enabled = menuOpen) { menuOpen = false }
    BackHandler(enabled = resting && !menuOpen) { resting = false }

    RestingBrightness(resting)

    // The notice that names the part under way needs this on Android 13+. Asked when it starts to
    // mean something; the gong sounds either way.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    fun askForNotices() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = ScreenRest.canEnter(resting = resting, blocked = menuOpen),
                onClickLabel = ScreenRest.REST_LABEL,
            ) { resting = true },
    ) {
        val gongWidth = min(
            min(maxWidth * GONG_WIDTH_SHARE, maxHeight * GONG_HEIGHT_SHARE * GONG_ASPECT),
            GONG_MAX,
        )

        // Shown once, early, then gone. The gesture only needs teaching the first time.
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
                .padding(horizontal = HaoTheme.spacing.screenH),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Room for the quiet top bar, then open paper. The still centre sits a little above
            // the middle, the same place the session clock keeps.
            Spacer(modifier = Modifier.height(TOUCH))
            Spacer(modifier = Modifier.weight(0.85f))

            Text(
                text = Hao.GOOD.toString(),
                modifier = Modifier.padding(bottom = HaoTheme.spacing.lg),
                style = HaoTheme.type.glyphMark,
                color = HaoTheme.colors.inkFaint,
            )

            PlayGong(
                progress = uiState.progress,
                chosen = uiState.chosen,
                width = gongWidth,
                onPlay = {
                    askForNotices()
                    viewModel.onPlay()
                },
            )

            Spacer(modifier = Modifier.height(HaoTheme.spacing.lg))
            Beneath(
                running = uiState.running,
                progress = uiState.progress,
                chosen = uiState.chosen,
                playing = uiState.playing,
                canChoose = uiState.schedules.size > 1,
                loaded = uiState.loaded,
                onChoose = viewModel::onChooseNext,
                onStop = viewModel::onStop,
                onOpenMenu = { menuOpen = true },
            )

            RestHint(
                visible = showRestHint,
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
            )

            Spacer(modifier = Modifier.weight(1.15f))

            // The next scheduled gong stays a faint line at the foot, and withdraws while a
            // sitting is the one thing on the page.
            if (!uiState.running) {
                uiState.nextRing?.let { ring ->
                    val schedule = uiState.schedules.firstOrNull { it.id == ring.sitting.scheduleId }
                    if (schedule != null && !ring.sitting.isExtra) {
                        Text(
                            text = "Next gong ${GongTimeFormat.format(context, ring.at)} · " +
                                schedule.name.ifBlank { "Untitled gong" },
                            style = HaoTheme.type.caption,
                            color = HaoTheme.colors.inkFaint,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = HaoTheme.spacing.lg),
                        )
                    }
                }
            }
        }

        // The fold-out: nothing of it shows until the mark is pressed.
        if (menuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(HaoTheme.colors.paper.copy(alpha = SCRIM_ALPHA))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Close",
                        onClick = { menuOpen = false },
                    ),
            )
        }
        AnimatedVisibility(
            visible = menuOpen,
            enter = expandVertically(
                animationSpec = tween(HaoMotion.STANDARD),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(HaoMotion.STANDARD)),
            exit = shrinkVertically(
                animationSpec = tween(HaoMotion.QUICK),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(HaoMotion.QUICK)),
        ) {
            GongMenu(
                schedules = uiState.schedules,
                ringsOnTime = uiState.ringsOnTime,
                strikeMode = uiState.strikeMode,
                vibrationStrength = uiState.vibrationStrength,
                watchAlerts = uiState.watchAlerts,
                onToggle = { schedule, on ->
                    if (on) askForNotices()
                    viewModel.onToggle(schedule, on)
                },
                onStrikeMode = viewModel::onStrikeMode,
                onVibrationStrength = viewModel::onVibrationStrength,
                onWatchAlerts = { on ->
                    if (on) askForNotices()
                    viewModel.onWatchAlerts(on)
                },
                onOpenSchedule = onOpenSchedule,
                onOpenSchedules = onOpenSchedules,
                onAllowExact = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }
                    }
                },
            )
        }

        // Drawn last so it stays on top of the open menu.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = HaoTheme.spacing.screenH),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (menuOpen) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                HaoBackLink(onClick = onNavigateBack)
                Spacer(modifier = Modifier.weight(1f))
            }
            MenuMark(open = menuOpen, onClick = { menuOpen = !menuOpen })
        }

        ScreenRestOverlay(
            resting = resting,
            onWake = { resting = false },
            wakeLabel = ScreenRest.WAKE_GONG,
            modifier = Modifier.matchParentSize(),
        )
    }
}

/** The temple gong: tappable at rest, the sitting's own clock while it runs. */
@Composable
private fun PlayGong(
    progress: GongSittingProgress?,
    chosen: GongSchedule?,
    width: androidx.compose.ui.unit.Dp,
    onPlay: () -> Unit,
) {
    val ink = HaoTheme.colors.ink
    if (progress != null) {
        Box(
            modifier = Modifier.semantics {
                contentDescription = "Part ${progress.partIndex + 1} of ${progress.partCount}, " +
                    "${GongCountdown.spokenMinutes(progress.partRemaining)} left in this part"
            },
        ) {
            GongTemple(
                width = width,
                tint = HaoTheme.colors.inkSoft,
                progress = progress.fraction,
                trackColor = HaoTheme.colors.stone,
                progressColor = ink,
                countdown = {
                    Text(
                        text = GongCountdown.format(progress.partRemaining),
                        style = HaoTheme.type.clock.copy(
                            fontSize = INNER_CLOCK,
                            lineHeight = INNER_CLOCK * 1.2f,
                        ),
                        color = ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    } else {
        // At rest it breathes, very slightly, at the app's own pace. No ring: the gong itself
        // is the mark, and the whole drawing is the tap target.
        val breath = rememberInfiniteTransition(label = "gong")
        val breathAlpha by breath.animateFloat(
            initialValue = 1f,
            targetValue = BREATH_LOW,
            animationSpec = infiniteRepeatable(
                animation = tween(HaoMotion.BREATH, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "gong-breath",
        )
        val label = chosen?.let { "Play ${it.name.ifBlank { "a sitting" }} now" } ?: "No schedule to play"
        Box(
            modifier = Modifier
                .clickable(
                    enabled = chosen != null,
                    role = Role.Button,
                    onClickLabel = label,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onPlay,
                )
                .semantics { contentDescription = label },
        ) {
            GongTemple(
                width = width,
                tint = HaoTheme.colors.inkSoft,
                modifier = Modifier.alpha(if (chosen != null) breathAlpha else DISABLED_ALPHA),
            )
        }
    }
}

/** What sits under the gong: which schedule it plays, or how the sitting stands. */
@Composable
private fun Beneath(
    running: Boolean,
    progress: GongSittingProgress?,
    chosen: GongSchedule?,
    playing: GongSchedule?,
    canChoose: Boolean,
    loaded: Boolean,
    onChoose: (Int) -> Unit,
    onStop: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.heightIn(min = BENEATH_MIN),
    ) {
        when {
            running && progress != null -> {
                val part = playing?.segments?.getOrNull(progress.partIndex)?.label.orEmpty()
                Text(
                    text = listOf(
                        part.ifBlank { null },
                        "Part ${progress.partIndex + 1} of ${progress.partCount}",
                    ).filterNotNull().joinToString(" · "),
                    style = HaoTheme.type.body,
                    color = HaoTheme.colors.ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${GongCountdown.format(progress.totalRemaining)} left in all",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                    modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                )
                QuietLink(text = "End this sitting", onClick = onStop)
            }
            chosen != null -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (canChoose) Arrow(text = "‹", label = "Previous schedule") { onChoose(-1) }
                    Text(
                        text = chosen.name.ifBlank { "Untitled gong" },
                        style = HaoTheme.type.body,
                        color = HaoTheme.colors.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (canChoose) Arrow(text = "›", label = "Next schedule") { onChoose(1) }
                }
                Text(
                    text = GongDescriptions.sitting(chosen),
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                )
            }
            loaded -> {
                Text(
                    text = "No schedules yet.",
                    style = HaoTheme.type.body,
                    color = HaoTheme.colors.ink,
                )
                QuietLink(text = "Add one in the menu", onClick = onOpenMenu)
            }
        }
    }
}

@Composable
private fun Arrow(text: String, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = TOUCH, minHeight = TOUCH)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = HaoTheme.type.heading, color = HaoTheme.colors.inkSoft)
    }
}

@Composable
private fun QuietLink(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(top = HaoTheme.spacing.sm)
            .heightIn(min = TOUCH)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = HaoTheme.spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
    }
}

/** Three brushed lines in the corner; the whole of the menu that shows until it is pressed. */
@Composable
private fun MenuMark(open: Boolean, onClick: () -> Unit) {
    val ink = HaoTheme.colors.inkSoft
    val label = if (open) "Close gong settings" else "Gong settings"
    Box(
        modifier = Modifier
            .size(TOUCH)
            .clickable(
                role = Role.Button,
                onClickLabel = label,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(MARK)) {
            val stroke = size.height * 0.07f
            if (open) {
                drawLine(ink, Offset(size.width * 0.2f, size.height * 0.2f),
                    Offset(size.width * 0.8f, size.height * 0.8f), stroke, StrokeCap.Round)
                drawLine(ink, Offset(size.width * 0.8f, size.height * 0.2f),
                    Offset(size.width * 0.2f, size.height * 0.8f), stroke, StrokeCap.Round)
            } else {
                // Uneven lengths, as a brush leaves them.
                listOf(0.28f to 0.9f, 0.5f to 0.7f, 0.72f to 0.82f).forEach { (y, length) ->
                    drawLine(
                        ink,
                        Offset(size.width * (1f - length), size.height * y),
                        Offset(size.width, size.height * y),
                        stroke,
                        StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/** The fold-out: the timetable's switches, and the way to the schedules themselves. */
@Composable
private fun GongMenu(
    schedules: List<GongSchedule>,
    ringsOnTime: Boolean,
    strikeMode: GongStrikeMode,
    vibrationStrength: GongVibrationStrength,
    watchAlerts: Boolean,
    onToggle: (GongSchedule, Boolean) -> Unit,
    onStrikeMode: (GongStrikeMode) -> Unit,
    onVibrationStrength: (GongVibrationStrength) -> Unit,
    onWatchAlerts: (Boolean) -> Unit,
    onOpenSchedule: (String) -> Unit,
    onOpenSchedules: () -> Unit,
    onAllowExact: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(HaoTheme.colors.paperRaised)
            .statusBarsPadding()
            .padding(top = TOUCH)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH)
            .padding(bottom = HaoTheme.spacing.lg),
    ) {
        Text(
            text = "Gong",
            style = HaoTheme.type.heading,
            color = HaoTheme.colors.ink,
        )
        Text(
            text = "The timetable keeps time whether this page is open or not. Sound plays at your alarm volume.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(top = HaoTheme.spacing.xs),
        )

        if (!ringsOnTime && schedules.any { it.enabled }) {
            GongNoticePanel(
                text = "Android needs your permission to sound the gong on the minute. Without " +
                    "it a gong can arrive several minutes late.",
                action = "Allow exact timing",
                onAction = onAllowExact,
            )
        }

        HaoSectionLabel("HOW IT STRIKES", topDivider = true)
        GongStrikeMode.entries.forEach { mode ->
            GongChoiceRow(
                title = mode.displayName,
                description = mode.description,
                selected = strikeMode == mode,
                onClick = { onStrikeMode(mode) },
            )
        }
        if (strikeMode.shouldVibrate) {
            Text(
                text = "Vibration strength",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
                modifier = Modifier.padding(top = HaoTheme.spacing.sm, bottom = HaoTheme.spacing.xs),
            )
            GongVibrationStrength.entries.forEach { strength ->
                GongChoiceRow(
                    title = strength.displayName,
                    description = strength.description,
                    selected = vibrationStrength == strength,
                    onClick = { onVibrationStrength(strength) },
                )
            }
        }
        GongToggleRow(
            title = "Watch & Fitbit alerts",
            description = "Send a brief notification on each strike so your watch buzzes; " +
                "enable Hǎo Shield in your watch app.",
            checked = watchAlerts,
            onCheckedChange = onWatchAlerts,
        )

        HaoSectionLabel("TIMETABLE", topDivider = true)
        schedules.forEach { schedule ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Edit") { onOpenSchedule(schedule.id) }
                    .padding(vertical = HaoTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = schedule.name.ifBlank { "Untitled gong" },
                        style = HaoTheme.type.body,
                        color = if (schedule.enabled) HaoTheme.colors.ink else HaoTheme.colors.inkSoft,
                    )
                    Text(
                        text = GongDescriptions.times(context, schedule),
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                    )
                }
                Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
                GongSwitch(
                    checked = schedule.enabled,
                    onCheckedChange = { onToggle(schedule, it) },
                    contentDescription = schedule.name,
                )
            }
        }
        GongLinkRow(
            title = "Schedules and presets",
            description = "Add a schedule, or change its times, parts and sound.",
            onClick = onOpenSchedules,
        )
    }
}

// The hanging gong is the page's one mark: large enough to sit with, still quiet enough that
// the paper around it is the subject.
private val GONG_MAX = 320.dp
/** Sized so an hour-long sitting, "1:04:59", still sits clear of the disc rim. */
private val INNER_CLOCK = 32.sp
private const val GONG_WIDTH_SHARE = 0.82f
private const val GONG_HEIGHT_SHARE = 0.42f
private const val GONG_ASPECT = 759f / 700f
private const val BREATH_LOW = 0.72f
private const val DISABLED_ALPHA = 0.35f
private const val SCRIM_ALPHA = 0.88f
private val BENEATH_MIN = 96.dp
private val TOUCH = 48.dp
private val MARK = 22.dp
