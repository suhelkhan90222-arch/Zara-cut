package com.example.data.repository

import com.example.core.database.ProjectDao
import com.example.core.database.ProjectEntity
import com.example.core.database.ProjectVersionEntity
import com.example.core.model.AspectRatioPreset
import com.example.core.model.PortableProjectFile
import com.example.core.model.ProjectVersion
import com.example.core.model.ResolutionPreset
import com.example.core.model.TimelineManifest
import com.example.core.model.VideoProject
import com.example.domain.repository.ProjectRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalProjectRepository @Inject constructor(
    private val projectDao: ProjectDao,
    private val json: Json
) : ProjectRepository {

    override fun observeProjects(): Flow<List<VideoProject>> =
        projectDao.observeAllProjects().map { list -> list.map { it.toDomain() } }

    override fun observePendingRecoveries(): Flow<List<VideoProject>> =
        projectDao.observePendingRecoveries().map { list -> list.map { it.toDomain() } }

    override fun observeProject(projectId: String): Flow<VideoProject?> =
        projectDao.observeProjectById(projectId).map { it?.toDomain() }

    override fun observeProjectVersions(projectId: String): Flow<List<ProjectVersion>> =
        projectDao.observeVersionsForProject(projectId).map { list -> list.map { it.toDomain() } }

    override suspend fun getProject(projectId: String): VideoProject? =
        projectDao.getProjectById(projectId)?.toDomain()

    override suspend fun createProject(
        title: String,
        aspectRatio: AspectRatioPreset,
        resolution: ResolutionPreset,
        frameRate: Int
    ): Result<VideoProject> = runCatchingExceptCancellation {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Project title cannot be empty." }

        val now = System.currentTimeMillis()
        val projectId = UUID.randomUUID().toString()
        val manifest = TimelineManifest(
            projectId = projectId,
            aspectRatio = aspectRatio,
            resolution = resolution,
            frameRate = frameRate
        )
        val manifestJson = json.encodeToString(manifest)

        val entity = ProjectEntity(
            id = projectId,
            title = cleanTitle,
            aspectRatio = aspectRatio.name,
            resolution = resolution.name,
            frameRate = frameRate,
            durationMs = 0L,
            thumbnailPath = null,
            timelineManifestJson = manifestJson,
            createdAt = now,
            updatedAt = now,
            hasPendingRecovery = false,
            isCloudSynced = false
        )
        projectDao.upsertProject(entity)

        val initialVersion = ProjectVersionEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            label = "Initial Project Setup",
            snapshotJson = manifestJson,
            createdAt = now
        )
        projectDao.insertVersion(initialVersion)
        entity.toDomain()
    }

    override suspend fun renameProject(projectId: String, newTitle: String): Result<Unit> =
        runCatchingExceptCancellation {
            val cleanTitle = newTitle.trim()
            require(cleanTitle.isNotEmpty()) { "Project title cannot be empty." }
            projectDao.renameProject(projectId, cleanTitle, System.currentTimeMillis())
        }

    override suspend fun duplicateProject(projectId: String): Result<VideoProject> =
        runCatchingExceptCancellation {
            val source = projectDao.getProjectById(projectId)
                ?: error("Source project not found.")
            val now = System.currentTimeMillis()
            val copyId = UUID.randomUUID().toString()
            val copyEntity = source.copy(
                id = copyId,
                title = "${source.title} (Copy)",
                createdAt = now,
                updatedAt = now,
                hasPendingRecovery = false,
                isCloudSynced = false
            )
            projectDao.upsertProject(copyEntity)
            projectDao.insertVersion(
                ProjectVersionEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = copyId,
                    label = "Duplicated from ${source.title}",
                    snapshotJson = copyEntity.timelineManifestJson,
                    createdAt = now
                )
            )
            copyEntity.toDomain()
        }

    override suspend fun deleteProject(projectId: String): Result<Unit> =
        runCatchingExceptCancellation {
            projectDao.deleteProjectById(projectId)
        }

    override suspend fun saveVersionSnapshot(
        projectId: String,
        label: String
    ): Result<ProjectVersion> = runCatchingExceptCancellation {
        val project = projectDao.getProjectById(projectId)
            ?: error("Project not found.")
        val now = System.currentTimeMillis()
        val version = ProjectVersionEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            label = label.trim().ifEmpty { "Manual Snapshot" },
            snapshotJson = project.timelineManifestJson,
            createdAt = now
        )
        projectDao.insertVersion(version)
        version.toDomain()
    }

    override suspend fun restoreVersion(projectId: String, versionId: String): Result<Unit> =
        runCatchingExceptCancellation {
            val project = projectDao.getProjectById(projectId) ?: error("Project not found.")
            val version = projectDao.getVersionById(versionId) ?: error("Version snapshot not found.")
            val now = System.currentTimeMillis()
            projectDao.upsertProject(
                project.copy(
                    timelineManifestJson = version.snapshotJson,
                    updatedAt = now,
                    hasPendingRecovery = false
                )
            )
        }

    override suspend fun saveTimelineState(
        projectId: String,
        timelineJson: String,
        durationMs: Long,
        isAutosave: Boolean
    ): Result<Unit> = runCatchingExceptCancellation {
        val existing = projectDao.getProjectById(projectId) ?: error("Project not found.")
        projectDao.upsertProject(
            existing.copy(
                timelineManifestJson = timelineJson,
                durationMs = durationMs.coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis(),
                hasPendingRecovery = isAutosave
            )
        )
    }

    override suspend fun markRecoveryHandled(projectId: String): Result<Unit> =
        runCatchingExceptCancellation {
            projectDao.setPendingRecovery(projectId, false, System.currentTimeMillis())
        }

    override suspend fun importProjectJson(rawJson: String): Result<VideoProject> =
        runCatchingExceptCancellation {
            val portable = json.decodeFromString<PortableProjectFile>(rawJson)
            val now = System.currentTimeMillis()
            val newId = UUID.randomUUID().toString()
            val entity = ProjectEntity(
                id = newId,
                title = "${portable.title.trim().ifEmpty { "Imported Project" }} (Imported)",
                aspectRatio = portable.aspectRatio.name,
                resolution = portable.resolution.name,
                frameRate = portable.frameRate,
                durationMs = portable.durationMs.coerceAtLeast(0L),
                thumbnailPath = null,
                timelineManifestJson = portable.timelineManifestJson,
                createdAt = now,
                updatedAt = now,
                hasPendingRecovery = false,
                isCloudSynced = false
            )
            projectDao.upsertProject(entity)
            projectDao.insertVersion(
                ProjectVersionEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = newId,
                    label = "Imported Project Manifest",
                    snapshotJson = entity.timelineManifestJson,
                    createdAt = now
                )
            )
            entity.toDomain()
        }

    override suspend fun exportProjectJson(projectId: String): Result<String> =
        runCatchingExceptCancellation {
            val project = projectDao.getProjectById(projectId)?.toDomain()
                ?: error("Project not found.")
            val portable = PortableProjectFile(
                title = project.title,
                aspectRatio = project.aspectRatio,
                resolution = project.resolution,
                frameRate = project.frameRate,
                durationMs = project.durationMs,
                timelineManifestJson = project.timelineManifestJson
            )
            json.encodeToString(portable)
        }

    private fun ProjectEntity.toDomain(): VideoProject = VideoProject(
        id = id,
        title = title,
        aspectRatio = AspectRatioPreset.entries.firstOrNull { it.name == aspectRatio }
            ?: AspectRatioPreset.RATIO_9_16,
        resolution = ResolutionPreset.entries.firstOrNull { it.name == resolution }
            ?: ResolutionPreset.RES_1080P,
        frameRate = frameRate,
        durationMs = durationMs,
        thumbnailPath = thumbnailPath,
        timelineManifestJson = timelineManifestJson,
        createdAt = createdAt,
        updatedAt = updatedAt,
        hasPendingRecovery = hasPendingRecovery,
        isCloudSynced = isCloudSynced
    )

    private fun ProjectVersionEntity.toDomain(): ProjectVersion = ProjectVersion(
        id = id,
        projectId = projectId,
        label = label,
        snapshotJson = snapshotJson,
        createdAt = createdAt
    )

    private inline fun <T> runCatchingExceptCancellation(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
