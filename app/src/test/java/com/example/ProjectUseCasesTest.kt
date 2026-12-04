package com.example

import com.example.core.common.FormatUtils
import com.example.core.model.AspectRatioPreset
import com.example.core.model.ProjectSortOrder
import com.example.core.model.ResolutionPreset
import com.example.core.model.VideoProject
import com.example.domain.usecase.FilterAndSortProjectsUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectUseCasesTest {

    private val filterAndSort = FilterAndSortProjectsUseCase()

    private val sampleProjects = listOf(
        VideoProject(
            id = "1",
            title = "Zebra Vlog",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 30,
            durationMs = 15_000L,
            thumbnailPath = null,
            timelineManifestJson = "{}",
            createdAt = 100L,
            updatedAt = 200L,
            hasPendingRecovery = false,
            isCloudSynced = false
        ),
        VideoProject(
            id = "2",
            title = "Alpha Reel",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            resolution = ResolutionPreset.RES_1440P,
            frameRate = 60,
            durationMs = 45_000L,
            thumbnailPath = null,
            timelineManifestJson = "{}",
            createdAt = 150L,
            updatedAt = 300L,
            hasPendingRecovery = false,
            isCloudSynced = false
        )
    )

    @Test
    fun `filter and sort orders projects correctly`() {
        val byName = filterAndSort(sampleProjects, "", ProjectSortOrder.NAME_ASC)
        assertEquals(listOf("Alpha Reel", "Zebra Vlog"), byName.map { it.title })

        val byDuration = filterAndSort(sampleProjects, "", ProjectSortOrder.DURATION_DESC)
        assertEquals(listOf("Alpha Reel", "Zebra Vlog"), byDuration.map { it.title })

        val filtered = filterAndSort(sampleProjects, "zebra", ProjectSortOrder.LAST_EDITED)
        assertEquals(1, filtered.size)
        assertEquals("Zebra Vlog", filtered.first().title)
    }

    @Test
    fun `duration formatting renders mm_ss and hh_mm_ss`() {
        assertEquals("00:45", FormatUtils.formatDurationMs(45_000L))
        assertEquals("01:02:05", FormatUtils.formatDurationMs(3_725_000L))
    }
}
