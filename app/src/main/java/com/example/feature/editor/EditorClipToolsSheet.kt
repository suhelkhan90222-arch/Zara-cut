package com.example.feature.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.FormatUtils
import com.example.core.design.TechChip
import com.example.core.model.MediaKind
import com.example.core.model.SpeedCurvePreset
import com.example.core.model.TimelineClip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipToolsModalSheet(
    clip: TimelineClip,
    selectedCount: Int,
    hasClipboard: Boolean,
    activeTab: ClipToolTab,
    onSelectTab: (ClipToolTab) -> Unit,
    onDismiss: () -> Unit,
    onTrim: (Long, Long) -> Unit,
    onSetDuration: (Long) -> Unit,
    onSplit: () -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onDuplicate: () -> Unit,
    onMerge: () -> Unit,
    onRearrangeEarlier: () -> Unit,
    onRearrangeLater: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSpeedCurveSelect: (SpeedCurvePreset) -> Unit,
    onToggleReverse: () -> Unit,
    onRotate90: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onUpdateTransform: (rotation: Float?, scale: Float?, offsetX: Float?, offsetY: Float?) -> Unit,
    onUpdateCrop: (Float, Float, Float, Float) -> Unit,
    onResetTransform: () -> Unit,
    onInsertFreezeFrame: () -> Unit,
    onExtractFrameToGallery: () -> Unit,
    onReplaceMedia: () -> Unit,
    onDetachAudio: () -> Unit,
    onExtractAudioCopy: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = clip.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${clip.mediaKind.name} • ${FormatUtils.formatDurationMs(clip.durationMs)} • ${String.format("%.2fx", clip.effectiveSpeed)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_clip_tools_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close clip tools")
                }
            }

            TabRow(
                selectedTabIndex = activeTab.ordinal,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                ClipToolTab.entries.forEach { tab ->
                    Tab(
                        selected = tab == activeTab,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = when (tab) {
                                    ClipToolTab.TRIM -> "Trim"
                                    ClipToolTab.SPEED -> "Speed"
                                    ClipToolTab.TRANSFORM -> "Transform"
                                    ClipToolTab.ACTIONS -> "Actions"
                                },
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("clip_tool_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (activeTab) {
                    ClipToolTab.TRIM -> TrimAndDurationPanel(
                        clip = clip,
                        onTrim = onTrim,
                        onSetDuration = onSetDuration
                    )

                    ClipToolTab.SPEED -> SpeedAndCurvePanel(
                        clip = clip,
                        onSpeedChange = onSpeedChange,
                        onSpeedCurveSelect = onSpeedCurveSelect
                    )

                    ClipToolTab.TRANSFORM -> TransformAndCropPanel(
                        clip = clip,
                        onRotate90 = onRotate90,
                        onFlipH = onFlipH,
                        onFlipV = onFlipV,
                        onUpdateTransform = onUpdateTransform,
                        onUpdateCrop = onUpdateCrop,
                        onResetTransform = onResetTransform
                    )

                    ClipToolTab.ACTIONS -> ClipActionsPanel(
                        clip = clip,
                        selectedCount = selectedCount,
                        hasClipboard = hasClipboard,
                        onSplit = onSplit,
                        onCut = onCut,
                        onCopy = onCopy,
                        onPaste = onPaste,
                        onDuplicate = onDuplicate,
                        onMerge = onMerge,
                        onRearrangeEarlier = onRearrangeEarlier,
                        onRearrangeLater = onRearrangeLater,
                        onToggleReverse = onToggleReverse,
                        onInsertFreezeFrame = onInsertFreezeFrame,
                        onExtractFrameToGallery = onExtractFrameToGallery,
                        onReplaceMedia = onReplaceMedia,
                        onDetachAudio = onDetachAudio,
                        onExtractAudioCopy = onExtractAudioCopy,
                        onDelete = onDelete
                    )
                }
            }
        }
    }
}

