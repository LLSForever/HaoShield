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
) {
    enum class Kind { CHAPTER_TITLE, HEADING, PARAGRAPH }
}

/** A heading that opens a section, as the contents list it. */
data class ReaderSection(val anchor: String, val title: String, val blockIndex: Int)

fun List<ReaderBlock>.sections(): List<ReaderSection> =
    filter { it.startsSection && it.section != null }
        .map { ReaderSection(anchor = it.section!!, title = it.text, blockIndex = it.index) }
