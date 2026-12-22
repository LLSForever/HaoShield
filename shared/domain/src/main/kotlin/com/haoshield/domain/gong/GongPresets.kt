package com.haoshield.domain.gong

/**
 * Ready-made schedules. A preset is only a starting point: once added it is an ordinary schedule
 * the person can rename, retime or take apart.
 *
 * No words of any practice are kept here — only times, lengths and plain names — so the
 * repository holds nothing that isn't the project's own.
 */
object GongPresets {

    const val SENDING_RIGHTEOUS_THOUGHTS = "falun-dafa-srt"
    const val SINGLE_DAILY = "single-daily"

    /** The clock the global sending-righteous-thoughts times are kept on. */
    const val BEIJING = "Asia/Shanghai"

    val all: List<GongPreset> = listOf(
        GongPreset(
            id = SENDING_RIGHTEOUS_THOUGHTS,
            title = "Sending righteous thoughts",
            description = "Falun Dafa's four daily global times, held to Beijing time so they " +
                "fall at the same moment wherever you are. Fifteen minutes in three parts of " +
                "five, with a gong at each change.",
        ) { id ->
            GongSchedule(
                id = id,
                name = "Sending righteous thoughts",
                // Added switched off: a gong at 1:55 in the morning should be a choice, not a
                // surprise on the first night.
                enabled = false,
                basis = GongTimeBasis.Zone(BEIJING),
                // 5:55, 11:55, 17:55 and 23:55 in Beijing — in Brisbane, 7:55 am, 1:55 pm,
                // 7:55 pm and 1:55 am.
                times = listOf(
                    GongTime(id = "t0555", hour = 5, minute = 55),
                    GongTime(id = "t1155", hour = 11, minute = 55),
                    GongTime(id = "t1755", hour = 17, minute = 55),
                    GongTime(id = "t2355", hour = 23, minute = 55),
                ),
                segments = listOf(
                    GongSegment(minutes = 5, label = "First five minutes"),
                    GongSegment(minutes = 5, label = "Second five minutes"),
                    GongSegment(minutes = 5, label = "Third five minutes"),
                ),
                gongAtStart = true,
                gongBetweenSegments = true,
                gongAtEnd = true,
                // A reminder five minutes ahead, in the singing bowl so it is never taken for
                // the temple gong that opens the first five minutes.
                preAlertMinutes = 5,
                sound = GongSound.TEMPLE,
                preAlertSound = GongSound.BOWL,
                ringWhenSilent = true,
                presetId = SENDING_RIGHTEOUS_THOUGHTS,
            )
        },
        GongPreset(
            id = SINGLE_DAILY,
            title = "A single daily gong",
            description = "One strike at a time you choose, on your phone's own clock. " +
                "A plain beginning for a practice of your own.",
        ) { id ->
            GongSchedule(
                id = id,
                name = "Daily gong",
                enabled = true,
                basis = GongTimeBasis.Local,
                times = listOf(GongTime(id = "t0700", hour = 7, minute = 0)),
                segments = emptyList(),
                sound = GongSound.BOWL,
                ringWhenSilent = false,
                presetId = SINGLE_DAILY,
            )
        },
    )

    /** The presets put in the list the first time someone opens the gong. */
    val seededOnFirstRun: List<String> = listOf(SENDING_RIGHTEOUS_THOUGHTS)

    fun byId(id: String): GongPreset? = all.firstOrNull { it.id == id }

    /**
     * The first-run schedules, each with the preset's own id. A stable id means a second seeding
     * replaces the same row rather than writing a twin beside it.
     */
    fun seededSchedules(): List<GongSchedule> =
        seededOnFirstRun.mapNotNull { id -> byId(id)?.create(id) }
}

class GongPreset(
    val id: String,
    val title: String,
    val description: String,
    private val build: (scheduleId: String) -> GongSchedule,
) {
    fun create(scheduleId: String): GongSchedule = build(scheduleId)
}
