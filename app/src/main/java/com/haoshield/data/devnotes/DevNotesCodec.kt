package com.haoshield.data.devnotes

/**
 * Notes kept on the phone, as a JSON array. The codec is small on purpose: the same six
 * fields as a send, plus the status, and nothing else.
 */
object DevNotesCodec {
    fun encode(notes: List<DevNote>): String = buildString {
        append('[')
        notes.forEachIndexed { index, note ->
            if (index > 0) append(',')
            append('{')
            append("\"id\":").append(DevNotePayload.quote(note.id)).append(',')
            append("\"text\":").append(DevNotePayload.quote(note.text)).append(',')
            append("\"screen\":").append(DevNotePayload.quote(note.screen)).append(',')
            append("\"appVersion\":").append(DevNotePayload.quote(note.appVersion)).append(',')
            append("\"createdAt\":").append(DevNotePayload.quote(note.createdAt)).append(',')
            append("\"status\":").append(DevNotePayload.quote(note.status.name))
            append('}')
        }
        append(']')
    }

    fun decode(raw: String): List<DevNote> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == "[]") return emptyList()
        if (!trimmed.startsWith('[') || !trimmed.endsWith(']')) return emptyList()
        val body = trimmed.substring(1, trimmed.length - 1).trim()
        if (body.isEmpty()) return emptyList()
        return splitObjects(body).mapNotNull(::decodeObject)
    }

    private fun decodeObject(raw: String): DevNote? {
        val fields = readFields(raw) ?: return null
        val id = fields["id"] ?: return null
        val status = runCatching { DevNoteStatus.valueOf(fields["status"] ?: return null) }.getOrNull()
            ?: return null
        return DevNote(
            id = id,
            text = fields["text"].orEmpty(),
            screen = fields["screen"].orEmpty(),
            appVersion = fields["appVersion"].orEmpty(),
            createdAt = fields["createdAt"].orEmpty(),
            status = status,
        )
    }

    private fun splitObjects(body: String): List<String> {
        val objects = mutableListOf<String>()
        var depth = 0
        var start = -1
        var inString = false
        var escape = false
        for (i in body.indices) {
            val ch = body[i]
            if (inString) {
                when {
                    escape -> escape = false
                    ch == '\\' -> escape = true
                    ch == '"' -> inString = false
                }
                continue
            }
            when (ch) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) start = i
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && start >= 0) {
                        objects += body.substring(start, i + 1)
                        start = -1
                    }
                }
            }
        }
        return objects
    }

    private fun readFields(raw: String): Map<String, String>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith('{') || !trimmed.endsWith('}')) return null
        val fields = mutableMapOf<String, String>()
        var i = 1
        val end = trimmed.length - 1
        while (i < end) {
            while (i < end && (trimmed[i] == ',' || trimmed[i].isWhitespace())) i++
            if (i >= end) break
            val key = readString(trimmed, i) ?: return null
            i = key.second
            while (i < end && trimmed[i].isWhitespace()) i++
            if (i >= end || trimmed[i] != ':') return null
            i++
            while (i < end && trimmed[i].isWhitespace()) i++
            val value = readString(trimmed, i) ?: return null
            fields[key.first] = value.first
            i = value.second
        }
        return fields
    }

    private fun readString(raw: String, start: Int): Pair<String, Int>? {
        if (start >= raw.length || raw[start] != '"') return null
        val out = StringBuilder()
        var i = start + 1
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '"') return out.toString() to (i + 1)
            if (ch == '\\') {
                if (i + 1 >= raw.length) return null
                when (val next = raw[i + 1]) {
                    '"', '\\', '/' -> out.append(next)
                    'b' -> out.append('\b')
                    'f' -> out.append('\u000C')
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    'u' -> {
                        if (i + 5 >= raw.length) return null
                        val hex = raw.substring(i + 2, i + 6)
                        val code = hex.toIntOrNull(16) ?: return null
                        out.append(code.toChar())
                        i += 4
                    }
                    else -> return null
                }
                i += 2
            } else {
                out.append(ch)
                i++
            }
        }
        return null
    }
}
