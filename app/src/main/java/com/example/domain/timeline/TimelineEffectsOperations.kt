package com.example.domain.timeline

import com.example.core.model.ClipBlendMode
import com.example.core.model.ClipKeyframe
import com.example.core.model.ColorGradingSpec
import com.example.core.model.EasingCurve
import com.example.core.model.MaskSpec
import com.example.core.model.MediaKind
import com.example.core.model.SavedColorPreset
import com.example.core.model.StickerClipStyle
import com.example.core.model.TextClipStyle
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineState
import com.example.core.model.TrackType
import com.example.core.model.TransitionSpec
import java.util.UUID
import kotlin.math.abs

object TimelineEffectsOperations {

    fun addTextClip(
        state: TimelineState,
        style: TextClipStyle,
        playheadMs: Long,
        durationMs: Long = 3_000L
    ): Pair<TimelineState, TimelineClip> {
        var working = state
        var textTrack = working.tracks.firstOrNull { it.type == TrackType.TEXT && !it.isLocked }
        if (textTrack == null) {
            working = TimelineOperations.addTrack(working, TrackType.TEXT)
            textTrack = working.tracks.last()
        }
        val cleanDur = durationMs.coerceIn(300L, 60_000L)
        val clip = TimelineClip(
            id = newClipId(),
            trackId = textTrack.id,
            mediaUri = "text://layer",
            displayName = style.text.replace("\n", " ").ifBlank { "Text" }.take(28),
            mediaKind = MediaKind.TEXT,
            sourceDurationMs = cleanDur,
            trimStartMs = 0L,
            trimEndMs = cleanDur,
            timelineStartMs = playheadMs.coerceAtLeast(0L),
            textStyle = style
        )
        val updated = working.copy(
            tracks = working.tracks.map { track ->
                if (track.id == textTrack.id) {
                    track.copy(clips = (track.clips + clip).sortedBy { it.timelineStartMs })
                } else {
                    track
                }
            }
        )
        return updated to clip
    }

    fun updateTextStyle(state: TimelineState, clipId: String, style: TextClipStyle): TimelineState {
        return updateClipIfUnlocked(state, clipId) { clip ->
            if (clip.mediaKind != MediaKind.TEXT) clip
            else clip.copy(
                displayName = style.text.replace("\n", " ").ifBlank { "Text" }.take(28),
                textStyle = style
            )
        }
    }

    fun importCaptionClips(
        state: TimelineState,
        captionClips: List<TimelineClip>,
        replaceExistingCaptions: Boolean = false
    ): TimelineState {
        if (captionClips.isEmpty()) return state
        var working = state
        var textTrack = working.tracks.firstOrNull { it.type == TrackType.TEXT && !it.isLocked }
        if (textTrack == null) {
            working = TimelineOperations.addTrack(working, TrackType.TEXT, "T1 Captions")
            textTrack = working.tracks.last()
        }
        val assigned = captionClips.map { it.copy(trackId = textTrack.id) }
        return working.copy(
            tracks = working.tracks.map { track ->
                if (track.id != textTrack.id) track
                else {
                    val base = if (replaceExistingCaptions) {
                        track.clips.filterNot { it.textStyle?.isCaption == true }
                    } else {
                        track.clips
                    }
                    track.copy(clips = (base + assigned).sortedBy { it.timelineStartMs })
                }
            }
        )
    }

    fun shiftCaptionClips(state: TimelineState, deltaMs: Long): TimelineState {
        return state.copy(
            tracks = state.tracks.map { track ->
                if (track.type != TrackType.TEXT || track.isLocked) track
                else track.copy(
                    clips = track.clips.map { clip ->
                        if (clip.textStyle?.isCaption == true) {
                            clip.copy(timelineStartMs = (clip.timelineStartMs + deltaMs).coerceAtLeast(0L))
                        } else {
                            clip
                        }
                    }.sortedBy { it.timelineStartMs }
                )
            }
        )
    }

    fun addStickerClip(
        state: TimelineState,
        style: StickerClipStyle,
        playheadMs: Long,
        durationMs: Long = 3_000L
    ): Pair<TimelineState, TimelineClip> {
        var working = state
        var stickerTrack = working.tracks.firstOrNull { it.type == TrackType.STICKER && !it.isLocked }
        if (stickerTrack == null) {
            working = TimelineOperations.addTrack(working, TrackType.STICKER)
            stickerTrack = working.tracks.last()
        }
        val cleanDur = durationMs.coerceIn(300L, 60_000L)
        val clip = TimelineClip(
            id = newClipId(),
            trackId = stickerTrack.id,
            mediaUri = "sticker://${style.kind.name}",
            displayName = "${style.glyph} ${style.kind.label}",
            mediaKind = MediaKind.STICKER,
            sourceDurationMs = cleanDur,
            trimStartMs = 0L,
            trimEndMs = cleanDur,
            timelineStartMs = playheadMs.coerceAtLeast(0L),
            stickerStyle = style
        )
        val updated = working.copy(
            tracks = working.tracks.map { track ->
                if (track.id == stickerTrack.id) {
                    track.copy(clips = (track.clips + clip).sortedBy { it.timelineStartMs })
                } else {
                    track
                }
            }
        )
        return updated to clip
    }

    fun updateStickerStyle(state: TimelineState, clipId: String, style: StickerClipStyle): TimelineState {
        return updateClipIfUnlocked(state, clipId) { clip ->
            if (clip.mediaKind != MediaKind.STICKER) clip
            else clip.copy(
                displayName = "${style.glyph} ${style.kind.label}",
                stickerStyle = style
            )
        }
    }

