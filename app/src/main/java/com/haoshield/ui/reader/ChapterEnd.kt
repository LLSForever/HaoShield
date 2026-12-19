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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.ui.theme.HaoTheme

/**
 * The foot of a chapter, set like the last lines of a printed page: one hairline, then the way
 * back on the left and the way on on the right. Nothing is drawn and nothing waits below, so the
 * last paragraph and the turning share the screen and nothing needs scrolling to.
 *
 * The left side reads "← Previous" (← 上一章 in Chinese books) over the previous chapter's title,
 * left-aligned. The right side reads "Next →" (下一章 →) over the next chapter's title,
 * right-aligned. Both titles sit smaller and quieter than the heading at the top of the page, up
 * to two lines, so the two sides stay calm on a narrow phone. The first chapter leaves the left
 * side empty; the last leaves the right side empty. Each whole side is the button.
 */
@Composable
fun ChapterEnd(
    previousTitle: String?,
    nextTitle: String?,
    language: ReaderLanguage,
    titleStyle: TextStyle,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (previousTitle != null) {
                    TurnLink(
                        title = previousTitle,
                        caption = "←  ${previousLabel(language)}",
                        titleStyle = titleStyle,
                        alignEnd = false,
                        onClick = onPrevious,
                    )
                }
            }
            Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
            Box(modifier = Modifier.weight(1f)) {
                if (nextTitle != null) {
                    TurnLink(
                        title = nextTitle,
                        caption = "${nextLabel(language)}  →",
                        titleStyle = titleStyle,
                        alignEnd = true,
                        onClick = onNext,
                    )
                }
            }
        }
    }
}

@Composable
private fun TurnLink(
    title: String,
    caption: String,
    titleStyle: TextStyle,
    alignEnd: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val style = footerTitleStyle(titleStyle)
    val alignment = if (alignEnd) Alignment.End else Alignment.Start
    val captionAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart
    Column(
        modifier = modifier
            .fillMaxWidth()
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
        horizontalAlignment = alignment,
    ) {
        Box(modifier = Modifier.heightIn(min = CAPTION_ROW), contentAlignment = captionAlignment) {
            Text(text = caption, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
        }
        Text(
            text = title,
            style = style.copy(textAlign = if (alignEnd) TextAlign.End else TextAlign.Start),
            color = HaoTheme.colors.inkSoft,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Smaller, regular weight, so a footer title never rivals the heading at the top of the page. */
private fun footerTitleStyle(titleStyle: TextStyle): TextStyle {
    val sourceSp = if (titleStyle.fontSize.isSp) titleStyle.fontSize.value else MAX_FOOTER_TITLE_SP
    val sizeSp = (sourceSp * FOOTER_TITLE_SCALE).coerceIn(MIN_FOOTER_TITLE_SP, MAX_FOOTER_TITLE_SP)
    val lineHeight = if (titleStyle.lineHeight.isSp && sourceSp > 0f) {
        (titleStyle.lineHeight.value * (sizeSp / sourceSp)).sp
    } else {
        titleStyle.lineHeight
    }
    return titleStyle.copy(
        fontSize = sizeSp.sp,
        lineHeight = lineHeight,
        fontWeight = FontWeight.Normal,
    )
}

private fun previousLabel(language: ReaderLanguage): String = when (language) {
    ReaderLanguage.ENGLISH -> "Previous"
    ReaderLanguage.CHINESE_SIMPLIFIED -> "上一章"
}

private fun nextLabel(language: ReaderLanguage): String = when (language) {
    ReaderLanguage.ENGLISH -> "Next"
    ReaderLanguage.CHINESE_SIMPLIFIED -> "下一章"
}

private const val FOOTER_TITLE_SCALE = 0.78f
private const val MIN_FOOTER_TITLE_SP = 12f
private const val MAX_FOOTER_TITLE_SP = 16f
private const val PRESSED_ALPHA = 0.55f
private val HAIRLINE = 1.dp
private val MIN_TOUCH_TARGET = 48.dp
private val CAPTION_ROW = 28.dp
