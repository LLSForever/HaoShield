package com.haoshield.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.R
import com.haoshield.domain.sky.SkyClock
import com.haoshield.domain.sky.SkyPhase
import com.haoshield.ui.launcher.LauncherOverlay
import com.haoshield.ui.launcher.LauncherViewModel
import com.haoshield.ui.launcher.LocalHomeScreen
import com.haoshield.ui.navigation.Route
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import com.haoshield.ui.theme.LocalHaoIsDark
import com.haoshield.ui.theme.NotoSerif
import com.haoshield.ui.theme.NotoSerifHao
import com.haoshield.ui.update.UpdateLine
import com.haoshield.ui.update.UpdateViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    onNavigateToProtected: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel(),
    launcherViewModel: LauncherViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val showsPractice by viewModel.showsPractice.collectAsStateWithLifecycle()
    val stillGoing by viewModel.stillGoing.collectAsStateWithLifecycle()
    val updateState by updateViewModel.homeState.collectAsStateWithLifecycle()
    val nextGong by viewModel.nextGongLabel.collectAsStateWithLifecycle()
    val launcherState by launcherViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var searchRequest by remember { mutableIntStateOf(0) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(30_000)
        }
    }

    LaunchedEffect(updateViewModel) { updateViewModel.onAppOpened() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updateViewModel.onResume() }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    fun beginWithNotificationConsent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.onGlyphClick()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                HomeEvent.NavigateToProtected -> onNavigateToProtected()
                HomeEvent.NavigateToSetup -> onNavigate(Route.Setup.path)
                HomeEvent.NavigateToGuide -> onNavigate(Route.Guide.path)
                is HomeEvent.NavigateToScanner -> onNavigate(Route.QrScanner.createRoute(event.mode))
            }
        }
    }

    val isHomeScreen = LocalHomeScreen.current
    BackHandler(enabled = isHomeScreen) { }
    val swipeToApps = with(LocalDensity.current) { SWIPE_TO_APPS.toPx() }
    val homeGestures = if (isHomeScreen) {
        Modifier.pointerInput(Unit) {
            var travelled = 0f
            detectVerticalDragGestures(
                onDragStart = { travelled = 0f },
                onDragEnd = { if (travelled < -swipeToApps) searchRequest += 1 },
                onVerticalDrag = { _, dragAmount -> travelled += dragAmount },
            )
        }
    } else {
        Modifier
    }

    val zone = remember { ZoneId.systemDefault() }
    val place = remember { readSkyPlace(context) }
    val solar = remember(now.toLocalDate(), place) { SkyClock.solarDay(now.toLocalDate(), place, zone) }
    val sky = SkyClock.moment(now.toLocalTime(), solar)
    val is24 = DateFormat.is24HourFormat(context)
    val clockText = now.toLocalTime().format(
        DateTimeFormatter.ofPattern(if (is24) "H:mm" else "h:mm"),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize().then(homeGestures)) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        Image(
            painter = painterResource(R.drawable.ill_home_landscape),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            alignment = Alignment.BottomCenter,
            contentScale = ContentScale.FillWidth,
            colorFilter = ColorFilter.tint(HaoTheme.colors.ink),
        )

        SkyBody(
            phase = sky.phase,
            alpha = 1f - sky.blend * 0.85f,
            x = sky.arcX,
            y = sky.arcY,
            widthPx = widthPx,
            heightPx = heightPx,
            onClick = ::beginWithNotificationConsent,
        )
        if (sky.blend > 0.02f) {
            val next = SkyClock.moment(
                now.toLocalTime().plusMinutes(40),
                solar,
            )
            SkyBody(
                phase = sky.blendTo,
                alpha = sky.blend,
                x = next.arcX,
                y = next.arcY,
                widthPx = widthPx,
                heightPx = heightPx,
                onClick = ::beginWithNotificationConsent,
            )
        }

        Text(
            text = "好",
            style = TextStyle(fontFamily = NotoSerifHao, fontSize = 44.sp),
            color = HaoTheme.colors.ink,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 36.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "Begin protected time",
                    onClick = ::beginWithNotificationConsent,
                )
                .semantics { contentDescription = "Begin protected time" }
                .padding(12.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = HaoTheme.spacing.screenH),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val clockPress = remember { MutableInteractionSource() }
            val clockPressed by clockPress.collectIsPressedAsState()
            val clockAlpha by animateFloatAsState(
                targetValue = if (clockPressed) 0.62f else 1f,
                animationSpec = tween(HaoMotion.QUICK),
                label = "clock",
            )
            Text(
                text = clockText,
                style = TextStyle(fontFamily = NotoSerif, fontSize = 26.sp),
                color = HaoTheme.colors.ink.copy(alpha = clockAlpha),
                modifier = Modifier
                    .padding(top = HaoTheme.spacing.lg)
                    .heightIn(min = 48.dp)
                    .clickable(
                        interactionSource = clockPress,
                        indication = null,
                        onClickLabel = "Open clock",
                        onClick = { openClockApp(context) },
                    )
                    .semantics { contentDescription = "Open clock" },
            )
            Text(
                text = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
                modifier = Modifier.padding(top = HaoTheme.spacing.xs),
            )
            val quiet = when {
                !launcherState.quietLine -> null
                uiState.phase == HomePhase.Active -> protectedLine(uiState)
                showsPractice && nextGong != null -> "Next gong  ·  $nextGong"
                else -> null
            }
            if (quiet != null) {
                Text(
                    text = quiet,
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                )
            }

            if (uiState.phase == HomePhase.AwaitingShield) {
                if (uiState.hasQrToken) {
                    TextButton(onClick = viewModel::onScanPrintedShield) {
                        Text("Scan your printed Shield", style = HaoTheme.type.caption, color = HaoTheme.colors.ink)
                    }
                }
                TextButton(onClick = viewModel::onCancelAwaiting) {
                    Text("Cancel", style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
                }
                Text(
                    text = "Hold your Shield to the back of your phone",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                    textAlign = TextAlign.Center,
                )
            }

            AnimatedVisibility(
                visible = uiState.errorMessage != null,
                enter = fadeIn(animationSpec = tween(HaoMotion.STANDARD)),
                exit = fadeOut(animationSpec = tween(HaoMotion.STANDARD)),
            ) {
                Text(
                    text = uiState.errorMessage.orEmpty(),
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.ink,
                    textAlign = TextAlign.Center,
                )
            }

            val update = updateState
            if (update != null && uiState.phase == HomePhase.Idle) {
                UpdateLine(
                    state = update,
                    viewModel = updateViewModel,
                    centred = true,
                    offerNotNow = true,
                    modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                )
            }

            if (!showsPractice) {
                stillGoing.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = HaoTheme.spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(item.sentence, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
                        TextButton(onClick = { viewModel.endStillGoing(item) }) {
                            Text(item.action, style = HaoTheme.type.caption, color = HaoTheme.colors.ink)
                        }
                    }
                }
            }
        }

        CoupletLinks(
            showsPractice = showsPractice,
            screenHeight = maxHeight,
            onRead = { onNavigate(Route.ReaderLibrary.path) },
            onPractise = { onNavigate(Route.Practice.path) },
            onReflections = { onNavigate(Route.Journal.path) },
            onSettings = { onNavigate(Route.Settings.path) },
        )

        if (isHomeScreen) {
            LauncherOverlay(
                state = launcherState,
                viewModel = launcherViewModel,
                openSearchRequest = searchRequest,
            )
        }
    }
}

