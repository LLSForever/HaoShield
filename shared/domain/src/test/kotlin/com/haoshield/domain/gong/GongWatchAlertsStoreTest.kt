package com.haoshield.domain.gong

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GongWatchAlertsStoreTest {

    @Test
    fun `watch alerts start off and keep a later choice`() = runTest {
        val store = InMemoryGongWatchAlertsStore()
        assertFalse(store.watchAlerts())
        assertFalse(store.observeWatchAlerts().first())

        store.setWatchAlerts(true)
        assertTrue(store.watchAlerts())
        assertTrue(store.observeWatchAlerts().first())

        store.setWatchAlerts(false)
        assertFalse(store.watchAlerts())
    }
}

private class InMemoryGongWatchAlertsStore : GongWatchAlertsStore {
    private val enabled = MutableStateFlow(false)

    override fun observeWatchAlerts(): Flow<Boolean> = enabled

    override suspend fun watchAlerts(): Boolean = enabled.value

    override suspend fun setWatchAlerts(enabled: Boolean) {
        this.enabled.value = enabled
    }
}
