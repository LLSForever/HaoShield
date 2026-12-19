package com.haoshield.domain.encouragement

/**
 * A quiet line for reading and for practice, kept too small to become a score.
 *
 * Concrete words cover only the last [WINDOW_DAYS] days. A day older than that is compared once,
 * as it leaves, and then its amount is dropped: what remains is a single direction, with no
 * numeral and no way back to one. Sitting is remembered as days only. Reading may also say how
 * those recent days were spent, when they share a shape.
 *
 * An empty window says nothing. Absence is not a nought, and a missed day changes the sentence
 * without announcing a loss.
 */
object Encouragement {
    const val WINDOW_DAYS = 4

    /** Below this, a glance at the book is not a day of reading and does not move the stroke. */
    const val MIN_READING_MILLIS = 60_000L

    /**
     * Two amounts are "about the same" inside this band. Calling a match a rise or a fall would
     * be the app deceiving you.
     */
    const val SAME_RATIO = 0.85

    fun addReading(record: EncouragementRecord, day: Long, millis: Long, today: Long): EncouragementRecord {
        if (millis <= 0L || day !in window(today)) return fold(record, today)
        val days = record.days.toMutableList()
        val index = days.indexOfFirst { it.epochDay == day }
        if (index >= 0) {
            days[index] = days[index].copy(readingMillis = days[index].readingMillis + millis)
        } else {
            days += PracticeDay(epochDay = day, readingMillis = millis)
        }
        return fold(record.copy(days = days), today)
    }

    fun addSitting(record: EncouragementRecord, day: Long, today: Long): EncouragementRecord {
        if (day !in window(today)) return fold(record, today)
        val days = record.days.toMutableList()
        val index = days.indexOfFirst { it.epochDay == day }
        if (index >= 0) {
            days[index] = days[index].copy(sat = true)
        } else {
            days += PracticeDay(epochDay = day, sat = true)
        }
        return fold(record.copy(days = days), today)
    }

    /**
     * Drops every day older than the window. If any such day still carried an amount, the reading
     * direction is decided now — the newest days that still have amounts, against that older
     * stretch — and then only the direction is kept. Several older days collapsing at once still
     * leave one direction, not a chart.
     */
    fun fold(record: EncouragementRecord, today: Long): EncouragementRecord {
        val open = window(today)
        val kept = record.days.filter { it.epochDay in open && it.hasAnything() }
        // A glance under a minute is let go without moving the stroke.
        val fading = record.days.filter {
            it.epochDay < open.first && it.readingMillis >= MIN_READING_MILLIS
        }
        if (fading.isEmpty() && kept == record.days) return record
        val direction = if (fading.isEmpty()) {
            record.direction
        } else {
            val newer = meanReading(kept)
            val older = meanReading(fading)
            if (newer == null && older == null) record.direction else compare(newer ?: 0L, older ?: 0L)
        }
        return EncouragementRecord(days = kept.sortedBy { it.epochDay }, direction = direction)
    }

    fun header(record: EncouragementRecord, today: Long): EncouragementHeader {
        val folded = fold(record, today)
        val reading = readingSentence(folded.days, today)
        val sitting = sittingSentence(folded.days, today)
        return EncouragementHeader(
            reading = reading,
            sitting = sitting,
            direction = folded.direction.takeIf { reading != null },
        )
    }

    fun encode(record: EncouragementRecord): String {
        val direction = record.direction?.name ?: "-"
        val days = record.days.joinToString(";") { day ->
            "${day.epochDay},${day.readingMillis},${if (day.sat) 1 else 0}"
        }
        return if (days.isEmpty()) direction else "$direction;$days"
    }

    fun decode(raw: String?): EncouragementRecord {
        if (raw.isNullOrBlank()) return EncouragementRecord()
        val parts = raw.split(';')
        val direction = ReadingDirection.entries.firstOrNull { it.name == parts.first() }
        val days = parts.drop(1).mapNotNull { token ->
            val fields = token.split(',')
            if (fields.size != 3) return@mapNotNull null
            val day = fields[0].toLongOrNull() ?: return@mapNotNull null
            val millis = fields[1].toLongOrNull() ?: return@mapNotNull null
            if (millis < 0L) return@mapNotNull null
            PracticeDay(epochDay = day, readingMillis = millis, sat = fields[2] == "1")
        }
        return EncouragementRecord(days = days, direction = direction)
    }

