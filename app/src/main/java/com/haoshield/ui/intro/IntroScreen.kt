package com.haoshield.ui.intro

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.R
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.components.haoSealed
import com.haoshield.ui.language.LanguageChoice
import com.haoshield.ui.language.ReadingLanguageViewModel
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import kotlinx.coroutines.launch
import com.haoshield.ui.art.FullBleedArt

@Composable
fun IntroScreen(
    onFinished: () -> Unit,
    viewModel: IntroViewModel = hiltViewModel(),
    languageViewModel: ReadingLanguageViewModel = hiltViewModel(),
) {
    val pages = IntroPages
    // The written pages, then one more that asks which language you read in.
    val pageCount = pages.size + 1
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pageCount - 1
    val language by languageViewModel.language.collectAsStateWithLifecycle()

    fun finish() {
        // Skipping keeps the guess shown on the last page, written down so the shelf stays put.
        language?.let(languageViewModel::select)
        viewModel.onComplete()
        onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Skip — quiet, top-right, gone on the last page where "Begin" takes over.
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = HaoTheme.spacing.screenH)) {
            if (!isLastPage) {
                HaoTextLink(
                    text = "Skip",
                    onClick = ::finish,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(top = HaoTheme.spacing.sm),
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkFaint,
                    alignEnd = true,
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 1,
        ) { pageIndex ->
            val page = pages.getOrNull(pageIndex)
            if (page != null) {
                IntroPageContent(page = page, artRes = IntroArt.getOrNull(pageIndex))
            } else {
                LanguagePageContent(selected = language, onSelect = languageViewModel::select)
            }
        }

        PageDots(
            count = pageCount,
            selected = pagerState.currentPage,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = HaoTheme.spacing.md),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = HaoTheme.spacing.screenH,
                    vertical = HaoTheme.spacing.lg,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isLastPage) {
                HaoPrimaryButton(
                    text = "Begin",
                    onClick = ::finish,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                TextButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                ) {
                    Text(text = "Next", style = HaoTheme.type.body, color = HaoTheme.colors.ink)
                }
            }
        }
    }
}

// One line drawing above each page's title, keyed by position. The drawable ids live here
// rather than on IntroPage, which is shared commonMain data and cannot carry them.
private val INTRO_ART_MAX_HEIGHT = 280.dp

private val IntroArt = listOf(
    R.drawable.line_intro_nature,
    R.drawable.line_intro_pulled,
    R.drawable.line_intro_space,
    R.drawable.line_intro_offers,
    R.drawable.line_intro_works,
)

@Composable
private fun IntroPageContent(page: IntroPage, artRes: Int?) {
    // Left-aligned and set at reading size: these pages carry real paragraphs, and centred display
    // type overflowed the shorter screens. Reads as a page of a book rather than a splash.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        if (page.showGlyph) {
            Text(text = "好", style = HaoTheme.type.glyphSmall, color = HaoTheme.colors.ink)
            Spacer(modifier = Modifier.height(HaoTheme.spacing.md))
        }

        if (artRes != null) {
            // Each page opens on one line drawing, a band across the head of the page that runs
            // off both edges like the tree line on Home: light lines, no shading, nothing behind
            // the words. Tinted, not baked, so the drawing follows Calm and Dusk.
            FullBleedArt(
                drawable = artRes,
                tint = HaoTheme.colors.inkSoft,
                bleed = HaoTheme.spacing.screenH,
                maxHeight = INTRO_ART_MAX_HEIGHT,
            )
            Spacer(modifier = Modifier.height(HaoTheme.spacing.md))
        }

        // "Hǎo" in a title carries its own character beside it, set as the page's one seal.
        Text(
            text = haoSealed(page.title),
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
        )

        page.paragraphs.forEach { paragraph ->
            Text(
                text = paragraph,
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.body,
                color = HaoTheme.colors.inkSoft,
            )
        }

        if (page.virtues.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(top = HaoTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md),
            ) {
                page.virtues.forEach { virtue -> VirtueRow(virtue) }
            }
        }

        Spacer(modifier = Modifier.height(HaoTheme.spacing.md))
    }
}

/**
 * The introduction's last page: which language you read in. Its books come first on the Read
 * shelf; the rest stay a tap away. Set like the pages before it, so it reads as part of the book.
 */
@Composable
private fun LanguagePageContent(selected: ReaderLanguage?, onSelect: (ReaderLanguage) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "Your Language", style = HaoTheme.type.display, color = HaoTheme.colors.ink)
        Text(
            text = "Which language do you read in? Its books come first when you open Read.",
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
        )
        LanguageChoice(
            selected = selected,
            onSelect = onSelect,
            modifier = Modifier.padding(top = HaoTheme.spacing.lg),
        )
        Text(
            text = "The books in other languages stay on the shelf, and you can change this in " +
                "Settings.",
            modifier = Modifier.padding(top = HaoTheme.spacing.lg),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkFaint,
        )
        Spacer(modifier = Modifier.height(HaoTheme.spacing.md))
    }
}

/**
 * One of 真善忍, set on its own line: the character large in the app's own glyph family, its
 * reading beside it in the serif voice, its sense beneath in the quiet register. Each quality
 * gets the room a paragraph would — named, not listed.
 */
@Composable
private fun VirtueRow(virtue: IntroVirtue) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = virtue.glyph,
            style = HaoTheme.type.glyphMark,
            color = HaoTheme.colors.ink,
        )
        Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
        Column {
            Text(
                text = virtue.pinyin,
                style = HaoTheme.type.heading,
                color = HaoTheme.colors.ink,
            )
            Text(
                text = virtue.meaning,
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
    }
}

@Composable
private fun PageDots(count: Int, selected: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.sm, Alignment.CenterHorizontally),
    ) {
        repeat(count) { index ->
            val active = index == selected
            val color by animateColorAsState(
                targetValue = if (active) HaoTheme.colors.ink else HaoTheme.colors.stone,
                animationSpec = tween(HaoMotion.STANDARD),
                label = "dot",
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .drawBehind { drawCircle(color = color) },
            )
        }
    }
}
