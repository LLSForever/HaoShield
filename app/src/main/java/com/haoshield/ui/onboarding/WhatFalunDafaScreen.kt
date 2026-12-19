package com.haoshield.ui.onboarding

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.intro.IntroVirtue
import com.haoshield.ui.theme.HaoTheme
import kotlinx.coroutines.launch

/**
 * What the practice is, in the app and offline. The site is where someone goes to be taught.
 * Opening it leaves Hǎo Shield; the way forward does not depend on it.
 */
const val LEARN_FALUN_GONG_URL = "https://learnfalungong.org"

private val virtues = listOf(
    IntroVirtue(glyph = "真", pinyin = "Zhēn", meaning = "Truthfulness"),
    IntroVirtue(glyph = "善", pinyin = "Shàn", meaning = "Compassion"),
    IntroVirtue(glyph = "忍", pinyin = "Rěn", meaning = "Forbearance"),
)

@Composable
fun WhatFalunDafaScreen(
    onboarding: Boolean,
    onContinue: () -> Unit,
    onBack: () -> Unit,
) {
    val pager = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var linkNote by remember { mutableStateOf<String?>(null) }
    val lastPage = pager.currentPage == 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        HaoBackLink(
            onClick = {
                if (pager.currentPage > 0) {
                    scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                } else {
                    onBack()
                }
            },
            modifier = Modifier.padding(horizontal = HaoTheme.spacing.screenH),
        )

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
        ) { page ->
            if (page == 0) {
                WhatItIsPage()
            } else {
                WhereToLearnPage(
                    linkFailed = linkNote != null,
                    onOpenSite = {
                        linkNote = if (openLearnSite(context)) null else "The link didn't open."
                    },
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = HaoTheme.spacing.screenH, vertical = HaoTheme.spacing.lg),
        ) {
            if (lastPage) {
                HaoPrimaryButton(
                    text = if (onboarding) "Continue" else "Done",
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                TextButton(
                    onClick = { scope.launch { pager.animateScrollToPage(1) } },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Next", style = HaoTheme.type.body, color = HaoTheme.colors.ink)
                }
            }
        }
    }
}

@Composable
private fun WhatItIsPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        Text(
            text = "What Falun Dafa is",
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
        )
        Text(
            text = "Falun Dafa, also called Falun Gong, is a spiritual practice. It has five " +
                "gentle exercises, including a sitting meditation, and a teaching about " +
                "cultivating one's character. That teaching is held in three words.",
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
        )
        Column(
            modifier = Modifier.padding(top = HaoTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md),
        ) {
            virtues.forEach { virtue ->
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
        }
        Text(
            text = "The books and the instruction are free.",
            modifier = Modifier.padding(top = HaoTheme.spacing.lg),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
        )
    }
}

@Composable
private fun WhereToLearnPage(linkFailed: Boolean, onOpenSite: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        Text(
            text = "If you want to learn",
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
        )
        Text(
            text = "The main book is Zhuan Falun. Free lectures and instruction in the exercises " +
                "are offered at",
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
        )
        HaoTextLink(
            text = "learnfalungong.org",
            onClick = onOpenSite,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            style = HaoTheme.type.body,
        )
        Text(
            text = "Opening it leaves Hǎo Shield and uses your browser. It needs a connection. " +
                "You can look later. The books and the exercises are not opened in the app on " +
                "this path. Settings can open them if you ever want them here.",
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
        )
        if (linkFailed) {
            Text(
                text = "The link didn't open.",
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkFaint,
            )
        }
    }
}

/** The person's own browser. False when nothing on the phone can open it. */
fun openLearnSite(context: Context): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(LEARN_FALUN_GONG_URL)))
    true
} catch (_: ActivityNotFoundException) {
    false
}
