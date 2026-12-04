package com.example

import com.example.core.model.AspectRatioPreset
import com.example.core.model.MediaKind
import com.example.core.model.ResolutionPreset
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineManifest
import com.example.core.model.TimelineState
import com.example.core.model.TrackType
import com.example.core.model.VideoProject
import com.example.domain.timeline.TimelineOperations
import com.example.domain.timeline.TimelineSerializer
import com.example.domain.timeline.UndoRedoStack
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEngineTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun sampleProject(): VideoProject {
        val manifest = TimelineManifest(
            projectId = "proj_1",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 30
        )
        return VideoProject(
            id = "proj_1",
            title = "M2 Test Project",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 30,
            durationMs = 0L,
            thumbnailPath = null,
            timelineManifestJson = json.encodeToString(manifest),
            createdAt = 1L,
            updatedAt = 1L,
            hasPendingRecovery = false,
            isCloudSynced = false
        )
    }

    @Test
    fun `migrates M1 manifest cleanly to multi-track timeline`() {
        val state = TimelineSerializer.deserializeOrMigrate(sampleProject(), json)
        assertEquals(4, state.tracks.size)
        assertEquals(TrackType.VIDEO, state.tracks[0].type)
        assertEquals(TrackType.AUDIO, state.tracks[3].type)
    }

    @Test
    fun `track controls add rename lock mute visibility and reorder work`() {
        var state = TimelineState.defaultForProject(sampleProject())
        state = TimelineOperations.addTrack(state, TrackType.PIP, "Facecam PIP")
        assertEquals(5, state.tracks.size)
        val pipTrack = state.tracks.last()
        assertEquals("Facecam PIP", pipTrack.name)

        state = TimelineOperations.renameTrack(state, pipTrack.id, "Overlay Cam")
        assertEquals("Overlay Cam", state.tracks.first { it.id == pipTrack.id }.name)

        state = TimelineOperations.toggleVisibility(state, pipTrack.id)
        assertFalse(state.tracks.first { it.id == pipTrack.id }.isVisible)

        state = TimelineOperations.toggleMute(state, pipTrack.id)
        assertTrue(state.tracks.first { it.id == pipTrack.id }.isMuted)

        state = TimelineOperations.toggleLock(state, pipTrack.id)
        assertTrue(state.tracks.first { it.id == pipTrack.id }.isLocked)

        val reordered = TimelineOperations.reorderTrack(state, pipTrack.id, moveUp = true)
        assertEquals(3, reordered.tracks.first { it.id == pipTrack.id }.orderIndex)
    }

    @Test
    fun `append move snap magnetic and locked track protection work`() {
        var state = TimelineState.defaultForProject(sampleProject())
        val clip1 = TimelineClip(
            id = "c1",
            trackId = "",
            mediaUri = "content://video/1",
            displayName = "Intro.mp4",
            mediaKind = MediaKind.VIDEO,
            sourceDurationMs = 3_000L
        )
        val clip2 = TimelineClip(
            id = "c2",
            trackId = "",
            mediaUri = "content://video/2",
            displayName = "Main.mp4",
            mediaKind = MediaKind.VIDEO,
            sourceDurationMs = 4_000L
        )
        val audio1 = TimelineClip(
            id = "a1",
            trackId = "",
            mediaUri = "content://audio/1",
            displayName = "Beat.mp3",
            mediaKind = MediaKind.AUDIO,
            sourceDurationMs = 5_000L
        )

        state = TimelineOperations.appendClipsToMatchingTrack(state, listOf(clip1, clip2, audio1))
        assertEquals(7_000L, state.totalDurationMs)

        val videoTrack = state.tracks.first { it.type == TrackType.VIDEO }
        assertEquals(0L, videoTrack.clips[0].timelineStartMs)
        assertEquals(3_000L, videoTrack.clips[1].timelineStartMs)

        // Snap near playhead (1000ms within 350ms threshold)
        val snapped = TimelineOperations.moveClip(
            state = state.copy(isMagnetic = false, isSnapEnabled = true),
            clipId = "c2",
            requestedStartMs = 1_150L,
            playheadMs = 1_000L
        )
        assertEquals(1_000L, snapped.tracks.first { it.type == TrackType.VIDEO }.clips.first { it.id == "c2" }.timelineStartMs)

        // Active clip lookup respects visibility and mute
        assertEquals("c1", TimelineOperations.activeVisualClipAt(state, 1_500L)?.id)
        assertEquals("a1", TimelineOperations.activeAudioClipAt(state, 1_500L)?.id)

        val hiddenState = TimelineOperations.toggleVisibility(state, videoTrack.id)
        assertNull(TimelineOperations.activeVisualClipAt(hiddenState, 1_500L))

        // Locked track blocks removal
        val lockedState = TimelineOperations.toggleLock(state, videoTrack.id)
        val afterBlockedDelete = TimelineOperations.removeClips(lockedState, setOf("c1"))
        assertEquals(2, afterBlockedDelete.tracks.first { it.id == videoTrack.id }.clips.size)

        // Magnetic removal packs remaining clips to 0ms
        val afterMagneticDelete = TimelineOperations.removeClips(state, setOf("c1"))
        val remaining = afterMagneticDelete.tracks.first { it.id == videoTrack.id }.clips
        assertEquals(1, remaining.size)
        assertEquals(0L, remaining.first().timelineStartMs)
    }

    @Test
    fun `undo redo stack restores timeline history accurately`() {
        val stack = UndoRedoStack<TimelineState>()
        val s0 = TimelineState.defaultForProject(sampleProject())
        val s1 = TimelineOperations.addTrack(s0, TrackType.TEXT, "Subtitles")
        stack.record(s0)

        assertTrue(stack.canUndo)
        assertFalse(stack.canRedo)

        val undone = stack.undo(s1)
        assertNotNull(undone)
        assertEquals(4, undone?.tracks?.size)
        assertTrue(stack.canRedo)

        val redone = stack.redo(undone!!)
        assertEquals(5, redone?.tracks?.size)
    }
}
