package com.haoshield.data.gong

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether the Gong page is in front, and whether any Hao Shield activity is resumed.
 * The alarm receiver reads this at the strike; the Gong page keeps it current while it is open.
 */
@Singleton
class GongPresence @Inject constructor() {

    @Volatile
    var pageVisible: Boolean = false

    @Volatile
    private var resumedActivities: Int = 0

    val appResumed: Boolean get() = resumedActivities > 0

    fun onActivityResumed() {
        resumedActivities += 1
    }

    fun onActivityPaused() {
        resumedActivities = (resumedActivities - 1).coerceAtLeast(0)
    }
}
