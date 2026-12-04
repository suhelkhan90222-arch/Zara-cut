package com.example.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.AspectRatioPreset
import com.example.core.model.ResolutionPreset
import com.example.core.model.StudioPreferences
import com.example.domain.repository.PreferencesRepository
import com.example.domain.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: StudioPreferences = StudioPreferences(),
    val projectCount: Int = 0,
    val estimatedManifestBytes: Long = 0L
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    projectRepository: ProjectRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        projectRepository.observeProjects()
    ) { prefs, projects ->
        SettingsUiState(
            preferences = prefs,
            projectCount = projects.size,
            estimatedManifestBytes = projects.sumOf { it.timelineManifestJson.toByteArray().size.toLong() }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun updateCreatorName(name: String) {
        viewModelScope.launch { preferencesRepository.updateCreatorName(name) }
    }

    fun updateDefaultAspectRatio(ratio: AspectRatioPreset) {
        viewModelScope.launch { preferencesRepository.updateDefaultAspectRatio(ratio) }
    }

    fun updateDefaultResolution(resolution: ResolutionPreset) {
        viewModelScope.launch { preferencesRepository.updateDefaultResolution(resolution) }
    }

    fun updateDefaultFrameRate(fps: Int) {
        viewModelScope.launch { preferencesRepository.updateDefaultFrameRate(fps) }
    }

    fun updateHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateHapticFeedback(enabled) }
    }

    fun updateAutosaveEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateAutosaveEnabled(enabled) }
    }
}
