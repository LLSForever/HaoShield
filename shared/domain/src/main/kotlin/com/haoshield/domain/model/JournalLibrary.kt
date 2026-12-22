package com.haoshield.domain.model

/**
 * How a kept page names itself in the library.
 *
 * A title the person wrote wins. Otherwise the first line of the body stands in, so an untitled
 * page is still findable. The preview is the quiet remainder, never a second copy of the title.
 */
object JournalLibrary {
    const val UNTITLED = "Untitled"

    fun displayTitle(entry: JournalEntry): String {
        entry.title?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return firstLine(entry.content).ifEmpty { UNTITLED }
    }

    fun preview(entry: JournalEntry, maxLines: Int = 2): String {
        val title = displayTitle(entry)
        val lines = entry.content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        val body = if (lines.firstOrNull() == title) lines.drop(1) else lines
        return body.take(maxLines).joinToString("\n")
    }

    fun firstLine(text: String): String =
        text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()

    fun titleFromIntention(intention: String): String = firstLine(intention)

    /**
     * The session's kept page, if writing has already begun for this sitting.
     * Unblock notes stay their own pages; they are a different kind of writing.
     */
    fun sessionPage(entries: List<JournalEntry>, sessionId: Long): JournalEntry? =
        entries
            .filter { it.sessionId == sessionId && it.type != JournalEntryType.UNBLOCK }
            .maxByOrNull { it.updatedAtEpochMillis }
}
