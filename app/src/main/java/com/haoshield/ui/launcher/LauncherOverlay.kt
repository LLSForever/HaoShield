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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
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
import androidx.compose.ui.platform.LocalFocusManager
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

private enum class OverlayMode { Rest, Browse, Search }

/**
 * The home-screen stone. A tap opens the app list, with search ready to type. A swipe up and
 * hold opens the favourites fan.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherOverlay(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    openSearchRequest: Int,
    homeShown: Int = 0,
    onFanReadout: (FanSkyReadout) -> Unit = {},
) {
    var mode by remember { mutableStateOf(OverlayMode.Rest) }
    var menuFor by remember { mutableStateOf<LauncherApp?>(null) }
    var focusBrowseSearch by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.isImeVisible

    fun closeOverlay() {
        viewModel.clearQuery()
        menuFor = null
        focusBrowseSearch = false
        mode = OverlayMode.Rest
    }

    // Every return to Home puts the resting stone back, even if the list was left open.
    LaunchedEffect(homeShown) {
        if (homeShown > 0) {
            closeOverlay()
        }
    }

    LaunchedEffect(openSearchRequest) {
        if (openSearchRequest > 0) {
            viewModel.clearQuery()
            focusBrowseSearch = false
            mode = OverlayMode.Search
        }
    }

    BackHandler(enabled = mode != OverlayMode.Rest) {
        // The keyboard takes the first Back, then the next one puts the stone back.
        if (imeVisible) {
            keyboard?.hide()
            focusManager.clearFocus()
        } else {
            closeOverlay()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (mode == OverlayMode.Browse || mode == OverlayMode.Search) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(HaoTheme.colors.paper.copy(alpha = 0.28f))
                    .clickable { closeOverlay() },
            )
        }

        if (mode == OverlayMode.Rest) {
            InkFan(
                favourites = state.favourites,
                icons = viewModel.icons,
                onTap = {
                    viewModel.clearQuery()
                    focusBrowseSearch = true
                    mode = OverlayMode.Browse
                },
                onOpen = { viewModel.open(it) },
                onReadout = onFanReadout,
            )
        }

        if (mode == OverlayMode.Browse) {
            BrowsePanel(
                modifier = Modifier.align(Alignment.Center),
                state = state,
                menuFor = menuFor,
                focusSearch = focusBrowseSearch,
                onMenu = { menuFor = it },
                onOpen = {
                    viewModel.open(it)
                    focusBrowseSearch = false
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
                onQuery = viewModel::onQueryChange,
                onOpen = {
                    viewModel.open(it)
                    focusBrowseSearch = false
                    mode = OverlayMode.Rest
                },
            )
        }
    }
}


@Composable
private fun BrowsePanel(
    modifier: Modifier = Modifier,
    state: LauncherUiState,
    menuFor: LauncherApp?,
    focusSearch: Boolean,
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
            .fillMaxWidth()
            .then(modifier)
            .background(HaoTheme.colors.paper.copy(alpha = 0.88f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = HaoTheme.spacing.md, vertical = HaoTheme.spacing.md)
            .semantics { contentDescription = "App panel" },
    ) {
        val searchFocus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(focusSearch) {
            if (!focusSearch) return@LaunchedEffect
            // The field has to be in the tree before the IME will attach on Android 12–15.
            delay(120)
            runCatching { searchFocus.requestFocus() }
            keyboard?.show()
        }
        QuietSearch(
            value = state.query,
            onValueChange = onQuery,
            modifier = Modifier.focusRequester(searchFocus),
        )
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
