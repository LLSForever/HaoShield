package com.haoshield.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.theme.HaoTheme

/**
 * The foot of a chapter, set like the last lines of a printed page: one hairline, then the
 * contents on the left and the way on on the right. Nothing is drawn and nothing waits below,
 * so the last paragraph and the way on share the screen and nothing needs scrolling to.
 *
 * The right side reads "Next →" (下一章 → in Chinese books) over the next chapter's title, set
 * in the reader's own bold serif as the site sets its titles, right-aligned, up to two lines.
 * The whole of that side is the button, in easy reach of the right thumb.
 */
@Composable
fun ChapterEnd(
    nextTitle: String?,
    language: ReaderLanguage,
    titleStyle: TextStyle,
    onNext: () -> Unit,
    onOpenContents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(HAIRLINE)
                .background(HaoTheme.colors.stone),
        )
        Spacer(modifier = Modifier.height(HaoTheme.spacing.sm))
        Row(verticalAlignment = Alignment.Top) {
            HaoTextLink(
                text = "Contents",
                onClick = onOpenContents,
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            if (nextTitle != null) {
                Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
                NextLink(
                    title = nextTitle,
                    caption = nextLabel(language),
                    titleStyle = titleStyle,
                    onClick = onNext,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun NextLink(
    title: String,
    caption: String,
    titleStyle: TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // A long title shouldn't shout at the foot of the page, even at a large reading size.
    val style = if (titleStyle.fontSize.isSp && titleStyle.fontSize.value > MAX_TITLE_SP) {
        val ratio = MAX_TITLE_SP / titleStyle.fontSize.value
        titleStyle.copy(
            fontSize = MAX_TITLE_SP.sp,
            lineHeight = if (titleStyle.lineHeight.isSp) (titleStyle.lineHeight.value * ratio).sp else titleStyle.lineHeight,
        )
    } else {
        titleStyle
    }
    Column(
        modifier = modifier
            .heightIn(min = MIN_TOUCH_TARGET)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "$caption $title",
                onClick = onClick,
            )
            .alpha(if (pressed) PRESSED_ALPHA else 1f)
            .padding(bottom = HaoTheme.spacing.sm),
        horizontalAlignment = Alignment.End,
    ) {
        // Level with the Contents link on the left, so the two read as one line.
        Box(modifier = Modifier.heightIn(min = CAPTION_ROW), contentAlignment = Alignment.CenterEnd) {
            Text(text = "$caption  →", style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
        }
        Text(
            text = title,
            style = style.copy(textAlign = TextAlign.End),
            color = HaoTheme.colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun nextLabel(language: ReaderLanguage): String = when (language) {
    ReaderLanguage.ENGLISH -> "Next"
    ReaderLanguage.CHINESE_SIMPLIFIED -> "下一章"
}

private const val MAX_TITLE_SP = 20f
private const val PRESSED_ALPHA = 0.55f
private val HAIRLINE = 1.dp
private val MIN_TOUCH_TARGET = 48.dp
private val CAPTION_ROW = 44.dp
