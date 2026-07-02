package com.example.runningapp.ui.activities

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import com.example.runningapp.data.model.ActivitySummary
import com.example.runningapp.worker.NrcSyncWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class ActivityListUiState(
    val activities: List<ActivitySummary> = emptyList(),
    val isLoading: Boolean = true,
    val isPaginating: Boolean = false,
    val error: String? = null,
    val canLoadMore: Boolean = true
)

class ActivityListViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RunningApp
    private val repository = app.nrcRepository
    private val tokenDataStore = app.tokenDataStore

    private val _uiState = MutableStateFlow(ActivityListUiState())
    val uiState: StateFlow<ActivityListUiState> = _uiState.asStateFlow()

    sealed class Event {
        object LoggedOut : Event()
    }

    private val _events = MutableSharedFlow<Event>()
    val events = _events.asSharedFlow()

    init {
        loadFirstPage()
    }

    fun loadFirstPage() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, activities = emptyList(), canLoadMore = true) }
            repository.getActivities("*").fold(
                onSuccess = { response ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            activities = response.activities,
                            canLoadMore = response.activities.size >= 30
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, error = errorMessage(error)) }
                }
            )
        }
    }

    fun loadNextPage() {
        val current = _uiState.value
        if (current.isPaginating || !current.canLoadMore || current.activities.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isPaginating = true) }
            val lastId = _uiState.value.activities.last().id
            repository.getActivities(lastId).fold(
                onSuccess = { response ->
                    val newItems = response.activities
                    _uiState.update {
                        it.copy(
                            isPaginating = false,
                            activities = it.activities + newItems,
                            canLoadMore = newItems.size >= 30
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isPaginating = false) }
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            tokenDataStore.clearTokens()
            NrcSyncWorker.cancel(getApplication())
            _events.emit(Event.LoggedOut)
        }
    }

    private fun errorMessage(error: Throwable): String = when (error) {
        is HttpException -> if (error.code() == 401) "Session expired. Please log in again." else "Server error: ${error.code()}"
        is IOException -> "Network error. Check your connection."
        else -> error.message ?: "Unknown error"
    }
}
