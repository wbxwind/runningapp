package com.example.runningapp.ui.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import com.example.runningapp.worker.NrcSyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WebViewLoginViewModel(application: Application) : AndroidViewModel(application) {
    private val tokenDataStore = (application as RunningApp).tokenDataStore

    sealed class State {
        object Checking : State()
        object ShowWebView : State()
        object Saving : State()
        object Success : State()
    }

    private val _state = MutableStateFlow<State>(State.Checking)
    val state: StateFlow<State> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val loggedIn = tokenDataStore.getRefreshToken() != null ||
                (tokenDataStore.getAccessToken() != null &&
                    tokenDataStore.getExpiresAtMs() > System.currentTimeMillis() + 60_000L)
            _state.value = if (loggedIn) State.Success else State.ShowWebView
        }
    }

    // Called when the JS bridge captures both tokens from the auth response body
    fun onTokensReceived(accessToken: String, refreshToken: String, expiresIn: Long) {
        if (_state.value is State.Success || _state.value is State.Saving) return
        viewModelScope.launch {
            _state.value = State.Saving
            val expiresAtMs = System.currentTimeMillis() + (expiresIn * 1000L)
            tokenDataStore.saveTokens(accessToken, refreshToken, expiresAtMs)
            NrcSyncWorker.schedule(getApplication())
            _state.value = State.Success
        }
    }

    // Called when shouldInterceptRequest sees a Bearer token on an api.nike.com request.
    // This fires even when the JS bridge misses the auth response (Nike SPA quirks).
    fun onAccessTokenCaptured(accessToken: String) {
        if (_state.value is State.Success || _state.value is State.Saving) return
        viewModelScope.launch {
            _state.value = State.Saving
            // 55-minute window — slightly under the standard 1h expiry
            val expiresAtMs = System.currentTimeMillis() + 55 * 60 * 1000L
            val existingRefresh = tokenDataStore.getRefreshToken()
            if (existingRefresh != null) {
                tokenDataStore.saveAccessToken(accessToken, expiresAtMs)
            } else {
                tokenDataStore.saveTokens(accessToken, "", expiresAtMs)
            }
            NrcSyncWorker.schedule(getApplication())
            _state.value = State.Success
        }
    }
}
