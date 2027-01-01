package com.haoshield.domain.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherFavouritesTest {

    @Test
    fun `favourites start empty and keep the order they were added`() {
        var keys = emptyList<String>()
        keys = LauncherFavourites.add(keys, "phone")
        keys = LauncherFavourites.add(keys, "maps")
        keys = LauncherFavourites.add(keys, "phone")
        assertEquals(listOf("phone", "maps"), keys)
    }

    @Test
    fun `a favourite can be removed and the rest keep their order`() {
        val keys = LauncherFavourites.remove(listOf("phone", "maps", "camera"), "maps")
        assertEquals(listOf("phone", "camera"), keys)
    }

    @Test
    fun `reordering moves one key and leaves the others in place`() {
        val keys = LauncherFavourites.move(listOf("phone", "maps", "camera"), from = 2, to = 0)
        assertEquals(listOf("camera", "phone", "maps"), keys)
    }

    @Test
    fun `keys that are no longer installed are dropped`() {
        val keys = LauncherFavourites.prune(listOf("phone", "gone", "maps"), setOf("phone", "maps"))
        assertEquals(listOf("phone", "maps"), keys)
    }

    @Test
    fun `encoded favourites round-trip in order`() {
        val keys = listOf("a", "b", "c")
        assertEquals(keys, LauncherFavourites.decode(LauncherFavourites.encode(keys)))
        assertEquals(emptyList<String>(), LauncherFavourites.decode(null))
    }
}
