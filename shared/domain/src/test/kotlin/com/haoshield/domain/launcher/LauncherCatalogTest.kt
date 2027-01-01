package com.haoshield.domain.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherCatalogTest {

    private data class App(val key: String, val label: String)

    private val apps = listOf(
        App("cal", "Calendar"),
        App("cam", "Camera"),
        App("mail", "Mail"),
        App("maps", "Maps"),
        App("msg", "Messages"),
        App("phone", "Phone"),
    )

    @Test
    fun `favourites keep their order and the rest stay alphabetical`() {
        val fav = LauncherCatalog.favourites(apps, listOf("phone", "maps"), emptySet()) { it.key }
        val others = LauncherCatalog.others(apps, listOf("phone", "maps"), emptySet(), { it.key }, { it.label })
        assertEquals(listOf("Phone", "Maps"), fav.map { it.label })
        assertEquals(listOf("Calendar", "Camera", "Mail", "Messages"), others.map { it.label })
    }

    @Test
    fun `hidden apps leave every list`() {
        val fav = LauncherCatalog.favourites(apps, listOf("phone", "maps"), setOf("maps")) { it.key }
        val others = LauncherCatalog.others(apps, listOf("phone"), setOf("mail"), { it.key }, { it.label })
        assertEquals(listOf("Phone"), fav.map { it.label })
        assertTrue(others.none { it.label == "Mail" })
    }

    @Test
    fun `search shows only matching apps, favourites first`() {
        val results = LauncherCatalog.search(
            apps = apps,
            query = "ma",
            favouriteKeys = listOf("maps", "msg", "phone"),
            hidden = emptySet(),
            key = { it.key },
            label = { it.label },
        )
        assertEquals(listOf("Maps"), results.favourites.map { it.label })
        assertEquals(listOf("Mail"), results.others.map { it.label })
        assertTrue(results.favourites.none { it.label == "Phone" || it.label == "Messages" })
        assertTrue((results.favourites + results.others).all { AppSearch.matches(it.label, "ma") })
    }

    @Test
    fun `a blank search is not a result list`() {
        val results = LauncherCatalog.search(apps, "  ", listOf("phone"), emptySet(), { it.key }, { it.label })
        assertTrue(results.isEmpty)
    }

    @Test
    fun `a letter jump lands on the first other app with that letter`() {
        val others = LauncherCatalog.others(apps, listOf("maps"), emptySet(), { it.key }, { it.label })
        assertEquals(2, LauncherCatalog.indexForLetter(others, 'M', { it.label }))
        assertEquals("Mail", others[2].label)
    }
}
