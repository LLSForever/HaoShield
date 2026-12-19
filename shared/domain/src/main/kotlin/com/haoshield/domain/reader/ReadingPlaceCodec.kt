package com.haoshield.domain.reader

/**
 * The on-device record of a reading place, one small line per edition.
 *
 * The line is the place and nothing of the paragraph. Editions never share a line, so opening
 * Hong Yin II cannot move the place saved in Hong Yin, or in Zhuan Falun.
 */
object ReadingPlaceCodec {

    const val FIELD_SEPARATOR = "\u001F"

    fun encode(place: ReadingPlace): String = listOf(
        place.chapterId,
        place.section.orEmpty(),
        place.paragraphIndex.toString(),
        place.fingerprint,
        place.offsetFraction.toString(),
        place.savedAtMillis.toString(),
    ).joinToString(FIELD_SEPARATOR)

    fun decode(editionId: String, raw: String): ReadingPlace? {
        val fields = raw.split(FIELD_SEPARATOR)
        if (fields.size != 6) return null
        return ReadingPlace(
            editionId = editionId,
            chapterId = fields[0],
            section = fields[1].ifEmpty { null },
            paragraphIndex = fields[2].toIntOrNull() ?: return null,
            fingerprint = fields[3],
            offsetFraction = fields[4].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0f,
            savedAtMillis = fields[5].toLongOrNull() ?: 0L,
        )
    }
}

/**
 * Whether a newly settled place is a different spot from the one already written.
 * The time it was written doesn't count: settling twice on the same line is one place.
 */
fun ReadingPlace.movedFrom(previous: ReadingPlace?): Boolean =
    previous == null || copy(savedAtMillis = 0) != previous.copy(savedAtMillis = 0)
