package com.example.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.SaveAlt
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.EditorFontFamily
import com.example.core.model.MediaKind
import com.example.core.model.StickerAnimation
import com.example.core.model.StickerClipStyle
import com.example.core.model.StickerKind
import com.example.core.model.TextAlignOption
import com.example.core.model.TextAnimationType
import com.example.core.model.TextClipStyle
import com.example.core.model.TimelineClip
import com.example.core.model.TransitionSpec
import com.example.core.model.TransitionType

private val textSwatchColors = listOf(
    0xFFFFFFFFL, 0xFF20D9D2L, 0xFFA78BFAL, 0xFFF472B6L,
    0xFFFACC15L, 0xFF4ADE80L, 0xFFFB7185L, 0xFF090B14L
)

private val stickerEmojis = listOf("✨", "🔥", "⚡", "🎬", "🚀", "💎", "❤️", "🎯", "🎵", "🌟")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TextAndCaptionsModalSheet(
    selectedTextClip: TimelineClip?,
    hasCaptionsOrText: Boolean,
    onDismiss: () -> Unit,
    onAddTextClip: (TextClipStyle) -> Unit,
    onUpdateTextStyle: (TextClipStyle) -> Unit,
    onImportSubtitles: () -> Unit,
    onExportSrt: () -> Unit,
    onExportAss: () -> Unit,
    onShiftCaptions: (Long) -> Unit
) {
    val initialStyle = selectedTextClip?.takeIf { it.mediaKind == MediaKind.TEXT }?.textStyle ?: TextClipStyle()
    var draft by remember(selectedTextClip?.id) { mutableStateOf(initialStyle) }
    val isEditingSelected = selectedTextClip?.mediaKind == MediaKind.TEXT

    fun applyDraft(next: TextClipStyle) {
        draft = next
        if (isEditingSelected) {
            onUpdateTextStyle(next)
        }
    }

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
                Text(
                    text = if (isEditingSelected) "Edit Text / Caption Layer" else "Text & Captions Studio",
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close text studio")
                }
            }

            OutlinedTextField(
                value = draft.text,
                onValueChange = { applyDraft(draft.copy(text = it)) },
                label = { Text("Text or Caption Content") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_studio_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onAddTextClip(draft) },
                    enabled = draft.text.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_text_layer_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isEditingSelected) "Add New Copy" else "Add Text Layer")
                }
            }

            // Font family
            Text("Font Family", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorFontFamily.entries.forEach { family ->
                    FilterChip(
                        selected = draft.fontFamily == family,
                        onClick = { applyDraft(draft.copy(fontFamily = family)) },
                        label = { Text(family.label) }
                    )
                }
            }

            // Size & Letter Spacing
            Text("Font Size: ${draft.fontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = draft.fontSizeSp,
                onValueChange = { applyDraft(draft.copy(fontSizeSp = it)) },
                valueRange = 14f..72f
            )

            Text("Letter Spacing: ${String.format("%.2fem", draft.letterSpacingEm)}", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = draft.letterSpacingEm,
                onValueChange = { applyDraft(draft.copy(letterSpacingEm = it)) },
                valueRange = -0.04f..0.25f
            )

            // Alignment & Weight
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextAlignOption.entries.forEach { align ->
                    FilterChip(
                        selected = draft.alignment == align,
                        onClick = { applyDraft(draft.copy(alignment = align)) },
                        label = { Text(align.label) }
                    )
                }
                FilterChip(
                    selected = draft.fontWeightLevel >= 700,
                    onClick = {
                        applyDraft(draft.copy(fontWeightLevel = if (draft.fontWeightLevel >= 700) 400 else 800))
                    },
                    label = { Text("Bold") }
                )
            }

            // Color swatches & Gradient
            Text("Text Color", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                textSwatchColors.forEach { argb ->
                    val selected = draft.colorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(argb.toInt()))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { applyDraft(draft.copy(colorArgb = argb)) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Neon Gradient Fill", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = draft.gradientEndArgb != null,
                    onCheckedChange = { enabled ->
                        applyDraft(draft.copy(gradientEndArgb = if (enabled) 0xFF20D9D2L else null))
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Outline & Drop Shadow", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = draft.outlineEnabled && draft.shadowEnabled,
                    onCheckedChange = { enabled ->
                        applyDraft(draft.copy(outlineEnabled = enabled, shadowEnabled = enabled))
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Caption Pill Background", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = draft.backgroundColorArgb != null,
                    onCheckedChange = { enabled ->
                        applyDraft(draft.copy(backgroundColorArgb = if (enabled) 0xAA090B14L else null))
                    }
                )
            }

            // Animations
            Text("Text & Caption Animation", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextAnimationType.entries.forEach { anim ->
                    FilterChip(
                        selected = draft.animation == anim,
                        onClick = { applyDraft(draft.copy(animation = anim)) },
                        label = { Text(anim.label) },
                        modifier = Modifier.testTag("text_anim_${anim.name.lowercase()}")
                    )
                }
            }

            // SRT / ASS Subtitle Import & Export
            Text("Subtitles & Captions (.SRT / .ASS)", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onImportSubtitles,
                    modifier = Modifier.testTag("import_subtitles_button")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import SRT/ASS")
                }
                OutlinedButton(
                    onClick = onExportSrt,
                    enabled = hasCaptionsOrText,
                    modifier = Modifier.testTag("export_srt_button")
                ) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export .SRT")
                }
                OutlinedButton(
                    onClick = onExportAss,
                    enabled = hasCaptionsOrText,
                    modifier = Modifier.testTag("export_ass_button")
                ) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export .ASS")
                }
                OutlinedButton(onClick = { onShiftCaptions(-500L) }, enabled = hasCaptionsOrText) {
                    Text("Shift -0.5s")
                }
                OutlinedButton(onClick = { onShiftCaptions(500L) }, enabled = hasCaptionsOrText) {
                    Text("Shift +0.5s")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StickersAndShapesModalSheet(
    selectedStickerClip: TimelineClip?,
    onDismiss: () -> Unit,
    onAddSticker: (StickerClipStyle) -> Unit,
    onUpdateSticker: (StickerClipStyle) -> Unit
) {
    val initial = selectedStickerClip?.takeIf { it.mediaKind == MediaKind.STICKER }?.stickerStyle ?: StickerClipStyle()
    var draft by remember(selectedStickerClip?.id) { mutableStateOf(initial) }
    val isEditing = selectedStickerClip?.mediaKind == MediaKind.STICKER

    fun applyDraft(next: StickerClipStyle) {
        draft = next
        if (isEditing) onUpdateSticker(next)
    }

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
                Text("Stickers & Geometric Shapes", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close stickers")
                }
            }

            Text("Sticker / Shape Type", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StickerKind.entries.forEach { kind ->
                    FilterChip(
                        selected = draft.kind == kind,
                        onClick = { applyDraft(draft.copy(kind = kind)) },
                        label = { Text(kind.label) }
                    )
                }
            }

            if (draft.kind == StickerKind.EMOJI) {
                Text("Pick Emoji Sticker", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    stickerEmojis.forEach { emoji ->
                        FilterChip(
                            selected = draft.glyph == emoji,
                            onClick = { applyDraft(draft.copy(glyph = emoji)) },
                            label = { Text(emoji) }
                        )
                    }
                }
            } else {
                if (draft.kind == StickerKind.SHAPE_BADGE) {
                    OutlinedTextField(
                        value = draft.glyph,
                        onValueChange = { applyDraft(draft.copy(glyph = it)) },
                        label = { Text("Badge Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text("Shape Accent Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    textSwatchColors.forEach { argb ->
                        val selected = draft.tintArgb == argb
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { applyDraft(draft.copy(tintArgb = argb)) }
                        )
                    }
                }
            }

            Text("Animation", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StickerAnimation.entries.forEach { anim ->
                    FilterChip(
                        selected = draft.animation == anim,
                        onClick = { applyDraft(draft.copy(animation = anim)) },
                        label = { Text(anim.label) }
                    )
                }
            }

            Button(
                onClick = { onAddSticker(draft) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_sticker_clip_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isEditing) "Add Another Sticker" else "Insert Sticker onto Timeline")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransitionsModalSheet(
    targetClip: TimelineClip?,
    onDismiss: () -> Unit,
    onApplyTransition: (TransitionSpec) -> Unit,
    onApplyToAll: (TransitionSpec) -> Unit
) {
    val current = targetClip?.transitionIn ?: TransitionSpec()
    var selectedType by remember(targetClip?.id) { mutableStateOf(current.type) }
    var durationMs by remember(targetClip?.id) { mutableStateOf(current.durationMs.coerceIn(150L, 3_000L)) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Transitions Library", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = targetClip?.displayName ?: "Select or scrub to a visual clip",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close transitions")
                }
            }

            Text("Transition Duration: ${String.format("%.2fs", durationMs / 1000f)}", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = durationMs.toFloat(),
                onValueChange = { durationMs = it.toLong() },
                valueRange = 200f..2500f,
                modifier = Modifier.testTag("transition_duration_slider")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransitionType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            onApplyTransition(TransitionSpec(type, durationMs))
                        },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("transition_${type.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onApplyTransition(TransitionSpec(selectedType, durationMs)) },
                    enabled = targetClip != null,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apply_transition_clip_button")
                ) {
                    Text("Apply to Clip")
                }
                OutlinedButton(
                    onClick = { onApplyToAll(TransitionSpec(selectedType, durationMs)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apply_transition_all_button")
                ) {
                    Text("Apply to All")
                }
            }
        }
    }
}
