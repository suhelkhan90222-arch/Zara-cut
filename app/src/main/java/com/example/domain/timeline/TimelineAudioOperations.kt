package com.example.domain.timeline

import com.example.core.model.AudioEffectsSpec
import com.example.core.model.AudioEqSpec
import com.example.core.model.AudioFadeSpec
import com.example.core.model.AudioKeyframe
import com.example.core.model.EasingCurve
import com.example.core.model.MediaKind
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineState
import com.example.core.model.TrackType
import java.util.UUID
import kotlin.math.abs

object TimelineAudioOperations {

    fun updateAudioVolumeAndFade(
        state: TimelineState,
        clipId: String,
        volume: Float? = null,
        fadeInMs: Long? = null,
        fadeOutMs: Long? = null
    ): TimelineState {
        return updateAudioCapableClip(state, clipId) { clip ->
            val maxFade = (clip.durationMs / 2L).coerceAtLeast(0L)
            val nextFade = AudioFadeSpec(
                fadeInMs = (fadeInMs ?: clip.audioFade.fadeInMs).coerceIn(0L, maxOf(5_000L, maxFade)),
                fadeOutMs = (fadeOutMs ?: clip.audioFade.fadeOutMs).coerceIn(0L, maxOf(5_000L, maxFade))
            )
            clip.copy(
                volume = (volume ?: clip.volume).coerceIn(0f, 2.0f),
                audioFade = nextFade
            )
        }
    }

    fun upsertAudioKeyframeAt(
        state: TimelineState,
        clipId: String,
        timelineTimeMs: Long,
        volume: Float,
        easing: EasingCurve = EasingCurve.LINEAR
    ): TimelineState {
        return updateAudioCapableClip(state, clipId) { clip ->
            val localOffset = (timelineTimeMs - clip.timelineStartMs).coerceIn(0L, clip.durationMs)
            val existing = clip.audioKeyframes.firstOrNull { abs(it.timeOffsetMs - localOffset) <= 100L }
            val newKf = AudioKeyframe(
                id = existing?.id ?: "akf_${UUID.randomUUID().toString().take(8)}",
                timeOffsetMs = localOffset,
                volume = volume.coerceIn(0f, 2.0f),
                easing = easing
            )
            val updated = (clip.audioKeyframes.filterNot { it.id == newKf.id } + newKf)
                .sortedBy { it.timeOffsetMs }
            clip.copy(audioKeyframes = updated)
        }
    }

    fun deleteAudioKeyframe(
        state: TimelineState,
        clipId: String,
        keyframeId: String
    ): TimelineState {
        return updateAudioCapableClip(state, clipId) { clip ->
            clip.copy(audioKeyframes = clip.audioKeyframes.filterNot { it.id == keyframeId })
        }
    }

    fun updateAudioEq(
        state: TimelineState,
        clipId: String,
        eqSpec: AudioEqSpec
    ): TimelineState {
        return updateAudioCapableClip(state, clipId) { clip ->
            clip.copy(audioEq = eqSpec)
        }
    }

    fun updateAudioEffects(
        state: TimelineState,
        clipId: String,
        effectsSpec: AudioEffectsSpec
    ): TimelineState {
        return updateAudioCapableClip(state, clipId) { clip ->
            clip.copy(
                audioEffects = effectsSpec.copy(
                    noiseReductionStrength = effectsSpec.noiseReductionStrength.coerceIn(0f, 1f),
                    reverbWetMix = effectsSpec.reverbWetMix.coerceIn(0f, 1f),
                    echoDelayMs = effectsSpec.echoDelayMs.coerceIn(0L, 600L),
                    echoFeedback = effectsSpec.echoFeedback.coerceIn(0f, 0.75f),
                    duckAmount = effectsSpec.duckAmount.coerceIn(0.1f, 0.9f)
                )
            )
        }
    }

    fun setClipBeats(
        state: TimelineState,
        clipId: String,
        beatTimestampsMs: List<Long>
    ): TimelineState {
        return updateAudioCapableClip(state, clipId) { clip ->
            clip.copy(beatTimestampsMs = beatTimestampsMs.filter { it >= 0L }.distinct().sorted())
        }
    }

