@file:OptIn(ExperimentalLayoutApi::class)

package com.haoshield.ui.reader

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.domain.reader.ReaderBlock
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.domain.reader.ReaderSettings
import com.haoshield.domain.reader.sections
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import com.haoshield.ui.theme.LocalHaoIsDark
import com.haoshield.ui.theme.ReaderTextStyles
import com.haoshield.ui.theme.readerColors
import com.haoshield.ui.theme.readerIsDark
import com.haoshield.ui.theme.readerMargin
import com.haoshield.ui.theme.readerTextStyles
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The reading page. Nothing on it but the words until you tap; one tap brings up the controls,
 * and another puts them away. A still press-and-hold locks the menu so a stray tap cannot
 * bring it up; holding again unlocks it. Scrolling and the chapter turns stay live either way.
 *
 * The text cannot be selected or copied. The site's terms don't allow its words to be copied,
 * and a reader that only shows them keeps within that.
 */
@Composable
fun ReaderScreen(
    onNavigateBack: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings
    val appDark = LocalHaoIsDark.current
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = readerIsDark(settings.theme, systemDark)

    ReaderSystemBars(dark = dark, restoreDark = appDark)
    LifecycleResumeEffect(viewModel) {
        viewModel.syncSound()
        viewModel.onReadingResumed()
        onPauseOrDispose { viewModel.onReadingPaused() }
    }

    HaoTheme(dark = dark, colors = readerColors(settings.theme, systemDark)) {
        val listState = rememberLazyListState()
        var controlsVisible by rememberSaveable { mutableStateOf(false) }
        var menuLocked by rememberSaveable { mutableStateOf(false) }
        var holdProgress by remember { mutableStateOf(0f) }
        var holdPosition by remember { mutableStateOf<Offset?>(null) }
        var lockCue by remember { mutableStateOf<String?>(null) }
        val contentsVisible = state.contentsOpen
        val styles = readerTextStyles(state.edition.language, settings)
        val hapticLock = rememberReaderMenuLockHaptic()
        val chrome = ReaderMenuChrome(menuVisible = controlsVisible, locked = menuLocked)

        fun applyChrome(next: ReaderMenuChrome) {
            controlsVisible = next.menuVisible
            menuLocked = next.locked
        }

        fun toggleLock() {
            val next = ReaderMenuChrome(menuVisible = controlsVisible, locked = menuLocked).hold()
            applyChrome(next)
            hapticLock()
            lockCue = readerMenuLockCue(next.locked, state.edition.language)
        }

        ReaderMenuLockCueEffect(lockCue) { lockCue = null }

        // The phone's status bar steps aside while you read. It comes back with the reader's own
        // controls or the contents, and a swipe from the top shows it for a moment.
        HideStatusBarWhileReading(hidden = !controlsVisible && !contentsVisible)

        ScrollToTarget(state.scrollTarget, listState)
        SavePlaceWhileReading(state.blocks, listState, viewModel::onPositionSettled)

        BackHandler(enabled = contentsVisible || controlsVisible) {
            if (contentsVisible) viewModel.hideContents() else applyChrome(chrome.hideMenu())
        }

        Box(modifier = Modifier.fillMaxSize().background(HaoTheme.colors.paper)) {
            when {
                state.loading -> Quiet("Opening ${state.chapter?.title.orEmpty()}…")
                state.unavailable -> Unavailable(onRetry = viewModel::retry, onBack = onNavigateBack)
                else -> ChapterText(
                    blocks = state.blocks,
                    pictures = state.pictures,
                    styles = styles,
                    settings = settings,
                    listState = listState,
                    previousChapterTitle = state.chapter?.let { state.edition.previous(it.id) }?.title,
                    nextChapterTitle = state.chapter?.let { state.edition.next(it.id) }?.title,
                    language = state.edition.language,
                    markedBlockIndex = state.markedBlockIndex,
                    locked = menuLocked,
                    onPreviousChapter = viewModel::openPreviousChapter,
                    onNextChapter = viewModel::openNextChapter,
                    onTap = {
                        applyChrome(ReaderMenuChrome(menuVisible = controlsVisible, locked = menuLocked).tap())
                    },
                    onHoldProgress = { progress, position ->
                        holdProgress = progress
                        holdPosition = position
                    },
                    onHoldFinished = {
                        holdProgress = 0f
                        holdPosition = null
                    },
                    onHoldCompleted = { toggleLock() },
                )
            }

            ReaderMenuLockOverlay(
                locked = menuLocked && !contentsVisible,
                holdProgress = holdProgress,
                holdPosition = holdPosition,
                cue = lockCue,
            )

            AnimatedVisibility(
                visible = controlsVisible && !contentsVisible,
                modifier = Modifier.align(Alignment.TopStart),
                enter = fadeIn(tween(HaoMotion.QUICK)),
                exit = fadeOut(tween(HaoMotion.QUICK)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HaoTheme.colors.paperRaised)
                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                        .padding(horizontal = HaoTheme.spacing.screenH),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HaoBackLink(onClick = onNavigateBack)
                    Spacer(modifier = Modifier.weight(1f))
                    // Contents sits with Back on this bar, so the two stay easy to reach
                    // without stacking under the overlay or repeating in the settings sheet.
                    HaoTextLink(
                        text = "Contents",
                        onClick = viewModel::showContents,
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                        alignEnd = state.soundPlaying == null,
                    )
                    state.soundPlaying?.let { playing ->
                        SessionSoundToggle(isPlaying = playing, onToggle = viewModel::toggleSound)
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !contentsVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(HaoMotion.STANDARD)) { it } + fadeIn(tween(HaoMotion.STANDARD)),
                exit = slideOutVertically(tween(HaoMotion.STANDARD)) { it } + fadeOut(tween(HaoMotion.STANDARD)),
            ) {
                ReaderControls(
                    chapterTitle = state.chapter?.title.orEmpty(),
                    settings = settings,
                    lockHint = readerMenuLockHint(menuLocked, state.edition.language),
                    onChange = viewModel::updateSettings,
                )
            }

            AnimatedVisibility(
                visible = contentsVisible,
                enter = fadeIn(tween(HaoMotion.STANDARD)),
                exit = fadeOut(tween(HaoMotion.STANDARD)),
            ) {
                val currentSection by remember(state.blocks) {
                    derivedStateOf {
                        state.blocks.getOrNull(listState.firstVisibleItemIndex)?.section
                    }
                }
                ReaderContents(
                    edition = state.edition,
                    currentChapterId = state.chapter?.id,
                    currentSections = state.blocks.sections(),
                    currentSection = currentSection,
                    onClose = viewModel::hideContents,
                    onOpenChapter = { chapter ->
                        controlsVisible = false
                        viewModel.openChapter(chapter)
                    },
                    onOpenSection = { section ->
                        controlsVisible = false
                        state.chapter?.let { viewModel.openChapter(it, section.blockIndex) }
                    },
                )
            }
        }
    }
}

