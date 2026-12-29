package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "iappclean_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val INCLUDE_SYSTEM = booleanPreferencesKey("include_system_packages")
        val IGNORED_IDS = stringSetPreferencesKey("ignored_ids")
        val LAST_SCAN_TIME = longPreferencesKey("last_scan_time_ms")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
            includeSystemPackages = prefs[Keys.INCLUDE_SYSTEM] ?: false,
            ignoredIds = prefs[Keys.IGNORED_IDS] ?: emptySet(),
            lastScanTimeMs = prefs[Keys.LAST_SCAN_TIME] ?: 0L,
        )
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setIncludeSystemPackages(enabled: Boolean) {
        context.dataStore.edit { it[Keys.INCLUDE_SYSTEM] = enabled }
    }

    suspend fun toggleIgnored(id: String): Boolean {
        var isNowIgnored = false
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.IGNORED_IDS] ?: emptySet()).toMutableSet()
            if (current.contains(id)) {
                current.remove(id)
                isNowIgnored = false
            } else {
                current.add(id)
                isNowIgnored = true
            }
            prefs[Keys.IGNORED_IDS] = current
        }
        return isNowIgnored
    }

    suspend fun resetIgnored() {
        context.dataStore.edit { it[Keys.IGNORED_IDS] = emptySet() }
    }

    suspend fun updateLastScanTime(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SCAN_TIME] = timestampMs }
    }
}