@Composable
private fun SkyBody(
    phase: SkyPhase,
    alpha: Float,
    x: Float,
    y: Float,
    widthPx: Float,
    heightPx: Float,
    onClick: () -> Unit,
) {
    val painter = painterResource(
        when (phase) {
            SkyPhase.DAWN -> R.drawable.ill_sky_dawn
            SkyPhase.DAY -> R.drawable.ill_sky_day
            SkyPhase.DUSK -> R.drawable.ill_sky_dusk
            SkyPhase.NIGHT -> R.drawable.ill_sky_night
        },
    )
    val size = if (phase == SkyPhase.DAY || phase == SkyPhase.NIGHT) 132.dp else 150.dp
    val sizePx = with(LocalDensity.current) { size.toPx() }
    val shown by animateFloatAsState(alpha, tween(HaoMotion.GENTLE), label = "sky")
    Image(
        painter = painter,
        contentDescription = "Begin protected time",
        modifier = Modifier
            .offset {
                IntOffset(
                    (x * widthPx - sizePx / 2f).roundToInt(),
                    (y * heightPx - sizePx / 2f).roundToInt(),
                )
            }
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Begin protected time",
                onClick = onClick,
            ),
        alpha = shown.coerceIn(0f, 1f),
        colorFilter = ColorFilter.tint(HaoTheme.colors.ink),
    )
}

@Composable
private fun CoupletLinks(
    showsPractice: Boolean,
    screenHeight: androidx.compose.ui.unit.Dp,
    onRead: () -> Unit,
    onPractise: () -> Unit,
    onReflections: () -> Unit,
    onSettings: () -> Unit,
) {
    val dark = LocalHaoIsDark.current
    val color = if (dark) Color(0xFF98A695) else Color(0xFF7A8377)
    // Short screens tighten the letter step before a column can reach the low sun.
    val step = if (screenHeight < 700.dp) 12.dp else 15.dp
    val top = if (screenHeight < 700.dp) 168.dp else 210.dp
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = top, start = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showsPractice) {
                StackedWord("Practise", step, color, onPractise)
                Spacer(modifier = Modifier.height(32.dp))
            }
            StackedWord("Settings", step, color, onSettings)
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = top, end = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showsPractice) {
                StackedWord("Read", step, color, onRead)
                Spacer(modifier = Modifier.height(32.dp))
            }
            StackedWord("Reflections", step, color, onReflections)
        }
    }
}

@Composable
private fun StackedWord(
    word: String,
    step: androidx.compose.ui.unit.Dp,
    color: Color,
    onClick: () -> Unit,
) {
    val letters = word.uppercase()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(56.dp)
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .clearAndSetSemantics { contentDescription = word },
    ) {
        letters.forEachIndexed { index, letter ->
            Text(
                text = letter.toString(),
                style = TextStyle(
                    fontFamily = NotoSerif,
                    fontSize = if (index == 0) 16.5.sp else 13.5.sp,
                ),
                color = color,
                modifier = Modifier.height(step),
            )
        }
    }
}

private val SWIPE_TO_APPS = 72.dp

private fun protectedLine(state: HomeUiState): String = when (state.elapsedMinutes) {
    0L -> "Protected · just now"
    1L -> "Protected · 1 minute"
    else -> "Protected · ${state.elapsedMinutes} minutes"
}
