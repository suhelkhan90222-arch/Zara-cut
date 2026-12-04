package com.example.feature.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.FormatUtils
import com.example.core.model.MediaKind
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineState
import com.example.core.model.TimelineTrack
import com.example.core.model.TrackType
import com.example.core.model.WaveformAnalysis
import kotlin.math.roundToInt

private val TRACK_HEADER_WIDTH = 104.dp
private val TRACK_ROW_HEIGHT = 62.dp
private val RULER_HEIGHT = 28.dp
private const val BASE_DP_PER_SECOND = 64f

@Composable
fun MultiTrackTimelineArea(
    timeline: TimelineState,
    playheadMs: Long,
    selectedClipIds: Set<String>,
    thumbnails: Map<String, Bitmap>,
    waveforms: Map<String, WaveformAnalysis> = emptyMap(),
    horizontalScroll: ScrollState,
    onSeekMs: (Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onMoveClip: (String, Long) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onRenameTrackRequest: (TimelineTrack) -> Unit,
    onReorderTrack: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val dpPerSecond = BASE_DP_PER_SECOND * timeline.zoomScale
    val pxPerMs = with(density) { (dpPerSecond / 1000f).dp.toPx() }
    val timelineLengthMs = maxOf(timeline.totalDurationMs + 10_000L, 20_000L)
    val contentWidthDp: Dp = ((timelineLengthMs / 1000f) * dpPerSecond).dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        // Fixed left track headers column
        Column(
            modifier = Modifier
                .width(TRACK_HEADER_WIDTH)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(RULER_HEIGHT)
                    .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${timeline.tracks.size} TRACKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            timeline.tracks.forEachIndexed { index, track ->
                TrackHeaderRow(
                    track = track,
                    canMoveUp = index > 0,
                    canMoveDown = index < timeline.tracks.lastIndex,
                    onToggleVisibility = { onToggleVisibility(track.id) },
                    onToggleLock = { onToggleLock(track.id) },
                    onToggleMute = { onToggleMute(track.id) },
                    onRename = { onRenameTrackRequest(track) },
                    onMoveUp = { onReorderTrack(track.id, true) },
                    onMoveDown = { onReorderTrack(track.id, false) }
                )
            }
        }

        // Scrollable ruler + tracks + cyan playhead needle
        Box(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(horizontalScroll)
        ) {
            Column(modifier = Modifier.width(contentWidthDp)) {
                TimelineRuler(
                    totalMs = timelineLengthMs,
                    dpPerSecond = dpPerSecond,
                    pxPerMs = pxPerMs,
                    onSeekMs = onSeekMs
                )

                timeline.tracks.forEach { track ->
                    TimelineTrackLane(
                        track = track,
                        dpPerSecond = dpPerSecond,
                        pxPerMs = pxPerMs,
                        selectedClipIds = selectedClipIds,
                        thumbnails = thumbnails,
                        waveforms = waveforms,
                        onSelectClip = onSelectClip,
                        onMoveClip = onMoveClip
                    )
                }
            }

            // Cyan Playhead Line across ruler & all tracks
            val playheadX = with(density) { (playheadMs * pxPerMs).roundToInt() }
            val lineColor = MaterialTheme.colorScheme.tertiary
            Box(
                modifier = Modifier
                    .offset { IntOffset(playheadX - 8, 0) }
                    .width(16.dp)
                    .height(RULER_HEIGHT + (TRACK_ROW_HEIGHT * timeline.tracks.size))
                    .pointerInput(pxPerMs, timelineLengthMs) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = (dragAmount.x / pxPerMs).toLong()
                            onSeekMs((playheadMs + deltaMs).coerceIn(0L, timeline.totalDurationMs))
                        }
                    }
                    .testTag("timeline_playhead"),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 12.dp, height = 14.dp)
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                        .background(lineColor)
                )
                Box(
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(lineColor)
                )
            }
        }
    }
}

