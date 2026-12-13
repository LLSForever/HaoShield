package com.haoshield.ui.home

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A request, from outside the app's screens, to begin protected time as if the glyph on Home had
 * been tapped. The accessibility button raises it; Home answers it once and clears it, so a
 * recreated screen never starts a second session from the same tap.
 */
@Singleton
class ProtectedTimeStartRequests @Inject constructor() {
    private val pending = MutableStateFlow(false)

    val isPending: StateFlow<Boolean> = pending.asStateFlow()

    fun request() {
        pending.value = true
    }

    /** True exactly once per request. */
    fun consume(): Boolean = pending.compareAndSet(expect = true, update = false)
}