@Composable
private fun TrimAndDurationPanel(
    clip: TimelineClip,
    onTrim: (Long, Long) -> Unit,
    onSetDuration: (Long) -> Unit
) {
    val isStill = clip.mediaKind == MediaKind.IMAGE || clip.isFreezeFrame
    if (isStill) {
        val currentSec = (clip.durationMs / 1000f).coerceIn(0.2f, 60f)
        Text(
            text = "Still / Freeze Duration: ${String.format("%.1fs", currentSec)}",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Slider(
            value = currentSec,
            onValueChange = { onSetDuration((it * 1000L).toLong()) },
            valueRange = 0.2f..30f,
            modifier = Modifier.testTag("still_duration_slider")
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            listOf(1_000L to "1s", 2_000L to "2s", 4_000L to "4s", 8_000L to "8s", 12_000L to "12s").forEach { (ms, label) ->
                FilterChip(
                    selected = clip.durationMs == ms,
                    onClick = { onSetDuration(ms) },
                    label = { Text(label) }
                )
            }
        }
    } else {
        val sourceMax = clip.sourceDurationMs.coerceAtLeast(200L).toFloat()
        Text(
            text = "Trim In/Out (${FormatUtils.formatDurationMs(clip.trimStartMs)} – ${FormatUtils.formatDurationMs(clip.trimEndMs)})",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        RangeSlider(
            value = clip.trimStartMs.toFloat().coerceIn(0f, sourceMax - 100f)..
                clip.trimEndMs.toFloat().coerceIn(100f, sourceMax),
            onValueChange = { range ->
                val start = range.start.toLong()
                val end = range.endInclusive.toLong().coerceAtLeast(start + 100L)
                onTrim(start, end)
            },
            valueRange = 0f..sourceMax,
            modifier = Modifier.testTag("clip_trim_range_slider")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = { onTrim(clip.trimStartMs - 100L, clip.trimEndMs) },
                    modifier = Modifier.testTag("trim_in_minus_button")
                ) { Text("In -0.1s") }
                OutlinedButton(
                    onClick = { onTrim(clip.trimStartMs + 100L, clip.trimEndMs) },
                    modifier = Modifier.testTag("trim_in_plus_button")
                ) { Text("In +0.1s") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = { onTrim(clip.trimStartMs, clip.trimEndMs - 100L) },
                    modifier = Modifier.testTag("trim_out_minus_button")
                ) { Text("Out -0.1s") }
                OutlinedButton(
                    onClick = { onTrim(clip.trimStartMs, clip.trimEndMs + 100L) },
                    modifier = Modifier.testTag("trim_out_plus_button")
                ) { Text("Out +0.1s") }
            }
        }
        TextButton(
            onClick = { onTrim(0L, clip.sourceDurationMs) },
            modifier = Modifier.testTag("reset_trim_button")
        ) {
            Text("Reset Full Source Span")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedAndCurvePanel(
    clip: TimelineClip,
    onSpeedChange: (Float) -> Unit,
    onSpeedCurveSelect: (SpeedCurvePreset) -> Unit
) {
    if (clip.mediaKind == MediaKind.IMAGE || clip.isFreezeFrame) {
        Text(
            text = "Still image and freeze-frame clips have static timing. Use the Trim tab to adjust duration.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Text(
        text = "Constant Speed: ${String.format("%.2fx", clip.speed)}",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface
    )
    Slider(
        value = clip.speed,
        onValueChange = onSpeedChange,
        valueRange = 0.25f..4.0f,
        modifier = Modifier.testTag("clip_speed_slider")
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { speedValue ->
            FilterChip(
                selected = clip.speedCurvePreset == SpeedCurvePreset.NONE && kotlin.math.abs(clip.speed - speedValue) < 0.05f,
                onClick = { onSpeedChange(speedValue) },
                label = { Text("${speedValue}x") },
                modifier = Modifier.testTag("speed_preset_${speedValue}")
            )
        }
    }

    Spacer(Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Variable Speed Curve",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        TechChip(label = clip.speedCurvePreset.label)
    }

    SpeedCurvePreviewCanvas(preset = clip.speedCurvePreset)

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SpeedCurvePreset.entries.forEach { preset ->
            FilterChip(
                selected = clip.speedCurvePreset == preset,
                onClick = { onSpeedCurveSelect(preset) },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("speed_curve_${preset.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun SpeedCurvePreviewCanvas(preset: SpeedCurvePreset) {
    val lineColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val points = preset.sampleMultipliers()
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        val midY = size.height * 0.6f
        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 2f
        )
        val path = Path()
        points.forEachIndexed { idx, multiplier ->
            val x = (idx.toFloat() / (points.size - 1)) * size.width
            val normY = 1f - ((multiplier - 0.25f) / 2.25f).coerceIn(0f, 1f)
            val y = normY * size.height
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(color = lineColor, radius = 5f, center = Offset(x, y))
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun TransformAndCropPanel(
    clip: TimelineClip,
    onRotate90: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onUpdateTransform: (rotation: Float?, scale: Float?, offsetX: Float?, offsetY: Float?) -> Unit,
    onUpdateCrop: (Float, Float, Float, Float) -> Unit,
    onResetTransform: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onRotate90,
            modifier = Modifier
                .weight(1f)
                .testTag("transform_rotate_90_button")
        ) {
            Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Rotate 90°")
        }
        OutlinedButton(
            onClick = onFlipH,
            modifier = Modifier
                .weight(1f)
                .testTag("transform_flip_h_button")
        ) {
            Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (clip.flipHorizontal) "Flip H ✓" else "Flip H")
        }
        OutlinedButton(
            onClick = onFlipV,
            modifier = Modifier
                .weight(1f)
                .testTag("transform_flip_v_button")
        ) {
            Text(if (clip.flipVertical) "Flip V ✓" else "Flip V")
        }
    }

    Text("Angle: ${clip.rotationDegrees.toInt()}°", style = MaterialTheme.typography.labelMedium)
    Slider(
        value = clip.rotationDegrees,
        onValueChange = { onUpdateTransform(it, null, null, null) },
        valueRange = 0f..360f,
        modifier = Modifier.testTag("transform_angle_slider")
    )

    Text("Scale: ${String.format("%.2fx", clip.scale)}", style = MaterialTheme.typography.labelMedium)
    Slider(
        value = clip.scale,
        onValueChange = { onUpdateTransform(null, it, null, null) },
        valueRange = 0.25f..3.0f,
        modifier = Modifier.testTag("transform_scale_slider")
    )

    Text("Position X / Y", style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Slider(
            value = clip.offsetX,
            onValueChange = { onUpdateTransform(null, null, it, null) },
            valueRange = -0.5f..0.5f,
            modifier = Modifier.weight(1f)
        )
        Slider(
            value = clip.offsetY,
            onValueChange = { onUpdateTransform(null, null, null, it) },
            valueRange = -0.5f..0.5f,
            modifier = Modifier.weight(1f)
        )
    }

    Text(
        text = "Crop Horizontal (${(clip.cropLeft * 100).toInt()}% – ${(clip.cropRight * 100).toInt()}%)",
        style = MaterialTheme.typography.labelMedium
    )
    RangeSlider(
        value = clip.cropLeft..clip.cropRight,
        onValueChange = { range -> onUpdateCrop(range.start, clip.cropTop, range.endInclusive, clip.cropBottom) },
        valueRange = 0f..1f,
        modifier = Modifier.testTag("crop_horizontal_slider")
    )

    Text(
        text = "Crop Vertical (${(clip.cropTop * 100).toInt()}% – ${(clip.cropBottom * 100).toInt()}%)",
        style = MaterialTheme.typography.labelMedium
    )
    RangeSlider(
        value = clip.cropTop..clip.cropBottom,
        onValueChange = { range -> onUpdateCrop(clip.cropLeft, range.start, clip.cropRight, range.endInclusive) },
        valueRange = 0f..1f,
        modifier = Modifier.testTag("crop_vertical_slider")
    )

    TextButton(
        onClick = onResetTransform,
        modifier = Modifier.testTag("reset_transform_crop_button")
    ) {
        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Reset Transform & Crop")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClipActionsPanel(
    clip: TimelineClip,
    selectedCount: Int,
    hasClipboard: Boolean,
    onSplit: () -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onDuplicate: () -> Unit,
    onMerge: () -> Unit,
    onRearrangeEarlier: () -> Unit,
    onRearrangeLater: () -> Unit,
    onToggleReverse: () -> Unit,
    onInsertFreezeFrame: () -> Unit,
    onExtractFrameToGallery: () -> Unit,
    onReplaceMedia: () -> Unit,
    onDetachAudio: () -> Unit,
    onExtractAudioCopy: () -> Unit,
    onDelete: () -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ActionTileButton(Icons.AutoMirrored.Rounded.CallSplit, "Split", true, "action_split_button", onSplit)
        ActionTileButton(Icons.Rounded.FileCopy, "Duplicate", true, "action_duplicate_button", onDuplicate)
        ActionTileButton(Icons.Rounded.ContentCut, "Cut", true, "action_cut_button", onCut)
        ActionTileButton(Icons.Rounded.ContentCopy, "Copy", true, "action_copy_button", onCopy)
        ActionTileButton(Icons.Rounded.ContentPaste, "Paste", hasClipboard, "action_paste_button", onPaste)
        ActionTileButton(Icons.AutoMirrored.Rounded.MergeType, "Merge", selectedCount >= 2, "action_merge_button", onMerge)
        ActionTileButton(Icons.AutoMirrored.Rounded.ArrowBack, "Move Earlier", true, "action_move_earlier_button", onRearrangeEarlier)
        ActionTileButton(Icons.AutoMirrored.Rounded.ArrowForward, "Move Later", true, "action_move_later_button", onRearrangeLater)
        ActionTileButton(
            Icons.Rounded.FastRewind,
            if (clip.isReversed) "Forward" else "Reverse",
            clip.mediaKind == MediaKind.VIDEO || clip.mediaKind == MediaKind.AUDIO,
            "action_reverse_button",
            onToggleReverse
        )
        ActionTileButton(
            Icons.Rounded.AcUnit,
            "Freeze Frame",
            clip.mediaKind == MediaKind.VIDEO,
            "action_freeze_button",
            onInsertFreezeFrame
        )
        ActionTileButton(
            Icons.Rounded.PhotoCamera,
            "Extract Frame",
            clip.mediaKind == MediaKind.VIDEO,
            "action_extract_frame_button",
            onExtractFrameToGallery
        )
        ActionTileButton(Icons.Rounded.SwapHoriz, "Replace Media", true, "action_replace_media_button", onReplaceMedia)
        ActionTileButton(
            Icons.AutoMirrored.Rounded.VolumeOff,
            "Detach Audio",
            clip.mediaKind == MediaKind.VIDEO && !clip.isAudioDetached,
            "action_detach_audio_button",
            onDetachAudio
        )
        ActionTileButton(
            Icons.Rounded.GraphicEq,
            "Extract Audio",
            clip.mediaKind == MediaKind.VIDEO,
            "action_extract_audio_button",
            onExtractAudioCopy
        )
        ActionTileButton(Icons.Rounded.DeleteOutline, "Delete", true, "action_delete_clip_button", onDelete)
    }
}

@Composable
private fun ActionTileButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .width(104.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
