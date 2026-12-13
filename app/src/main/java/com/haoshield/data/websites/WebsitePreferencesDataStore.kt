package com.haoshield.data.websites

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoshield.domain.websites.WebsiteRules
import com.haoshield.domain.websites.WebsiteRulesCodec
import com.haoshield.domain.websites.WebsiteUsage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.websiteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "website_preferences",
)

/**
 * The website setting, today's time on listed sites for the allowance, and the written passes that
 * are still running. Kept on this phone only (see backup_rules.xml): the passes and the day's time
 * mean nothing anywhere else.
 */
@Singleton
class WebsitePreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore = context.websiteDataStore

    fun observeRules(): Flow<WebsiteRules> =
        dataStore.data.map { WebsiteRulesCodec.decode(it[Keys.RULES]) }

    suspend fun getRules(): WebsiteRules = observeRules().first()

    suspend fun updateRules(change: (WebsiteRules) -> WebsiteRules) {
        dataStore.edit { preferences ->
            val current = WebsiteRulesCodec.decode(preferences[Keys.RULES])
            preferences[Keys.RULES] = WebsiteRulesCodec.encode(change(current))
        }
    }

    suspend fun getUsage(): WebsiteUsage? {
        val preferences = dataStore.data.first()
        val day = preferences[Keys.USAGE_DAY] ?: return null
        val date = runCatching { LocalDate.ofEpochDay(day) }.getOrNull() ?: return null
        return WebsiteUsage(date, preferences[Keys.USAGE_MILLIS] ?: 0L)
    }

    suspend fun addUsage(day: LocalDate, millis: Long) {
        if (millis <= 0L) return
        dataStore.edit { preferences ->
            val storedDay = preferences[Keys.USAGE_DAY]
            val current = if (storedDay == day.toEpochDay()) preferences[Keys.USAGE_MILLIS] ?: 0L else 0L
            preferences[Keys.USAGE_DAY] = day.toEpochDay()
            preferences[Keys.USAGE_MILLIS] = current + millis
        }
    }

    /** Running passes, site to the moment it ends. Ended ones are dropped as they're read. */
    suspend fun getPasses(nowMillis: Long): Map<String, Long> =
        decodePasses(dataStore.data.first()[Keys.PASSES]).filterValues { it > nowMillis }

    suspend fun addPass(site: String, untilMillis: Long, nowMillis: Long) {
        dataStore.edit { preferences ->
            val live = decodePasses(preferences[Keys.PASSES]).filterValues { it > nowMillis }
            preferences[Keys.PASSES] = (live + (site to untilMillis))
                .map { (key, until) -> "$key$PASS_SEPARATOR$until" }
                .toSet()
        }
    }

    private fun decodePasses(raw: Set<String>?): Map<String, Long> =
        raw.orEmpty().mapNotNull { entry ->
            val site = entry.substringBefore(PASS_SEPARATOR, missingDelimiterValue = "")
            val until = entry.substringAfter(PASS_SEPARATOR, missingDelimiterValue = "").toLongOrNull()
            if (site.isEmpty() || until == null) null else site to until
        }.toMap()

    private object Keys {
        val RULES = stringPreferencesKey("rules")
        val USAGE_DAY = longPreferencesKey("usage_epoch_day")
        val USAGE_MILLIS = longPreferencesKey("usage_millis")
        val PASSES = stringSetPreferencesKey("passes")
    }

    private companion object {
        const val PASS_SEPARATOR = "|"
    }
}
