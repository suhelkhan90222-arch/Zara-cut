package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.ZaraCutDatabase
import com.example.core.model.AspectRatioPreset
import com.example.core.model.ResolutionPreset
import com.example.data.repository.LocalProjectRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: ZaraCutDatabase
    private lateinit var repository: LocalProjectRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ZaraCutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LocalProjectRepository(
            projectDao = database.projectDao(),
            json = Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ZaraCut AI", context.getString(R.string.app_name))
    }

    @Test
    fun `create rename duplicate export import and delete project lifecycle`() = runTest {
        val created = repository.createProject(
            title = "Trailer Cut",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 60
        ).getOrThrow()

        assertEquals("Trailer Cut", created.title)
        assertEquals(60, created.frameRate)

        repository.renameProject(created.id, "Trailer Cut Final").getOrThrow()
        val renamed = repository.getProject(created.id)
        assertNotNull(renamed)
        assertEquals("Trailer Cut Final", renamed?.title)

        val duplicated = repository.duplicateProject(created.id).getOrThrow()
        assertEquals("Trailer Cut Final (Copy)", duplicated.title)

        val exportedJson = repository.exportProjectJson(created.id).getOrThrow()
        val imported = repository.importProjectJson(exportedJson).getOrThrow()
        assertTrue(imported.title.contains("Imported"))

        val allProjects = repository.observeProjects().first()
        assertEquals(3, allProjects.size)

        repository.deleteProject(duplicated.id).getOrThrow()
        assertEquals(2, repository.observeProjects().first().size)
    }
}
