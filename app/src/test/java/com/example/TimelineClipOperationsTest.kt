package com.example

import com.example.core.model.AspectRatioPreset
import com.example.core.model.MediaKind
import com.example.core.model.ResolutionPreset
import com.example.core.model.SpeedCurvePreset
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineState
import com.example.core.model.TrackType
import com.example.core.model.VideoProject
import com.example.domain.timeline.TimelineClipOperations
import com.example.domain.timeline.TimelineOperations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineClipOperationsTest {

    private fun baseState(): Pair<TimelineState, TimelineClip> {
        val project = VideoProject(
            id = "proj_m3",
            title = "M3 Editing Test",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 30,
            durationMs = 0L,
            thumbnailPath = null,
            timelineManifestJson = "{}",
            createdAt = 1L,
            updatedAt = 1L,
            hasPendingRecovery = false,
            isCloudSynced = false
        )
        val clip = TimelineClip(
            id = "clip_1",
            trackId = "",
            mediaUri = "content://media/video1",
            displayName = "ClipOne.mp4",
            mediaKind = MediaKind.VIDEO,
            sourceDurationMs = 10_000L,
            trimStartMs = 0L,
            trimEndMs = 10_000L
        )
        val state = TimelineOperations.appendClipsToMatchingTrack(
            TimelineState.defaultForProject(project),
            listOf(clip)
        )
        val placed = state.tracks.first { it.type == TrackType.VIDEO }.clips.first()
        return state to placed
    }

    @Test
    fun `trim and duration control update bounds and ripple magnetic timeline`() {
        val (s0, c1) = baseState()
        val c2 = TimelineClip(
            id = "clip_2",
            trackId = "",
            mediaUri = "content://media/img1",
            displayName = "Still.jpg",
            mediaKind = MediaKind.IMAGE,
            sourceDurationMs = 4_000L
        )
        var state = TimelineOperations.appendClipsToMatchingTrack(s0, listOf(c2))

        state = TimelineClipOperations.trimClip(state, c1.id, 2_000L, 6_000L)
        val videoClips = state.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(4_000L, videoClips[0].durationMs)
        assertEquals(4_000L, videoClips[1].timelineStartMs)

        // Image still duration can extend past initial 4s
        state = TimelineClipOperations.setClipDuration(state, c2.id, 12_000L)
        val updatedImage = state.tracks.first { it.type == TrackType.VIDEO }.clips[1]
        assertEquals(12_000L, updatedImage.durationMs)
    }

    @Test
    fun `split duplicate merge and paste work cleanly`() {
        val (s0, c1) = baseState()
        val splitState = TimelineClipOperations.splitClipAt(s0, c1.id, 4_000L)
        val halves = splitState.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(2, halves.size)
        assertEquals(4_000L, halves[0].durationMs)
        assertEquals(6_000L, halves[1].durationMs)
        assertEquals(4_000L, halves[1].timelineStartMs)

        // Merge back contiguous halves of same source
        val merged = TimelineClipOperations.mergeClips(splitState, setOf(halves[0].id, halves[1].id))
        assertTrue(merged.merged)
        val mergedClips = merged.state.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(1, mergedClips.size)
        assertEquals(10_000L, mergedClips.first().durationMs)

        // Duplicate and paste
        val duplicated = TimelineClipOperations.duplicateClip(merged.state, mergedClips.first().id)
        assertEquals(2, duplicated.tracks.first { it.type == TrackType.VIDEO }.clips.size)

        val pasted = TimelineClipOperations.pasteClipAt(duplicated, mergedClips.first(), 20_000L)
        assertEquals(3, pasted.tracks.first { it.type == TrackType.VIDEO }.clips.size)
    }

    @Test
    fun `rearrange clip order swaps sequence cleanly`() {
        val (s0, c1) = baseState()
        val c2 = TimelineClip(
            id = "clip_2",
            trackId = "",
            mediaUri = "content://media/video2",
            displayName = "Second.mp4",
            mediaKind = MediaKind.VIDEO,
            sourceDurationMs = 3_000L
        )
        val s1 = TimelineOperations.appendClipsToMatchingTrack(s0, listOf(c2))
        val swapped = TimelineClipOperations.rearrangeClipOrder(s1, c2.id, moveEarlier = true)
        val clips = swapped.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(c2.id, clips[0].id)
        assertEquals(0L, clips[0].timelineStartMs)
        assertEquals(c1.id, clips[1].id)
        assertEquals(3_000L, clips[1].timelineStartMs)
    }

    @Test
    fun `speed speedCurve and reverse map duration and source positions accurately`() {
        val (s0, c1) = baseState()
        val fast = TimelineClipOperations.updateClipSpeed(s0, c1.id, 2.0f)
        val fastClip = fast.tracks.first { it.type == TrackType.VIDEO }.clips.first()
        assertEquals(5_000L, fastClip.durationMs)
        assertEquals(5_000L, fastClip.sourcePositionAt(2_500L))

        val curved = TimelineClipOperations.updateClipSpeedCurve(fast, c1.id, SpeedCurvePreset.HERO)
        val curvedClip = curved.tracks.first { it.type == TrackType.VIDEO }.clips.first()
        assertEquals(SpeedCurvePreset.HERO, curvedClip.speedCurvePreset)
        assertTrue(curvedClip.durationMs > 10_000L)

        val reversed = TimelineClipOperations.toggleReverseClip(fast, c1.id)
        val revClip = reversed.tracks.first { it.type == TrackType.VIDEO }.clips.first()
        assertTrue(revClip.isReversed)
        assertEquals(10_000L, revClip.sourcePositionAt(0L))
        assertEquals(0L, revClip.sourcePositionAt(revClip.durationMs))
    }

    @Test
    fun `transform crop replace freeze frame and audio detach work with lock protection`() {
        var (state, c1) = baseState()
        state = TimelineClipOperations.updateClipTransform(
            state = state,
            clipId = c1.id,
            rotationDegrees = 90f,
            flipHorizontal = true,
            flipVertical = false,
            scale = 1.5f,
            offsetX = 0.2f,
            offsetY = -0.1f
        )
        state = TimelineClipOperations.updateClipCrop(state, c1.id, 0.1f, 0.1f, 0.9f, 0.9f)
        val transformed = state.tracks.first { it.type == TrackType.VIDEO }.clips.first()
        assertEquals(90f, transformed.rotationDegrees, 0.01f)
        assertTrue(transformed.flipHorizontal)
        assertTrue(transformed.hasTransformOrCrop)

        // Detach audio
        state = TimelineClipOperations.detachOrExtractAudio(state, c1.id, detachOriginal = true)
        val videoAfterDetach = state.tracks.first { it.type == TrackType.VIDEO }.clips.first()
        val audioClips = state.tracks.first { it.type == TrackType.AUDIO }.clips
        assertTrue(videoAfterDetach.isAudioDetached)
        assertEquals(1, audioClips.size)
        assertEquals(10_000L, audioClips.first().durationMs)

        // Insert freeze frame in the middle splits clip into 3 pieces
        state = TimelineClipOperations.insertFreezeFrameAt(
            state = state,
            targetClipId = c1.id,
            playheadMs = 5_000L,
            freezeUri = "file:///tmp/freeze.png",
            freezeName = "ClipOne Freeze",
            freezeWidth = 1080,
            freezeHeight = 1920,
            freezeDurationMs = 2_000L
        )
        val withFreeze = state.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(3, withFreeze.size)
        assertTrue(withFreeze[1].isFreezeFrame)
        assertEquals(2_000L, withFreeze[1].durationMs)

        // Replace media resets freeze/detach while preserving placement
        state = TimelineClipOperations.replaceClipMedia(
            state = state,
            clipId = withFreeze[1].id,
            newUri = "content://media/new_video",
            newDisplayName = "Replacement.mp4",
            newMediaKind = MediaKind.VIDEO,
            newSourceDurationMs = 6_000L,
            newWidth = 1080,
            newHeight = 1920
        )
        val replacedClip = state.tracks.first { it.type == TrackType.VIDEO }.clips[1]
        assertEquals("Replacement.mp4", replacedClip.displayName)
        assertFalse(replacedClip.isFreezeFrame)
        assertEquals(6_000L, replacedClip.durationMs)

        // Locked track blocks edits
        val videoTrackId = state.tracks.first { it.type == TrackType.VIDEO }.id
        val locked = TimelineOperations.toggleLock(state, videoTrackId)
        val blockedSpeed = TimelineClipOperations.updateClipSpeed(locked, replacedClip.id, 3.0f)
        assertEquals(locked, blockedSpeed)
    }
}
