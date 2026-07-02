package com.example.runningapp.data.strava

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class StravaTokenManager(
    private val dataStore: StravaTokenDataStore,
    private val authApi: StravaAuthApi
) {
    private val mutex = Mutex()
    private val fiveMinutes = 5 * 60 * 1000L

    suspend fun isLoggedIn(): Boolean {
        val refresh = dataStore.getRefreshToken()
        val access = dataStore.getAccessToken()
        val expiry = dataStore.getExpiresAtMs()
        return !refresh.isNullOrBlank() ||
            (!access.isNullOrBlank() && System.currentTimeMillis() < expiry)
    }

    suspend fun getValidAccessToken(): String? {
        val token = dataStore.getAccessToken()
        val expiry = dataStore.getExpiresAtMs()
        if (!token.isNullOrBlank() && System.currentTimeMillis() < expiry - fiveMinutes) {
            return token
        }
        return mutex.withLock {
            val t = dataStore.getAccessToken()
            val e = dataStore.getExpiresAtMs()
            if (!t.isNullOrBlank() && System.currentTimeMillis() < e - fiveMinutes) {
                return@withLock t
            }
            silentRefresh()
        }
    }

    private suspend fun silentRefresh(): String? {
        val refreshToken = dataStore.getRefreshToken()?.takeIf { it.isNotBlank() } ?: return null
        return try {
            val response = authApi.refreshToken(
                clientId = StravaConfig.CLIENT_ID,
                clientSecret = StravaConfig.CLIENT_SECRET,
                refreshToken = refreshToken
            )
            // Strava returns expires_at as Unix seconds
            dataStore.saveTokens(
                accessToken = response.accessToken,
                refreshToken = response.refreshToken,
                expiresAtMs = response.expiresAt * 1000L
            )
            response.accessToken
        } catch (e: Exception) {
            null
        }
    }
}
