package com.example.runningapp.ui.provider

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProviderSelectionViewModel(application: Application) : AndroidViewModel(application) {
    sealed class State {
        object Checking : State()
        object ShowSelection : State()
        object GoToNike : State()
        object GoToStrava : State()
    }

    private val _state = MutableStateFlow<State>(State.Checking)
    val state: StateFlow<State> = _state.asStateFlow()

    init {
        val app = application as RunningApp
        viewModelScope.launch {
            _state.value = when {
                app.tokenManager.isLoggedIn() -> State.GoToNike
                app.stravaTokenManager.isLoggedIn() -> State.GoToStrava
                else -> State.ShowSelection
            }
        }
    }
}
