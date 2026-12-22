package com.haoshield.domain.reader

/**
 * One block of a chapter as the reader draws it: the chapter's title, a section heading, or a
 * paragraph. The text is the page's own, unaltered; only the page's furniture (navigation
 * arrows, size buttons, images) is left behind when a page becomes blocks.
 */
data class ReaderBlock(
    /** Position in the chapter, from 0. Also the paragraph number of a saved place. */
    val index: Int,
    val kind: Kind,
    val text: String,
    /**
     * The section this block belongs to: the site's own anchor (`1`, `2`, …), which the contents
     * link to as `page.html#3`. Null before the first section.
     */
    val section: String?,
    /** True on the heading that opens [section]. */
    val startsSection: Boolean = false,
    /**
     * How far a verse line sits in from the poem's left edge. The original Hong Yin pages
     * indent the second line of a couplet; 0 is a flush line.
     */
    val indent: Int = 0,
) {
    enum class Kind {
        CHAPTER_TITLE,
        HEADING,
        PARAGRAPH,

        /** A parenthetical note under a poem's title, such as the verse form. */
        SUBTITLE,

        /** One line of a poem, kept as its own line. */
        VERSE,

        /** A blank line between stanzas. The text is empty. */
        STANZA_BREAK,

        /** The date, or a short note, under a poem. */
        COLOPHON,

        /** A footnote belonging to the poem. */
        FOOTNOTE,

        /**
         * A scanned page. The text is empty once the picture has been loaded; until then it may
         * hold the picture's address.
         */
        PICTURE,
    }
}

/** A heading that opens a section, as the contents list it. */
data class ReaderSection(val anchor: String, val title: String, val blockIndex: Int)

fun List<ReaderBlock>.sections(): List<ReaderSection> =
    filter { it.startsSection && it.section != null }
        .map { ReaderSection(anchor = it.section!!, title = it.text, blockIndex = it.index) }
