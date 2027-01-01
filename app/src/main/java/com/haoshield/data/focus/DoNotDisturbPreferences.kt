package com.haoshield.data.focus

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.focusDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "focus_preferences",
)

/**
 * Whether protected time should turn on Do Not Disturb, and the bookkeeping that lets the app
 * turn off exactly what it turned on. Kept apart from the main settings because only Android
 * has a Do Not Disturb to speak of.
 */
@Singleton
class DoNotDisturbPreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dataStore = context.focusDataStore

    /** Off until you choose it: it needs a permission, and it silences your whole phone. */
    fun observeEnabled(): Flow<Boolean> = dataStore.data.map { it[Keys.ENABLED] ?: false }

    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.ENABLED] = enabled }
    }

    /** The id Android gave the app's own Do Not Disturb rule, on Android 10 and later. */
    suspend fun ruleId(): String? = dataStore.data.first()[Keys.RULE_ID]

    suspend fun setRuleId(id: String) {
        dataStore.edit { it[Keys.RULE_ID] = id }
    }

    /** On older Android, whether the app itself switched Do Not Disturb on for this session. */
    suspend fun isLegacyApplied(): Boolean = dataStore.data.first()[Keys.LEGACY_APPLIED] ?: false

    suspend fun setLegacyApplied(applied: Boolean) {
        dataStore.edit { it[Keys.LEGACY_APPLIED] = applied }
    }

    suspend fun saveLegacyState(filter: Int, categories: Int, callSenders: Int, messageSenders: Int, effects: Int) {
        dataStore.edit {
            it[Keys.LEGACY_FILTER] = filter
            it[Keys.LEGACY_CATEGORIES] = categories
            it[Keys.LEGACY_CALLS] = callSenders
            it[Keys.LEGACY_MESSAGES] = messageSenders
            it[Keys.LEGACY_EFFECTS] = effects
        }
    }

    suspend fun legacyFilter(): Int? = dataStore.data.first()[Keys.LEGACY_FILTER]

    suspend fun legacyCategories(): Int = dataStore.data.first()[Keys.LEGACY_CATEGORIES] ?: 0

    suspend fun legacyCalls(): Int = dataStore.data.first()[Keys.LEGACY_CALLS] ?: 0

    suspend fun legacyMessages(): Int = dataStore.data.first()[Keys.LEGACY_MESSAGES] ?: 0

    suspend fun legacyEffects(): Int = dataStore.data.first()[Keys.LEGACY_EFFECTS] ?: 0

    private object Keys {
        val ENABLED = booleanPreferencesKey("do_not_disturb_enabled")
        val RULE_ID = stringPreferencesKey("do_not_disturb_rule_id")
        val LEGACY_APPLIED = booleanPreferencesKey("do_not_disturb_legacy_applied")
        val LEGACY_FILTER = intPreferencesKey("do_not_disturb_legacy_filter")
        val LEGACY_CATEGORIES = intPreferencesKey("do_not_disturb_legacy_categories")
        val LEGACY_CALLS = intPreferencesKey("do_not_disturb_legacy_calls")
        val LEGACY_MESSAGES = intPreferencesKey("do_not_disturb_legacy_messages")
        val LEGACY_EFFECTS = intPreferencesKey("do_not_disturb_legacy_effects")
    }
}
