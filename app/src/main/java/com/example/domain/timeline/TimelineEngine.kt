package com.example.domain.timeline

import com.example.core.model.MediaKind
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineManifest
import com.example.core.model.TimelineState
import com.example.core.model.TimelineTrack
import com.example.core.model.TrackType
import com.example.core.model.VideoProject
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.abs

class UndoRedoStack<T>(private val maxCapacity: Int = 40) {
    private val undoHistory = ArrayDeque<T>()
    private val redoHistory = ArrayDeque<T>()

    val canUndo: Boolean get() = undoHistory.isNotEmpty()
    val canRedo: Boolean get() = redoHistory.isNotEmpty()

    fun record(previousState: T) {
        if (undoHistory.size >= maxCapacity) {
            undoHistory.removeFirst()
        }
        undoHistory.addLast(previousState)
        redoHistory.clear()
    }

    fun undo(currentState: T): T? {
        if (undoHistory.isEmpty()) return null
        val previous = undoHistory.removeLast()
        redoHistory.addLast(currentState)
        return previous
    }

    fun redo(currentState: T): T? {
        if (redoHistory.isEmpty()) return null
        val next = redoHistory.removeLast()
        undoHistory.addLast(currentState)
        return next
    }

    fun clear() {
        undoHistory.clear()
        redoHistory.clear()
    }
}

object TimelineSerializer {
    fun deserializeOrMigrate(project: VideoProject, json: Json): TimelineState {
        val raw = project.timelineManifestJson
        if (raw.contains("\"tracks\"")) {
            runCatching {
                val parsed = json.decodeFromString<TimelineState>(raw)
                if (parsed.tracks.isNotEmpty()) {
                    return parsed.copy(tracks = parsed.tracks.sortedBy { it.orderIndex })
                }
            }
        }
        runCatching {
            val v1 = json.decodeFromString<TimelineManifest>(raw)
            return TimelineState.defaultForProject(
                project.copy(
                    aspectRatio = v1.aspectRatio,
                    resolution = v1.resolution,
                    frameRate = v1.frameRate
                )
            )
        }
        return TimelineState.defaultForProject(project)
    }

    fun serialize(state: TimelineState, json: Json): String = json.encodeToString(state)
}

object TimelineOperations {
    private const val SNAP_THRESHOLD_MS = 350L

    fun addTrack(state: TimelineState, type: TrackType, customName: String? = null): TimelineState {
        val countOfType = state.tracks.count { it.type == type } + 1
        val prefix = when (type) {
            TrackType.VIDEO -> "V"
            TrackType.AUDIO -> "A"
            TrackType.TEXT -> "T"
            TrackType.STICKER -> "S"
            TrackType.OVERLAY -> "O"
            TrackType.IMAGE -> "I"
            TrackType.PIP -> "P"
        }
        val name = customName?.trim()?.takeIf { it.isNotEmpty() }
            ?: "$prefix$countOfType ${type.defaultLabel}"
        val nextOrder = (state.tracks.maxOfOrNull { it.orderIndex } ?: -1) + 1
        val newTrack = TimelineTrack(
            id = "track_${UUID.randomUUID().toString().take(8)}",
            name = name,
            type = type,
            orderIndex = nextOrder
        )
        return state.copy(tracks = state.tracks + newTrack)
    }

    fun renameTrack(state: TimelineState, trackId: String, newName: String): TimelineState {
        val clean = newName.trim()
        if (clean.isEmpty()) return state
        return state.copy(
            tracks = state.tracks.map { if (it.id == trackId) it.copy(name = clean) else it }
        )
    }

    fun toggleVisibility(state: TimelineState, trackId: String): TimelineState =
        state.copy(
            tracks = state.tracks.map {
                if (it.id == trackId) it.copy(isVisible = !it.isVisible) else it
            }
        )

    fun toggleLock(state: TimelineState, trackId: String): TimelineState =
        state.copy(
            tracks = state.tracks.map {
                if (it.id == trackId) it.copy(isLocked = !it.isLocked) else it
            }
        )

    fun toggleMute(state: TimelineState, trackId: String): TimelineState =
        state.copy(
            tracks = state.tracks.map {
                if (it.id == trackId) it.copy(isMuted = !it.isMuted) else it
            }
        )

