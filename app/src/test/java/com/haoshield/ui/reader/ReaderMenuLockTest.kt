package com.haoshield.ui.reader

import com.haoshield.domain.reader.ReaderLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderMenuLockTest {

    @Test
    fun `a tap turns the menu on and off while unlocked`() {
        val shown = ReaderMenuChrome().tap()
        assertTrue(shown.menuVisible)
        assertFalse(shown.locked)

        val hidden = shown.tap()
        assertFalse(hidden.menuVisible)
        assertFalse(hidden.locked)
    }

    @Test
    fun `a tap does nothing while the menu is locked`() {
        val locked = ReaderMenuChrome().hold()
        assertTrue(locked.locked)
        assertFalse(locked.menuVisible)

        val afterTap = locked.tap()
        assertEquals(locked, afterTap)
        assertFalse(afterTap.menuVisible)
    }

    @Test
    fun `holding locks the menu and puts it away`() {
        val open = ReaderMenuChrome(menuVisible = true)
        val locked = open.hold()
        assertTrue(locked.locked)
        assertFalse(locked.menuVisible)
    }

    @Test
    fun `holding again unlocks and leaves the menu away`() {
        val unlocked = ReaderMenuChrome().hold().hold()
        assertFalse(unlocked.locked)
        assertFalse(unlocked.menuVisible)

        val shown = unlocked.tap()
        assertTrue(shown.menuVisible)
    }

    @Test
    fun `hiding the menu does not change the lock`() {
        val lockedOpen = ReaderMenuChrome(menuVisible = true, locked = true)
        val hidden = lockedOpen.hideMenu()
        assertTrue(hidden.locked)
        assertFalse(hidden.menuVisible)
    }

    @Test
    fun `a short still press is a tap`() {
        assertEquals(
            ReaderPointerOutcome.TAP,
            classifyReaderPointer(
                durationMs = 120,
                movedBeyondSlop = false,
                consumedByChild = false,
                released = true,
            ),
        )
    }

    @Test
    fun `a still press that lasts the hold is a lock`() {
        assertEquals(
            ReaderPointerOutcome.HOLD,
            classifyReaderPointer(
                durationMs = ReaderMenuChrome.HOLD_MS,
                movedBeyondSlop = false,
                consumedByChild = false,
                released = false,
            ),
        )
        assertEquals(
            ReaderPointerOutcome.HOLD,
            classifyReaderPointer(
                durationMs = ReaderMenuChrome.HOLD_MS + 40,
                movedBeyondSlop = false,
                consumedByChild = false,
                released = true,
            ),
        )
    }

    @Test
    fun `scrolling or a chapter turn cancels the press`() {
        assertEquals(
            ReaderPointerOutcome.CANCEL,
            classifyReaderPointer(
                durationMs = 200,
                movedBeyondSlop = true,
                consumedByChild = false,
                released = false,
            ),
        )
        assertEquals(
            ReaderPointerOutcome.CANCEL,
            classifyReaderPointer(
                durationMs = ReaderMenuChrome.HOLD_MS,
                movedBeyondSlop = false,
                consumedByChild = true,
                released = false,
            ),
        )
    }

    @Test
    fun `hold progress runs from empty to full`() {
        assertEquals(0f, readerHoldProgress(0), 0.0001f)
        assertEquals(0.5f, readerHoldProgress(ReaderMenuChrome.HOLD_MS / 2), 0.0001f)
        assertEquals(1f, readerHoldProgress(ReaderMenuChrome.HOLD_MS), 0.0001f)
        assertEquals(1f, readerHoldProgress(ReaderMenuChrome.HOLD_MS + 200), 0.0001f)
    }

    @Test
    fun `lock cues follow the book's language`() {
        assertEquals("Menu locked", readerMenuLockCue(locked = true, ReaderLanguage.ENGLISH))
        assertEquals("Menu unlocked", readerMenuLockCue(locked = false, ReaderLanguage.ENGLISH))
        assertEquals("菜单已锁定", readerMenuLockCue(locked = true, ReaderLanguage.CHINESE_SIMPLIFIED))
        assertEquals("菜单已解锁", readerMenuLockCue(locked = false, ReaderLanguage.CHINESE_SIMPLIFIED))
    }
}
