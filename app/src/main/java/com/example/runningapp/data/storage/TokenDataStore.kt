package com.example.runningapp.data.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nrc_prefs")

class TokenDataStore(context: Context) {
    private val store = context.applicationContext.dataStore

    companion object {
        private val ACCESS_TOKEN_KEY = stringPreferencesKey("nrc_access_token")
        private val REFRESH_TOKEN_KEY = stringPreferencesKey("nrc_refresh_token")
        private val EXPIRES_AT_KEY = longPreferencesKey("nrc_expires_at_ms")
        private val LAST_SYNC_KEY = longPreferencesKey("nrc_last_sync_ms")
    }

    val hasSession: Flow<Boolean> = store.data
        .catch { emit(emptyPreferences()) }
        .map { it[REFRESH_TOKEN_KEY] != null }

    suspend fun getAccessToken(): String? =
        store.data.catch { emit(emptyPreferences()) }.map { it[ACCESS_TOKEN_KEY] }.firstOrNull()

    suspend fun getRefreshToken(): String? =
        store.data.catch { emit(emptyPreferences()) }.map { it[REFRESH_TOKEN_KEY] }.firstOrNull()

    suspend fun getExpiresAtMs(): Long =
        store.data.catch { emit(emptyPreferences()) }.map { it[EXPIRES_AT_KEY] ?: 0L }.firstOrNull() ?: 0L

    suspend fun saveTokens(accessToken: String, refreshToken: String, expiresAtMs: Long) {
        store.edit {
            it[ACCESS_TOKEN_KEY] = accessToken
            it[REFRESH_TOKEN_KEY] = refreshToken
            it[EXPIRES_AT_KEY] = expiresAtMs
        }
    }

    suspend fun saveAccessToken(accessToken: String, expiresAtMs: Long) {
        store.edit {
            it[ACCESS_TOKEN_KEY] = accessToken
            it[EXPIRES_AT_KEY] = expiresAtMs
        }
    }

    suspend fun updateLastSync() {
        store.edit { it[LAST_SYNC_KEY] = System.currentTimeMillis() }
    }

    suspend fun clearTokens() {
        store.edit { it.clear() }
    }
}