@Composable
private fun TrackHeaderRow(
    track: TimelineTrack,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleMute: () -> Unit,
    onRename: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(TRACK_ROW_HEIGHT)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onRename)
                .testTag("track_rename_${track.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = track.name,
                style = MaterialTheme.typography.labelSmall,
                color = if (track.isVisible) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (canMoveUp) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Move track up",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(14.dp)
                        .clickable(onClick = onMoveUp)
                )
            }
            if (canMoveDown) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = "Move track down",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(14.dp)
                        .clickable(onClick = onMoveDown)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("track_vis_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = "Toggle visibility",
                    tint = if (track.isVisible) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("track_mute_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Toggle mute",
                    tint = if (track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(
                onClick = onToggleLock,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("track_lock_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = "Toggle lock",
                    tint = if (track.isLocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun TimelineRuler(
    totalMs: Long,
    dpPerSecond: Float,
    pxPerMs: Float,
    onSeekMs: (Long) -> Unit
) {
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val totalSeconds = (totalMs / 1000L).toInt()
    val stepSeconds = when {
        dpPerSecond < 45f -> 4
        dpPerSecond < 80f -> 2
        else -> 1
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(RULER_HEIGHT)
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(pxPerMs) {
                detectTapGestures { offset ->
                    val tappedMs = (offset.x / pxPerMs).toLong().coerceAtLeast(0L)
                    onSeekMs(tappedMs)
                }
            }
            .testTag("timeline_ruler")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (sec in 0..totalSeconds) {
                val x = sec * 1000f * pxPerMs
                if (x > size.width) break
                val isMajor = sec % stepSeconds == 0
                val tickHeight = if (isMajor) 12.dp.toPx() else 6.dp.toPx()
                drawLine(
                    color = tickColor,
                    start = Offset(x, size.height - tickHeight),
                    end = Offset(x, size.height),
                    strokeWidth = if (isMajor) 2f else 1f
                )
            }
        }
        for (sec in 0..totalSeconds step stepSeconds) {
            Text(
                text = FormatUtils.formatDurationMs(sec * 1000L),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.offset(x = (sec * dpPerSecond + 4f).dp, y = 2.dp)
            )
        }
    }
}

@Composable
private fun TimelineTrackLane(
    track: TimelineTrack,
    dpPerSecond: Float,
    pxPerMs: Float,
    selectedClipIds: Set<String>,
    thumbnails: Map<String, Bitmap>,
    waveforms: Map<String, WaveformAnalysis>,
    onSelectClip: (String) -> Unit,
    onMoveClip: (String, Long) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TRACK_ROW_HEIGHT)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            .background(
                if (track.isLocked) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
                else Color.Transparent
            )
    ) {
        track.clips.forEach { clip ->
            TimelineClipView(
                clip = clip,
                trackType = track.type,
                isLocked = track.isLocked,
                isSelected = clip.id in selectedClipIds,
                dpPerSecond = dpPerSecond,
                pxPerMs = pxPerMs,
                thumbnail = thumbnails[clip.id],
                waveform = waveforms[clip.mediaUri],
                onSelect = { onSelectClip(clip.id) },
                onDragFinished = { newStartMs -> onMoveClip(clip.id, newStartMs) }
            )
        }
    }
}

@Composable
private fun TimelineClipView(
    clip: TimelineClip,
    trackType: TrackType,
    isLocked: Boolean,
    isSelected: Boolean,
    dpPerSecond: Float,
    pxPerMs: Float,
    thumbnail: Bitmap?,
    waveform: WaveformAnalysis?,
    onSelect: () -> Unit,
    onDragFinished: (Long) -> Unit
) {
    val startDp = ((clip.timelineStartMs / 1000f) * dpPerSecond).dp
    val widthDp = ((clip.durationMs / 1000f) * dpPerSecond).dp.coerceAtLeast(38.dp)
    var dragOffsetPx by remember(clip.id, clip.timelineStartMs) { mutableFloatStateOf(0f) }

    val baseColor = when (trackType) {
        TrackType.VIDEO, TrackType.IMAGE -> MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
        TrackType.AUDIO -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.26f)
        TrackType.TEXT, TrackType.STICKER -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
        TrackType.OVERLAY, TrackType.PIP -> MaterialTheme.colorScheme.primaryContainer
    }
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.outline
    }

    Surface(
        modifier = Modifier
            .offset(x = startDp)
            .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
            .padding(vertical = 6.dp)
            .width(widthDp)
            .fillMaxHeight()
            .pointerInput(clip.id, isLocked, pxPerMs) {
                detectTapGestures(onTap = { onSelect() })
            }
            .pointerInput(clip.id, isLocked, pxPerMs, clip.timelineStartMs) {
                if (!isLocked) {
                    detectDragGestures(
                        onDragEnd = {
                            val deltaMs = (dragOffsetPx / pxPerMs).toLong()
                            val newStart = (clip.timelineStartMs + deltaMs).coerceAtLeast(0L)
                            dragOffsetPx = 0f
                            onDragFinished(newStart)
                        },
                        onDragCancel = { dragOffsetPx = 0f },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx += dragAmount.x
                        }
                    )
                }
            }
            .testTag("timeline_clip_${clip.id}"),
        shape = RoundedCornerShape(8.dp),
        color = baseColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (clip.mediaKind) {
                MediaKind.VIDEO -> {
                    if (thumbnail != null) {
                        Image(
                            bitmap = thumbnail.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.55f,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                MediaKind.IMAGE -> {
                    AsyncImage(
                        model = clip.mediaUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.55f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> Unit
            }

            if ((clip.mediaKind == MediaKind.AUDIO || (clip.mediaKind == MediaKind.VIDEO && !clip.isAudioDetached)) &&
                waveform != null && waveform.peaks.isNotEmpty()
            ) {
                val waveColor = if (clip.isVoiceOver) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                val beatTickColor = MaterialTheme.colorScheme.secondary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val peaks = waveform.peaks
                    val sourceDur = clip.sourceDurationMs.coerceAtLeast(1L).toFloat()
                    val startFrac = (clip.trimStartMs / sourceDur).coerceIn(0f, 1f)
                    val endFrac = (clip.trimEndMs / sourceDur).coerceIn(startFrac + 0.01f, 1f)
                    val startIdx = (startFrac * peaks.lastIndex).toInt().coerceIn(0, peaks.lastIndex)
                    val endIdx = (endFrac * peaks.lastIndex).toInt().coerceIn(startIdx, peaks.lastIndex)
                    val slice = peaks.subList(startIdx, endIdx + 1)
                    if (slice.isNotEmpty()) {
                        val stepW = size.width / slice.size.toFloat()
                        val barW = (stepW * 0.62f).coerceAtLeast(1.5f)
                        val baseY = if (clip.mediaKind == MediaKind.VIDEO) size.height * 0.78f else size.height * 0.56f
                        val maxAmpH = if (clip.mediaKind == MediaKind.VIDEO) size.height * 0.34f else size.height * 0.72f
                        slice.forEachIndexed { idx, amp ->
                            val barH = (amp * maxAmpH).coerceAtLeast(2f)
                            val topY = if (clip.mediaKind == MediaKind.VIDEO) baseY - barH else baseY - barH / 2f
                            drawRect(
                                color = waveColor.copy(alpha = if (clip.mediaKind == MediaKind.VIDEO) 0.55f else 0.72f),
                                topLeft = Offset(idx * stepW, topY),
                                size = androidx.compose.ui.geometry.Size(barW, barH)
                            )
                        }
                    }
                    // Beat marker ticks inside clip
                    clip.beatTimestampsMs.forEach { beatMs ->
                        if (beatMs in clip.trimStartMs..clip.trimEndMs) {
                            val localFrac = (beatMs - clip.trimStartMs).toFloat() /
                                (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(1L).toFloat()
                            val x = localFrac.coerceIn(0f, 1f) * size.width
                            drawLine(
                                color = beatTickColor,
                                start = Offset(x, 0f),
                                end = Offset(x, 8f),
                                strokeWidth = 2f
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val icon = when (clip.mediaKind) {
                    MediaKind.VIDEO -> Icons.Rounded.Movie
                    MediaKind.IMAGE -> Icons.Rounded.Image
                    MediaKind.AUDIO -> Icons.Rounded.GraphicEq
                    MediaKind.TEXT, MediaKind.STICKER -> Icons.Rounded.TextFields
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = clip.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                val badge = buildList {
                    if (clip.isFreezeFrame) add("FRZ")
                    if (clip.isReversed) add("REV")
                    if (kotlin.math.abs(clip.effectiveSpeed - 1f) >= 0.05f) {
                        add("${String.format("%.1f", clip.effectiveSpeed)}x")
                    }
                    if (clip.isAudioDetached) add("DET")
                    if (clip.isVoiceOver) add("VO")
                    if (clip.audioEffects.duckOtherTracksWhenActive) add("DUCK")
                    if (!clip.audioEq.isDefault) add("EQ")
                    if (clip.beatTimestampsMs.isNotEmpty()) add("B${clip.beatTimestampsMs.size}")
                    if (clip.transitionIn.type != com.example.core.model.TransitionType.NONE) add("TR")
                    if (!clip.colorGrading.isDefault) add("CLR")
                    if (clip.keyframes.isNotEmpty()) add("KF${clip.keyframes.size}")
                }.joinToString("·")
                if (badge.isNotEmpty()) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
