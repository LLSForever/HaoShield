package com.haoshield.domain.model

/**
 * How a person uses the app, chosen once at the door and changeable later in Settings.
 *
 * The word "branch" stays in the spec. The app speaks in the sentences on the choice itself.
 *
 * [PRACTISE] is the books, the exercises and the gong, along with protected time.
 * [QUIET] is protected time and reflections, and nothing to practise.
 * [LEARN] is that same attention app, after a short explanation of what Falun Dafa is.
 *
 * An install that already finished the introduction before this choice existed resolves to
 * [PRACTISE]: that is the app they have, and they are not asked again.
 */
enum class WayIn {
    PRACTISE,
    QUIET,
    LEARN,
    ;

    /** Read, Practise and the gong. The other two paths leave these closed. */
    val opensPractice: Boolean get() = this == PRACTISE

    companion object {
        fun fromStored(name: String?): WayIn? =
            entries.firstOrNull { it.name == name }

        /**
         * The path in force.
         *
         * A stored choice wins. A missing value on an install that has already seen the
         * introduction is the practice path. Before that, a missing value means the choice has
         * not been made, and nothing may be assumed — a silent default would decide, for a
         * stranger, whether the books appear.
         */
        fun resolve(stored: WayIn?, hasSeenIntro: Boolean): WayIn? =
            stored ?: if (hasSeenIntro) PRACTISE else null
    }
}