@Composable
private fun ChapterText(
    blocks: List<ReaderBlock>,
    pictures: List<ImageBitmap>,
    styles: ReaderTextStyles,
    settings: ReaderSettings,
    listState: LazyListState,
    previousChapterTitle: String?,
    nextChapterTitle: String?,
    language: ReaderLanguage,
    markedBlockIndex: Int?,
    locked: Boolean,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onTap: () -> Unit,
    onHoldProgress: (Float, Offset) -> Unit,
    onHoldFinished: () -> Unit,
    onHoldCompleted: () -> Unit,
) {
    val margin = readerMargin(settings.margin)
    val density = LocalDensity.current
    val paragraphGap = with(density) { styles.paragraphGap.toDp() }
    val headingGap = with(density) { styles.paragraph.lineHeight.toDp() }
    val tap by rememberUpdatedState(onTap)
    val holdProgress by rememberUpdatedState(onHoldProgress)
    val holdFinished by rememberUpdatedState(onHoldFinished)
    val holdCompleted by rememberUpdatedState(onHoldCompleted)
    // Measured as if the status bar were showing, so the page doesn't jump when it hides.
    val top = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .semantics {
                stateDescription = readerMenuLockCue(locked, language)
                onLongClick(label = readerMenuLockActionLabel(locked, language)) {
                    holdCompleted()
                    true
                }
            }
            .readerMenuGestures(
                onTap = { tap() },
                onHoldProgress = { progress, position -> holdProgress(progress, position) },
                onHoldFinished = { holdFinished() },
                onHoldCompleted = { holdCompleted() },
            ),
        contentPadding = PaddingValues(
            start = margin,
            end = margin,
            top = top + HaoTheme.spacing.xl,
            // Just enough below the chapter's foot to clear the gesture bar, and no more.
            bottom = bottom + HaoTheme.spacing.md,
        ),
    ) {
        itemsIndexed(blocks, key = { _, block -> block.index }) { _, block ->
            when (block.kind) {
                ReaderBlock.Kind.CHAPTER_TITLE -> Text(
                    text = block.text,
                    style = styles.chapterTitle,
                    color = HaoTheme.colors.ink,
                    modifier = Modifier.padding(bottom = headingGap / 2),
                )
                ReaderBlock.Kind.SUBTITLE -> Text(
                    text = block.text,
                    style = styles.subtitle,
                    color = HaoTheme.colors.inkSoft,
                    modifier = Modifier.padding(bottom = headingGap),
                )
                ReaderBlock.Kind.HEADING -> Text(
                    text = block.text,
                    style = styles.heading,
                    color = HaoTheme.colors.ink,
                    modifier = Modifier
                        .padding(top = headingGap, bottom = headingGap / 2)
                        .placeMark(block.index == markedBlockIndex, margin, styles.heading.lineHeight),
                )
                ReaderBlock.Kind.PARAGRAPH -> Text(
                    text = block.text,
                    style = styles.paragraph,
                    color = HaoTheme.colors.ink,
                    modifier = Modifier
                        .padding(bottom = paragraphGap)
                        .placeMark(block.index == markedBlockIndex, margin, styles.paragraph.lineHeight),
                )
                // A poem's lines sit close, with a blank line only where the stanza breaks.
                // Indent is padding, so a long line that wraps stays in the couplet's column
                // instead of dropping back to the left margin.
                ReaderBlock.Kind.VERSE -> Text(
                    text = block.text,
                    style = styles.verse,
                    color = HaoTheme.colors.ink,
                    modifier = Modifier
                        .padding(start = verseIndent(block.indent), bottom = 2.dp)
                        .placeMark(block.index == markedBlockIndex, margin, styles.verse.lineHeight),
                )
                ReaderBlock.Kind.STANZA_BREAK -> Spacer(modifier = Modifier.height(headingGap))
                ReaderBlock.Kind.COLOPHON -> Text(
                    text = block.text,
                    style = styles.paragraph,
                    color = HaoTheme.colors.inkSoft,
                    modifier = Modifier.padding(
                        start = verseIndent(block.indent),
                        top = headingGap,
                        bottom = paragraphGap,
                    ),
                )
                ReaderBlock.Kind.FOOTNOTE -> Text(
                    text = block.text,
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                    modifier = Modifier.padding(top = HaoTheme.spacing.md, bottom = HaoTheme.spacing.sm),
                )
                ReaderBlock.Kind.PICTURE -> {
                    val pictureIndex = blocks.subList(0, block.index + 1).count { it.kind == ReaderBlock.Kind.PICTURE } - 1
                    pictures.getOrNull(pictureIndex)?.let { bitmap ->
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Page",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth().padding(bottom = HaoTheme.spacing.md),
                        )
                    }
                }
            }
        }
        item(key = "end") {
            ChapterEnd(
                previousTitle = previousChapterTitle,
                nextTitle = nextChapterTitle,
                language = language,
                titleStyle = styles.chapterTitle,
                onPrevious = onPreviousChapter,
                onNext = onNextChapter,
                modifier = Modifier.padding(top = HaoTheme.spacing.xl),
            )
        }
    }
}

