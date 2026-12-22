package com.haoshield.domain.gong

import java.time.DayOfWeek

/**
 * Schedules to and from one string, for a preferences store.
 *
 * Plain text with ASCII separator characters rather than a JSON library: the domain module has no
 * dependencies to spare, the shape is small, and [GongSchedule.sanitised] already keeps control
 * characters out of names and labels, so a separator can never appear inside a field.
 *
 * Decoding forgives: an unknown sound becomes the temple gong (for the reminder, the bowl), a
 * damaged record is dropped and the rest survive. Losing one schedule is better than losing them all to one bad byte.
 */
object GongScheduleCodec {

    private const val VERSION = "gong-v1"
    private const val RECORD = '\u001E' // between schedules
    private const val FIELD = '\u001F'  // between a schedule's fields
    private const val ITEM = '\u001D'   // between items of a list field
    private const val PART = '\u001C'   // between the parts of one item

    fun encode(schedules: List<GongSchedule>): String = buildString {
        append(VERSION)
        schedules.map { it.sanitised() }.forEach { schedule ->
            append(RECORD)
            append(encodeOne(schedule))
        }
    }

    fun decode(raw: String?): List<GongSchedule> =
        GongSchedules.deduplicate(decodeKeepingDuplicates(raw))

    /**
     * Every readable record, including copies that later collapse. The store uses this to see
     * whether the saved string still holds duplicates that need writing away.
     */
    fun decodeKeepingDuplicates(raw: String?): List<GongSchedule> {
        if (raw.isNullOrEmpty()) return emptyList()
        val records = raw.split(RECORD)
        if (records.first() != VERSION) return emptyList()
        return records.drop(1).mapNotNull { record -> runCatching { decodeOne(record) }.getOrNull() }
    }

    private fun encodeOne(s: GongSchedule): String = listOf(
        s.id,
        s.name,
        s.enabled.flag(),
        when (val basis = s.basis) {
            GongTimeBasis.Local -> "local"
            is GongTimeBasis.Zone -> "zone:${basis.zoneId}"
        },
        s.times.joinToString(ITEM.toString()) { t ->
            listOf(t.id, t.hour.toString(), t.minute.toString(), t.enabled.flag())
                .joinToString(PART.toString())
        },
        s.days.sorted().joinToString(",") { it.value.toString() },
        s.segments.joinToString(ITEM.toString()) { seg ->
            listOf(seg.minutes.toString(), seg.label).joinToString(PART.toString())
        },
        s.gongAtStart.flag(),
        s.gongBetweenSegments.flag(),
        s.gongAtEnd.flag(),
        s.preAlertMinutes.toString(),
        s.sound.name,
        s.volume.toString(),
        s.ringWhenSilent.flag(),
        s.presetId.orEmpty(),
        s.preAlertSound.name,
    ).joinToString(FIELD.toString())

    private fun decodeOne(record: String): GongSchedule? {
        val f = record.split(FIELD)
        if (f.size < 15) return null
        val id = f[0].ifEmpty { return null }
        val basis = when {
            f[3] == "local" -> GongTimeBasis.Local
            f[3].startsWith("zone:") -> GongTimeBasis.Zone(f[3].removePrefix("zone:"))
            else -> return null
        }
        val times = f[4].items().mapNotNull { item ->
            val p = item.split(PART)
            if (p.size < 4) return@mapNotNull null
            GongTime(
                id = p[0].ifEmpty { return@mapNotNull null },
                hour = p[1].toIntOrNull() ?: return@mapNotNull null,
                minute = p[2].toIntOrNull() ?: return@mapNotNull null,
                enabled = p[3].isOn(),
            )
        }
        val days = f[5].split(',').mapNotNull { v ->
            v.toIntOrNull()?.takeIf { it in 1..7 }?.let(DayOfWeek::of)
        }.toSet()
        val segments = f[6].items().mapNotNull { item ->
            val p = item.split(PART)
            GongSegment(
                minutes = p[0].toIntOrNull() ?: return@mapNotNull null,
                label = p.getOrNull(1).orEmpty(),
            )
        }
        return GongSchedule(
            id = id,
            name = f[1],
            enabled = f[2].isOn(),
            basis = basis,
            times = times,
            days = days,
            segments = segments,
            gongAtStart = f[7].isOn(),
            gongBetweenSegments = f[8].isOn(),
            gongAtEnd = f[9].isOn(),
            preAlertMinutes = f[10].toIntOrNull() ?: 0,
            sound = GongSound.entries.firstOrNull { it.name == f[11] } ?: GongSound.TEMPLE,
            volume = f[12].toFloatOrNull() ?: GongSchedule.DEFAULT_VOLUME,
            ringWhenSilent = f[13].isOn(),
            presetId = f[14].ifEmpty { null },
            preAlertSound = GongSound.entries.firstOrNull { it.name == f.getOrNull(15) } ?: GongSound.BOWL,
        ).let { schedule ->
            // Records from before the reminder had its own sound: the sending-righteous-thoughts
            // preset was seeded with no reminder, and now carries one five minutes ahead. Applied
            // once, as the record is next saved with the new field.
            val fromBefore = f.size < 16
            if (fromBefore && schedule.presetId == GongPresets.SENDING_RIGHTEOUS_THOUGHTS && schedule.preAlertMinutes == 0) {
                schedule.copy(preAlertMinutes = 5)
            } else {
                schedule
            }
        }.sanitised()
    }

    private fun Boolean.flag(): String = if (this) "1" else "0"

    private fun String.isOn(): Boolean = this == "1"

    private fun String.items(): List<String> = if (isEmpty()) emptyList() else split(ITEM)
}
