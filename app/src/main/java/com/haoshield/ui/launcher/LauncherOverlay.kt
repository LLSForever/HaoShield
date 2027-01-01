package com.haoshield.ui.launcher

import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.haoshield.data.launcher.BubbleSide
import com.haoshield.data.launcher.HomeScreenRole
import com.haoshield.domain.launcher.HoldBand
import com.haoshield.domain.launcher.LauncherScrub
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private enum class OverlayMode { Rest, Hold, Browse, Search }

private val STRIP_WIDTH = 156.dp
private val ROW_HEIGHT = 44.dp
private val STRIP_ROWS = 7
private const val EMPTY_HINT = "Tap the bubble, then long-press an app to add favourites"

/**
 * The home-screen bubble: a faint half-disc on the edge. Hold fans favourites, a flick opens
 * search, a tap opens the browse panel. TalkBack opens the panel with a tap.
 */
@Composable
fun LauncherOverlay(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    openSearchRequest: Int,
) {
    var mode by remember { mutableStateOf(OverlayMode.Rest) }
    var band by remember { mutableStateOf(HoldBand.FAVOURITES) }
    var scrubIndex by remember { mutableIntStateOf(0) }
    var fingerY by remember { mutableFloatStateOf(0f) }
    var scroll by remember { mutableFloatStateOf(0f) }
    var stripTop by remember { mutableFloatStateOf(0f) }
    var stripBottom by remember { mutableFloatStateOf(0f) }
    var holding by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<LauncherApp?>(null) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val right = state.bubbleSide == BubbleSide.RIGHT
    val rowPx = with(density) { ROW_HEIGHT.toPx() }
    val edgePx = with(density) { 56.dp.toPx() }

    val holdApps = when (band) {
        HoldBand.FAVOURITES -> state.favourites
        HoldBand.OTHERS -> state.others
        HoldBand.EMPTY_HINT -> emptyList()
    }
    val rowCount = LauncherScrub.rowCount(band, state.favourites.size, state.others.size)

    LaunchedEffect(openSearchRequest) {
        if (openSearchRequest > 0) {
            viewModel.clearQuery()
            mode = OverlayMode.Search
        }
    }

    BackHandler(enabled = mode != OverlayMode.Rest) {
        viewModel.clearQuery()
        menuFor = null
        holding = false
        mode = OverlayMode.Rest
    }

    LaunchedEffect(holding, band, rowCount) {
        if (!holding) return@LaunchedEffect
        var last = System.nanoTime()
        while (holding) {
            delay(16)
            val now = System.nanoTime()
            val dt = (now - last) / 1_000_000_000f
            last = now
            val maxScroll = ((rowCount - STRIP_ROWS).coerceAtLeast(0)) * rowPx
            val speed = LauncherScrub.edgeSpeed(fingerY, stripTop, stripBottom, edgePx, 900f)
            if (speed != 0f && maxScroll > 0f) {
                scroll = (scroll + speed * dt).coerceIn(0f, maxScroll)
            }
            val proposed = LauncherScrub.rowAt(fingerY, stripBottom, scroll, rowPx, rowCount)
            val next = LauncherScrub.settle(
                current = scrubIndex,
                proposed = proposed,
                fingerY = fingerY,
                stripBottom = stripBottom,
                scroll = scroll,
                rowHeight = rowPx,
                hysteresis = rowPx * 0.18f,
            )
            if (next != scrubIndex) {
                scrubIndex = next
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            val nextBand = LauncherScrub.bandAfterSlide(band, fingerY, stripTop, state.favourites.size)
            if (nextBand != band) {
                band = nextBand
                scrubIndex = 0
                scroll = 0f
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (mode == OverlayMode.Hold || mode == OverlayMode.Browse || mode == OverlayMode.Search) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(HaoTheme.colors.paper.copy(alpha = if (mode == OverlayMode.Hold) 0.46f else 0.28f))
                    .then(
                        if (mode != OverlayMode.Hold) {
                            Modifier.clickable {
                                viewModel.clearQuery()
                                menuFor = null
                                mode = OverlayMode.Rest
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        if (mode == OverlayMode.Hold) {
            HoldStrip(
                apps = holdApps,
                hint = band == HoldBand.EMPTY_HINT,
                index = scrubIndex,
                scroll = scroll,
                band = band,
                right = right,
                letterVisible = holding && band == HoldBand.OTHERS,
                onBounds = { top, bottom ->
                    stripTop = top
                    stripBottom = bottom
                },
            )
        }

        if (mode == OverlayMode.Browse) {
            BrowsePanel(
                modifier = Modifier.align(if (right) Alignment.CenterEnd else Alignment.CenterStart),
                state = state,
                right = right,
                menuFor = menuFor,
                onMenu = { menuFor = it },
                onOpen = {
                    viewModel.open(it)
                    mode = OverlayMode.Rest
                },
                onFavourite = viewModel::toggleFavourite,
                onMove = viewModel::moveFavourite,
                onDetails = viewModel::openDetails,
                onUninstall = viewModel::uninstall,
                onHide = {
                    viewModel.hide(it)
                    menuFor = null
                },
                onQuery = viewModel::onQueryChange,
            )
        }

        if (mode == OverlayMode.Search) {
            SearchPanel(
                modifier = Modifier.align(Alignment.TopCenter),
                state = state,
                right = right,
                onQuery = viewModel::onQueryChange,
                onOpen = {
                    viewModel.open(it)
                    mode = OverlayMode.Rest
                },
            )
        }

        EdgeBubble(
            right = right,
            held = mode == OverlayMode.Hold,
            onTap = {
                viewModel.clearQuery()
                mode = OverlayMode.Browse
            },
            onHoldStart = { y ->
                band = LauncherScrub.startBand(state.favourites.size)
                scrubIndex = 0
                scroll = 0f
                fingerY = y
                holding = true
                mode = OverlayMode.Hold
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onHoldMove = { y, backOnBubble ->
                fingerY = y
                if (backOnBubble) scrubIndex = -1
            },
            onHoldEnd = { cancelled ->
                holding = false
                val chosen = holdApps.getOrNull(scrubIndex)
                mode = OverlayMode.Rest
                if (!cancelled && chosen != null && scrubIndex >= 0) {
                    viewModel.open(chosen)
                }
            },
            onFlickUp = {
                viewModel.clearQuery()
                mode = OverlayMode.Search
            },
        )
    }
}

@Composable
private fun EdgeBubble(
    right: Boolean,
    held: Boolean,
    onTap: () -> Unit,
    onHoldStart: (fingerY: Float) -> Unit,
    onHoldMove: (fingerY: Float, backOnBubble: Boolean) -> Unit,
    onHoldEnd: (cancelled: Boolean) -> Unit,
    onFlickUp: () -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (held) 0.42f else 0.22f,
        animationSpec = tween(HaoMotion.QUICK),
        label = "bubble",
    )
    var originY by remember { mutableFloatStateOf(0f) }
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(if (right) Alignment.BottomEnd else Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(bottom = 72.dp)
                .size(width = 28.dp, height = 72.dp)
                .onGloballyPositioned { originY = it.positionInWindow().y }
                .semantics {
                    role = Role.Button
                    contentDescription = "Apps. Tap to browse. Hold to open favourites."
                }
                .pointerInput(right) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val start = down.position
                        var travelled = 0f
                        val hold = withTimeoutOrNull(280) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.first()
                                travelled += change.positionChange().y
                                if (!change.pressed) return@withTimeoutOrNull "up"
                            }
                            "hold"
                        }
                        if (hold == null) {
                            onHoldStart(originY + start.y)
                            var cancelled = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.first()
                                val back = abs(change.position.x - start.x) < 48f &&
                                    abs(change.position.y - start.y) < 48f
                                cancelled = back
                                onHoldMove(originY + change.position.y, back)
                                if (!change.pressed) break
                            }
                            onHoldEnd(cancelled)
                        } else {
                            if (travelled < -80f) onFlickUp() else onTap()
                        }
                    }
                }
                .background(
                    HaoTheme.colors.ink.copy(alpha = alpha),
                    RoundedCornerShape(
                        topStart = if (right) 36.dp else 0.dp,
                        bottomStart = if (right) 36.dp else 0.dp,
                        topEnd = if (right) 0.dp else 36.dp,
                        bottomEnd = if (right) 0.dp else 36.dp,
                    ),
                ),
        )
    }
}

