package com.example.runningapp.data.auth

import kotlinx.datetime.Clock
import com.example.runningapp.data.api.StravaApiClient
import com.example.runningapp.data.storage.StravaTokenStorage
import com.example.runningapp.data.storage.TokenStorage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NikeTokenManager(
    private val storage: TokenStorage,
    private val refreshFn: suspend (refreshToken: String) -> Pair<String, Long>
) {
    private val mutex = Mutex()
    private val buffer = 5 * 60 * 1000L

    suspend fun getValidAccessToken(): String? {
        val token   = storage.getAccessToken() ?: return tryRefresh()
        val expires = storage.getExpiresAtMs()
        return if (currentTimeMs() < expires - buffer) token else tryRefresh()
    }

    private suspend fun tryRefresh(): String? = mutex.withLock {
        // Re-check after lock acquisition
        val token   = storage.getAccessToken()
        val expires = storage.getExpiresAtMs()
        if (token != null && currentTimeMs() < expires - buffer) return@withLock token

        val refresh = storage.getRefreshToken()?.takeIf { it.isNotBlank() } ?: return@withLock null
        return@withLock try {
            val (newToken, newExpiry) = refreshFn(refresh)
            storage.saveAccessToken(newToken, newExpiry)
            newToken
        } catch (e: Exception) { null }
    }

    fun isLoggedIn(): Boolean =
        storage.getRefreshToken()?.isNotBlank() == true ||
        (storage.getAccessToken()?.isNotBlank() == true &&
            currentTimeMs() < storage.getExpiresAtMs() + 60_000L)
}

class StravaTokenManager(
    private val storage: StravaTokenStorage,
    private val api: StravaApiClient
) {
    private val mutex  = Mutex()
    private val buffer = 5 * 60 * 1000L

    suspend fun getValidAccessToken(): String? {
        val token   = storage.getAccessToken() ?: return tryRefresh()
        val expires = storage.getExpiresAtMs()
        return if (currentTimeMs() < expires - buffer) token else tryRefresh()
    }

    private suspend fun tryRefresh(): String? = mutex.withLock {
        val token   = storage.getAccessToken()
        val expires = storage.getExpiresAtMs()
        if (token != null && currentTimeMs() < expires - buffer) return@withLock token

        val refresh = storage.getRefreshToken()?.takeIf { it.isNotBlank() } ?: return@withLock null
        return@withLock try {
            val resp = api.refreshToken(refresh)
            storage.saveTokens(resp.accessToken, resp.refreshToken, resp.expiresAt * 1000L)
            resp.accessToken
        } catch (e: Exception) { null }
    }

    fun isLoggedIn(): Boolean =
        storage.getRefreshToken()?.isNotBlank() == true
}

fun currentTimeMs(): Long = Clock.System.now().toEpochMilliseconds()
