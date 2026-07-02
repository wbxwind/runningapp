package com.example.runningapp.ui.strava

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import com.example.runningapp.data.strava.StravaDetailedActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StravaDetailUiState(
    val activity: StravaDetailedActivity? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

class StravaActivityDetailViewModel(
    application: Application,
    private val activityId: Long
) : AndroidViewModel(application) {
    private val repository = (application as RunningApp).stravaRepository

    private val _uiState = MutableStateFlow(StravaDetailUiState())
    val uiState: StateFlow<StravaDetailUiState> = _uiState.asStateFlow()

    init { loadDetail() }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.getActivity(activityId).fold(
                onSuccess = { a -> _uiState.update { it.copy(isLoading = false, activity = a) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, error = e.message ?: "Error") } }
            )
        }
    }

    class Factory(private val app: Application, private val id: Long) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
            StravaActivityDetailViewModel(app, id) as T
    }
}
