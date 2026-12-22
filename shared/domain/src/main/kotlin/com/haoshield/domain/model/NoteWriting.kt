package com.haoshield.domain.model

/**
 * A reflection is the same kind of writing wherever it is begun.
 *
 * The ceiling is high enough that an intention, a session note, or a journal page can grow into
 * several paragraphs without hitting a wall. Single-line previews on the protection screen still
 * ellipsize; the writing itself is not clipped to a sentence.
 */
object NoteWriting {
    const val MAX_CHARS = 100_000

    fun allows(text: String): Boolean = text.length <= MAX_CHARS

    fun keep(text: String): String =
        if (text.length <= MAX_CHARS) text else text.take(MAX_CHARS)
}