@Composable
private fun HoldStrip(
    apps: List<LauncherApp>,
    hint: Boolean,
    index: Int,
    scroll: Float,
    band: HoldBand,
    right: Boolean,
    letterVisible: Boolean,
    onBounds: (top: Float, bottom: Float) -> Unit,
) {
    val density = LocalDensity.current
    val rowPx = with(density) { ROW_HEIGHT.toPx() }
    val stripHeight = ROW_HEIGHT * STRIP_ROWS
    val letterAlpha by animateFloatAsState(
        targetValue = if (letterVisible) 1f else 0f,
        animationSpec = tween(HaoMotion.QUICK),
        label = "letter",
    )
    val current = apps.getOrNull(index)
    val letter = current?.let { LauncherScrub.letterFor(it.app.label) }.orEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { contentDescription = "App strip" },
    ) {
        Box(
            modifier = Modifier
                .align(if (right) Alignment.BottomEnd else Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(bottom = 120.dp)
                .width(STRIP_WIDTH)
                .height(stripHeight)
                .onGloballyPositioned {
                    val top = it.positionInWindow().y
                    onBounds(top, top + it.size.height)
                },
        ) {
            val frost = HaoTheme.colors.paper.copy(alpha = 0.88f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(18.dp) else Modifier)
                    .background(frost),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(HaoTheme.colors.paper.copy(alpha = 0.88f)),
            )
            if (hint) {
                Text(
                    text = EMPTY_HINT,
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                    textAlign = if (right) TextAlign.End else TextAlign.Start,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                )
            } else {
                // Row 0 sits at the bottom. Scroll lifts later rows into view.
                apps.forEachIndexed { i, item ->
                    val selected = i == index
                    val yFromBottom = i * rowPx - scroll
                    val y = with(density) { (stripHeight.toPx() - rowPx - yFromBottom).toDp() }
                    Text(
                        text = displayName(item),
                        style = if (selected) HaoTheme.type.body else HaoTheme.type.caption,
                        color = when {
                            item.faded -> HaoTheme.colors.inkSoft.copy(alpha = 0.42f)
                            selected -> HaoTheme.colors.ink
                            else -> HaoTheme.colors.inkSoft
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (right) TextAlign.End else TextAlign.Start,
                        modifier = Modifier
                            .align(if (right) Alignment.TopEnd else Alignment.TopStart)
                            .offset { IntOffset(0, with(density) { y.toPx() }.roundToInt()) }
                            .width(STRIP_WIDTH)
                            .height(ROW_HEIGHT)
                            .padding(horizontal = 10.dp, vertical = if (selected) 8.dp else 12.dp)
                            .alpha(if (selected) 1f else 0.9f),
                    )
                }
            }
        }

        if (letter.isNotEmpty() && letterAlpha > 0.01f && band == HoldBand.OTHERS) {
            val selectedFromBottom = index * rowPx - scroll
            val letterY = with(density) {
                (stripHeight.toPx() - rowPx - selectedFromBottom + rowPx / 2f - 16.dp.toPx())
            }
            Box(
                modifier = Modifier
                    .align(if (right) Alignment.BottomEnd else Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(bottom = 120.dp)
                    .offset {
                        val inward = with(density) { (STRIP_WIDTH + 8.dp).toPx() }.roundToInt()
                        IntOffset(if (right) -inward else inward, letterY.roundToInt())
                    }
                    .size(32.dp)
                    .alpha(letterAlpha)
                    .background(HaoTheme.colors.paperRaised.copy(alpha = 0.94f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter,
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.ink,
                )
            }
        }
    }
}

@Composable
private fun BrowsePanel(
    modifier: Modifier = Modifier,
    state: LauncherUiState,
    right: Boolean,
    menuFor: LauncherApp?,
    onMenu: (LauncherApp?) -> Unit,
    onOpen: (LauncherApp) -> Unit,
    onFavourite: (LauncherApp) -> Unit,
    onMove: (Int, Int) -> Unit,
    onDetails: (LauncherApp) -> Unit,
    onUninstall: (LauncherApp) -> Unit,
    onHide: (LauncherApp) -> Unit,
    onQuery: (String) -> Unit,
) {
    val context = LocalContext.current
    val role = remember(context) { HomeScreenRole(context) }
    val searching = state.query.isNotBlank()
    val fav = if (searching) state.searchFavourites else state.favourites
    val others = if (searching) state.searchOthers else state.others

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 280.dp)
            .fillMaxWidth(0.72f)
            .then(modifier)
            .background(HaoTheme.colors.paper.copy(alpha = 0.88f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = HaoTheme.spacing.md, vertical = HaoTheme.spacing.md)
            .semantics { contentDescription = "App panel" },
    ) {
        QuietSearch(value = state.query, onValueChange = onQuery)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            if (fav.isNotEmpty()) {
                SectionLabel("FAVOURITES")
                fav.forEachIndexed { index, item ->
                    AppLine(
                        item = item,
                        large = true,
                        onOpen = { onOpen(item) },
                        onLong = { onMenu(item) },
                    )
                    if (!searching && menuFor?.app?.key == item.app.key) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (index > 0) MiniAction("Up") { onMove(index, index - 1) }
                            if (index < fav.lastIndex) MiniAction("Down") { onMove(index, index + 1) }
                        }
                    }
                }
            } else if (!searching) {
                Text(
                    text = "Hold an app to keep it here.",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkFaint,
                    modifier = Modifier.padding(vertical = HaoTheme.spacing.sm),
                )
            }
            SectionLabel("ALL APPS")
            if (searching && fav.isEmpty() && others.isEmpty()) {
                Text(
                    text = "No app called “${state.query.trim()}”.",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                )
            }
            others.forEach { item ->
                AppLine(
                    item = item,
                    large = false,
                    onOpen = { onOpen(item) },
                    onLong = { onMenu(item) },
                )
            }
            Spacer(Modifier.height(HaoTheme.spacing.lg))
            MiniAction("Choose another home screen") {
                try {
                    context.startActivity(role.homeSettingsIntent())
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(role.fallbackIntent())
                }
            }
        }
        menuFor?.let { item ->
            AppMenu(
                item = item,
                onFavourite = { onFavourite(item); onMenu(null) },
                onDetails = { onDetails(item); onMenu(null) },
                onUninstall = { onUninstall(item); onMenu(null) },
                onHide = { onHide(item) },
                onDismiss = { onMenu(null) },
            )
        }
    }
}

