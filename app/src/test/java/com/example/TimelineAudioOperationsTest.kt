package com.example

import com.example.core.media.WaveformAndBeatAnalyzer
import com.example.core.model.AspectRatioPreset
import com.example.core.model.AudioEffectsSpec
import com.example.core.model.AudioEqPreset
import com.example.core.model.AudioEqSpec
import com.example.core.model.AudioReverbPreset
import com.example.core.model.EasingCurve
import com.example.core.model.MediaKind
import com.example.core.model.ResolutionPreset
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineState
import com.example.core.model.TrackType
import com.example.core.model.VideoProject
import com.example.domain.timeline.TimelineAudioOperations
import com.example.domain.timeline.TimelineOperations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineAudioOperationsTest {

    private fun sampleState(withClips: List<TimelineClip> = emptyList()): TimelineState {
        val project = VideoProject(
            id = "proj_audio_test",
            title = "Audio Test",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 30,
            durationMs = 10_000L,
            thumbnailPath = null,
            timelineManifestJson = "{}",
            createdAt = 1L,
            updatedAt = 1L,
            hasPendingRecovery = false,
            isCloudSynced = false
        )
        val base = TimelineState.defaultForProject(project)
        return TimelineOperations.appendClipsToMatchingTrack(base, withClips)
    }

    @Test
    fun waveformAnalyzer_extractsPeaksAndDetectsBeatOnsets() {
        // Synthetic energy pulses every 500ms (~120 BPM) across 3 seconds
        val frames = (0..60).map { idx ->
            val ts = idx * 50L
            val isPulse = idx % 10 == 0 && idx > 0
            val energy = if (isPulse) 0.85f else 0.08f
            ts to energy
        }
        val analysis = WaveformAndBeatAnalyzer.analyzeEnergyFrames(
            energyFrames = frames,
            durationMs = 3_000L,
            targetBuckets = 32
        )
        assertTrue(analysis.hasAudioTrack)
        assertEquals(32, analysis.peaks.size)
        assertTrue(analysis.beatTimestampsMs.size >= 4)
        assertTrue(analysis.estimatedBpm in 105..135)
    }

    @Test
    fun effectiveGain_interpolatesKeyframesFadesAndAutoDucking() {
        val musicClip = TimelineClip(
            id = "music_1",
            trackId = "track_a1",
            mediaUri = "file:///music.m4a",
            displayName = "BGM",
            mediaKind = MediaKind.AUDIO,
            sourceDurationMs = 10_000L,
            timelineStartMs = 0L,
            volume = 1.0f
        )
        var state = sampleState(listOf(musicClip))
        state = TimelineAudioOperations.updateAudioVolumeAndFade(
            state = state,
            clipId = "music_1",
            fadeInMs = 1_000L,
            fadeOutMs = 1_000L
        )
        state = TimelineAudioOperations.upsertAudioKeyframeAt(state, "music_1", 2_000L, 1.0f, EasingCurve.LINEAR)
        state = TimelineAudioOperations.upsertAudioKeyframeAt(state, "music_1", 4_000L, 0.4f, EasingCurve.LINEAR)

        val updatedMusic = state.tracks.flatMap { it.clips }.first { it.id == "music_1" }
        // Halfway through fade in (500ms) -> ~0.5
        assertEquals(0.5f, updatedMusic.evaluateEffectiveGainAt(500L), 0.05f)
        // Midpoint between keyframe 2000ms (1.0) and 4000ms (0.4) at 3000ms -> 0.7
        assertEquals(0.7f, updatedMusic.evaluateEffectiveGainAt(3_000L), 0.05f)
        // Ducked by 60% when dialogue plays -> 0.7 * 0.4 = 0.28
        assertEquals(0.28f, updatedMusic.evaluateEffectiveGainAt(3_000L, isDuckedByDialogue = true, duckReduction = 0.6f), 0.05f)
        // Fade out at 9500ms (500ms before 10_000ms end; last kf is 0.4) -> 0.4 * 0.5 = 0.2
        assertEquals(0.2f, updatedMusic.evaluateEffectiveGainAt(9_500L), 0.05f)
    }

    @Test
    fun voiceOverInsertion_createsDedicatedTrackAndTriggersAutoDuckingAndEq() {
        val musicClip = TimelineClip(
            id = "bgm_1",
            trackId = "",
            mediaUri = "file:///bgm.m4a",
            displayName = "Music",
            mediaKind = MediaKind.AUDIO,
            sourceDurationMs = 12_000L,
            timelineStartMs = 0L
        )
        var state = sampleState(listOf(musicClip))
        val (withVo, voClip) = TimelineAudioOperations.addVoiceOverClip(
            state = state,
            uriString = "file:///vo.m4a",
            displayName = "Voice-Over 1",
            durationMs = 3_000L,
            playheadMs = 2_000L,
            beatTimestampsMs = listOf(500L, 1_500L)
        )
        state = withVo

        assertTrue(voClip.isVoiceOver)
        assertTrue(voClip.audioEffects.duckOtherTracksWhenActive)
        assertTrue(state.tracks.count { it.type == TrackType.AUDIO } >= 2)

        // Music clip should be ducked at 3_000ms while VO (2_000..5_000) is active
        val (duckedDuringVo, amount) = TimelineAudioOperations.isClipDuckedAt(state, "bgm_1", 3_000L)
        assertTrue(duckedDuringVo)
        assertEquals(0.65f, amount, 0.01f)

        // Voice-Over clip does not duck itself
        val (voDuckedBySelf, _) = TimelineAudioOperations.isClipDuckedAt(state, voClip.id, 3_000L)
        assertFalse(voDuckedBySelf)

        // Not ducked outside VO span
        val (duckedAfterVo, _) = TimelineAudioOperations.isClipDuckedAt(state, "bgm_1", 7_000L)
        assertFalse(duckedAfterVo)

        // Apply EQ and Reverb
        state = TimelineAudioOperations.updateAudioEq(state, voClip.id, AudioEqSpec.fromPreset(AudioEqPreset.VOICE_CLARITY))
        state = TimelineAudioOperations.updateAudioEffects(
            state,
            voClip.id,
            AudioEffectsSpec(reverbPreset = AudioReverbPreset.STUDIO_HALL, reverbWetMix = 0.35f, duckOtherTracksWhenActive = true)
        )
        val refreshedVo = state.tracks.flatMap { it.clips }.first { it.id == voClip.id }
        assertEquals(AudioEqPreset.VOICE_CLARITY, refreshedVo.audioEq.preset)
        assertEquals(AudioReverbPreset.STUDIO_HALL, refreshedVo.audioEffects.reverbPreset)
    }

    @Test
    fun beatMarkers_enableNextBeatJumpAndSnapToBeatMove() {
        val musicClip = TimelineClip(
            id = "bgm_beat",
            trackId = "",
            mediaUri = "file:///beat.m4a",
            displayName = "Beat Track",
            mediaKind = MediaKind.AUDIO,
            sourceDurationMs = 8_000L,
            beatTimestampsMs = listOf(1_000L, 2_000L, 3_000L)
        )
        val bRoll = TimelineClip(
            id = "v_1",
            trackId = "",
            mediaUri = "file:///broll.mp4",
            displayName = "B-Roll",
            mediaKind = MediaKind.VIDEO,
            sourceDurationMs = 1_500L
        )
        var state = sampleState(listOf(musicClip, bRoll))
        val nextBeat = TimelineAudioOperations.nextBeatAfter(state, 1_100L)
        assertNotNull(nextBeat)
        assertEquals(2_000L, nextBeat)

        // Disable magnetic packing temporarily and verify snap-to-beat at ~2_080ms snaps cleanly to 2_000ms
        state = state.copy(isMagnetic = false, isSnapEnabled = true)
        val snapped = TimelineOperations.moveClip(state, "v_1", requestedStartMs = 2_080L, playheadMs = 0L)
        val movedVideo = snapped.tracks.flatMap { it.clips }.first { it.id == "v_1" }
        assertEquals(2_000L, movedVideo.timelineStartMs)
    }
}
