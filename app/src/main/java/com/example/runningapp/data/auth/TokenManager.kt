package com.example.runningapp.data.auth

import com.example.runningapp.data.storage.TokenDataStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TokenManager(
    private val dataStore: TokenDataStore,
    private val refreshApi: NikeRefreshApi
) {
    // Prevent concurrent refresh races
    private val refreshMutex = Mutex()

    suspend fun getValidAccessToken(): String? {
        val accessToken = dataStore.getAccessToken()
        val expiresAt = dataStore.getExpiresAtMs()
        val fiveMinutes = 5 * 60 * 1000L

        if (!accessToken.isNullOrBlank() && System.currentTimeMillis() < expiresAt - fiveMinutes) {
            return accessToken
        }

        return refreshMutex.withLock {
            // Re-check after acquiring lock — another coroutine may have already refreshed
            val freshToken = dataStore.getAccessToken()
            val freshExpiry = dataStore.getExpiresAtMs()
            if (!freshToken.isNullOrBlank() && System.currentTimeMillis() < freshExpiry - fiveMinutes) {
                return@withLock freshToken
            }

            silentRefresh()
        }
    }

    private suspend fun silentRefresh(): String? {
        val refreshToken = dataStore.getRefreshToken() ?: return null
        return try {
            val response = refreshApi.refreshToken(refreshToken)
            val expiresAtMs = System.currentTimeMillis() + (response.expiresIn * 1000L)
            // Nike may or may not return a new refresh token; keep the old one if absent
            if (response.refreshToken != null) {
                dataStore.saveTokens(response.accessToken, response.refreshToken, expiresAtMs)
            } else {
                dataStore.saveAccessToken(response.accessToken, expiresAtMs)
            }
            response.accessToken
        } catch (e: Exception) {
            // Refresh failed — caller will see null and should prompt re-login
            null
        }
    }

    suspend fun isLoggedIn(): Boolean = dataStore.getRefreshToken() != null
}
