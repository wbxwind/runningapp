package com.example.runningapp

import com.example.runningapp.data.api.NrcApiClient
import com.example.runningapp.data.api.StravaApiClient
import com.example.runningapp.data.auth.NikeTokenManager
import com.example.runningapp.data.auth.StravaTokenManager
import com.example.runningapp.data.repository.NrcRepository
import com.example.runningapp.data.repository.StravaRepository
import com.example.runningapp.data.storage.StravaTokenStorage
import com.example.runningapp.data.storage.TokenStorage
import kotlinx.coroutines.flow.MutableStateFlow

object AppState {
    val nikeTokenStorage: TokenStorage      = TokenStorage()
    val stravaTokenStorage: StravaTokenStorage = StravaTokenStorage()

    // Strava auth API (no token needed for exchange/refresh)
    val stravaAuthClient: StravaApiClient = StravaApiClient { null }

    val nikeTokenManager: NikeTokenManager = NikeTokenManager(
        storage   = nikeTokenStorage,
        refreshFn = { _ -> "" to 0L }   // Nike refresh handled in WebView layer
    )

    val stravaTokenManager: StravaTokenManager = StravaTokenManager(
        storage = stravaTokenStorage,
        api     = stravaAuthClient
    )

    val nrcApiClient: NrcApiClient          = NrcApiClient { nikeTokenManager.getValidAccessToken() }
    val nrcRepository: NrcRepository        = NrcRepository(nrcApiClient)

    val stravaApiClient: StravaApiClient    = StravaApiClient { stravaTokenManager.getValidAccessToken() }
    val stravaRepository: StravaRepository  = StravaRepository(stravaApiClient)

    /** Populated by platform deep-link handler after Strava OAuth redirect. */
    val stravaAuthCode: MutableStateFlow<String?> = MutableStateFlow(null)
}
