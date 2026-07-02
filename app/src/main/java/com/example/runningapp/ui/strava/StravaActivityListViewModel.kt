package com.example.runningapp.ui.strava

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import com.example.runningapp.data.strava.StravaActivity
import com.example.runningapp.worker.NrcSyncWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StravaListUiState(
    val activities: List<StravaActivity> = emptyList(),
    val isLoading: Boolean = true,
    val isPaginating: Boolean = false,
    val error: String? = null,
    val canLoadMore: Boolean = true,
    val currentPage: Int = 1
)

class StravaActivityListViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as RunningApp).stravaRepository

    private val _uiState = MutableStateFlow(StravaListUiState())
    val uiState: StateFlow<StravaListUiState> = _uiState.asStateFlow()

    sealed class Event { object LoggedOut : Event() }
    private val _events = MutableSharedFlow<Event>()
    val events = _events.asSharedFlow()

    init { loadFirstPage() }

    fun loadFirstPage() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, activities = emptyList(), currentPage = 1, canLoadMore = true) }
            repository.getActivities(1).fold(
                onSuccess = { items ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            activities = items,
                            canLoadMore = !repository.isLastPage(items),
                            currentPage = 2
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message ?: "Error loading runs") }
                }
            )
        }
    }

    fun loadNextPage() {
        val s = _uiState.value
        if (s.isPaginating || !s.canLoadMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPaginating = true) }
            repository.getActivities(s.currentPage).fold(
                onSuccess = { items ->
                    _uiState.update {
                        it.copy(
                            isPaginating = false,
                            activities = it.activities + items,
                            canLoadMore = !repository.isLastPage(items),
                            currentPage = it.currentPage + 1
                        )
                    }
                },
                onFailure = { _uiState.update { it.copy(isPaginating = false) } }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            (getApplication<RunningApp>()).stravaTokenDataStore.clearTokens()
            NrcSyncWorker.cancel(getApplication())
            _events.emit(Event.LoggedOut)
        }
    }
}
