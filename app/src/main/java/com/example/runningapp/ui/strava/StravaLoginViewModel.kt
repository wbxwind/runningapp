package com.example.runningapp.ui.strava

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import com.example.runningapp.data.strava.StravaConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class StravaLoginViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RunningApp

    sealed class State {
        object Checking : State()
        object ReadyToConnect : State()
        object WaitingForCallback : State()
        object Exchanging : State()
        object Success : State()
        data class Error(val message: String) : State()
    }

    private val _state = MutableStateFlow<State>(State.Checking)
    val state: StateFlow<State> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = if (app.stravaTokenManager.isLoggedIn()) {
                State.Success
            } else {
                State.ReadyToConnect
            }
        }
        // Collect the auth code delivered by MainActivity after the CCT redirect
        viewModelScope.launch {
            app.stravaAuthCode.filterNotNull().collect { code ->
                exchangeCode(code)
                app.stravaAuthCode.value = null // reset so it isn't replayed
            }
        }
    }

    fun onConnectClicked() {
        _state.value = State.WaitingForCallback
    }

    fun retry() {
        _state.value = State.ReadyToConnect
    }

    private suspend fun exchangeCode(code: String) {
        _state.value = State.Exchanging
        try {
            val response = app.stravaAuthApi.exchangeCode(
                clientId = StravaConfig.CLIENT_ID,
                clientSecret = StravaConfig.CLIENT_SECRET,
                code = code
            )
            app.stravaTokenDataStore.saveTokens(
                accessToken = response.accessToken,
                refreshToken = response.refreshToken,
                expiresAtMs = response.expiresAt * 1000L
            )
            _state.value = State.Success
        } catch (e: Exception) {
            _state.value = State.Error(e.message ?: "Token exchange failed")
        }
    }
}
