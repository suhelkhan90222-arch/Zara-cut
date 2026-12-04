package com.example.feature.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.ClipBlendMode
import com.example.core.model.ColorGradingSpec
import com.example.core.model.EasingCurve
import com.example.core.model.FilterPreset
import com.example.core.model.MaskSpec
import com.example.core.model.SavedColorPreset
import com.example.core.model.ShapeMaskType
import com.example.core.model.TimelineClip

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ColorGradingAndLutModalSheet(
    targetClip: TimelineClip?,
    customPresets: List<SavedColorPreset>,
    onDismiss: () -> Unit,
    onUpdateGrading: (ColorGradingSpec) -> Unit,
    onImportCubeLut: () -> Unit,
    onSaveCustomPreset: (String, ColorGradingSpec) -> Unit,
    onDeleteCustomPreset: (String) -> Unit
) {
    val grading = targetClip?.colorGrading ?: ColorGradingSpec()
    var presetNameDraft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Filters, LUTs & Color Grading", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = targetClip?.displayName ?: "Select a visual clip",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close color grading")
                }
            }

            if (targetClip == null) {
                Text(
                    text = "Add or select a video/image clip on the timeline to apply filters, LUTs, and color grading.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            // Before / After Preview Toggle & LUT Import
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Before / After", style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = grading.showBeforeOriginal,
                        onCheckedChange = { onUpdateGrading(grading.copy(showBeforeOriginal = it)) },
                        modifier = Modifier.testTag("color_before_after_switch")
                    )
                }
                OutlinedButton(
                    onClick = onImportCubeLut,
                    modifier = Modifier.testTag("import_cube_lut_button")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import .CUBE LUT")
                }
            }

            Text("Filter Presets", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPreset.entries.filter { it != FilterPreset.CUSTOM_LUT || grading.lutName != null }.forEach { preset ->
                    FilterChip(
                        selected = grading.preset == preset,
                        onClick = { onUpdateGrading(grading.copy(preset = preset)) },
                        label = {
                            Text(if (preset == FilterPreset.CUSTOM_LUT) grading.lutName ?: "LUT" else preset.label)
                        },
                        modifier = Modifier.testTag("filter_preset_${preset.name.lowercase()}")
                    )
                }
            }

            if (customPresets.isNotEmpty()) {
                Text("Saved Custom Presets", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customPresets.forEach { saved ->
                        FilterChip(
                            selected = false,
                            onClick = { onUpdateGrading(saved.grading) },
                            label = { Text(saved.name) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onDeleteCustomPreset(saved.id) },
                                    modifier = Modifier.size(16.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Delete preset", modifier = Modifier.size(12.dp))
                                }
                            }
                        )
                    }
                }
            }

            GradingSlider("Exposure", grading.exposure, -1f..1f) { onUpdateGrading(grading.copy(exposure = it)) }
            GradingSlider("Contrast", grading.contrast, 0.5f..1.8f) { onUpdateGrading(grading.copy(contrast = it)) }
            GradingSlider("Saturation", grading.saturation, 0f..2f) { onUpdateGrading(grading.copy(saturation = it)) }
            GradingSlider("Temperature", grading.temperature, -1f..1f) { onUpdateGrading(grading.copy(temperature = it)) }
            GradingSlider("Tint", grading.tint, -1f..1f) { onUpdateGrading(grading.copy(tint = it)) }
            GradingSlider("Highlights", grading.highlights, -1f..1f) { onUpdateGrading(grading.copy(highlights = it)) }
            GradingSlider("Shadows", grading.shadows, -1f..1f) { onUpdateGrading(grading.copy(shadows = it)) }
            GradingSlider("Whites", grading.whites, -1f..1f) { onUpdateGrading(grading.copy(whites = it)) }
            GradingSlider("Blacks", grading.blacks, -1f..1f) { onUpdateGrading(grading.copy(blacks = it)) }
            GradingSlider("Clarity", grading.clarity, 0f..1f) { onUpdateGrading(grading.copy(clarity = it)) }
            GradingSlider("Sharpness", grading.sharpness, 0f..1f) { onUpdateGrading(grading.copy(sharpness = it)) }
            GradingSlider("Vignette", grading.vignette, 0f..1f) { onUpdateGrading(grading.copy(vignette = it)) }
            GradingSlider("Film Grain", grading.grain, 0f..1f) { onUpdateGrading(grading.copy(grain = it)) }
            GradingSlider("HSL Hue Shift", grading.hslHueShift, -180f..180f) { onUpdateGrading(grading.copy(hslHueShift = it)) }
            GradingSlider("Shadow Wheel Tint", grading.shadowWheelTint, -1f..1f) { onUpdateGrading(grading.copy(shadowWheelTint = it)) }
            GradingSlider("Highlight Wheel Tint", grading.highlightWheelTint, -1f..1f) { onUpdateGrading(grading.copy(highlightWheelTint = it)) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = presetNameDraft,
                    onValueChange = { presetNameDraft = it },
                    label = { Text("Save Preset Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onSaveCustomPreset(presetNameDraft, grading)
                        presetNameDraft = ""
                    },
                    enabled = presetNameDraft.isNotBlank(),
                    modifier = Modifier.testTag("save_color_preset_button")
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }

            TextButton(
                onClick = { onUpdateGrading(ColorGradingSpec()) },
                modifier = Modifier.testTag("reset_color_grading_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset Color Grading")
            }
        }
    }
}

