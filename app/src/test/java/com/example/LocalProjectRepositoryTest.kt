package com.example

import com.example.core.database.ProjectDao
import com.example.core.database.ProjectEntity
import com.example.core.database.ProjectVersionEntity
import com.example.core.model.AspectRatioPreset
import com.example.core.model.ResolutionPreset
import com.example.data.repository.LocalProjectRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LocalProjectRepositoryTest {

    private lateinit var dao: FakeProjectDao
    private lateinit var repository: LocalProjectRepository

    @Before
    fun setUp() {
        dao = FakeProjectDao()
        repository = LocalProjectRepository(
            projectDao = dao,
            json = Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }
        )
    }

    @Test
    fun `create rename duplicate version restore export import and delete work end to end`() = runTest {
        val created = repository.createProject(
            title = "Documentary Intro",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 24
        ).getOrThrow()

        assertEquals("Documentary Intro", created.title)
        assertEquals(24, created.frameRate)

        val versionsAfterCreate = repository.observeProjectVersions(created.id).first()
        assertEquals(1, versionsAfterCreate.size)

        repository.renameProject(created.id, "Documentary Cut 2").getOrThrow()
        assertEquals("Documentary Cut 2", repository.getProject(created.id)?.title)

        val snapshot = repository.saveVersionSnapshot(created.id, "Before Color Pass").getOrThrow()
        assertEquals("Before Color Pass", snapshot.label)
        assertEquals(2, repository.observeProjectVersions(created.id).first().size)

        repository.restoreVersion(created.id, snapshot.id).getOrThrow()

        val copy = repository.duplicateProject(created.id).getOrThrow()
        assertEquals("Documentary Cut 2 (Copy)", copy.title)

        val exported = repository.exportProjectJson(created.id).getOrThrow()
        val imported = repository.importProjectJson(exported).getOrThrow()
        assertTrue(imported.title.contains("(Imported)"))

        assertEquals(3, repository.observeProjects().first().size)

        repository.deleteProject(copy.id).getOrThrow()
        assertNull(repository.getProject(copy.id))
        assertEquals(2, repository.observeProjects().first().size)
    }

    @Test
    fun `empty project title fails validation`() = runTest {
        val result = repository.createProject(
            title = "   ",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 30
        )
        assertTrue(result.isFailure)
    }

    @Test
    fun `markRecoveryHandled clears pending recovery flag`() = runTest {
        val created = repository.createProject(
            title = "Recovered Cut",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 30
        ).getOrThrow()

        dao.setPendingRecovery(created.id, true, System.currentTimeMillis())
        assertEquals(1, repository.observePendingRecoveries().first().size)

        repository.markRecoveryHandled(created.id).getOrThrow()
        assertEquals(0, repository.observePendingRecoveries().first().size)
        assertFalse(repository.getProject(created.id)?.hasPendingRecovery ?: true)
    }
}

private class FakeProjectDao : ProjectDao {
    private val projects = MutableStateFlow<List<ProjectEntity>>(emptyList())
    private val versions = MutableStateFlow<List<ProjectVersionEntity>>(emptyList())

    override fun observeAllProjects(): Flow<List<ProjectEntity>> =
        projects.map { it.sortedByDescending { p -> p.updatedAt } }

    override fun observePendingRecoveries(): Flow<List<ProjectEntity>> =
        projects.map { list -> list.filter { it.hasPendingRecovery } }

    override fun observeProjectById(projectId: String): Flow<ProjectEntity?> =
        projects.map { list -> list.firstOrNull { it.id == projectId } }

    override suspend fun getProjectById(projectId: String): ProjectEntity? =
        projects.value.firstOrNull { it.id == projectId }

    override suspend fun upsertProject(project: ProjectEntity) {
        projects.value = projects.value.filterNot { it.id == project.id } + project
    }

    override suspend fun updateProject(project: ProjectEntity) {
        upsertProject(project)
    }

    override suspend fun renameProject(projectId: String, newTitle: String, updatedAt: Long) {
        projects.value = projects.value.map {
            if (it.id == projectId) it.copy(title = newTitle, updatedAt = updatedAt) else it
        }
    }

    override suspend fun setPendingRecovery(projectId: String, pending: Boolean, updatedAt: Long) {
        projects.value = projects.value.map {
            if (it.id == projectId) it.copy(hasPendingRecovery = pending, updatedAt = updatedAt) else it
        }
    }

    override suspend fun deleteProjectById(projectId: String) {
        projects.value = projects.value.filterNot { it.id == projectId }
        versions.value = versions.value.filterNot { it.projectId == projectId }
    }

    override fun observeVersionsForProject(projectId: String): Flow<List<ProjectVersionEntity>> =
        versions.map { list -> list.filter { it.projectId == projectId }.sortedByDescending { it.createdAt } }

    override suspend fun insertVersion(version: ProjectVersionEntity) {
        versions.value = versions.value.filterNot { it.id == version.id } + version
    }

    override suspend fun getVersionById(versionId: String): ProjectVersionEntity? =
        versions.value.firstOrNull { it.id == versionId }
}
