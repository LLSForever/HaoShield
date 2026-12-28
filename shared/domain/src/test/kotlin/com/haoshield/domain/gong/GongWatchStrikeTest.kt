package com.haoshield.domain.gong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GongWatchStrikeTest {

    @Test
    fun `a sitting start names the schedule and the part`() {
        val notice = GongWatchStrikes.notice(
            scheduleName = "Sending righteous thoughts",
            kind = GongRingKind.START,
            segmentIndex = 0,
            segmentCount = 3,
        )
        assertEquals("Sending righteous thoughts", notice.title)
        assertEquals("Part 1 of 3", notice.line)
    }

    @Test
    fun `a part change keeps the schedule name and the new part`() {
        val notice = GongWatchStrikes.notice(
            scheduleName = "Sending righteous thoughts",
            kind = GongRingKind.SEGMENT,
            segmentIndex = 1,
            segmentCount = 3,
        )
        assertEquals("Sending righteous thoughts", notice.title)
        assertEquals("Part 2 of 3", notice.line)
    }

    @Test
    fun `a named part is kept beside the part count`() {
        val notice = GongWatchStrikes.notice(
            scheduleName = "Evening sitting",
            kind = GongRingKind.SEGMENT,
            segmentIndex = 0,
            segmentCount = 2,
            partLabel = "Reading",
        )
        assertEquals("Reading · Part 1 of 2", notice.line)
    }

    @Test
    fun `reminders, endings and lone strikes still have a line`() {
        assertEquals(
            "Begins soon",
            GongWatchStrikes.notice("Gong", GongRingKind.PRE_ALERT, -1, 3).line,
        )
        assertEquals(
            "Finished",
            GongWatchStrikes.notice("Gong", GongRingKind.END, 3, 3).line,
        )
        assertEquals(
            "7:00",
            GongWatchStrikes.notice(
                scheduleName = "My gong",
                kind = GongRingKind.START,
                segmentIndex = 0,
                segmentCount = 0,
                fallbackLine = "7:00",
            ).line,
        )
    }

    @Test
    fun `dispatch stays quiet unless the toggle is on and notices are allowed`() {
        val notice = GongWatchStrikeNotice("Sending righteous thoughts", "Part 1 of 3")
        assertFalse(GongWatchStrikes.shouldPost(enabled = false, notificationsAllowed = true))
        assertFalse(GongWatchStrikes.shouldPost(enabled = true, notificationsAllowed = false))
        assertTrue(GongWatchStrikes.shouldPost(enabled = true, notificationsAllowed = true))

        assertNull(GongWatchStrikes.plan(false, true, GongWatchStrikes.NO_ID, notice))
        assertNull(GongWatchStrikes.plan(true, false, GongWatchStrikes.NO_ID, notice))
        assertNotNull(GongWatchStrikes.plan(true, true, GongWatchStrikes.NO_ID, notice))
    }

    @Test
    fun `each strike gets a fresh id and takes the previous strike away`() {
        val notice = GongWatchStrikeNotice("Sending righteous thoughts", "Part 1 of 3")
        val first = GongWatchStrikes.plan(true, true, GongWatchStrikes.NO_ID, notice)!!
        assertEquals(GongWatchStrikes.FIRST_ID, first.notificationId)
        assertNull(first.cancelId)
        assertEquals("Sending righteous thoughts", first.title)
        assertEquals("Part 1 of 3", first.line)

        val second = GongWatchStrikes.plan(true, true, first.notificationId, notice)!!
        assertEquals(first.notificationId + 1, second.notificationId)
        assertEquals(first.notificationId, second.cancelId)

        var last = GongWatchStrikes.LAST_ID
        val wrapped = GongWatchStrikes.plan(true, true, last, notice)!!
        assertEquals(GongWatchStrikes.FIRST_ID, wrapped.notificationId)
        assertEquals(last, wrapped.cancelId)
    }
}
