package com.example.runningapp.data.strava

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.stravaStore: DataStore<Preferences> by preferencesDataStore(name = "strava_prefs")

class StravaTokenDataStore(context: Context) {
    private val store = context.applicationContext.stravaStore

    companion object {
        private val ACCESS_TOKEN  = stringPreferencesKey("strava_access_token")
        private val REFRESH_TOKEN = stringPreferencesKey("strava_refresh_token")
        private val EXPIRES_AT    = longPreferencesKey("strava_expires_at_ms")
    }

    suspend fun getAccessToken(): String? =
        store.data.catch { emit(emptyPreferences()) }.map { it[ACCESS_TOKEN] }.firstOrNull()

    suspend fun getRefreshToken(): String? =
        store.data.catch { emit(emptyPreferences()) }.map { it[REFRESH_TOKEN] }.firstOrNull()

    suspend fun getExpiresAtMs(): Long =
        store.data.catch { emit(emptyPreferences()) }.map { it[EXPIRES_AT] ?: 0L }.firstOrNull() ?: 0L

    suspend fun saveTokens(accessToken: String, refreshToken: String, expiresAtMs: Long) {
        store.edit {
            it[ACCESS_TOKEN]  = accessToken
            it[REFRESH_TOKEN] = refreshToken
            it[EXPIRES_AT]    = expiresAtMs
        }
    }

    suspend fun clearTokens() {
        store.edit { it.clear() }
    }
}
