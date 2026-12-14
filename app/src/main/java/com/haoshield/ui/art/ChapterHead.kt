package com.haoshield.ui.art

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.haoshield.ui.theme.HaoTheme

/**
 * A page's title as a manuscript opens a chapter: the name in the display face, and one line
 * drawing that comes in from the top-right corner of the page, off the edge, the way a branch
 * leans into a scroll. The drawing keeps to the corner the title leaves empty, so it never sits
 * behind a word, and it is drawn in the quiet ink so it stays a margin, not a picture.
 *
 * The drawings are vector line art (see tools/art/motifs.py) and can be swapped for a finished
 * piece without changing any page.
 */
@Composable
fun ChapterHead(
    title: String,
    @DrawableRes motif: Int,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Image(
            painter = painterResource(motif),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = HaoTheme.spacing.screenH)
                .fillMaxWidth(MOTIF_SHARE),
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.TopEnd,
            colorFilter = ColorFilter.tint(HaoTheme.colors.inkSoft),
        )
        Column {
            Spacer(modifier = Modifier.height(TITLE_DROP))
            Text(
                text = title,
                style = HaoTheme.type.display,
                color = HaoTheme.colors.ink,
            )
        }
    }
}

/** How much of the width the corner drawing takes; the title keeps the rest. */
private const val MOTIF_SHARE = 0.66f

/** The title sits low in the drawing's band, under the open left side of the branch. */
private val TITLE_DROP = 56.dp
