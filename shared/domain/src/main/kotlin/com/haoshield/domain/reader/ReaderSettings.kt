package com.haoshield.domain.reader

/** How the reader's page looks. Kept per language, so English and Chinese can differ. */
data class ReaderSettings(
    val textSizeSp: Int,
    /** Line height as a multiple of the text size. */
    val lineSpacing: Float,
    /** Space between paragraphs, in lines. */
    val paragraphSpacing: Float,
    val margin: ReaderMargin,
    val theme: ReaderTheme,
) {
    fun withTextSize(sp: Int) = copy(textSizeSp = sp.coerceIn(MIN_TEXT_SP, MAX_TEXT_SP))

    fun withLineSpacing(value: Float) =
        copy(lineSpacing = value.roundToTenth().coerceIn(MIN_LINE_SPACING, MAX_LINE_SPACING))

    fun withParagraphSpacing(value: Float) =
        copy(paragraphSpacing = value.roundToTenth().coerceIn(0f, MAX_PARAGRAPH_SPACING))

    companion object {
        const val MIN_TEXT_SP = 14
        const val MAX_TEXT_SP = 32
        const val MIN_LINE_SPACING = 1.3f
        const val MAX_LINE_SPACING = 2.0f
        const val MAX_PARAGRAPH_SPACING = 1.0f
        const val LINE_SPACING_STEP = 0.1f
        const val PARAGRAPH_SPACING_STEP = 0.25f

        /**
         * English reads at 19sp on 1.6 with half a line between paragraphs. Chinese sits a size
         * up on looser leading, and keeps its two-character first-line indent instead of a gap.
         */
        fun defaultsFor(language: ReaderLanguage) = when (language) {
            ReaderLanguage.ENGLISH -> ReaderSettings(
                textSizeSp = 19,
                lineSpacing = 1.6f,
                paragraphSpacing = 0.5f,
                margin = ReaderMargin.MEDIUM,
                theme = ReaderTheme.SYSTEM,
            )
            ReaderLanguage.CHINESE_SIMPLIFIED -> ReaderSettings(
                textSizeSp = 20,
                lineSpacing = 1.8f,
                paragraphSpacing = 0f,
                margin = ReaderMargin.MEDIUM,
                theme = ReaderTheme.SYSTEM,
            )
        }

        private fun Float.roundToTenth(): Float = kotlin.math.round(this * 100f) / 100f
    }
}

enum class ReaderMargin { NARROW, MEDIUM, WIDE }

enum class ReaderTheme {
    /** Paper by day, Night when the phone is dark. */
    SYSTEM,
    PAPER,
    SEPIA,
    NIGHT,
    /** Pure black ground with off-white text, so an OLED screen lights only the words. */
    BLACK,
}