@Composable
private fun SearchPanel(
    modifier: Modifier = Modifier,
    state: LauncherUiState,
    right: Boolean,
    onQuery: (String) -> Unit,
    onOpen: (LauncherApp) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            .padding(top = 72.dp)
            .background(HaoTheme.colors.paper.copy(alpha = 0.92f))
            .statusBarsPadding()
            .imePadding()
            .padding(HaoTheme.spacing.md)
            .semantics { contentDescription = "Search apps" },
    ) {
        QuietSearch(
            value = state.query,
            onValueChange = onQuery,
            modifier = Modifier.focusRequester(focus),
        )
        if (state.query.isNotBlank()) {
            if (state.searchFavourites.isNotEmpty()) {
                SectionLabel("FAVOURITES")
                state.searchFavourites.forEach { item ->
                    AppLine(item, large = true, onOpen = { onOpen(item) }, onLong = {})
                }
            }
            if (state.searchOthers.isNotEmpty()) {
                SectionLabel("ALL APPS")
                state.searchOthers.forEach { item ->
                    AppLine(item, large = false, onOpen = { onOpen(item) }, onLong = {})
                }
            }
            if (state.searchFavourites.isEmpty() && state.searchOthers.isEmpty()) {
                Text(
                    text = "No app called “${state.query.trim()}”.",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                    modifier = Modifier.padding(top = HaoTheme.spacing.md),
                )
            }
        }
    }
}

