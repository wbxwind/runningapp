package com.example.runningapp.ui.strava

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.AppState
import com.example.runningapp.data.strava.StravaConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class StravaLoginViewModel : ViewModel() {
    sealed class State {
        object Checking          : State()
        object ReadyToConnect    : State()
        object WaitingForCallback: State()
        object Exchanging        : State()
        object Success           : State()
        data class Error(val message: String) : State()
    }

    private val _state = MutableStateFlow<State>(State.Checking)
    val state: StateFlow<State> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = if (AppState.stravaTokenManager.isLoggedIn()) State.Success
                           else State.ReadyToConnect
        }
        viewModelScope.launch {
            AppState.stravaAuthCode.filterNotNull().collect { code ->
                exchangeCode(code)
                AppState.stravaAuthCode.value = null
            }
        }
    }

    fun onConnectClicked() { _state.value = State.WaitingForCallback }
    fun retry()             { _state.value = State.ReadyToConnect }

    private suspend fun exchangeCode(code: String) {
        _state.value = State.Exchanging
        try {
            val resp = AppState.stravaRepository.let {
                AppState.let { as_ ->
                    com.example.runningapp.data.api.StravaApiClient { null }.exchangeCode(code)
                }
            }
            AppState.stravaTokenStorage.saveTokens(
                resp.accessToken, resp.refreshToken, resp.expiresAt * 1000L
            )
            _state.value = State.Success
        } catch (e: Exception) {
            _state.value = State.Error(e.message ?: "Connection failed")
        }
    }
}