/** Moves the list to a saved place, then into the paragraph by the saved fraction. */
@Composable
private fun ScrollToTarget(target: ScrollTarget?, listState: LazyListState) {
    LaunchedEffect(target?.token) {
        val t = target ?: return@LaunchedEffect
        // At a chapter's start, show its head.
        if (t.blockIndex == 0 && t.offsetFraction == 0f) {
            listState.scrollToItem(0)
            return@LaunchedEffect
        }
        val item = t.blockIndex
        listState.scrollToItem(item)
        if (t.offsetFraction > 0f) {
            val size = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == item }?.size ?: 0
            if (size > 0) listState.scrollToItem(item, (size * t.offsetFraction).toInt())
        }
    }
}

/**
 * Keeps your place: a second after scrolling stops, and again whenever the app goes to the
 * background, so a closed app or a flat battery loses nothing.
 */
@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
private fun SavePlaceWhileReading(
    blocks: List<ReaderBlock>,
    listState: LazyListState,
    onSettled: (Int, Float) -> Unit,
) {
    val save by rememberUpdatedState(onSettled)
    fun current(): Pair<Int, Float>? {
        if (blocks.isEmpty()) return null
        val index = listState.firstVisibleItemIndex
        if (index !in blocks.indices) return null
        val size = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size ?: 0
        val fraction = if (size > 0) listState.firstVisibleItemScrollOffset.toFloat() / size else 0f
        return index to fraction
    }

    LaunchedEffect(blocks, listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(SAVE_DELAY_MS)
            .collectLatest { current()?.let { (i, f) -> save(i, f) } }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, blocks) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) current()?.let { (i, f) -> save(i, f) }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/** System bar icons follow the page's ground while reading, and go back to the app's after. */