    fun reorderTrack(state: TimelineState, trackId: String, moveUp: Boolean): TimelineState {
        val sorted = state.tracks.sortedBy { it.orderIndex }.toMutableList()
        val index = sorted.indexOfFirst { it.id == trackId }
        if (index == -1) return state
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in sorted.indices) return state
        val item = sorted.removeAt(index)
        sorted.add(targetIndex, item)
        val reindexed = sorted.mapIndexed { idx, track -> track.copy(orderIndex = idx) }
        return state.copy(tracks = reindexed)
    }

    fun appendClipsToMatchingTrack(
        state: TimelineState,
        newClips: List<TimelineClip>,
        preferredTrackId: String? = null
    ): TimelineState {
        if (newClips.isEmpty()) return state
        var updatedState = state
        for (clip in newClips) {
            val targetType = when (clip.mediaKind) {
                MediaKind.AUDIO -> TrackType.AUDIO
                MediaKind.TEXT -> TrackType.TEXT
                MediaKind.STICKER -> TrackType.STICKER
                MediaKind.IMAGE, MediaKind.VIDEO -> TrackType.VIDEO
            }
            var targetTrack = updatedState.tracks.firstOrNull {
                it.id == preferredTrackId && !it.isLocked
            } ?: updatedState.tracks.firstOrNull {
                it.type == targetType && !it.isLocked
            }
            if (targetTrack == null) {
                updatedState = addTrack(updatedState, targetType)
                targetTrack = updatedState.tracks.last()
            }
            val startAt = targetTrack.clips.maxOfOrNull { it.timelineEndMs } ?: 0L
            val placed = clip.copy(trackId = targetTrack.id, timelineStartMs = startAt)
            updatedState = updatedState.copy(
                tracks = updatedState.tracks.map { track ->
                    if (track.id == targetTrack.id) {
                        track.copy(clips = (track.clips + placed).sortedBy { it.timelineStartMs })
                    } else {
                        track
                    }
                }
            )
        }
        return updatedState
    }

    fun moveClip(
        state: TimelineState,
        clipId: String,
        requestedStartMs: Long,
        playheadMs: Long
    ): TimelineState {
        val ownerTrack = state.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return state
        if (ownerTrack.isLocked) return state
        val targetClip = ownerTrack.clips.firstOrNull { it.id == clipId } ?: return state

        var candidateStart = requestedStartMs.coerceAtLeast(0L)
        if (state.isSnapEnabled) {
            candidateStart = snapStartTime(
                candidateStartMs = candidateStart,
                clipDurationMs = targetClip.durationMs,
                excludeClipId = clipId,
                tracks = state.tracks,
                playheadMs = playheadMs
            )
        }

        val updatedTracks = state.tracks.map { track ->
            if (track.id != ownerTrack.id) {
                track
            } else {
                val moved = targetClip.copy(timelineStartMs = candidateStart)
                val others = track.clips.filterNot { it.id == clipId }
                val arranged = if (state.isMagnetic) {
                    ripplePack(others, moved)
                } else {
                    (others + moved).sortedBy { it.timelineStartMs }
                }
                track.copy(clips = arranged)
            }
        }
        return state.copy(tracks = updatedTracks)
    }

    fun removeClips(state: TimelineState, clipIds: Set<String>): TimelineState {
        if (clipIds.isEmpty()) return state
        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) {
                track
            } else {
                val remaining = track.clips.filterNot { it.id in clipIds }
                val finalClips = if (state.isMagnetic && track.type == TrackType.VIDEO) {
                    packContiguous(remaining)
                } else {
                    remaining
                }
                track.copy(clips = finalClips)
            }
        }
        return state.copy(tracks = updatedTracks)
    }

    private fun snapStartTime(
        candidateStartMs: Long,
        clipDurationMs: Long,
        excludeClipId: String,
        tracks: List<TimelineTrack>,
        playheadMs: Long
    ): Long {
        val snapPoints = buildList {
            add(0L)
            add(playheadMs)
            tracks.flatMap { it.clips }
                .filter { it.id != excludeClipId }
                .forEach { clip ->
                    add(clip.timelineStartMs)
                    add(clip.timelineEndMs)
                    clip.beatTimestampsMs.forEach { sourceBeatMs ->
                        if (sourceBeatMs in clip.trimStartMs..clip.trimEndMs) {
                            val offset = ((sourceBeatMs - clip.trimStartMs) / clip.effectiveSpeed).toLong()
                            add((clip.timelineStartMs + offset).coerceIn(clip.timelineStartMs, clip.timelineEndMs))
                        }
                    }
                }
        }
        val candidateEnd = candidateStartMs + clipDurationMs
        var bestStart = candidateStartMs
        var bestDist = SNAP_THRESHOLD_MS

        for (point in snapPoints) {
            val startDist = abs(candidateStartMs - point)
            if (startDist < bestDist) {
                bestDist = startDist
                bestStart = point
            }
            val endDist = abs(candidateEnd - point)
            if (endDist < bestDist && point >= clipDurationMs) {
                bestDist = endDist
                bestStart = point - clipDurationMs
            }
        }
        return bestStart.coerceAtLeast(0L)
    }

    private fun ripplePack(others: List<TimelineClip>, moved: TimelineClip): List<TimelineClip> {
        val sorted = (others + moved).sortedBy { it.timelineStartMs }
        var cursor = 0L
        return sorted.map { clip ->
            val resolvedStart = if (clip.timelineStartMs < cursor) cursor else clip.timelineStartMs
            val updated = clip.copy(timelineStartMs = resolvedStart)
            cursor = updated.timelineEndMs
            updated
        }
    }

    private fun packContiguous(clips: List<TimelineClip>): List<TimelineClip> {
        var cursor = 0L
        return clips.sortedBy { it.timelineStartMs }.map { clip ->
            val packed = clip.copy(timelineStartMs = cursor)
            cursor = packed.timelineEndMs
            packed
        }
    }

    fun activeVisualClipAt(state: TimelineState, playheadMs: Long): TimelineClip? {
        return state.tracks
            .sortedBy { it.orderIndex }
            .filter {
                it.isVisible && (it.type == TrackType.VIDEO || it.type == TrackType.IMAGE || it.type == TrackType.OVERLAY || it.type == TrackType.PIP)
            }
            .firstNotNullOfOrNull { track ->
                track.clips.firstOrNull { playheadMs in it.timelineStartMs until it.timelineEndMs }
            }
    }

    fun activeOverlayVisualClipsAt(state: TimelineState, playheadMs: Long): List<TimelineClip> {
        val baseId = activeVisualClipAt(state, playheadMs)?.id
        return state.tracks
            .sortedByDescending { it.orderIndex }
            .filter {
                it.isVisible && (it.type == TrackType.OVERLAY || it.type == TrackType.PIP || it.type == TrackType.IMAGE || it.type == TrackType.VIDEO)
            }
            .flatMap { track ->
                track.clips.filter {
                    it.id != baseId && playheadMs in it.timelineStartMs until it.timelineEndMs
                }
            }
    }

    fun activeStickerClipsAt(state: TimelineState, playheadMs: Long): List<TimelineClip> {
        return state.tracks
            .sortedByDescending { it.orderIndex }
            .filter { it.isVisible && (it.type == TrackType.STICKER || it.type == TrackType.OVERLAY) }
            .flatMap { track ->
                track.clips.filter {
                    it.mediaKind == MediaKind.STICKER && playheadMs in it.timelineStartMs until it.timelineEndMs
                }
            }
    }

    fun activeTextClipsAt(state: TimelineState, playheadMs: Long): List<TimelineClip> {
        return state.tracks
            .sortedByDescending { it.orderIndex }
            .filter { it.isVisible && (it.type == TrackType.TEXT || it.type == TrackType.OVERLAY) }
            .flatMap { track ->
                track.clips.filter {
                    it.mediaKind == MediaKind.TEXT && playheadMs in it.timelineStartMs until it.timelineEndMs
                }
            }
    }

    fun activeAudioClipAt(state: TimelineState, playheadMs: Long): TimelineClip? {
        return state.tracks
            .sortedBy { it.orderIndex }
            .filter { !it.isMuted && it.type == TrackType.AUDIO }
            .firstNotNullOfOrNull { track ->
                track.clips.firstOrNull { playheadMs in it.timelineStartMs until it.timelineEndMs }
            }
    }
}
