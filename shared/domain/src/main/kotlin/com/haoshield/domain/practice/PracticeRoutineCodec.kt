package com.haoshield.domain.practice

/**
 * Routines to and from one string, for a preferences store. The same plain format as the gong
 * timer's schedules: ASCII separator characters, no JSON library, and [PracticeRoutine.sanitised]
 * keeps control characters out of every field so a separator can never appear inside one.
 *
 * Decoding forgives: a damaged step is dropped, a damaged routine is dropped, and the rest survive.
 */
object PracticeRoutineCodec {

    private const val VERSION = "practice-v1"
    private const val RECORD = '\u001E' // between routines
    private const val FIELD = '\u001F'  // between a routine's fields
    private const val ITEM = '\u001D'   // between steps
    private const val PART = '\u001C'   // between the parts of one step

    fun encode(routines: List<PracticeRoutine>): String = buildString {
        append(VERSION)
        routines.map { it.sanitised() }.forEach { routine ->
            append(RECORD)
            append(encodeOne(routine))
        }
    }

    fun decode(raw: String?): List<PracticeRoutine> {
        if (raw.isNullOrEmpty()) return emptyList()
        val records = raw.split(RECORD)
        if (records.first() != VERSION) return emptyList()
        return records.drop(1)
            .mapNotNull { record -> runCatching { decodeOne(record) }.getOrNull() }
            .distinctBy { it.id }
    }

    private fun encodeOne(r: PracticeRoutine): String = listOf(
        r.id,
        r.name,
        r.protectTime.flag(),
        r.quietPhone.flag(),
        r.presetId.orEmpty(),
        r.steps.joinToString(ITEM.toString()) { step ->
            val (kind, value, name) = when (val audio = step.audio) {
                PracticeAudio.Silence -> Triple("silence", "", "")
                is PracticeAudio.Link -> Triple("link", audio.url, "")
                is PracticeAudio.DeviceFile -> Triple("file", audio.uri, audio.displayName)
            }
            listOf(step.id, step.label, step.minutes.toString(), kind, value, name)
                .joinToString(PART.toString())
        },
    ).joinToString(FIELD.toString())

    private fun decodeOne(record: String): PracticeRoutine? {
        val f = record.split(FIELD)
        if (f.size < 6) return null
        val id = f[0].ifEmpty { return null }
        val steps = if (f[5].isEmpty()) emptyList() else f[5].split(ITEM).mapNotNull(::decodeStep)
        return PracticeRoutine(
            id = id,
            name = f[1],
            protectTime = f[2] == "1",
            quietPhone = f[3] == "1",
            presetId = f[4].ifEmpty { null },
            steps = steps,
        ).sanitised()
    }

    private fun decodeStep(item: String): PracticeStep? {
        val p = item.split(PART)
        if (p.size < 6) return null
        val audio = when (p[3]) {
            "silence" -> PracticeAudio.Silence
            "link" -> p[4].takeIf(PracticeLinks::isPlayable)?.let(PracticeAudio::Link) ?: return null
            "file" -> p[4].ifEmpty { return null }.let { PracticeAudio.DeviceFile(it, p[5]) }
            else -> return null
        }
        return PracticeStep(
            id = p[0].ifEmpty { return null },
            label = p[1],
            minutes = p[2].toIntOrNull() ?: return null,
            audio = audio,
        )
    }

    private fun Boolean.flag(): String = if (this) "1" else "0"
}
