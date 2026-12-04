package com.example.domain.usecase

import com.example.core.model.AspectRatioPreset
import com.example.core.model.ProjectSortOrder
import com.example.core.model.ResolutionPreset
import com.example.core.model.VideoProject
import com.example.domain.repository.ProjectRepository
import javax.inject.Inject

class CreateProjectUseCase @Inject constructor(
    private val repository: ProjectRepository
) {
    suspend operator fun invoke(
        title: String,
        aspectRatio: AspectRatioPreset,
        resolution: ResolutionPreset,
        frameRate: Int
    ): Result<VideoProject> = repository.createProject(title, aspectRatio, resolution, frameRate)
}

class FilterAndSortProjectsUseCase @Inject constructor() {
    operator fun invoke(
        projects: List<VideoProject>,
        query: String,
        sortOrder: ProjectSortOrder
    ): List<VideoProject> {
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            projects
        } else {
            projects.filter { project ->
                project.title.contains(trimmed, ignoreCase = true) ||
                    project.aspectRatio.label.contains(trimmed, ignoreCase = true) ||
                    project.resolution.label.contains(trimmed, ignoreCase = true)
            }
        }
        return when (sortOrder) {
            ProjectSortOrder.LAST_EDITED -> filtered.sortedByDescending { it.updatedAt }
            ProjectSortOrder.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            ProjectSortOrder.DURATION_DESC -> filtered.sortedByDescending { it.durationMs }
        }
    }
}
