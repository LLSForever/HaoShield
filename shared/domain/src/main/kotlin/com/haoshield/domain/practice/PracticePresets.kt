package com.haoshield.domain.practice

/**
 * Ready-made routines. Like the gong timer's presets, a preset is only a starting point: once
 * added it is an ordinary routine the person can rename, reorder or take apart.
 *
 * No recording is kept in this repository. A preset holds names, lengths and the addresses the
 * practice's own site publishes its recordings at; the phone fetches them from there and keeps a
 * private copy for playing offline.
 */
object PracticePresets {

    const val FALUN_DAFA_EXERCISES = "falun-dafa-exercises"
    const val FALUN_DAFA_STANDING = "falun-dafa-standing"
    const val FALUN_DAFA_MEDITATION = "falun-dafa-meditation"
    const val QUIET_SITTING = "quiet-sitting"

    /**
     * The exercise music as en.falundafa.org lists it (checked 13 December 2026): one MP3 for each
     * exercise, 320 kbps, with the lengths the site gives.
     */
    private const val EXERCISE_MEDIA = "https://media.falundafa.org/media1/media/dafa/exercise/320k"

    private data class Exercise(val number: Int, val name: String, val minutes: Int)

    private val exercises = listOf(
        Exercise(1, "Buddha Showing a Thousand Hands", 9),
        Exercise(2, "Falun Standing Stance", 30),
        Exercise(3, "Penetrating the Two Cosmic Extremes", 9),
        Exercise(4, "Falun Heavenly Circuit", 12),
        Exercise(5, "Strengthening Divine Powers", 60),
    )

    private fun exerciseStep(e: Exercise) = PracticeStep(
        id = "exercise-${e.number}",
        label = "Exercise ${e.number} · ${e.name}",
        minutes = e.minutes,
        audio = PracticeAudio.Link("$EXERCISE_MEDIA/exercise_0${e.number}.mp3"),
    )

    val all: List<PracticePreset> = listOf(
        PracticePreset(
            id = FALUN_DAFA_EXERCISES,
            title = "The five exercises",
            description = "Falun Dafa's five exercises in order, about two hours, with the " +
                "exercise music from falundafa.org.",
        ) { id ->
            PracticeRoutine(
                id = id,
                name = "The five exercises",
                steps = exercises.map(::exerciseStep),
                presetId = FALUN_DAFA_EXERCISES,
            )
        },
        PracticePreset(
            id = FALUN_DAFA_STANDING,
            title = "The four standing exercises",
            description = "Exercises one to four, about an hour, with the exercise music " +
                "from falundafa.org.",
        ) { id ->
            PracticeRoutine(
                id = id,
                name = "Standing exercises",
                steps = exercises.take(4).map(::exerciseStep),
                presetId = FALUN_DAFA_STANDING,
            )
        },
        PracticePreset(
            id = FALUN_DAFA_MEDITATION,
            title = "The sitting meditation",
            description = "The fifth exercise on its own, an hour, with the exercise music " +
                "from falundafa.org.",
        ) { id ->
            PracticeRoutine(
                id = id,
                name = "Sitting meditation",
                steps = listOf(exerciseStep(exercises[4])),
                presetId = FALUN_DAFA_MEDITATION,
            )
        },
        PracticePreset(
            id = QUIET_SITTING,
            title = "A quiet sitting",
            description = "Twenty minutes of silence under protected time. A plain beginning " +
                "for a practice of your own: add your own recordings or a guide.",
        ) { id ->
            PracticeRoutine(
                id = id,
                name = "Quiet sitting",
                steps = listOf(
                    PracticeStep(id = "sitting", label = "Sitting", minutes = 20, audio = PracticeAudio.Silence),
                ),
                presetId = QUIET_SITTING,
            )
        },
    )

    /** The presets put in the list the first time someone opens Practise. */
    val seededOnFirstRun: List<String> = listOf(FALUN_DAFA_EXERCISES)

    fun byId(id: String): PracticePreset? = all.firstOrNull { it.id == id }
}

/** Shaped like the gong timer's preset, so the app has one idea of what a preset is. */
class PracticePreset(
    val id: String,
    val title: String,
    val description: String,
    private val build: (routineId: String) -> PracticeRoutine,
) {
    fun create(routineId: String): PracticeRoutine = build(routineId)
}
