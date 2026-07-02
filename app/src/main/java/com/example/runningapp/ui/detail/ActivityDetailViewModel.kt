package com.example.runningapp.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import com.example.runningapp.data.model.ActivityDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class ActivityDetailUiState(
    val detail: ActivityDetail? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

class ActivityDetailViewModel(
    application: Application,
    private val activityId: String
) : AndroidViewModel(application) {
    private val repository = (application as RunningApp).nrcRepository

    private val _uiState = MutableStateFlow(ActivityDetailUiState())
    val uiState: StateFlow<ActivityDetailUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.getActivityDetail(activityId).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(isLoading = false, detail = detail) }
                },
                onFailure = { error ->
                    val msg = when (error) {
                        is HttpException -> if (error.code() == 401) "Token expired. Please get a new token." else "Server error: ${error.code()}"
                        is IOException -> "Network error. Check your connection."
                        else -> error.message ?: "Unknown error"
                    }
                    _uiState.update { it.copy(isLoading = false, error = msg) }
                }
            )
        }
    }

    class Factory(
        private val application: Application,
        private val activityId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
            ActivityDetailViewModel(application, activityId) as T
    }
}
