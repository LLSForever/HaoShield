package com.haoshield.domain.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchTest {

    @Test
    fun `a blank query keeps every app`() {
        assertTrue(AppSearch.matches("Calendar", ""))
        assertTrue(AppSearch.matches("Calendar", "   "))
    }

    @Test
    fun `case and accents are ignored`() {
        assertTrue(AppSearch.matches("Café Finder", "cafe"))
        assertTrue(AppSearch.matches("MAPS", "maps"))
    }

    @Test
    fun `every word typed must appear`() {
        assertTrue(AppSearch.matches("Google Maps", "maps goo"))
        assertFalse(AppSearch.matches("Google Maps", "maps mail"))
    }

    @Test
    fun `punctuation reads as a space`() {
        assertTrue(AppSearch.matches("Files by Google", "files-by"))
    }

    @Test
    fun `names that begin with the query come first, then word starts, then the rest`() {
        val apps = listOf("Authenticator", "Google Maps", "Maps.me", "Tomato Timer")
        assertEquals(
            listOf("Maps.me", "Google Maps"),
            AppSearch.rank(apps, "map") { it },
        )
        assertEquals(
            listOf("Tomato Timer", "Authenticator"),
            AppSearch.rank(apps, "t") { it },
        )
    }

    @Test
    fun `alphabetical order is kept within each rank`() {
        val apps = listOf("Mail", "Maps", "Messages")
        assertEquals(listOf("Mail", "Maps", "Messages"), AppSearch.rank(apps, "m") { it })
    }
}