@Composable
private fun QuietSearch(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text("Search your apps", style = HaoTheme.type.body, color = HaoTheme.colors.inkFaint)
        },
        textStyle = HaoTheme.type.body,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = HaoTheme.colors.paperRaised,
            unfocusedContainerColor = HaoTheme.colors.paper,
            focusedIndicatorColor = HaoTheme.colors.ink,
            unfocusedIndicatorColor = HaoTheme.colors.stone,
            cursorColor = HaoTheme.colors.ink,
            focusedTextColor = HaoTheme.colors.ink,
            unfocusedTextColor = HaoTheme.colors.ink,
        ),
    )
}

@Composable
private fun AppLine(
    item: LauncherApp,
    large: Boolean,
    onOpen: () -> Unit,
    onLong: () -> Unit,
) {
    Text(
        text = displayName(item),
        style = if (large) HaoTheme.type.heading else HaoTheme.type.body,
        color = if (item.faded) HaoTheme.colors.inkSoft.copy(alpha = 0.42f) else HaoTheme.colors.ink,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(item.app.key) {
                detectTapGestures(
                    onTap = { onOpen() },
                    onLongPress = { onLong() },
                )
            }
            .padding(vertical = HaoTheme.spacing.sm)
            .semantics {
                contentDescription = buildString {
                    append(displayName(item))
                    if (item.faded) append(", resting")
                    if (item.favourite) append(", favourite")
                }
            },
    )
}

@Composable
private fun AppMenu(
    item: LauncherApp,
    onFavourite: () -> Unit,
    onDetails: () -> Unit,
    onUninstall: () -> Unit,
    onHide: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(HaoTheme.colors.paperRaised, HaoTheme.shapes.card)
            .padding(HaoTheme.spacing.sm),
    ) {
        MiniAction(if (item.favourite) "Remove from favourites" else "Keep on favourites", onFavourite)
        MiniAction("App info", onDetails)
        MiniAction("Uninstall", onUninstall)
        MiniAction("Hide app", onHide)
        MiniAction("Close", onDismiss)
    }
}

@Composable
private fun MiniAction(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = HaoTheme.type.caption,
        color = HaoTheme.colors.ink,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = HaoTheme.spacing.sm),
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = HaoTheme.type.label,
        color = HaoTheme.colors.inkFaint,
        modifier = Modifier.padding(top = HaoTheme.spacing.md, bottom = HaoTheme.spacing.xs),
    )
}

private fun displayName(item: LauncherApp): String =
    if (item.app.isWork) "${item.app.label} · work" else item.app.label
