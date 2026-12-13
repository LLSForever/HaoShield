package com.haoshield.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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
 * The reader's page: its three grounds and its type, all drawn from the five palette colours and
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
    ReaderTheme.NIGHT -> true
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
    /** Space under a paragraph, in sp so it scales with the text. */
    val paragraphGap: TextUnit,
)

/**
 * English is set in Noto Serif, the app's own book face, ragged right. Chinese uses the phone's
 * own Chinese font (a full Chinese serif is 10–20 MB, too much to bundle) and is justified, as
 * Chinese books are; its paragraphs keep the page's own two-character indent.
 */
fun readerTextStyles(language: ReaderLanguage, settings: ReaderSettings): ReaderTextStyles {
    val size = settings.textSizeSp.toFloat()
    val family = when (language) {
        ReaderLanguage.ENGLISH -> NotoSerif
        ReaderLanguage.CHINESE_SIMPLIFIED -> FontFamily.Default
    }
    val paragraph = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = size.sp,
        lineHeight = (size * settings.lineSpacing).sp,
        textAlign = if (language == ReaderLanguage.ENGLISH) TextAlign.Start else TextAlign.Justify,
        lineBreak = LineBreak.Paragraph,
        hyphens = Hyphens.None,
    )
    return ReaderTextStyles(
        chapterTitle = paragraph.copy(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (size * 1.5f).sp,
            lineHeight = (size * 1.5f * 1.25f).sp,
            textAlign = TextAlign.Start,
        ),
        heading = paragraph.copy(
            fontWeight = FontWeight.Medium,
            fontSize = (size * 1.1f).sp,
            lineHeight = (size * 1.1f * 1.35f).sp,
            textAlign = TextAlign.Start,
        ),
        paragraph = paragraph,
        paragraphGap = (size * settings.lineSpacing * settings.paragraphSpacing).sp,
    )
}
