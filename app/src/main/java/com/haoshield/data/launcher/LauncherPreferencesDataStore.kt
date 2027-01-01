package com.haoshield.data.launcher

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoshield.domain.launcher.LauncherFavourites
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "launcher_preferences",
)

enum class BubbleSide { RIGHT, LEFT }

/**
 * Home-screen bubble preferences. Favourites start empty. Hidden apps stay on the phone and
 * can be restored. Existing settings keys elsewhere are left alone.
 */
@Singleton
class LauncherPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore = context.launcherDataStore

    fun observeFavourites(): Flow<List<String>> =
        dataStore.data.map { LauncherFavourites.decode(it[Keys.FAVOURITES]) }

    fun observeHidden(): Flow<Set<String>> =
        dataStore.data.map { it[Keys.HIDDEN].orEmpty() }

    fun observeBubbleSide(): Flow<BubbleSide> =
        dataStore.data.map {
            if (it[Keys.BUBBLE_SIDE] == BubbleSide.LEFT.name) BubbleSide.LEFT else BubbleSide.RIGHT
        }

    fun observeQuietLine(): Flow<Boolean> =
        dataStore.data.map { it[Keys.QUIET_LINE] ?: true }

    suspend fun setFavourites(keys: List<String>) {
        dataStore.edit { it[Keys.FAVOURITES] = LauncherFavourites.encode(keys) }
    }

    suspend fun setHidden(keys: Set<String>) {
        dataStore.edit { it[Keys.HIDDEN] = keys }
    }

    suspend fun setBubbleSide(side: BubbleSide) {
        dataStore.edit { it[Keys.BUBBLE_SIDE] = side.name }
    }

    suspend fun setQuietLine(shown: Boolean) {
        dataStore.edit { it[Keys.QUIET_LINE] = shown }
    }

    private object Keys {
        val FAVOURITES = stringPreferencesKey("favourites")
        val HIDDEN = stringSetPreferencesKey("hidden_apps")
        val BUBBLE_SIDE = stringPreferencesKey("bubble_side")
        val QUIET_LINE = booleanPreferencesKey("quiet_line")
    }
}
