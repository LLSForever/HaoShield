package com.haoshield.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoshield.data.lock.StayOnProtectionLocks
import com.haoshield.data.service.accessibility.AccessibilityButtonAction
import com.haoshield.domain.model.BlockingMode
import com.haoshield.domain.model.ThemePreference
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.service.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings_preferences",
)

/**
 * Persisted user preferences: which blocking mode is active, and session defaults.
 */
@Singleton
class SettingsPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsStore {
    private val dataStore = context.settingsDataStore

    override fun observeBlockingMode(): Flow<BlockingMode> =
        dataStore.data.map { preferences ->
            when (preferences[Keys.BLOCKING_MODE]) {
                BlockingMode.SHIELD.name -> BlockingMode.SHIELD
                else -> BlockingMode.SOFTWARE
            }
        }

    override suspend fun setBlockingMode(mode: BlockingMode) {
        dataStore.edit { preferences ->
            preferences[Keys.BLOCKING_MODE] = mode.name
        }
    }

    override fun observeAmbientSoundEnabled(): Flow<Boolean> =
        dataStore.data.map { preferences ->
            preferences[Keys.AMBIENT_SOUND] ?: true
        }

    override suspend fun setAmbientSoundEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.AMBIENT_SOUND] = enabled
        }
    }

    override fun observeQuotesEnabled(): Flow<Boolean> =
        dataStore.data.map { preferences ->
            preferences[Keys.QUOTES] ?: true
        }

    override suspend fun setQuotesEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.QUOTES] = enabled
        }
    }

    // --- Strict blocking (root) ---

    override fun observeStrictBlockingEnabled(): Flow<Boolean> =
        dataStore.data.map { preferences ->
            preferences[Keys.STRICT_BLOCKING] ?: false
        }

    suspend fun isStrictBlockingEnabled(): Boolean =
        dataStore.data.first()[Keys.STRICT_BLOCKING] ?: false

    override suspend fun setStrictBlockingEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.STRICT_BLOCKING] = enabled
        }
    }

    /**
     * Whether packages are currently OS-suspended. Persisted so that if the process is killed while
     * a strict session is live, we can still release the suspensions on next launch.
     */
    suspend fun isStrictApplied(): Boolean =
        dataStore.data.first()[Keys.STRICT_APPLIED] ?: false

    suspend fun setStrictApplied(applied: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.STRICT_APPLIED] = applied
        }
    }

    /**
     * The exact packages suspended for the current strict session. Persisted so release unsuspends
     * precisely what was suspended, even if the blocklist was edited mid-session.
     */
    suspend fun getStrictSuspendedPackages(): Set<String> =
        dataStore.data.first()[Keys.STRICT_SUSPENDED].orEmpty()

    suspend fun setStrictSuspendedPackages(packages: Set<String>) {
        dataStore.edit { preferences ->
            preferences[Keys.STRICT_SUSPENDED] = packages
        }
    }

    // --- Appearance ---

    override fun observeThemePreference(): Flow<ThemePreference> =
        dataStore.data.map { preferences -> preferences.readTheme() }

    suspend fun getThemePreference(): ThemePreference =
        dataStore.data.first().readTheme()

    override suspend fun setThemePreference(preference: ThemePreference) {
        dataStore.edit { preferences ->
            preferences[Keys.THEME] = preference.name
        }
    }

    private fun Preferences.readTheme(): ThemePreference = when (this[Keys.THEME]) {
        ThemePreference.LIGHT.name -> ThemePreference.LIGHT
        ThemePreference.DARK.name -> ThemePreference.DARK
        else -> ThemePreference.SYSTEM
    }

    // --- Accessibility button (Android only) ---

    fun observeAccessibilityButtonAction(): Flow<AccessibilityButtonAction> =
        dataStore.data.map { preferences -> preferences.readAccessibilityButtonAction() }

    suspend fun getAccessibilityButtonAction(): AccessibilityButtonAction =
        dataStore.data.first().readAccessibilityButtonAction()

    suspend fun setAccessibilityButtonAction(action: AccessibilityButtonAction) {
        dataStore.edit { preferences -> preferences[Keys.ACCESSIBILITY_BUTTON_ACTION] = action.name }
    }

    private fun Preferences.readAccessibilityButtonAction(): AccessibilityButtonAction =
        when (this[Keys.ACCESSIBILITY_BUTTON_ACTION]) {
            AccessibilityButtonAction.START_PROTECTED_TIME.name ->
                AccessibilityButtonAction.START_PROTECTED_TIME
            else -> AccessibilityButtonAction.OPEN_APP
        }

    // --- Stay on the protection screen (Android only) ---

    fun observeStayOnProtectionLocks(): Flow<StayOnProtectionLocks> =
        dataStore.data.map { preferences -> preferences.readStayOnProtectionLocks() }

    suspend fun getStayOnProtectionLocks(): StayOnProtectionLocks =
        dataStore.data.first().readStayOnProtectionLocks()

    suspend fun setSnapBackIfLeave(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SNAP_BACK_IF_LEAVE] = enabled }
    }

    suspend fun setPinScreen(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.PIN_SCREEN] = enabled }
    }

    // --- Soft block social media (Android only) ---

    fun observeSoftBlockSocialEnabled(): Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[Keys.SOFT_BLOCK_SOCIAL] ?: false }

    suspend fun isSoftBlockSocialEnabled(): Boolean =
        dataStore.data.first()[Keys.SOFT_BLOCK_SOCIAL] ?: false

    suspend fun setSoftBlockSocialEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SOFT_BLOCK_SOCIAL] = enabled }
    }

    private fun Preferences.readStayOnProtectionLocks(): StayOnProtectionLocks =
        StayOnProtectionLocks.fromStored(
            snapBackIfLeave = this[Keys.SNAP_BACK_IF_LEAVE],
            pinScreen = this[Keys.PIN_SCREEN],
        )

    // --- First-run intro ---

    override fun observeHasSeenIntro(): Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[Keys.HAS_SEEN_INTRO] ?: false }

    override suspend fun setHasSeenIntro(seen: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.HAS_SEEN_INTRO] = seen }
    }

    override fun observeWayIn(): Flow<WayIn?> =
        dataStore.data.map { preferences -> WayIn.fromStored(preferences[Keys.WAY_IN]) }

    override suspend fun setWayIn(way: WayIn) {
        dataStore.edit { preferences -> preferences[Keys.WAY_IN] = way.name }
    }

    private object Keys {
        val BLOCKING_MODE = stringPreferencesKey("blocking_mode")
        val THEME = stringPreferencesKey("theme_preference")
        val HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")
        val WAY_IN = stringPreferencesKey("way_in")
        val AMBIENT_SOUND = booleanPreferencesKey("ambient_sound_enabled")
        val QUOTES = booleanPreferencesKey("quotes_enabled")
        val STRICT_BLOCKING = booleanPreferencesKey("strict_blocking_enabled")
        val STRICT_APPLIED = booleanPreferencesKey("strict_blocking_applied")
        val STRICT_SUSPENDED = stringSetPreferencesKey("strict_suspended_packages")
        val ACCESSIBILITY_BUTTON_ACTION = stringPreferencesKey("accessibility_button_action")
        val SNAP_BACK_IF_LEAVE = booleanPreferencesKey("snap_back_if_leave")
        val PIN_SCREEN = booleanPreferencesKey("pin_screen")
        val SOFT_BLOCK_SOCIAL = booleanPreferencesKey("soft_block_social")
    }
}
