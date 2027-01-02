package com.haoshield.domain.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class FanPanelLabelTest {

    @Test
    fun `short names stay whole and longer names shorten`() {
        assertEquals("GMAIL", FanPanelLabel.of("Gmail"))
        assertEquals("PS", FanPanelLabel.of("Play Store"))
        assertEquals("GJB", FanPanelLabel.of("Gan Jing Browser"))
        assertEquals(
            "GJB",
            FanGeometry.lettersRimToHub(FanPanelLabel.of("Gan Jing Browser"), panel = 5, panels = 7),
        )
        assertEquals("INSTAG", FanPanelLabel.of("Instagram"))
        assertEquals("MESSAGES", FanPanelLabel.of("Messages"))
    }
}
