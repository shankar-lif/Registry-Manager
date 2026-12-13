package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.registryPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bihar_registry_prefs"
)

data class AppLocalSettings(
    val languageCode: String = "en",
    val rememberSession: Boolean = true,
    val activeUserId: String = "",
    val sessionStartedAtMillis: Long = 0L,
    val lastActivityAtMillis: Long = 0L
)

class LocalPreferences(private val context: Context) {
    private val dataStore = context.applicationContext.registryPrefsDataStore

    val settingsFlow: Flow<AppLocalSettings> = dataStore.data.map { prefs ->
        AppLocalSettings(
            languageCode = prefs[KEY_LANGUAGE] ?: "en",
            rememberSession = prefs[KEY_REMEMBER_SESSION] ?: true,
            activeUserId = prefs[KEY_ACTIVE_USER_ID] ?: "",
            sessionStartedAtMillis = prefs[KEY_SESSION_STARTED_AT] ?: 0L,
            lastActivityAtMillis = prefs[KEY_LAST_ACTIVITY_AT] ?: 0L
        )
    }

    suspend fun setLanguageCode(code: String) {
        dataStore.edit { it[KEY_LANGUAGE] = if (code == "hi") "hi" else "en" }
    }

    suspend fun setRememberSession(enabled: Boolean) {
        dataStore.edit { it[KEY_REMEMBER_SESSION] = enabled }
    }

    suspend fun saveActiveSession(userId: String, remember: Boolean) {
        val now = System.currentTimeMillis()
        dataStore.edit {
            it[KEY_ACTIVE_USER_ID] = if (remember) userId else ""
            it[KEY_REMEMBER_SESSION] = remember
            it[KEY_SESSION_STARTED_AT] = now
            it[KEY_LAST_ACTIVITY_AT] = now
        }
    }

    suspend fun touchLastActivity() {
        dataStore.edit {
            it[KEY_LAST_ACTIVITY_AT] = System.currentTimeMillis()
        }
    }

    suspend fun clearSession() {
        dataStore.edit {
            it[KEY_ACTIVE_USER_ID] = ""
            it[KEY_SESSION_STARTED_AT] = 0L
            it[KEY_LAST_ACTIVITY_AT] = 0L
        }
    }

    companion object {
        private val KEY_LANGUAGE = stringPreferencesKey("language_code")
        private val KEY_REMEMBER_SESSION = booleanPreferencesKey("remember_session")
        private val KEY_ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        private val KEY_SESSION_STARTED_AT = longPreferencesKey("session_started_at")
        private val KEY_LAST_ACTIVITY_AT = longPreferencesKey("last_activity_at")
    }
}
