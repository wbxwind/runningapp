package com.example.runningapp.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StravaProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as RunningApp).stravaRepository
    private val pretty     = GsonBuilder().setPrettyPrinting().create()

    sealed class State {
        object Loading : State()
        data class Success(val json: String) : State()
        data class Error(val message: String) : State()
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = State.Loading
            repository.getAthlete().fold(
                onSuccess = { obj ->
                    // Strava deliberately does not expose email in their API.
                    // athlete.id is the correct unique identifier to use.
                    val wrapper = JsonObject()
                    wrapper.add("athlete", obj)
                    wrapper.addProperty(
                        "_note",
                        "Strava does not expose email via their API (by design). Use athlete.id as the unique user identifier."
                    )
                    _state.value = State.Success(pretty.toJson(wrapper))
                },
                onFailure = { _state.value = State.Error(it.message ?: "Unknown error") }
            )
        }
    }
}
