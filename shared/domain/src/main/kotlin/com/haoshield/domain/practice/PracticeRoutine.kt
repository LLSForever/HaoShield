package com.haoshield.domain.practice

/**
 * A practice someone sits down to do: a run of steps, each with its own sound or silence, kept
 * under protected time with the phone quietened.
 *
 * It is the gong timer's idea turned the other way round. A gong schedule is *when* to practise,
 * with timed segments that follow; a routine is *what* happens once you begin, step by step. A
 * [PracticeStep] is a gong segment with a sound attached: a label, a length, and where its audio
 * comes from. As with the gong, nothing here belongs to one tradition. The Falun Dafa exercises in
 * [PracticePresets] are one routine built from these parts; anyone can build another for their
 * own practice, with a recording on the phone or a link of their own.
 */
data class PracticeRoutine(
    val id: String,
    val name: String,
    val steps: List<PracticeStep>,
    /** Begin protected time when the practice begins, if none is running already. */
    val protectTime: Boolean = true,
    /** Turn on Do Not Disturb for as long as the practice runs, then put it back. */
    val quietPhone: Boolean = true,
    /** The preset this routine was made from, if any, so the list can say so. */
    val presetId: String? = null,
) {
    /** The expected length, from each step's stated minutes. A recording's real length may differ. */
    val totalMinutes: Int get() = steps.sumOf { it.minutes }

    /** Every link the routine plays from, for keeping it on the phone and for the network check. */
    val links: List<String> get() = steps.mapNotNull { (it.audio as? PracticeAudio.Link)?.url }

    /** The same routine with every field held inside the bounds the editor and player assume. */
    fun sanitised(): PracticeRoutine = copy(
        name = cleanText(name).take(MAX_NAME_LENGTH),
        steps = steps.take(MAX_STEPS).map { it.sanitised() }.distinctBy { it.id },
    )

    companion object {
        const val MAX_NAME_LENGTH = 60
        const val MAX_STEPS = 20
        const val MAX_STEP_MINUTES = 180
        const val MAX_LABEL_LENGTH = 80
        const val MAX_LINK_LENGTH = 2_000
    }
}

/** One stretch of a practice: what it is called, about how long it lasts, and what plays. */
data class PracticeStep(
    val id: String,
    val label: String,
    /**
     * How long the step lasts. For [PracticeAudio.Silence] this is the length of the quiet; for a
     * recording it is what the list shows before the recording has been opened, and the recording
     * itself decides when the step ends.
     */
    val minutes: Int,
    val audio: PracticeAudio,
) {
    fun sanitised(): PracticeStep = copy(
        label = cleanText(label).take(PracticeRoutine.MAX_LABEL_LENGTH),
        minutes = minutes.coerceIn(1, PracticeRoutine.MAX_STEP_MINUTES),
        audio = when (audio) {
            is PracticeAudio.Link -> audio.copy(url = audio.url.trim().take(PracticeRoutine.MAX_LINK_LENGTH))
            is PracticeAudio.DeviceFile -> audio.copy(
                displayName = cleanText(audio.displayName).take(PracticeRoutine.MAX_LABEL_LENGTH),
            )
            PracticeAudio.Silence -> audio
        },
    )
}

/** Where a step's sound comes from. */
sealed interface PracticeAudio {
    /** No recording: a quiet stretch of the step's length, for a sitting kept in silence. */
    data object Silence : PracticeAudio

    /**
     * A recording at an https address, played inside the app and kept on the phone once played or
     * saved. A preset's links point at the practice's own site; a person can add a link of their own.
     */
    data class Link(val url: String) : PracticeAudio

    /** A recording the person chose from their own phone. [uri] is the system's handle to it. */
    data class DeviceFile(val uri: String, val displayName: String) : PracticeAudio
}

/** Names and labels are shown on one line and stored between separators, so keep them plain. */
internal fun cleanText(text: String): String = text.filterNot { it.isISOControl() }.trim()
