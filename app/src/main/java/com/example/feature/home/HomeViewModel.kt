package com.example.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.StudioPreferences
import com.example.core.model.VideoProject
import com.example.domain.repository.PreferencesRepository
import com.example.domain.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(
        val preferences: StudioPreferences,
        val recentProjects: List<VideoProject>,
        val pendingRecoveries: List<VideoProject>,
        val totalProjectCount: Int
    ) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    val uiState: StateFlow<HomeUiState> = combine(
        preferencesRepository.preferences,
        projectRepository.observeProjects(),
        projectRepository.observePendingRecoveries()
    ) { prefs, projects, recoveries ->
        HomeUiState.Ready(
            preferences = prefs,
            recentProjects = projects.take(4),
            pendingRecoveries = recoveries,
            totalProjectCount = projects.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState.Loading
    )

    fun dismissRecovery(projectId: String) {
        viewModelScope.launch {
            projectRepository.markRecoveryHandled(projectId)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to dismiss recovery." }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
