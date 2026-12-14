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
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.haoshield.R
import com.haoshield.data.gong.GongTimeFormat
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongSittingProgress
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import java.time.Duration

/**
 * The gong page. A bell hangs across the top, edge to edge, and below it a brushed ensō is the
 * play button: press it and a sitting of the chosen schedule starts now, the circle drawing itself
 * closed as the sitting runs. The timetable carries on around it untouched. Everything else, the
 * schedules and their switches, waits behind the mark in the corner.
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

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermission() }
    BackHandler(enabled = menuOpen) { menuOpen = false }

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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val width = maxWidth
        val enso = min(min(width * ENSO_WIDTH_SHARE, maxHeight * ENSO_HEIGHT_SHARE), ENSO_MAX)

        // The bell hangs on one cord that comes down from the top edge of the screen, drawn in a
        // few light lines like the tree line on Home: it sets the page without competing with
        // the ensō beneath it, which is the thing you touch.
        Image(
            painter = painterResource(R.drawable.line_gong_bell),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .width(width * BELL_WIDTH_SHARE),
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.TopCenter,
            colorFilter = ColorFilter.tint(HaoTheme.colors.inkSoft),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = HaoTheme.spacing.screenH),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Room for the top bar and the bell's mouth, so the ensō hangs just under it.
            Spacer(modifier = Modifier.height(width * BELL_CLEARANCE))
            Spacer(modifier = Modifier.weight(1f))

            PlayEnso(
                progress = uiState.progress,
                chosen = uiState.chosen,
                size = enso,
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

            Spacer(modifier = Modifier.weight(1.4f))

            uiState.nextRing?.let { ring ->
                val schedule = uiState.schedules.firstOrNull { it.id == ring.sitting.scheduleId }
                if (schedule != null && !ring.sitting.isExtra) {
                    Text(
                        text = "Next gong ${GongTimeFormat.format(context, ring.at)} · " +
                            schedule.name.ifBlank { "Untitled gong" },
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = HaoTheme.spacing.lg),
                    )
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
                onToggle = { schedule, on ->
                    if (on) askForNotices()
                    viewModel.onToggle(schedule, on)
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
    }
}

/** The ensō: a play button at rest, the sitting's own clock while it runs. */
@Composable
private fun PlayEnso(
    progress: GongSittingProgress?,
    chosen: GongSchedule?,
    size: androidx.compose.ui.unit.Dp,
    onPlay: () -> Unit,
) {
    val ink = HaoTheme.colors.ink
    if (progress != null) {
        Box(
            modifier = Modifier
                .size(size)
                .semantics {
                    contentDescription = "Part ${progress.partIndex + 1} of ${progress.partCount}, " +
                        "${spoken(progress.partRemaining)} left in this part"
                },
            contentAlignment = Alignment.Center,
        ) {
            GongEnso(
                color = ink,
                drawn = progress.fraction,
                traceColor = HaoTheme.colors.stone,
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                text = countdown(progress.partRemaining),
                style = HaoTheme.type.clock.copy(fontSize = INNER_CLOCK, lineHeight = INNER_CLOCK * 1.2f),
                color = ink,
            )
        }
    } else {
        // At rest it breathes, very slightly, at the app's own pace.
        val breath = rememberInfiniteTransition(label = "enso")
        val breathAlpha by breath.animateFloat(
            initialValue = 1f,
            targetValue = BREATH_LOW,
            animationSpec = infiniteRepeatable(
                animation = tween(HaoMotion.BREATH, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "enso-breath",
        )
        val label = chosen?.let { "Play ${it.name.ifBlank { "a sitting" }} now" } ?: "No schedule to play"
        Box(
            modifier = Modifier
                .size(size)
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
            GongEnso(
                color = ink,
                showPlay = chosen != null,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (chosen != null) breathAlpha else DISABLED_ALPHA),
            )
        }
    }
}

/** What sits under the ensō: which schedule it plays, or how the sitting stands. */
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
                    text = "${countdown(progress.totalRemaining)} left in all",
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
    onToggle: (GongSchedule, Boolean) -> Unit,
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
            text = "The timetable sounds at your alarm volume, whether this page is open or not.",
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

/** "4:59", or "1:04:59" past the hour. Rounded up, so it reads 0:01 until the gong, not 0:00. */
private fun countdown(remaining: Duration): String {
    val total = (remaining.toMillis() + 999) / 1000
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun spoken(remaining: Duration): String {
    val minutes = (remaining.toSeconds() + 59) / 60
    return if (minutes == 1L) "1 minute" else "$minutes minutes"
}

// Kept small: the ensō is a quiet play button and clock, not the subject of the page.
private val ENSO_MAX = 168.dp

/** The countdown inside the smaller ensō, sized so four digits sit clear of the brush. */
private val INNER_CLOCK = 28.sp
private const val ENSO_WIDTH_SHARE = 0.42f
private const val ENSO_HEIGHT_SHARE = 0.22f
/** The bell's width as a share of the screen's; its mouth then sits about half a width down. */
private const val BELL_WIDTH_SHARE = 0.3f
private const val BELL_CLEARANCE = 0.44f
private const val BREATH_LOW = 0.72f
private const val DISABLED_ALPHA = 0.35f
private const val SCRIM_ALPHA = 0.88f
private val BENEATH_MIN = 96.dp
private val TOUCH = 48.dp
private val MARK = 22.dp