    fun appendOverlayClips(
        state: TimelineState,
        newClips: List<TimelineClip>,
        playheadMs: Long
    ): TimelineState {
        if (newClips.isEmpty()) return state
        var working = state
        var overlayTrack = working.tracks.firstOrNull {
            (it.type == TrackType.OVERLAY || it.type == TrackType.PIP) && !it.isLocked
        }
        if (overlayTrack == null) {
            working = TimelineOperations.addTrack(working, TrackType.PIP)
            overlayTrack = working.tracks.last()
        }
        var cursor = playheadMs.coerceAtLeast(0L)
        val placed = newClips.map { clip ->
            val positioned = clip.copy(
                trackId = overlayTrack.id,
                timelineStartMs = cursor,
                scale = 0.45f
            )
            cursor = positioned.timelineEndMs
            positioned
        }
        return working.copy(
            tracks = working.tracks.map { track ->
                if (track.id == overlayTrack.id) {
                    track.copy(clips = (track.clips + placed).sortedBy { it.timelineStartMs })
                } else {
                    track
                }
            }
        )
    }

    fun updateClipTransition(
        state: TimelineState,
        clipId: String,
        transition: TransitionSpec
    ): TimelineState {
        val safeDur = transition.durationMs.coerceIn(150L, 3_000L)
        return updateClipIfUnlocked(state, clipId) { clip ->
            clip.copy(transitionIn = transition.copy(durationMs = safeDur))
        }
    }

    fun applyTransitionToAllVisualClips(
        state: TimelineState,
        transition: TransitionSpec
    ): TimelineState {
        val safeDur = transition.durationMs.coerceIn(150L, 3_000L)
        val cleanSpec = transition.copy(durationMs = safeDur)
        return state.copy(
            tracks = state.tracks.map { track ->
                if (track.isLocked || (track.type != TrackType.VIDEO && track.type != TrackType.IMAGE && track.type != TrackType.OVERLAY && track.type != TrackType.PIP)) {
                    track
                } else {
                    track.copy(clips = track.clips.map { it.copy(transitionIn = cleanSpec) })
                }
            }
        )
    }

    fun updateClipColorGrading(
        state: TimelineState,
        clipId: String,
        grading: ColorGradingSpec
    ): TimelineState {
        return updateClipIfUnlocked(state, clipId) { clip ->
            clip.copy(colorGrading = grading)
        }
    }

    fun saveCustomColorPreset(
        state: TimelineState,
        name: String,
        grading: ColorGradingSpec
    ): TimelineState {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return state
        val preset = SavedColorPreset(
            name = cleanName,
            grading = grading.copy(showBeforeOriginal = false)
        )
        return state.copy(customColorPresets = state.customColorPresets + preset)
    }

    fun deleteCustomColorPreset(state: TimelineState, presetId: String): TimelineState {
        return state.copy(
            customColorPresets = state.customColorPresets.filterNot { it.id == presetId }
        )
    }

    fun updateClipCompositing(
        state: TimelineState,
        clipId: String,
        opacity: Float? = null,
        blendMode: ClipBlendMode? = null,
        mask: MaskSpec? = null
    ): TimelineState {
        return updateClipIfUnlocked(state, clipId) { clip ->
            clip.copy(
                opacity = (opacity ?: clip.opacity).coerceIn(0f, 1f),
                blendMode = blendMode ?: clip.blendMode,
                mask = mask ?: clip.mask
            )
        }
    }

    fun upsertKeyframeAt(
        state: TimelineState,
        clipId: String,
        timelineTimeMs: Long,
        scale: Float,
        offsetX: Float,
        offsetY: Float,
        rotationDegrees: Float,
        opacity: Float,
        easing: EasingCurve
    ): TimelineState {
        return updateClipIfUnlocked(state, clipId) { clip ->
            val localOffset = (timelineTimeMs - clip.timelineStartMs).coerceIn(0L, clip.durationMs)
            val existing = clip.keyframes.firstOrNull { abs(it.timeOffsetMs - localOffset) <= 80L }
            val newKf = ClipKeyframe(
                id = existing?.id ?: "kf_${UUID.randomUUID().toString().take(8)}",
                timeOffsetMs = localOffset,
                scale = scale.coerceIn(0.2f, 3.0f),
                offsetX = offsetX.coerceIn(-0.6f, 0.6f),
                offsetY = offsetY.coerceIn(-0.6f, 0.6f),
                rotationDegrees = ((rotationDegrees % 360f) + 360f) % 360f,
                opacity = opacity.coerceIn(0f, 1f),
                easing = easing
            )
            val updatedList = (clip.keyframes.filterNot { it.id == newKf.id } + newKf)
                .sortedBy { it.timeOffsetMs }
            clip.copy(keyframes = updatedList)
        }
    }

    fun deleteKeyframe(state: TimelineState, clipId: String, keyframeId: String): TimelineState {
        return updateClipIfUnlocked(state, clipId) { clip ->
            clip.copy(keyframes = clip.keyframes.filterNot { it.id == keyframeId })
        }
    }

    private inline fun updateClipIfUnlocked(
        state: TimelineState,
        clipId: String,
        transform: (TimelineClip) -> TimelineClip
    ): TimelineState {
        val owner = state.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return state
        if (owner.isLocked) return state
        val updatedTracks = state.tracks.map { track ->
            if (track.id != owner.id) track
            else track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) transform(clip) else clip
                }
            )
        }
        return state.copy(tracks = updatedTracks)
    }

    private fun newClipId(): String = "clip_${UUID.randomUUID().toString().take(8)}"
}
