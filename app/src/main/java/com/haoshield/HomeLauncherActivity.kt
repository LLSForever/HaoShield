package com.haoshield

import dagger.hilt.android.AndroidEntryPoint

/**
 * Hǎo Shield standing in as the phone's home screen. It is switched off in the manifest and stays
 * invisible to Android's list of home apps until the person turns it on in Settings, and the
 * person then confirms the choice in Android's own screen (see HomeScreenRole). Turning it off, or
 * uninstalling the app, gives the phone back its usual launcher.
 *
 * It is the same app as [MainActivity] in a task of its own: Home opens on the 好 glyph and the
 * temple, with the app list one step away, and the Home button always comes back to it.
 */
@AndroidEntryPoint
class HomeLauncherActivity : HaoShieldActivity() {
    override val isHomeScreen: Boolean = true
}
