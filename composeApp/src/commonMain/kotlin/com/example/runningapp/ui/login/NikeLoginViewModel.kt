package com.example.runningapp.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.AppState
import com.example.runningapp.data.auth.currentTimeMs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NikeLoginViewModel : ViewModel() {
    private val storage = AppState.nikeTokenStorage

    sealed class State {
        object Checking       : State()
        object ShowWebView    : State()
        object Saving         : State()
        object Success        : State()
    }

    private val _state = MutableStateFlow<State>(State.Checking)
    val state: StateFlow<State> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = if (AppState.nikeTokenManager.isLoggedIn()) State.Success
                           else State.ShowWebView
        }
    }

    fun onTokensReceived(access: String, refresh: String, expiresIn: Long) {
        if (_state.value is State.Success || _state.value is State.Saving) return
        viewModelScope.launch {
            _state.value = State.Saving
            val expiresAt = currentTimeMs() + expiresIn * 1000L
            storage.saveTokens(access, refresh, expiresAt)
            _state.value = State.Success
        }
    }

    fun onAccessTokenCaptured(token: String) {
        if (_state.value is State.Success || _state.value is State.Saving) return
        viewModelScope.launch {
            _state.value = State.Saving
            val expiresAt = currentTimeMs() + 55 * 60 * 1000L
            storage.saveAccessToken(token, expiresAt)
            _state.value = State.Success
        }
    }

}
