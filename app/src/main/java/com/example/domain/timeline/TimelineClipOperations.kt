package com.example.domain.timeline

import com.example.core.model.MediaKind
import com.example.core.model.SpeedCurvePreset
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineState
import com.example.core.model.TimelineTrack
import com.example.core.model.TrackType
import java.util.UUID
import kotlin.math.abs

data class ClipMergeResult(
    val state: TimelineState,
    val merged: Boolean,
    val message: String
)

object TimelineClipOperations {

    fun trimClip(
        state: TimelineState,
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long
    ): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, clip ->
            val isUnboundedGraphic = clip.mediaKind == MediaKind.IMAGE ||
                clip.mediaKind == MediaKind.TEXT ||
                clip.mediaKind == MediaKind.STICKER ||
                clip.isFreezeFrame
            val updatedClip = if (isUnboundedGraphic) {
                val targetSpan = (newTrimEndMs - newTrimStartMs).coerceIn(200L, 60_000L)
                clip.copy(
                    sourceDurationMs = maxOf(clip.sourceDurationMs, targetSpan),
                    trimStartMs = 0L,
                    trimEndMs = targetSpan
                )
            } else {
                val maxDur = clip.sourceDurationMs.coerceAtLeast(100L)
                val safeStart = newTrimStartMs.coerceIn(0L, (maxDur - 100L).coerceAtLeast(0L))
                val safeEnd = newTrimEndMs.coerceIn((safeStart + 100L).coerceAtMost(maxDur), maxDur)
                clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
            }
            val replaced = track.clips.map { if (it.id == clipId) updatedClip else it }
            repackTrackIfNeeded(state, track.type, replaced)
        }
    }

    fun setClipDuration(
        state: TimelineState,
        clipId: String,
        targetTimelineDurationMs: Long
    ): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, clip ->
            val isUnboundedGraphic = clip.mediaKind == MediaKind.IMAGE ||
                clip.mediaKind == MediaKind.TEXT ||
                clip.mediaKind == MediaKind.STICKER ||
                clip.isFreezeFrame
            val updatedClip = if (isUnboundedGraphic) {
                val clamped = targetTimelineDurationMs.coerceIn(200L, 60_000L)
                clip.copy(
                    sourceDurationMs = maxOf(clip.sourceDurationMs, clamped),
                    trimStartMs = 0L,
                    trimEndMs = clamped
                )
            } else {
                val desiredSourceSpan = (targetTimelineDurationMs * clip.effectiveSpeed).toLong().coerceAtLeast(100L)
                val maxEnd = clip.sourceDurationMs.coerceAtLeast(clip.trimStartMs + 100L)
                val newEnd = (clip.trimStartMs + desiredSourceSpan).coerceIn(clip.trimStartMs + 100L, maxEnd)
                clip.copy(trimEndMs = newEnd)
            }
            val replaced = track.clips.map { if (it.id == clipId) updatedClip else it }
            repackTrackIfNeeded(state, track.type, replaced)
        }
    }

    fun splitClipAt(
        state: TimelineState,
        clipId: String,
        playheadMs: Long
    ): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, clip ->
            if (playheadMs <= clip.timelineStartMs + 100L || playheadMs >= clip.timelineEndMs - 100L) {
                return@mutateClipOnUnlockedTrack track.clips
            }
            val leftDurationTimeline = playheadMs - clip.timelineStartMs
            val splitSourceMs = clip.sourcePositionAt(playheadMs)
            val isUnboundedGraphic = clip.mediaKind == MediaKind.IMAGE ||
                clip.mediaKind == MediaKind.TEXT ||
                clip.mediaKind == MediaKind.STICKER ||
                clip.isFreezeFrame
            val (leftTrimStart, leftTrimEnd, rightTrimStart, rightTrimEnd) =
                if (isUnboundedGraphic) {
                    val rightDuration = (clip.durationMs - leftDurationTimeline).coerceAtLeast(100L)
                    listOf(0L, leftDurationTimeline, 0L, rightDuration)
                } else if (!clip.isReversed) {
                    val safeSplit = splitSourceMs.coerceIn(clip.trimStartMs + 100L, clip.trimEndMs - 100L)
                    listOf(clip.trimStartMs, safeSplit, safeSplit, clip.trimEndMs)
                } else {
                    val safeSplit = splitSourceMs.coerceIn(clip.trimStartMs + 100L, clip.trimEndMs - 100L)
                    listOf(safeSplit, clip.trimEndMs, clip.trimStartMs, safeSplit)
                }

            val leftClip = clip.copy(
                trimStartMs = leftTrimStart,
                trimEndMs = leftTrimEnd
            )
            val rightClip = clip.copy(
                id = newClipId(),
                trimStartMs = rightTrimStart,
                trimEndMs = rightTrimEnd,
                timelineStartMs = leftClip.timelineEndMs
            )
            val updated = track.clips.flatMap {
                if (it.id == clipId) listOf(leftClip, rightClip) else listOf(it)
            }.sortedBy { it.timelineStartMs }
            repackTrackIfNeeded(state, track.type, updated)
        }
    }

    fun duplicateClip(state: TimelineState, clipId: String): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, clip ->
            val duplicate = clip.copy(
                id = newClipId(),
                timelineStartMs = clip.timelineEndMs
            )
            val shiftAmount = duplicate.durationMs
            val updated = track.clips.flatMap { existing ->
                when {
                    existing.id == clip.id -> listOf(existing, duplicate)
                    existing.timelineStartMs >= clip.timelineEndMs ->
                        listOf(existing.copy(timelineStartMs = existing.timelineStartMs + shiftAmount))
                    else -> listOf(existing)
                }
            }.sortedBy { it.timelineStartMs }
            repackTrackIfNeeded(state, track.type, updated)
        }
    }

    fun pasteClipAt(
        state: TimelineState,
        clipboardClip: TimelineClip,
        playheadMs: Long
    ): TimelineState {
        val targetType = when (clipboardClip.mediaKind) {
            MediaKind.AUDIO -> TrackType.AUDIO
            MediaKind.TEXT -> TrackType.TEXT
            MediaKind.STICKER -> TrackType.STICKER
            MediaKind.IMAGE, MediaKind.VIDEO -> TrackType.VIDEO
        }
        var working = state
        var targetTrack = working.tracks.firstOrNull { it.id == clipboardClip.trackId && !it.isLocked }
            ?: working.tracks.firstOrNull { it.type == targetType && !it.isLocked }
        if (targetTrack == null) {
            working = TimelineOperations.addTrack(working, targetType)
            targetTrack = working.tracks.last()
        }
        val placed = clipboardClip.copy(
            id = newClipId(),
            trackId = targetTrack.id,
            timelineStartMs = playheadMs.coerceAtLeast(0L)
        )
        val updatedTracks = working.tracks.map { track ->
            if (track.id != targetTrack.id) {
                track
            } else {
                val combined = (track.clips + placed).sortedBy { it.timelineStartMs }
                val finalClips = if (working.isMagnetic) {
                    packNoOverlap(combined)
                } else {
                    combined
                }
                track.copy(clips = finalClips)
            }
        }
        return working.copy(tracks = updatedTracks)
    }

    fun mergeClips(state: TimelineState, clipIds: Set<String>): ClipMergeResult {
        if (clipIds.size < 2) {
            return ClipMergeResult(state, false, "Select at least 2 adjacent clips to merge.")
        }
        val track = state.tracks.firstOrNull { t ->
            t.clips.count { it.id in clipIds } >= 2
        } ?: return ClipMergeResult(state, false, "Selected clips must be on the same track.")

        if (track.isLocked) {
            return ClipMergeResult(state, false, "Unlock track ${track.name} before merging clips.")
        }

        val selected = track.clips.filter { it.id in clipIds }.sortedBy { it.timelineStartMs }
        if (selected.size < 2) {
            return ClipMergeResult(state, false, "Select at least 2 clips on the same track.")
        }

        val first = selected.first()
        val sameSource = selected.all {
            it.mediaUri == first.mediaUri &&
                it.mediaKind == first.mediaKind &&
                it.isReversed == first.isReversed &&
                it.isFreezeFrame == first.isFreezeFrame
        }
        if (!sameSource) {
            return ClipMergeResult(
                state,
                false,
                "Non-destructive merge combines adjacent segments of the same source clip."
            )
        }

        val mergedClip = if (first.mediaKind == MediaKind.IMAGE || first.isFreezeFrame) {
            val totalSpan = selected.sumOf { it.sourceSpanMs }.coerceIn(200L, 60_000L)
            first.copy(
                sourceDurationMs = maxOf(first.sourceDurationMs, totalSpan),
                trimStartMs = 0L,
                trimEndMs = totalSpan
            )
        } else {
            val areContiguousSource = selected.zipWithNext().all { (a, b) ->
                if (!first.isReversed) {
                    abs(a.trimEndMs - b.trimStartMs) <= 250L
                } else {
                    abs(a.trimStartMs - b.trimEndMs) <= 250L
                }
            }
            if (!areContiguousSource) {
                return ClipMergeResult(
                    state,
                    false,
                    "Selected segments are not contiguous in the source media."
                )
            }
            first.copy(
                trimStartMs = selected.minOf { it.trimStartMs },
                trimEndMs = selected.maxOf { it.trimEndMs }
            )
        }

        val selectedIds = selected.map { it.id }.toSet()
        val replaced = track.clips.mapNotNull { clip ->
            when {
                clip.id == first.id -> mergedClip
                clip.id in selectedIds -> null
                else -> clip
            }
        }.sortedBy { it.timelineStartMs }

        val finalClips = repackTrackIfNeeded(state, track.type, replaced)
        val updatedState = state.copy(
            tracks = state.tracks.map { if (it.id == track.id) it.copy(clips = finalClips) else it }
        )
        return ClipMergeResult(updatedState, true, "Merged ${selected.size} segments.")
    }

    fun rearrangeClipOrder(
        state: TimelineState,
        clipId: String,
        moveEarlier: Boolean
    ): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, _ ->
            val sorted = track.clips.sortedBy { it.timelineStartMs }.toMutableList()
            val index = sorted.indexOfFirst { it.id == clipId }
            if (index == -1) return@mutateClipOnUnlockedTrack track.clips
            val targetIndex = if (moveEarlier) index - 1 else index + 1
            if (targetIndex !in sorted.indices) return@mutateClipOnUnlockedTrack track.clips

            val swapped = sorted.removeAt(index)
            sorted.add(targetIndex, swapped)
            packContiguousFrom(sorted, sorted.minOfOrNull { it.timelineStartMs } ?: 0L)
        }
    }

    fun updateClipSpeed(state: TimelineState, clipId: String, newSpeed: Float): TimelineState {
        val clamped = newSpeed.coerceIn(0.25f, 4.0f)
        return mutateClipOnUnlockedTrack(state, clipId) { track, clip ->
            if (clip.mediaKind == MediaKind.IMAGE || clip.isFreezeFrame) return@mutateClipOnUnlockedTrack track.clips
            val updated = track.clips.map {
                if (it.id == clipId) it.copy(speed = clamped, speedCurvePreset = SpeedCurvePreset.NONE) else it
            }
            repackTrackIfNeeded(state, track.type, updated)
        }
    }

    fun updateClipSpeedCurve(
        state: TimelineState,
        clipId: String,
        preset: SpeedCurvePreset
    ): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, clip ->
            if (clip.mediaKind == MediaKind.IMAGE || clip.isFreezeFrame) return@mutateClipOnUnlockedTrack track.clips
            val updated = track.clips.map {
                if (it.id == clipId) it.copy(speedCurvePreset = preset) else it
            }
            repackTrackIfNeeded(state, track.type, updated)
        }
    }

    fun toggleReverseClip(state: TimelineState, clipId: String): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, clip ->
            if (clip.mediaKind != MediaKind.VIDEO && clip.mediaKind != MediaKind.AUDIO) {
                return@mutateClipOnUnlockedTrack track.clips
            }
            track.clips.map {
                if (it.id == clipId) it.copy(isReversed = !it.isReversed) else it
            }
        }
    }

    fun updateClipCrop(
        state: TimelineState,
        clipId: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): TimelineState {
        val safeLeft = left.coerceIn(0f, 0.85f)
        val safeTop = top.coerceIn(0f, 0.85f)
        val safeRight = right.coerceIn(safeLeft + 0.15f, 1f)
        val safeBottom = bottom.coerceIn(safeTop + 0.15f, 1f)
        return mutateClipOnUnlockedTrack(state, clipId) { track, _ ->
            track.clips.map {
                if (it.id == clipId) {
                    it.copy(
                        cropLeft = safeLeft,
                        cropTop = safeTop,
                        cropRight = safeRight,
                        cropBottom = safeBottom
                    )
                } else {
                    it
                }
            }
        }
    }

    fun updateClipTransform(
        state: TimelineState,
        clipId: String,
        rotationDegrees: Float? = null,
        flipHorizontal: Boolean? = null,
        flipVertical: Boolean? = null,
        scale: Float? = null,
        offsetX: Float? = null,
        offsetY: Float? = null
    ): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, _ ->
            track.clips.map { clip ->
                if (clip.id == clipId) {
                    clip.copy(
                        rotationDegrees = ((rotationDegrees ?: clip.rotationDegrees) % 360f + 360f) % 360f,
                        flipHorizontal = flipHorizontal ?: clip.flipHorizontal,
                        flipVertical = flipVertical ?: clip.flipVertical,
                        scale = (scale ?: clip.scale).coerceIn(0.25f, 3.0f),
                        offsetX = (offsetX ?: clip.offsetX).coerceIn(-0.6f, 0.6f),
                        offsetY = (offsetY ?: clip.offsetY).coerceIn(-0.6f, 0.6f)
                    )
                } else {
                    clip
                }
            }
        }
    }

    fun resetClipTransformAndCrop(state: TimelineState, clipId: String): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, _ ->
            track.clips.map { clip ->
                if (clip.id == clipId) {
                    clip.copy(
                        rotationDegrees = 0f,
                        flipHorizontal = false,
                        flipVertical = false,
                        scale = 1.0f,
                        offsetX = 0f,
                        offsetY = 0f,
                        cropLeft = 0f,
                        cropTop = 0f,
                        cropRight = 1f,
                        cropBottom = 1f
                    )
                } else {
                    clip
                }
            }
        }
    }

    fun replaceClipMedia(
        state: TimelineState,
        clipId: String,
        newUri: String,
        newDisplayName: String,
        newMediaKind: MediaKind,
        newSourceDurationMs: Long,
        newWidth: Int,
        newHeight: Int
    ): TimelineState {
        return mutateClipOnUnlockedTrack(state, clipId) { track, _ ->
            val updated = track.clips.map { clip ->
                if (clip.id == clipId) {
                    clip.copy(
                        mediaUri = newUri,
                        displayName = newDisplayName,
                        mediaKind = newMediaKind,
                        sourceDurationMs = newSourceDurationMs,
                        trimStartMs = 0L,
                        trimEndMs = newSourceDurationMs,
                        width = newWidth,
                        height = newHeight,
                        isFreezeFrame = false,
                        isAudioDetached = false
                    )
                } else {
                    clip
                }
            }
            repackTrackIfNeeded(state, track.type, updated)
        }
    }

    fun insertFreezeFrameAt(
        state: TimelineState,
        targetClipId: String,
        playheadMs: Long,
        freezeUri: String,
        freezeName: String,
        freezeWidth: Int,
        freezeHeight: Int,
        freezeDurationMs: Long = 2_000L
    ): TimelineState {
        return mutateClipOnUnlockedTrack(state, targetClipId) { track, clip ->
            val freezeClip = TimelineClip(
                id = newClipId(),
                trackId = track.id,
                mediaUri = freezeUri,
                displayName = freezeName,
                mediaKind = MediaKind.IMAGE,
                sourceDurationMs = freezeDurationMs,
                trimStartMs = 0L,
                trimEndMs = freezeDurationMs,
                timelineStartMs = playheadMs.coerceAtLeast(clip.timelineStartMs),
                width = freezeWidth,
                height = freezeHeight,
                isFreezeFrame = true,
                rotationDegrees = clip.rotationDegrees,
                flipHorizontal = clip.flipHorizontal,
                flipVertical = clip.flipVertical,
                scale = clip.scale,
                offsetX = clip.offsetX,
                offsetY = clip.offsetY,
                cropLeft = clip.cropLeft,
                cropTop = clip.cropTop,
                cropRight = clip.cropRight,
                cropBottom = clip.cropBottom
            )

            val canSplitInside = playheadMs > clip.timelineStartMs + 100L && playheadMs < clip.timelineEndMs - 100L
            val newClips: List<TimelineClip> = if (canSplitInside) {
                val leftDuration = playheadMs - clip.timelineStartMs
                val splitSource = clip.sourcePositionAt(playheadMs)
                val (lStart, lEnd, rStart, rEnd) = if (clip.mediaKind == MediaKind.IMAGE || clip.isFreezeFrame) {
                    listOf(0L, leftDuration, 0L, (clip.durationMs - leftDuration).coerceAtLeast(100L))
                } else if (!clip.isReversed) {
                    val s = splitSource.coerceIn(clip.trimStartMs + 100L, clip.trimEndMs - 100L)
                    listOf(clip.trimStartMs, s, s, clip.trimEndMs)
                } else {
                    val s = splitSource.coerceIn(clip.trimStartMs + 100L, clip.trimEndMs - 100L)
                    listOf(s, clip.trimEndMs, clip.trimStartMs, s)
                }
                val left = clip.copy(trimStartMs = lStart, trimEndMs = lEnd)
                val placedFreeze = freezeClip.copy(timelineStartMs = left.timelineEndMs)
                val right = clip.copy(
                    id = newClipId(),
                    trimStartMs = rStart,
                    trimEndMs = rEnd,
                    timelineStartMs = placedFreeze.timelineEndMs
                )
                track.clips.flatMap { existing ->
                    when {
                        existing.id == clip.id -> listOf(left, placedFreeze, right)
                        existing.timelineStartMs >= clip.timelineEndMs ->
                            listOf(existing.copy(timelineStartMs = existing.timelineStartMs + freezeDurationMs))
                        else -> listOf(existing)
                    }
                }
            } else {
                val placedFreeze = freezeClip.copy(timelineStartMs = clip.timelineEndMs)
                track.clips.flatMap { existing ->
                    when {
                        existing.id == clip.id -> listOf(existing, placedFreeze)
                        existing.timelineStartMs >= clip.timelineEndMs ->
                            listOf(existing.copy(timelineStartMs = existing.timelineStartMs + freezeDurationMs))
                        else -> listOf(existing)
                    }
                }
            }
            packNoOverlap(newClips.sortedBy { it.timelineStartMs })
        }
    }

    fun detachOrExtractAudio(
        state: TimelineState,
        clipId: String,
        detachOriginal: Boolean
    ): TimelineState {
        val ownerTrack = state.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return state
        if (ownerTrack.isLocked) return state
        val sourceClip = ownerTrack.clips.firstOrNull { it.id == clipId } ?: return state
        if (sourceClip.mediaKind != MediaKind.VIDEO) return state

        var working = state
        var audioTrack = working.tracks.firstOrNull { it.type == TrackType.AUDIO && !it.isLocked }
        if (audioTrack == null) {
            working = TimelineOperations.addTrack(working, TrackType.AUDIO)
            audioTrack = working.tracks.last()
        }

        val audioClip = TimelineClip(
            id = newClipId(),
            trackId = audioTrack.id,
            mediaUri = sourceClip.mediaUri,
            displayName = "${sourceClip.displayName.substringBeforeLast('.')} (Audio)",
            mediaKind = MediaKind.AUDIO,
            sourceDurationMs = sourceClip.sourceDurationMs,
            trimStartMs = sourceClip.trimStartMs,
            trimEndMs = sourceClip.trimEndMs,
            timelineStartMs = sourceClip.timelineStartMs,
            speed = sourceClip.speed,
            speedCurvePreset = sourceClip.speedCurvePreset,
            isReversed = sourceClip.isReversed,
            volume = sourceClip.volume
        )

        val updatedTracks = working.tracks.map { track ->
            when (track.id) {
                ownerTrack.id -> {
                    if (detachOriginal) {
                        track.copy(
                            clips = track.clips.map {
                                if (it.id == clipId) it.copy(isAudioDetached = true) else it
                            }
                        )
                    } else {
                        track
                    }
                }
                audioTrack.id -> {
                    val combined = (track.clips + audioClip).sortedBy { it.timelineStartMs }
                    track.copy(clips = combined)
                }
                else -> track
            }
        }
        return working.copy(tracks = updatedTracks)
    }

    private inline fun mutateClipOnUnlockedTrack(
        state: TimelineState,
        clipId: String,
        transform: (TimelineTrack, TimelineClip) -> List<TimelineClip>
    ): TimelineState {
        val ownerTrack = state.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return state
        if (ownerTrack.isLocked) return state
        val clip = ownerTrack.clips.firstOrNull { it.id == clipId } ?: return state
        val updatedClips = transform(ownerTrack, clip)
        if (updatedClips == ownerTrack.clips) return state
        return state.copy(
            tracks = state.tracks.map {
                if (it.id == ownerTrack.id) it.copy(clips = updatedClips) else it
            }
        )
    }

    private fun repackTrackIfNeeded(
        state: TimelineState,
        trackType: TrackType,
        clips: List<TimelineClip>
    ): List<TimelineClip> {
        return if (state.isMagnetic && trackType == TrackType.VIDEO) {
            packContiguousFrom(clips.sortedBy { it.timelineStartMs }, 0L)
        } else {
            clips.sortedBy { it.timelineStartMs }
        }
    }

    private fun packContiguousFrom(clips: List<TimelineClip>, startMs: Long): List<TimelineClip> {
        var cursor = startMs.coerceAtLeast(0L)
        return clips.map { clip ->
            val packed = clip.copy(timelineStartMs = cursor)
            cursor = packed.timelineEndMs
            packed
        }
    }

    private fun packNoOverlap(sorted: List<TimelineClip>): List<TimelineClip> {
        var cursor = 0L
        return sorted.map { clip ->
            val resolvedStart = if (clip.timelineStartMs < cursor) cursor else clip.timelineStartMs
            val updated = clip.copy(timelineStartMs = resolvedStart)
            cursor = updated.timelineEndMs
            updated
        }
    }

    private fun newClipId(): String = "clip_${UUID.randomUUID().toString().take(8)}"
}