    fun addVoiceOverClip(
        state: TimelineState,
        uriString: String,
        displayName: String,
        durationMs: Long,
        playheadMs: Long,
        beatTimestampsMs: List<Long> = emptyList()
    ): Pair<TimelineState, TimelineClip> {
        var working = state
        var voTrack = working.tracks.firstOrNull {
            it.type == TrackType.AUDIO && !it.isLocked && it.name.contains("Voice", ignoreCase = true)
        } ?: working.tracks.lastOrNull { it.type == TrackType.AUDIO && !it.isLocked }

        if (voTrack == null) {
            working = TimelineOperations.addTrack(working, TrackType.AUDIO, "A2 Voice-Over")
            voTrack = working.tracks.last()
        } else if (voTrack.clips.any { playheadMs in it.timelineStartMs until it.timelineEndMs }) {
            // Avoid overlapping an existing audio clip on the same lane when adding voice-over
            val hasDedicatedVo = working.tracks.any { it.type == TrackType.AUDIO && !it.isLocked && it.id != voTrack.id }
            if (!hasDedicatedVo) {
                working = TimelineOperations.addTrack(working, TrackType.AUDIO, "A2 Voice-Over")
                voTrack = working.tracks.last()
            } else {
                voTrack = working.tracks.first { it.type == TrackType.AUDIO && !it.isLocked && it.id != voTrack.id }
            }
        }

        val cleanDur = durationMs.coerceAtLeast(500L)
        val clip = TimelineClip(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            trackId = voTrack.id,
            mediaUri = uriString,
            displayName = displayName,
            mediaKind = MediaKind.AUDIO,
            sourceDurationMs = cleanDur,
            trimStartMs = 0L,
            trimEndMs = cleanDur,
            timelineStartMs = playheadMs.coerceAtLeast(0L),
            isVoiceOver = true,
            audioEffects = AudioEffectsSpec(duckOtherTracksWhenActive = true, duckAmount = 0.65f),
            beatTimestampsMs = beatTimestampsMs
        )
        val updated = working.copy(
            tracks = working.tracks.map { track ->
                if (track.id == voTrack.id) {
                    track.copy(clips = (track.clips + clip).sortedBy { it.timelineStartMs })
                } else {
                    track
                }
            }
        )
        return updated to clip
    }

    fun isClipDuckedAt(
        state: TimelineState,
        clipId: String,
        timelineTimeMs: Long
    ): Pair<Boolean, Float> {
        val activeDuckers = state.tracks
            .filter { !it.isMuted }
            .flatMap { it.clips }
            .filter { clip ->
                clip.id != clipId &&
                    (clip.mediaKind == MediaKind.AUDIO || (clip.mediaKind == MediaKind.VIDEO && !clip.isAudioDetached)) &&
                    clip.audioEffects.duckOtherTracksWhenActive &&
                    timelineTimeMs in clip.timelineStartMs until clip.timelineEndMs
            }
        if (activeDuckers.isEmpty()) return false to 0f
        val maxDuck = activeDuckers.maxOf { it.audioEffects.duckAmount }
        return true to maxDuck
    }

    fun allTimelineBeatMarkers(state: TimelineState): List<Long> {
        return state.tracks
            .filter { !it.isMuted }
            .flatMap { it.clips }
            .flatMap { clip ->
                if (clip.beatTimestampsMs.isEmpty()) emptyList()
                else {
                    clip.beatTimestampsMs.mapNotNull { sourceBeatMs ->
                        if (sourceBeatMs in clip.trimStartMs..clip.trimEndMs) {
                            val offset = ((sourceBeatMs - clip.trimStartMs) / clip.effectiveSpeed).toLong()
                            (clip.timelineStartMs + offset).coerceIn(clip.timelineStartMs, clip.timelineEndMs)
                        } else {
                            null
                        }
                    }
                }
            }
            .distinct()
            .sorted()
    }

    fun nextBeatAfter(state: TimelineState, playheadMs: Long): Long? {
        val beats = allTimelineBeatMarkers(state)
        return beats.firstOrNull { it > playheadMs + 40L } ?: beats.firstOrNull()
    }

    private inline fun updateAudioCapableClip(
        state: TimelineState,
        clipId: String,
        transform: (TimelineClip) -> TimelineClip
    ): TimelineState {
        val owner = state.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return state
        if (owner.isLocked) return state
        val target = owner.clips.firstOrNull { it.id == clipId } ?: return state
        if (target.mediaKind != MediaKind.AUDIO && target.mediaKind != MediaKind.VIDEO) return state
        return state.copy(
            tracks = state.tracks.map { track ->
                if (track.id != owner.id) track
                else track.copy(
                    clips = track.clips.map { clip ->
                        if (clip.id == clipId) transform(clip) else clip
                    }
                )
            }
        )
    }
}