@Composable
private fun HideStatusBarWhileReading(hidden: Boolean) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    val view = LocalView.current
    DisposableEffect(activity, view, hidden) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hidden) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

@Composable
private fun ReaderSystemBars(dark: Boolean, restoreDark: Boolean) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    DisposableEffect(dark, restoreDark) {
        activity.applyBars(dark)
        onDispose { activity.applyBars(restoreDark) }
    }
}

private fun ComponentActivity.applyBars(dark: Boolean) {
    val style = if (dark) {
        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    } else {
        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
    }
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}

@Composable
private fun Quiet(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = text, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
    }
}

@Composable
private fun Unavailable(onRetry: () -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = HaoTheme.spacing.screenH),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "This chapter isn't on your phone yet, and the site can't be reached just now.",
            style = HaoTheme.type.body,
            color = HaoTheme.colors.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(HaoTheme.spacing.lg))
        HaoTextLink(text = "Try again", onClick = onRetry, style = HaoTheme.type.body)
        HaoTextLink(text = "Back", onClick = onBack, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
    }
}

/**
 * A small seal-red ribbon in the margin beside the first line of the paragraph where you left off.
 * Drawn behind the text, so it takes no room and the words don't move for it.
 */
@Composable
private fun Modifier.placeMark(marked: Boolean, margin: Dp, firstLineHeight: TextUnit): Modifier {
    if (!marked) return this
    val color = HaoTheme.colors.seal
    val density = LocalDensity.current
    val lineHeightPx = with(density) { if (firstLineHeight.isSp) firstLineHeight.toPx() else 0f }
    return this
        .semantics { stateDescription = "Where you left off" }
        .drawBehind {
            val width = MARK_WIDTH.toPx()
            val height = MARK_HEIGHT.toPx()
            val notch = MARK_NOTCH.toPx()
            val left = -margin.toPx() / 2f - width / 2f
            val top = ((lineHeightPx - height) / 2f).coerceAtLeast(0f)
            val ribbon = Path().apply {
                moveTo(left, top)
                lineTo(left + width, top)
                lineTo(left + width, top + height)
                lineTo(left + width / 2f, top + height - notch)
                lineTo(left, top + height)
                close()
            }
            drawPath(ribbon, color)
        }
}

private fun verseIndent(level: Int) = (level.coerceAtLeast(0) * 20).dp

private val MARK_WIDTH = 6.dp
private val MARK_HEIGHT = 11.dp
private val MARK_NOTCH = 3.dp

private const val SAVE_DELAY_MS = 1_000L
