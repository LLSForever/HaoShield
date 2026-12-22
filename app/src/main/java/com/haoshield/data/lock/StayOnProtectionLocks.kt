package com.haoshield.data.lock

/**
 * The two ways a person can ask Hǎo Shield to keep them on the protection screen. Both stay off
 * until chosen, so an existing install keeps the quieter session it already had.
 */
data class StayOnProtectionLocks(
    val snapBackIfLeave: Boolean = false,
    val pinScreen: Boolean = false,
) {
    companion object {
        val DEFAULT = StayOnProtectionLocks()

        /** Missing keys are the unused defaults: neither lock is on. */
        fun fromStored(snapBackIfLeave: Boolean?, pinScreen: Boolean?): StayOnProtectionLocks =
            StayOnProtectionLocks(
                snapBackIfLeave = snapBackIfLeave ?: false,
                pinScreen = pinScreen ?: false,
            )
    }
}
