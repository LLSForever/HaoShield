package com.haoshield.data.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "update_preferences",
)

/**
 * The updater's few notes to itself: whether to look on opening, when it last looked, the newest
 * build it saw, and a build you set aside with "Not now". All about this phone's copy of the app,
 * so none of it goes into a backup.
 */
@Singleton
class UpdatePreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dataStore = context.updateDataStore

    /** On unless turned off: the reason a test build has an updater at all. */
    fun observeAutoCheck(): Flow<Boolean> = dataStore.data.map { it[Keys.AUTO_CHECK] ?: true }

    suspend fun autoCheck(): Boolean = observeAutoCheck().first()

    suspend fun setAutoCheck(on: Boolean) {
        dataStore.edit { it[Keys.AUTO_CHECK] = on }
    }

    suspend fun lastCheckedMillis(): Long? = dataStore.data.first()[Keys.LAST_CHECKED]

    /** Records a look and what it found, as the raw build-info text. */
    suspend fun recordCheck(atMillis: Long, buildInfo: String) {
        dataStore.edit {
            it[Keys.LAST_CHECKED] = atMillis
            it[Keys.LAST_BUILD_INFO] = buildInfo
        }
    }

    suspend fun lastBuildInfo(): String? = dataStore.data.first()[Keys.LAST_BUILD_INFO]

    fun observeSetAside(): Flow<Long?> = dataStore.data.map { it[Keys.SET_ASIDE] }

    suspend fun setAside(versionCode: Long) {
        dataStore.edit { it[Keys.SET_ASIDE] = versionCode }
    }

    private object Keys {
        val AUTO_CHECK = booleanPreferencesKey("update_auto_check")
        val LAST_CHECKED = longPreferencesKey("update_last_checked")
        val LAST_BUILD_INFO = stringPreferencesKey("update_last_build_info")
        val SET_ASIDE = longPreferencesKey("update_set_aside_version")
    }
}
