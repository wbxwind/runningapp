package com.example.runningapp.data.storage

import com.russhwolf.settings.Settings

/** Nike token storage — backed by SharedPreferences (Android), NSUserDefaults (iOS), localStorage (Web). */
class TokenStorage {
    private val s = Settings()

    fun getAccessToken(): String?  = s.getStringOrNull(KEY_ACCESS)
    fun getRefreshToken(): String? = s.getStringOrNull(KEY_REFRESH)
    fun getExpiresAtMs(): Long     = s.getLong(KEY_EXPIRES, 0L)

    fun saveTokens(access: String, refresh: String, expiresAtMs: Long) {
        s.putString(KEY_ACCESS,  access)
        s.putString(KEY_REFRESH, refresh)
        s.putLong(KEY_EXPIRES,   expiresAtMs)
    }

    fun saveAccessToken(access: String, expiresAtMs: Long) {
        s.putString(KEY_ACCESS, access)
        s.putLong(KEY_EXPIRES,  expiresAtMs)
    }

    fun clear() {
        s.remove(KEY_ACCESS); s.remove(KEY_REFRESH); s.remove(KEY_EXPIRES)
    }

    companion object {
        private const val KEY_ACCESS  = "nrc_access_token"
        private const val KEY_REFRESH = "nrc_refresh_token"
        private const val KEY_EXPIRES = "nrc_expires_at_ms"
    }
}

/** Strava token storage. */
class StravaTokenStorage {
    private val s = Settings()

    fun getAccessToken(): String?  = s.getStringOrNull(KEY_ACCESS)
    fun getRefreshToken(): String? = s.getStringOrNull(KEY_REFRESH)
    fun getExpiresAtMs(): Long     = s.getLong(KEY_EXPIRES, 0L)

    fun saveTokens(access: String, refresh: String, expiresAtMs: Long) {
        s.putString(KEY_ACCESS,  access)
        s.putString(KEY_REFRESH, refresh)
        s.putLong(KEY_EXPIRES,   expiresAtMs)
    }

    fun clear() {
        s.remove(KEY_ACCESS); s.remove(KEY_REFRESH); s.remove(KEY_EXPIRES)
    }

    companion object {
        private const val KEY_ACCESS  = "strava_access_token"
        private const val KEY_REFRESH = "strava_refresh_token"
        private const val KEY_EXPIRES = "strava_expires_at_ms"
    }
}
