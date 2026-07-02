package com.example.runningapp

import android.app.Application
import com.example.runningapp.data.api.NrcApiClient
import com.example.runningapp.data.auth.NikeRefreshClient
import com.example.runningapp.data.auth.TokenManager
import com.example.runningapp.data.repository.NrcRepository
import com.example.runningapp.data.storage.TokenDataStore
import com.example.runningapp.data.strava.StravaApiClient
import com.example.runningapp.data.strava.StravaAuthApi
import com.example.runningapp.data.strava.StravaRepository
import com.example.runningapp.data.strava.StravaTokenDataStore
import com.example.runningapp.data.strava.StravaTokenManager
import kotlinx.coroutines.flow.MutableStateFlow

class RunningApp : Application() {

    // ── Nike ────────────────────────────────────────────────────────────────
    val tokenDataStore by lazy { TokenDataStore(this) }
    val tokenManager by lazy { TokenManager(tokenDataStore, NikeRefreshClient.create()) }
    val nrcRepository by lazy {
        NrcRepository(NrcApiClient.create { tokenManager.getValidAccessToken() })
    }

    // ── Strava ──────────────────────────────────────────────────────────────
    val stravaTokenDataStore by lazy { StravaTokenDataStore(this) }
    val stravaAuthApi: StravaAuthApi by lazy { StravaApiClient.createAuthApi() }
    val stravaTokenManager by lazy { StravaTokenManager(stravaTokenDataStore, stravaAuthApi) }
    val stravaRepository by lazy {
        StravaRepository(StravaApiClient.create { stravaTokenManager.getValidAccessToken() })
    }

    // Auth code delivered by MainActivity when the OAuth deep link fires.
    // StateFlow replays the last value so the ViewModel gets it even if collection
    // starts slightly after onNewIntent fires.
    val stravaAuthCode = MutableStateFlow<String?>(null)
}
