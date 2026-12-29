package com.haoshield.data.devnotes

/**
 * The JSON body of a Dev notes POST. Only these six string fields leave the phone: the kind,
 * the note's stable id, the words, the screen it was written on, the app version, and when it
 * was written. Nothing from the journal, and no device identifier.
 */
object DevNotePayload {
    fun json(
        kind: DevNoteKind,
        id: String,
        text: String,
        screen: String,
        appVersion: String,
        createdAt: String,
    ): String = buildString {
        append('{')
        field("kind", kind.wire)
        append(',')
        field("id", id)
        append(',')
        field("text", text)
        append(',')
        field("screen", screen)
        append(',')
        field("appVersion", appVersion)
        append(',')
        field("createdAt", createdAt)
        append('}')
    }

    fun json(note: DevNote, kind: DevNoteKind = DevNoteKind.NOTE): String = json(
        kind = kind,
        id = note.id,
        text = note.text,
        screen = note.screen,
        appVersion = note.appVersion,
        createdAt = note.createdAt,
    )

    private fun StringBuilder.field(name: String, value: String) {
        append('"')
        append(name)
        append("\":")
        append(quote(value))
    }

    internal fun quote(value: String): String = buildString(value.length + 2) {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u")
                    append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }
}
