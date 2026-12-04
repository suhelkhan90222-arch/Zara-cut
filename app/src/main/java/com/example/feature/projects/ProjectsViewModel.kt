package com.example.feature.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.AspectRatioPreset
import com.example.core.model.ProjectSortOrder
import com.example.core.model.ProjectVersion
import com.example.core.model.ResolutionPreset
import com.example.core.model.StudioPreferences
import com.example.core.model.VideoProject
import com.example.domain.repository.PreferencesRepository
import com.example.domain.repository.ProjectRepository
import com.example.domain.usecase.CreateProjectUseCase
import com.example.domain.usecase.FilterAndSortProjectsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ProjectsUiState {
    data object Loading : ProjectsUiState
    data class Success(
        val projects: List<VideoProject>,
        val searchQuery: String,
        val sortOrder: ProjectSortOrder
    ) : ProjectsUiState
    data class Error(val message: String) : ProjectsUiState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    preferencesRepository: PreferencesRepository,
    private val createProjectUseCase: CreateProjectUseCase,
    private val filterAndSortProjects: FilterAndSortProjectsUseCase
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _sortOrder = MutableStateFlow(ProjectSortOrder.LAST_EDITED)
    private val _selectedProjectForVersions = MutableStateFlow<String?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val studioPreferences: StateFlow<StudioPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StudioPreferences()
        )

    val uiState: StateFlow<ProjectsUiState> = combine(
        projectRepository.observeProjects(),
        _searchQuery,
        _sortOrder
    ) { projects, query, sort ->
        ProjectsUiState.Success(
            projects = filterAndSortProjects(projects, query, sort),
            searchQuery = query,
            sortOrder = sort
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProjectsUiState.Loading
    )

    val selectedVersions: StateFlow<List<ProjectVersion>> = _selectedProjectForVersions
        .flatMapLatest { projectId ->
            if (projectId == null) flowOf(emptyList())
            else projectRepository.observeProjectVersions(projectId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSortOrder(order: ProjectSortOrder) {
        _sortOrder.value = order
    }

    fun openVersionHistory(projectId: String?) {
        _selectedProjectForVersions.value = projectId
    }

    fun createProject(
        title: String,
        aspectRatio: AspectRatioPreset,
        resolution: ResolutionPreset,
        frameRate: Int,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            createProjectUseCase(title, aspectRatio, resolution, frameRate)
                .onSuccess { project ->
                    _feedbackMessage.value = "Created \"${project.title}\""
                    onCreated(project.id)
                }
                .onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "Failed to create project."
                }
        }
    }

    fun renameProject(projectId: String, newTitle: String) {
        viewModelScope.launch {
            projectRepository.renameProject(projectId, newTitle)
                .onSuccess { _feedbackMessage.value = "Project renamed." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Rename failed." }
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.duplicateProject(projectId)
                .onSuccess { _feedbackMessage.value = "Duplicated as \"${it.title}\"" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Duplicate failed." }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId)
                .onSuccess { _feedbackMessage.value = "Project deleted." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun saveSnapshot(projectId: String, label: String) {
        viewModelScope.launch {
            projectRepository.saveVersionSnapshot(projectId, label)
                .onSuccess { _feedbackMessage.value = "Saved snapshot \"${it.label}\"" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Snapshot failed." }
        }
    }

    fun restoreVersion(projectId: String, versionId: String) {
        viewModelScope.launch {
            projectRepository.restoreVersion(projectId, versionId)
                .onSuccess {
                    _feedbackMessage.value = "Project version restored."
                    _selectedProjectForVersions.value = null
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Restore failed." }
        }
    }

    fun importProjectManifest(rawJson: String) {
        viewModelScope.launch {
            projectRepository.importProjectJson(rawJson)
                .onSuccess { _feedbackMessage.value = "Imported \"${it.title}\"" }
                .onFailure { _feedbackMessage.value = "Invalid project file: ${it.localizedMessage}" }
        }
    }

    suspend fun getExportJson(projectId: String): Result<String> =
        projectRepository.exportProjectJson(projectId)

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