    private fun readingSentence(days: List<PracticeDay>, today: Long): String? {
        val recent = days.filter { it.epochDay in window(today) && it.readingMillis >= MIN_READING_MILLIS }
        if (recent.isEmpty()) return null
        val body = if (recent.size >= 2 && shareShape(recent)) {
            val mean = recent.sumOf { it.readingMillis } / recent.size
            val noun = if (recent.size == 1) "day" else "days"
            "${amountPhrase(mean)} a day for ${word(recent.size, capital = false)} $noun."
        } else {
            daySentence(recent.map { it.epochDay }.toSet(), today) ?: return null
        }
        return "Reading. $body"
    }

    private fun sittingSentence(days: List<PracticeDay>, today: Long): String? {
        val sat = days.filter { it.epochDay in window(today) && it.sat }.map { it.epochDay }.toSet()
        val body = daySentence(sat, today) ?: return null
        return "Practice. $body"
    }

    /**
     * A run that still reaches today, or yesterday while today is unfinished, is said as a run.
     * Anything with a gap in it is said as a count of the window, and that sentence is the whole
     * of it — no longest run is kept.
     */
    private fun daySentence(active: Set<Long>, today: Long): String? {
        val inWindow = active.filter { it in window(today) }.toSet()
        if (inWindow.isEmpty()) return null
        val run = openRun(inWindow, today)
        if (run != null && run == inWindow.size && run >= 2) {
            return "${word(run)} days in a row."
        }
        return "${word(inWindow.size)} of the last four days."
    }

    /** Consecutive marked days ending today, or ending yesterday if today is not marked yet. */
    private fun openRun(active: Set<Long>, today: Long): Int? {
        val end = when {
            today in active -> today
            today - 1 in active -> today - 1
            else -> return null
        }
        var length = 0
        var day = end
        val earliest = window(today).first
        while (day in active && day >= earliest) {
            length++
            day--
        }
        return length
    }

    private fun shareShape(days: List<PracticeDay>): Boolean {
        val amounts = days.map { it.readingMillis }
        val most = amounts.max()
        val least = amounts.min()
        if (most <= 0L) return false
        return least.toDouble() / most.toDouble() >= SAME_RATIO
    }

    /** Mean of the days that still have a real amount. Days with none are not a zero to average in. */
    private fun meanReading(days: List<PracticeDay>): Long? {
        val withTime = days.filter { it.readingMillis >= MIN_READING_MILLIS }
        if (withTime.isEmpty()) return null
        return withTime.sumOf { it.readingMillis } / withTime.size
    }

    private fun compare(newer: Long, older: Long): ReadingDirection {
        val big = maxOf(newer, older).toDouble()
        val small = minOf(newer, older).toDouble()
        if (big == 0.0 || small / big >= SAME_RATIO) return ReadingDirection.STEADY
        return if (newer > older) ReadingDirection.UP else ReadingDirection.DOWN
    }

    private fun amountPhrase(millis: Long): String {
        val minutes = ((millis + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
        return when {
            minutes < 10 -> "A few minutes"
            minutes < 23 -> "A quarter of an hour"
            minutes < 38 -> "Half an hour"
            minutes < 53 -> "Three quarters of an hour"
            minutes < 75 -> "One hour"
            minutes < 105 -> "An hour and a half"
            else -> "${word((minutes + 30) / 60)} hours"
        }
    }

    private fun window(today: Long): LongRange = (today - (WINDOW_DAYS - 1))..today

    private fun word(count: Int, capital: Boolean = true): String {
        val lower = when (count) {
            1 -> "one"
            2 -> "two"
            3 -> "three"
            4 -> "four"
            5 -> "five"
            6 -> "six"
            7 -> "seven"
            8 -> "eight"
            9 -> "nine"
            10 -> "ten"
            11 -> "eleven"
            12 -> "twelve"
            else -> count.toString()
        }
        return if (capital) lower.replaceFirstChar { it.uppercase() } else lower
    }
}

/** One local day inside the open window. Older than that, this object is not kept. */
data class PracticeDay(
    val epochDay: Long,
    val readingMillis: Long = 0L,
    val sat: Boolean = false,
) {
    fun hasAnything(): Boolean = readingMillis > 0L || sat
}

/** The only thing kept once a day's amount has been let go. */
enum class ReadingDirection { UP, DOWN, STEADY }

data class EncouragementRecord(
    val days: List<PracticeDay> = emptyList(),
    val direction: ReadingDirection? = null,
)

/**
 * What Reflections may say. Either sentence is absent when its window is empty. [direction] is
 * absent until a reading day has actually faded, and absent whenever there is no reading sentence
 * to sit under — a new reader is not greeted with a stroke.
 */
data class EncouragementHeader(
    val reading: String? = null,
    val sitting: String? = null,
    val direction: ReadingDirection? = null,
) {
    val visible: Boolean get() = reading != null || sitting != null
}
