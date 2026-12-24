package com.haoshield.ui.art

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.haoshield.ui.theme.HaoTheme

/**
 * A page's title as a manuscript opens a chapter: the name in the display face, and one ink
 * branch that comes in from the top-right of the page, off the edge, and sweeps left across
 * the head. The drawing stays above the title and clear of Back, so it never sits behind a
 * word, and it is drawn in the quiet ink so it stays a margin, not a picture.
 *
 * The drawings are hatched ink pieces, tinted at runtime so they follow Paper and Dusk.
 * [Modifier.fillMaxWidth] only accepts 0..1, so the motif width is taken from the screen
 * rather than the padded column: about 93% of the screen, bleeding [HaoTheme.spacing.screenH]
 * off the right edge.
 */
@Composable
fun ChapterHead(
    title: String,
    @DrawableRes motif: Int,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val painter = painterResource(motif)
        val screenH = HaoTheme.spacing.screenH
        // The page column is already inset by screenH on both sides.
        val screenWidth = maxWidth + screenH * 2
        val motifWidth = screenWidth * MOTIF_SCREEN_SHARE
        val intrinsic = painter.intrinsicSize
        val motifHeight = if (intrinsic.width > 0f) {
            motifWidth * (intrinsic.height / intrinsic.width)
        } else {
            motifWidth
        }
        // Keep the title under the branch even when a wide screen makes the band taller
        // than the old corner drop.
        val titleDrop = max(TITLE_DROP, motifHeight + TITLE_GAP)

        Image(
            painter = painter,
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = screenH)
                .requiredWidth(motifWidth)
                .height(motifHeight),
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.TopEnd,
            colorFilter = ColorFilter.tint(HaoTheme.colors.inkSoft),
        )
        Column {
            Spacer(modifier = Modifier.height(titleDrop))
            Text(
                text = title,
                style = HaoTheme.type.display,
                color = HaoTheme.colors.ink,
            )
        }
    }
}

/** Share of the screen width the branch takes, bleeding off the right edge. */
private const val MOTIF_SCREEN_SHARE = 0.93f

/** Minimum drop of the title under the branch band. */
private val TITLE_DROP = 56.dp

/** Air between the lowest ink of the branch and the title. */
private val TITLE_GAP = 8.dp
