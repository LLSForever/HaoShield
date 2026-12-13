package com.haoshield.domain.reader

/**
 * Where you are in a book, kept so the book reopens at the paragraph you stopped on.
 *
 * A place is anchored to a paragraph rather than a page, so it survives a change of text size or
 * spacing. The [fingerprint] lets it find the same paragraph again after the site revises the
 * text and the paragraph numbers shift. It holds a few letters to match on, never the paragraph.
 */
data class ReadingPlace(
    val editionId: String,
    val chapterId: String,
    val section: String?,
    val paragraphIndex: Int,
    val fingerprint: String,
    /** How far through the paragraph the top of the screen sat, 0 to 1. */
    val offsetFraction: Float,
    val savedAtMillis: Long,
)

object PlaceFingerprint {

    /** Letters kept from the start of the paragraph. */
    const val PREFIX_LENGTH = 40

    private const val SEPARATOR = '#'

    /**
     * The paragraph's first [PREFIX_LENGTH] letters and digits — spaces and punctuation removed,
     * so a corrected comma doesn't lose your place — and a short hash of all of it.
     */
    fun of(text: String): String {
        val letters = normalise(text)
        return letters.take(PREFIX_LENGTH) + SEPARATOR + fnv1a(letters)
    }

    internal fun prefixOf(fingerprint: String): String = fingerprint.substringBeforeLast(SEPARATOR)

    private fun normalise(text: String): String =
        buildString { text.forEach { if (it.isLetterOrDigit()) append(it.lowercaseChar()) } }

    private fun fnv1a(text: String): String {
        var hash = 0x811C9DC5.toInt()
        text.forEach { char ->
            hash = hash xor char.code
            hash *= 0x01000193
        }
        return Integer.toHexString(hash).padStart(8, '0')
    }
}

object PlaceResolver {

    /**
     * Finds the block a saved place points to in the chapter as it reads now.
     *
     * In order: the same paragraph if it is unchanged; the paragraph with the same fingerprint,
     * preferring the saved section and the one nearest the old position; a paragraph that begins
     * the same way (the site edited later in it); and failing all of those, the old paragraph
     * number, kept within the chapter.
     */
    fun resolve(place: ReadingPlace, blocks: List<ReaderBlock>): Int {
        if (blocks.isEmpty()) return 0
        val old = place.paragraphIndex.coerceIn(0, blocks.lastIndex)
        if (place.fingerprint.isEmpty()) return old

        if (PlaceFingerprint.of(blocks[old].text) == place.fingerprint) return old

        fun List<ReaderBlock>.nearest(): Int? =
            minByOrNull { kotlin.math.abs(it.index - old) }?.index

        val exact = blocks.filter { PlaceFingerprint.of(it.text) == place.fingerprint }
        exact.filter { it.section == place.section }.nearest()?.let { return it }
        exact.nearest()?.let { return it }

        val prefix = PlaceFingerprint.prefixOf(place.fingerprint)
        if (prefix.length >= MIN_PREFIX_TO_MATCH) {
            val similar = blocks.filter {
                PlaceFingerprint.prefixOf(PlaceFingerprint.of(it.text)) == prefix
            }
            similar.filter { it.section == place.section }.nearest()?.let { return it }
            similar.nearest()?.let { return it }
        }
        return old
    }

    /** Below this, a matching start is too short to tell one paragraph from another. */
    private const val MIN_PREFIX_TO_MATCH = 12
}
