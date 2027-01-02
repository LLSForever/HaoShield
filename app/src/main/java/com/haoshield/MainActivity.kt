package com.haoshield

import dagger.hilt.android.AndroidEntryPoint

/** The app as anyone opens it, from their launcher's icon. Everything it does is in [HaoShieldActivity]. */
@AndroidEntryPoint
class MainActivity : HaoShieldActivity() {

    companion object {
        const val EXTRA_UNBLOCK_PACKAGE = "com.haoshield.extra.UNBLOCK_PACKAGE"
        const val EXTRA_OPEN_SESSION = "com.haoshield.extra.OPEN_SESSION"
        const val EXTRA_START_PROTECTED_TIME = "com.haoshield.extra.START_PROTECTED_TIME"
        const val EXTRA_OPEN_PRACTICE = "com.haoshield.extra.OPEN_PRACTICE"
        const val EXTRA_OPEN_GONG = "com.haoshield.extra.OPEN_GONG"
        const val EXTRA_DEV_NOTE = "com.haoshield.extra.DEV_NOTE"
    }
}
