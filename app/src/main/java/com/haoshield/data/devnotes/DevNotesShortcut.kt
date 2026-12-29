package com.haoshield.data.devnotes

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.haoshield.MainActivity
import com.haoshield.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A launcher shortcut that exists only while Dev notes is enabled on this device. Ordinary
 * installs never see it, because nothing is published until the owner unlocks the feature.
 */
@Singleton
class DevNotesShortcut @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun sync(enabled: Boolean) {
        if (!enabled) {
            ShortcutManagerCompat.removeAllDynamicShortcuts(context)
            return
        }
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra(MainActivity.EXTRA_DEV_NOTE, true)
        val shortcut = ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
            .setShortLabel(context.getString(R.string.dev_notes_shortcut_short))
            .setLongLabel(context.getString(R.string.dev_notes_shortcut_long))
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
        ShortcutManagerCompat.setDynamicShortcuts(context, listOf(shortcut))
    }

    private companion object {
        const val SHORTCUT_ID = "dev_notes"
    }
}
