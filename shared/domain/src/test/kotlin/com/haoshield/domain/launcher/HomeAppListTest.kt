package com.haoshield.domain.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAppListTest {

    private data class App(val label: String, val packageName: String)

    private val apps = listOf(
        App("Calendar", "cal"),
        App("Maps", "maps"),
        App("Messages", "sms"),
        App("Photos", "photos"),
    )

    private fun arrange(
        query: String = "",
        protected: Boolean = true,
        restedOpen: Boolean = false,
        blocked: Set<String> = setOf("maps", "photos"),
    ) = HomeAppList.arrange(
        apps = apps,
        query = query,
        blocked = blocked,
        protected = protected,
        restedOpen = restedOpen,
        packageName = { it.packageName },
        label = { it.label },
    )

    @Test
    fun `outside protected time the list is unchanged`() {
        val arranged = arrange(protected = false)
        assertEquals(listOf("Calendar", "Maps", "Messages", "Photos"), arranged.shown.map { it.label })
        assertTrue(arranged.rested.isEmpty())
        assertFalse(arranged.someAreResting)
    }

    @Test
    fun `rested apps leave the ordinary list and wait under the line`() {
        val arranged = arrange()
        assertEquals(listOf("Calendar", "Messages"), arranged.shown.map { it.label })
        assertEquals(listOf("Maps", "Photos"), arranged.rested.map { it.label })
        assertFalse(arranged.someAreResting)
    }

    @Test
    fun `search does not surface a rested app while the line is closed`() {
        val arranged = arrange(query = "map")
        assertTrue(arranged.shown.isEmpty())
        assertTrue(arranged.rested.isEmpty())
        assertTrue(arranged.someAreResting)
    }

    @Test
    fun `a search that matches nothing at all does not blame the session`() {
        val arranged = arrange(query = "zzzz")
        assertTrue(arranged.shown.isEmpty())
        assertFalse(arranged.someAreResting)
    }

    @Test
    fun `an open line can be searched, and an ordinary match stays in view`() {
        val open = arrange(query = "map", restedOpen = true)
        assertEquals(listOf("Maps"), open.rested.map { it.label })
        assertTrue(open.shown.isEmpty())
        assertFalse(open.someAreResting)

        val both = arrange(query = "m", restedOpen = true)
        assertEquals(listOf("Messages"), both.shown.map { it.label })
        assertEquals(listOf("Maps"), both.rested.map { it.label })
    }
}
