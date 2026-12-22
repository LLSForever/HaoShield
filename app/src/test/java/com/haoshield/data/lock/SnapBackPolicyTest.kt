package com.haoshield.data.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapBackPolicyTest {

    @Test
    fun `an inactive session never snaps back`() {
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(sessionActive = false, foregroundPackage = OTHER_APP),
            ),
        )
    }

    @Test
    fun `snap back stays quiet until it is turned on`() {
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(snapBackEnabled = false, foregroundPackage = OTHER_APP),
            ),
        )
    }

    @Test
    fun `Hao Shield's own package is allowed`() {
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(foregroundPackage = OWN_PACKAGE),
            ),
        )
    }

    @Test
    fun `the keyboard over Hao Shield is allowed`() {
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = "com.google.android.inputmethod.latin",
                    inputMethodPackage = "com.google.android.inputmethod.latin",
                ),
            ),
        )
    }

    @Test
    fun `dialer and emergency packages are allowed`() {
        listOf(
            "com.google.android.dialer",
            "com.android.dialer",
            "com.android.incallui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.samsung.android.incallui",
            "com.android.emergency",
            "com.example.oem.dialer",
        ).forEach { packageName ->
            assertFalse(
                packageName,
                SnapBackPolicy.shouldSnapBack(activeLeave().copy(foregroundPackage = packageName)),
            )
        }
    }

    @Test
    fun `the default dialer role is allowed even under an unfamiliar package`() {
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = "com.oem.phoneapp",
                    defaultDialerPackage = "com.oem.phoneapp",
                ),
            ),
        )
    }

    @Test
    fun `another app triggers snap-back`() {
        assertTrue(
            SnapBackPolicy.shouldSnapBack(activeLeave().copy(foregroundPackage = OTHER_APP)),
        )
    }

    @Test
    fun `the launcher triggers snap-back`() {
        assertTrue(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(foregroundPackage = "com.google.android.apps.nexuslauncher"),
            ),
        )
    }

    @Test
    fun `recents in System UI triggers snap-back`() {
        assertTrue(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = "com.android.systemui",
                    foregroundClassName = "com.android.systemui.recents.RecentsActivity",
                ),
            ),
        )
    }

    @Test
    fun `the lock screen is respected`() {
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = OTHER_APP,
                    keyguardLocked = true,
                ),
            ),
        )
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = "com.android.systemui",
                    screenInteractive = false,
                ),
            ),
        )
    }

    @Test
    fun `the pinning confirmation is respected`() {
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = "com.android.systemui",
                    foregroundClassName = "com.android.systemui.screenpinning.ScreenPinningRequest",
                    pinPromptOutstanding = true,
                ),
            ),
        )
    }

    @Test
    fun `permission and NFC dialogs are allowed`() {
        listOf(
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.nfc",
        ).forEach { packageName ->
            assertFalse(
                packageName,
                SnapBackPolicy.shouldSnapBack(activeLeave().copy(foregroundPackage = packageName)),
            )
        }
    }

    @Test
    fun `the notification shade is not treated as leaving`() {
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = "com.android.systemui",
                    foregroundClassName = "com.android.systemui.statusbar.phone.NotificationShadeWindowView",
                ),
            ),
        )
    }

    @Test
    fun `a second snap-back waits out the debounce`() {
        val now = 10_000L
        assertFalse(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = OTHER_APP,
                    nowMillis = now,
                    lastSnapBackAtMillis = now - 100L,
                ),
            ),
        )
        assertTrue(
            SnapBackPolicy.shouldSnapBack(
                activeLeave().copy(
                    foregroundPackage = OTHER_APP,
                    nowMillis = now,
                    lastSnapBackAtMillis = now - SnapBackPolicy.DEBOUNCE_MILLIS,
                ),
            ),
        )
    }

    private fun activeLeave() = SnapBackState(
        sessionActive = true,
        snapBackEnabled = true,
        foregroundPackage = OTHER_APP,
        ownPackage = OWN_PACKAGE,
        screenInteractive = true,
        keyguardLocked = false,
    )

    private companion object {
        const val OWN_PACKAGE = "com.haoshield"
        const val OTHER_APP = "com.example.chat"
    }
}