@Composable
private fun GradingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Text(
            text = "$label: ${String.format("%.2f", value)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompositingAndKeyframesModalSheet(
    targetClip: TimelineClip?,
    playheadMs: Long,
    onDismiss: () -> Unit,
    onAddPipOverlay: () -> Unit,
    onUpdateCompositing: (opacity: Float?, blendMode: ClipBlendMode?, mask: MaskSpec?) -> Unit,
    onAddOrUpdateKeyframe: (EasingCurve) -> Unit,
    onDeleteKeyframe: (String) -> Unit
) {
    var selectedEasing by remember { mutableStateOf(EasingCurve.EASE_IN_OUT) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Compositing, Masks & Keyframes", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close compositing")
                }
            }

            OutlinedButton(
                onClick = onAddPipOverlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_pip_overlay_button")
            ) {
                Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Picture-in-Picture / Overlay Clip")
            }

            if (targetClip == null) {
                Text(
                    text = "Select a clip on the timeline to adjust opacity, blend modes, masks, and keyframes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            Text("Layer Opacity: ${(targetClip.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = targetClip.opacity,
                onValueChange = { onUpdateCompositing(it, null, null) },
                valueRange = 0f..1f,
                modifier = Modifier.testTag("clip_opacity_slider")
            )

            Text("Blend Mode", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ClipBlendMode.entries.forEach { mode ->
                    FilterChip(
                        selected = targetClip.blendMode == mode,
                        onClick = { onUpdateCompositing(null, mode, null) },
                        label = { Text(mode.label) }
                    )
                }
            }

            Text("Shape Mask", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ShapeMaskType.entries.forEach { type ->
                    FilterChip(
                        selected = targetClip.mask.type == type,
                        onClick = { onUpdateCompositing(null, null, targetClip.mask.copy(type = type)) },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("mask_type_${type.name.lowercase()}")
                    )
                }
            }

            if (targetClip.mask.type != ShapeMaskType.NONE) {
                Text("Mask Scale: ${String.format("%.2fx", targetClip.mask.scale)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = targetClip.mask.scale,
                    onValueChange = { onUpdateCompositing(null, null, targetClip.mask.copy(scale = it)) },
                    valueRange = 0.3f..1.15f
                )
            }

            Text("Keyframe Animation Curve", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EasingCurve.entries.forEach { curve ->
                    FilterChip(
                        selected = selectedEasing == curve,
                        onClick = { selectedEasing = curve },
                        label = { Text(curve.label) }
                    )
                }
            }

            val localOffset = (playheadMs - targetClip.timelineStartMs).coerceIn(0L, targetClip.durationMs)
            Button(
                onClick = { onAddOrUpdateKeyframe(selectedEasing) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_keyframe_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add / Update Keyframe at ${localOffset}ms")
            }

            if (targetClip.keyframes.isNotEmpty()) {
                Text("Clip Keyframes (${targetClip.keyframes.size})", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    targetClip.keyframes.forEach { kf ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${kf.timeOffsetMs}ms • ${String.format("%.1fx", kf.scale)} • ${kf.rotationDegrees.toInt()}° • ${kf.easing.label}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                IconButton(
                                    onClick = { onDeleteKeyframe(kf.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete keyframe",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
