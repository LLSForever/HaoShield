package com.haoshield.data.launcher

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.haoshield.HomeLauncherActivity

/**
 * Whether Hǎo Shield offers itself as a home screen, and whether the person has chosen it.
 *
 * Two separate things, on purpose. Offering is ours to switch: the home activity ships disabled,
 * so until the person turns it on in Settings Hǎo Shield does not even appear among the phone's
 * home apps. Choosing is always theirs, made in Android's own screen; this class only opens it.
 */
class HomeScreenRole(context: Context) {

    private val context = context.applicationContext
    private val packageManager = this.context.packageManager
    private val component = ComponentName(this.context, HomeLauncherActivity::class.java)

    /** True when Hǎo Shield is offered as a home app. */
    fun isOffered(): Boolean =
        packageManager.getComponentEnabledSetting(component) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    /**
     * Offers or withdraws the home screen. Withdrawing while it is the chosen home hands Home
     * back to Android, which then uses the phone's other launcher or asks which to use.
     */
    fun setOffered(offered: Boolean) {
        packageManager.setComponentEnabledSetting(
            component,
            if (offered) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }

    /** True when the phone's Home button currently opens Hǎo Shield. */
    fun isChosen(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = context.getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roles.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == context.packageName
    }

    /**
     * Android's own question, "use Hǎo Shield as your home app?", where the phone has it
     * (Android 10 and later); otherwise the phone's home app settings, where the person picks.
     */
    fun chooseIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = context.getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roles.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return homeSettingsIntent()
    }

    /** The phone's own page for choosing the home app, where another launcher can be picked. */
    fun homeSettingsIntent(): Intent = Intent(Settings.ACTION_HOME_SETTINGS)

    /** For the rare phone without a home app page: the phone's settings, from the top. */
    fun fallbackIntent(): Intent = Intent(Settings.ACTION_SETTINGS)
}
