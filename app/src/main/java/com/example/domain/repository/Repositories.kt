package com.example.domain.repository

import com.example.core.model.AspectRatioPreset
import com.example.core.model.ProjectVersion
import com.example.core.model.ResolutionPreset
import com.example.core.model.StudioPreferences
import com.example.core.model.VideoProject
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun observeProjects(): Flow<List<VideoProject>>
    fun observePendingRecoveries(): Flow<List<VideoProject>>
    fun observeProject(projectId: String): Flow<VideoProject?>
    fun observeProjectVersions(projectId: String): Flow<List<ProjectVersion>>
    suspend fun getProject(projectId: String): VideoProject?
    suspend fun createProject(
        title: String,
        aspectRatio: AspectRatioPreset,
        resolution: ResolutionPreset,
        frameRate: Int
    ): Result<VideoProject>
    suspend fun renameProject(projectId: String, newTitle: String): Result<Unit>
    suspend fun duplicateProject(projectId: String): Result<VideoProject>
    suspend fun deleteProject(projectId: String): Result<Unit>
    suspend fun saveVersionSnapshot(projectId: String, label: String): Result<ProjectVersion>
    suspend fun restoreVersion(projectId: String, versionId: String): Result<Unit>
    suspend fun saveTimelineState(
        projectId: String,
        timelineJson: String,
        durationMs: Long,
        isAutosave: Boolean
    ): Result<Unit>
    suspend fun markRecoveryHandled(projectId: String): Result<Unit>
    suspend fun importProjectJson(rawJson: String): Result<VideoProject>
    suspend fun exportProjectJson(projectId: String): Result<String>
}

interface PreferencesRepository {
    val preferences: Flow<StudioPreferences>
    suspend fun updateCreatorName(name: String)
    suspend fun updateDefaultAspectRatio(ratio: AspectRatioPreset)
    suspend fun updateDefaultResolution(resolution: ResolutionPreset)
    suspend fun updateDefaultFrameRate(fps: Int)
    suspend fun updateHapticFeedback(enabled: Boolean)
    suspend fun updateAutosaveEnabled(enabled: Boolean)
}
