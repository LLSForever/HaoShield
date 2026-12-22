package com.haoshield.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.domain.reader.ReaderMargin
import com.haoshield.domain.reader.ReaderSettings
import com.haoshield.domain.reader.ReaderTheme

/**
 * The reader's page: its grounds and its type, all drawn from the five palette colours and
 * the bundled families. Kept here because the theme package is where values live.
 */

/**
 * Paper is the app's own light palette and Night its dusk palette. Sepia is not a sixth colour:
 * it is paper pulled towards stone with a breath of the seal in it, warmer for long evenings,
 * with the same ink on it so the contrast stays a reading contrast.
 */
fun readerColors(theme: ReaderTheme, systemDark: Boolean): HaoColors = when (theme) {
    ReaderTheme.SYSTEM -> if (systemDark) DarkHaoColors else LightHaoColors
    ReaderTheme.PAPER -> LightHaoColors
    ReaderTheme.NIGHT -> DarkHaoColors
    ReaderTheme.BLACK -> BlackHaoColors
    ReaderTheme.SEPIA -> {
        val ground = lerp(lerp(LightHaoColors.paper, LightHaoColors.stone, 0.6f), LightHaoColors.seal, 0.06f)
        LightHaoColors.copy(
            paper = ground,
            paperRaised = lerp(ground, LightHaoColors.paperRaised, 0.5f),
            stone = lerp(LightHaoColors.stone, LightHaoColors.seal, 0.08f),
        )
    }
}

fun readerIsDark(theme: ReaderTheme, systemDark: Boolean): Boolean = when (theme) {
    ReaderTheme.SYSTEM -> systemDark
    ReaderTheme.NIGHT, ReaderTheme.BLACK -> true
    ReaderTheme.PAPER, ReaderTheme.SEPIA -> false
}

fun readerMargin(margin: ReaderMargin): Dp = when (margin) {
    ReaderMargin.NARROW -> 16.dp
    ReaderMargin.MEDIUM -> 24.dp
    ReaderMargin.WIDE -> 36.dp
}

@Immutable
data class ReaderTextStyles(
    val chapterTitle: TextStyle,
    val heading: TextStyle,
    val paragraph: TextStyle,
    /** Verse sits a little closer than prose, so a stanza reads as one breath. */
    val verse: TextStyle,
    val subtitle: TextStyle,
    /** Space under a paragraph, in sp so it scales with the text. */
    val paragraphGap: TextUnit,
)

/**
 * The book pages on falundafa.org set no fonts of their own, so a browser shows them in its
 * standard serif face, with titles and section headings in bold at the text's own size, left
 * aligned. The reader keeps to that, to honour the host's choice: the phone's serif face for both
 * languages, bold chapter titles, English section headings in bold and Chinese section headings
 * as the plain lines the Chinese pages give them. Chinese paragraphs keep the page's own
 * two-character indent.
 */
fun readerTextStyles(language: ReaderLanguage, settings: ReaderSettings): ReaderTextStyles {
    val size = settings.textSizeSp.toFloat()
    val paragraph = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = size.sp,
        lineHeight = (size * settings.lineSpacing).sp,
        textAlign = TextAlign.Start,
        lineBreak = LineBreak.Paragraph,
        hyphens = Hyphens.None,
    )
    return ReaderTextStyles(
        chapterTitle = paragraph.copy(fontWeight = FontWeight.Bold),
        heading = paragraph.copy(
            fontWeight = when (language) {
                ReaderLanguage.ENGLISH -> FontWeight.Bold
                ReaderLanguage.CHINESE_SIMPLIFIED -> FontWeight.Normal
            },
        ),
        paragraph = paragraph,
        verse = paragraph.copy(
            lineHeight = (size * settings.lineSpacing.coerceAtMost(1.35f)).sp,
        ),
        subtitle = paragraph.copy(fontStyle = FontStyle.Italic),
        paragraphGap = (size * settings.lineSpacing * settings.paragraphSpacing).sp,
    )
}
