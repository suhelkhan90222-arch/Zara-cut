package com.example.feature.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.common.FormatUtils
import com.example.core.design.StudioCard
import com.example.core.design.TechChip
import com.example.core.media.VoiceOverRecorderState
import com.example.core.model.AudioEffectsSpec
import com.example.core.model.AudioEqPreset
import com.example.core.model.AudioEqSpec
import com.example.core.model.AudioReverbPreset
import com.example.core.model.EasingCurve
import com.example.core.model.MediaKind
import com.example.core.model.TimelineClip
import com.example.core.model.WaveformAnalysis
import kotlin.math.roundToInt

enum class AudioToolTab(val label: String) {
    MIX_FADE("Mix & Fade"),
    EQ_FX("EQ & FX"),
    WAVEFORM_BEATS("Waveform & Beats"),
    VOICE_OVER("Voice-Over")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioToolsModalSheet(
    targetClip: TimelineClip?,
    playheadMs: Long,
    waveform: WaveformAnalysis?,
    activeTab: AudioToolTab,
    voiceOverState: VoiceOverRecorderState,
    onSelectTab: (AudioToolTab) -> Unit,
    onDismiss: () -> Unit,
    onImportAudio: () -> Unit,
    onUpdateVolumeAndFade: (volume: Float?, fadeInMs: Long?, fadeOutMs: Long?) -> Unit,
    onUpsertAudioKeyframe: (volume: Float, easing: EasingCurve) -> Unit,
    onDeleteAudioKeyframe: (String) -> Unit,
    onUpdateEq: (AudioEqSpec) -> Unit,
    onUpdateEffects: (AudioEffectsSpec) -> Unit,
    onAnalyzeBeats: () -> Unit,
    onJumpNextBeat: () -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onStartVoiceOver: () -> Unit,
    onStopVoiceOver: () -> Unit,
    onCancelVoiceOver: () -> Unit,
    onMicPermissionDenied: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 22.dp)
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
                        text = targetClip?.displayName ?: "Audio Studio & Mixer",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (targetClip != null) {
                            val volPct = (targetClip.volume * 100).roundToInt()
                            "Vol ${volPct}% • ${targetClip.audioEq.preset.label} • ${targetClip.beatTimestampsMs.size} beats"
                        } else {
                            "Record Voice-Over or select a video/audio clip"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_audio_tools_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close audio tools")
                }
            }

            TabRow(
                selectedTabIndex = activeTab.ordinal,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                AudioToolTab.entries.forEach { tab ->
                    Tab(
                        selected = tab == activeTab,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = when (tab) {
                                    AudioToolTab.MIX_FADE -> "Mix"
                                    AudioToolTab.EQ_FX -> "EQ & FX"
                                    AudioToolTab.WAVEFORM_BEATS -> "Beats"
                                    AudioToolTab.VOICE_OVER -> "Voice-Over"
                                },
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("audio_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    AudioToolTab.MIX_FADE -> MixAndFadePanel(
                        clip = targetClip,
                        playheadMs = playheadMs,
                        onImportAudio = onImportAudio,
                        onUpdateVolumeAndFade = onUpdateVolumeAndFade,
                        onUpsertAudioKeyframe = onUpsertAudioKeyframe,
                        onDeleteAudioKeyframe = onDeleteAudioKeyframe,
                        onUpdateEffects = onUpdateEffects
                    )

                    AudioToolTab.EQ_FX -> EqAndEffectsPanel(
                        clip = targetClip,
                        onUpdateEq = onUpdateEq,
                        onUpdateEffects = onUpdateEffects
                    )

                    AudioToolTab.WAVEFORM_BEATS -> WaveformAndBeatsPanel(
                        clip = targetClip,
                        playheadMs = playheadMs,
                        waveform = waveform,
                        onAnalyzeBeats = onAnalyzeBeats,
                        onJumpNextBeat = onJumpNextBeat,
                        onSplitAtPlayhead = onSplitAtPlayhead
                    )

                    AudioToolTab.VOICE_OVER -> VoiceOverRecorderPanel(
                        recorderState = voiceOverState,
                        onStartRecording = onStartVoiceOver,
                        onStopRecording = onStopVoiceOver,
                        onCancelRecording = onCancelVoiceOver,
                        onPermissionDenied = onMicPermissionDenied
                    )
                }
            }
        }
    }
}

@Composable
private fun MixAndFadePanel(
    clip: TimelineClip?,
    playheadMs: Long,
    onImportAudio: () -> Unit,
    onUpdateVolumeAndFade: (volume: Float?, fadeInMs: Long?, fadeOutMs: Long?) -> Unit,
    onUpsertAudioKeyframe: (volume: Float, easing: EasingCurve) -> Unit,
    onDeleteAudioKeyframe: (String) -> Unit,
    onUpdateEffects: (AudioEffectsSpec) -> Unit
) {
    if (clip == null || (clip.mediaKind != MediaKind.AUDIO && clip.mediaKind != MediaKind.VIDEO)) {
        StudioCard {
            Text(
                text = "Select an audio clip or video clip with sound to mix volume, fades, keyframes, and auto-ducking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onImportAudio,
                modifier = Modifier.testTag("audio_sheet_import_button")
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import Audio Track")
            }
        }
        return
    }

    Text(
        text = "Master Clip Volume: ${(clip.volume * 100).roundToInt()}%",
        style = MaterialTheme.typography.titleSmall
    )
    Slider(
        value = clip.volume,
        onValueChange = { onUpdateVolumeAndFade(it, null, null) },
        valueRange = 0f..1.5f,
        modifier = Modifier.testTag("audio_volume_slider")
    )

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Fade In: ${String.format("%.1fs", clip.audioFade.fadeInMs / 1000f)}",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = clip.audioFade.fadeInMs.toFloat(),
                onValueChange = { onUpdateVolumeAndFade(null, it.toLong(), null) },
                valueRange = 0f..4_000f,
                modifier = Modifier.testTag("audio_fade_in_slider")
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Fade Out: ${String.format("%.1fs", clip.audioFade.fadeOutMs / 1000f)}",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = clip.audioFade.fadeOutMs.toFloat(),
                onValueChange = { onUpdateVolumeAndFade(null, null, it.toLong()) },
                valueRange = 0f..4_000f,
                modifier = Modifier.testTag("audio_fade_out_slider")
            )
        }
    }

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Auto-Duck Background Music", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Automatically lowers other audio tracks while this dialogue/voice-over plays.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = clip.audioEffects.duckOtherTracksWhenActive,
                onCheckedChange = { enabled ->
                    onUpdateEffects(clip.audioEffects.copy(duckOtherTracksWhenActive = enabled))
                },
                modifier = Modifier.testTag("audio_duck_switch")
            )
        }
        if (clip.audioEffects.duckOtherTracksWhenActive) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Duck Reduction Depth: ${(clip.audioEffects.duckAmount * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = clip.audioEffects.duckAmount,
                onValueChange = { onUpdateEffects(clip.audioEffects.copy(duckAmount = it)) },
                valueRange = 0.2f..0.9f,
                modifier = Modifier.testTag("audio_duck_depth_slider")
            )
        }
    }

    // Volume Keyframes Automation
    StudioCard {
        var kfVolume by remember(clip.id, playheadMs) {
            mutableFloatStateOf(clip.evaluateEffectiveGainAt(playheadMs).coerceIn(0f, 1.5f))
        }
        var selectedEasing by remember { mutableStateOf(EasingCurve.LINEAR) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Volume Automation Keyframes (${clip.audioKeyframes.size})", style = MaterialTheme.typography.titleSmall)
            Button(
                onClick = { onUpsertAudioKeyframe(kfVolume, selectedEasing) },
                modifier = Modifier.testTag("add_audio_keyframe_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Key")
            }
        }
        Text(
            text = "Keyframe Level at Playhead: ${(kfVolume * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary
        )
        Slider(
            value = kfVolume,
            onValueChange = { kfVolume = it },
            valueRange = 0f..1.5f
        )
        if (clip.audioKeyframes.isNotEmpty()) {
            VolumeEnvelopePreviewCanvas(clip = clip)
            Spacer(Modifier.height(6.dp))
            clip.audioKeyframes.forEach { kf ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${FormatUtils.formatDurationMs(kf.timeOffsetMs)} • ${(kf.volume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    IconButton(onClick = { onDeleteAudioKeyframe(kf.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete volume keyframe", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeEnvelopePreviewCanvas(clip: TimelineClip) {
    val lineColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        drawLine(gridColor, Offset(0f, size.height * 0.33f), Offset(size.width, size.height * 0.33f), 1.5f)
        val path = Path()
        val steps = 32
        for (i in 0..steps) {
            val frac = i / steps.toFloat()
            val tMs = clip.timelineStartMs + (clip.durationMs * frac).toLong()
            val gain = clip.evaluateEffectiveGainAt(tMs)
            val x = frac * size.width
            val y = (1f - (gain / 1.5f).coerceIn(0f, 1f)) * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, lineColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EqAndEffectsPanel(
    clip: TimelineClip?,
    onUpdateEq: (AudioEqSpec) -> Unit,
    onUpdateEffects: (AudioEffectsSpec) -> Unit
) {
    if (clip == null || (clip.mediaKind != MediaKind.AUDIO && clip.mediaKind != MediaKind.VIDEO)) {
        Text(
            text = "Select an audio or video clip to apply EQ, Noise Reduction, Reverb, or Echo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Text("5-Band Parametric EQ Presets", style = MaterialTheme.typography.titleSmall)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AudioEqPreset.entries.filter { it != AudioEqPreset.CUSTOM }.forEach { preset ->
            FilterChip(
                selected = clip.audioEq.preset == preset,
                onClick = { onUpdateEq(AudioEqSpec.fromPreset(preset)) },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("eq_preset_${preset.name.lowercase()}")
            )
        }
    }

    val eq = clip.audioEq
    EqBandSlider("60 Hz Sub Bass", eq.band60HzDb) {
        onUpdateEq(eq.copy(preset = AudioEqPreset.CUSTOM, band60HzDb = it))
    }
    EqBandSlider("230 Hz Warmth", eq.band230HzDb) {
        onUpdateEq(eq.copy(preset = AudioEqPreset.CUSTOM, band230HzDb = it))
    }
    EqBandSlider("910 Hz Mid Body", eq.band910HzDb) {
        onUpdateEq(eq.copy(preset = AudioEqPreset.CUSTOM, band910HzDb = it))
    }
    EqBandSlider("3.6 kHz Clarity", eq.band3600HzDb) {
        onUpdateEq(eq.copy(preset = AudioEqPreset.CUSTOM, band3600HzDb = it))
    }
    EqBandSlider("14 kHz Air/Brilliance", eq.band14000HzDb) {
        onUpdateEq(eq.copy(preset = AudioEqPreset.CUSTOM, band14000HzDb = it))
    }

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Normalize Peak Loudness", style = MaterialTheme.typography.titleSmall)
            Switch(
                checked = clip.audioEffects.normalizePeak,
                onCheckedChange = { onUpdateEffects(clip.audioEffects.copy(normalizePeak = it)) },
                modifier = Modifier.testTag("audio_normalize_switch")
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Noise & Hum Reduction: ${(clip.audioEffects.noiseReductionStrength * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium
        )
        Slider(
            value = clip.audioEffects.noiseReductionStrength,
            onValueChange = { onUpdateEffects(clip.audioEffects.copy(noiseReductionStrength = it)) },
            valueRange = 0f..1f,
            modifier = Modifier.testTag("audio_noise_reduction_slider")
        )
    }

    Text("Reverb & Room Ambience", style = MaterialTheme.typography.titleSmall)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AudioReverbPreset.entries.forEach { preset ->
            FilterChip(
                selected = clip.audioEffects.reverbPreset == preset,
                onClick = {
                    val wet = if (preset == AudioReverbPreset.NONE) 0f
                    else clip.audioEffects.reverbWetMix.takeIf { it > 0.05f } ?: 0.4f
                    onUpdateEffects(clip.audioEffects.copy(reverbPreset = preset, reverbWetMix = wet))
                },
                label = { Text(preset.label) }
            )
        }
    }
    if (clip.audioEffects.reverbPreset != AudioReverbPreset.NONE) {
        Text(
            text = "Reverb Wet Mix: ${(clip.audioEffects.reverbWetMix * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium
        )
        Slider(
            value = clip.audioEffects.reverbWetMix,
            onValueChange = { onUpdateEffects(clip.audioEffects.copy(reverbWetMix = it)) },
            valueRange = 0f..1f
        )
    }
    Text(
        text = "Echo Delay: ${clip.audioEffects.echoDelayMs}ms • Feedback ${(clip.audioEffects.echoFeedback * 100).roundToInt()}%",
        style = MaterialTheme.typography.labelMedium
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Slider(
            value = clip.audioEffects.echoDelayMs.toFloat(),
            onValueChange = { onUpdateEffects(clip.audioEffects.copy(echoDelayMs = it.toLong())) },
            valueRange = 0f..600f,
            modifier = Modifier.weight(1f)
        )
        Slider(
            value = clip.audioEffects.echoFeedback,
            onValueChange = { onUpdateEffects(clip.audioEffects.copy(echoFeedback = it)) },
            valueRange = 0f..0.75f,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun EqBandSlider(label: String, valueDb: Float, onValueChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = "${if (valueDb > 0f) "+" else ""}${String.format("%.1f", valueDb)} dB",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        Slider(
            value = valueDb,
            onValueChange = onValueChange,
            valueRange = -12f..12f
        )
    }
}

@Composable
private fun WaveformAndBeatsPanel(
    clip: TimelineClip?,
    playheadMs: Long,
    waveform: WaveformAnalysis?,
    onAnalyzeBeats: () -> Unit,
    onJumpNextBeat: () -> Unit,
    onSplitAtPlayhead: () -> Unit
) {
    if (clip == null || (clip.mediaKind != MediaKind.AUDIO && clip.mediaKind != MediaKind.VIDEO)) {
        Text(
            text = "Select an audio or video clip to inspect its real decoded PCM waveform and beat markers.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    StudioCard(accentBorder = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PCM Waveform & Beat Grid", style = MaterialTheme.typography.titleSmall)
            val bpmText = waveform?.estimatedBpm?.takeIf { it > 0 }?.let { "$it BPM" }
                ?: "${clip.beatTimestampsMs.size} Beats"
            TechChip(label = bpmText)
        }
        Spacer(Modifier.height(10.dp))

        val peaks = waveform?.peaks.orEmpty()
        val barColor = MaterialTheme.colorScheme.tertiary
        val beatColor = MaterialTheme.colorScheme.secondary
        val playheadColor = MaterialTheme.colorScheme.error

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            if (peaks.isEmpty()) {
                drawLine(
                    color = barColor.copy(alpha = 0.35f),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 2f
                )
            } else {
                val stepW = size.width / peaks.size.toFloat()
                val barW = (stepW * 0.68f).coerceAtLeast(2f)
                val midY = size.height / 2f
                peaks.forEachIndexed { idx, amp ->
                    val h = (amp * size.height * 0.88f).coerceAtLeast(4f)
                    val x = idx * stepW
                    drawRect(
                        color = barColor.copy(alpha = 0.85f),
                        topLeft = Offset(x, midY - h / 2f),
                        size = Size(barW, h)
                    )
                }
            }

            // Beat markers mapped across source duration
            val dur = clip.sourceDurationMs.coerceAtLeast(1L).toFloat()
            clip.beatTimestampsMs.forEach { beatMs ->
                val x = ((beatMs / dur).coerceIn(0f, 1f)) * size.width
                drawLine(
                    color = beatColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 2.5f
                )
            }

            // Current playhead indicator inside clip
            if (playheadMs in clip.timelineStartMs..clip.timelineEndMs) {
                val sourcePos = clip.sourcePositionAt(playheadMs)
                val x = ((sourcePos / dur).coerceIn(0f, 1f)) * size.width
                drawLine(
                    color = playheadColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 3f
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAnalyzeBeats,
                modifier = Modifier.testTag("analyze_waveform_beats_button")
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Analyze PCM & Beats")
            }
            OutlinedButton(
                onClick = onJumpNextBeat,
                enabled = clip.beatTimestampsMs.isNotEmpty(),
                modifier = Modifier.testTag("jump_next_beat_button")
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Next Beat")
            }
            OutlinedButton(
                onClick = onSplitAtPlayhead,
                modifier = Modifier.testTag("audio_split_at_playhead_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Split at Playhead")
            }
        }
    }
}

@Composable
private fun VoiceOverRecorderPanel(
    recorderState: VoiceOverRecorderState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onPermissionDenied: () -> Unit
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            onStartRecording()
        } else {
            permissionDeniedOnce = true
            onPermissionDenied()
        }
    }

    StudioCard(accentBorder = true) {
        Text("Live Microphone Voice-Over", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Records clean AAC voice-over at the playhead onto an auto-ducking Voice-Over track so background music lowers automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        if (!hasMicPermission && !recorderState.isRecording) {
            Text(
                text = if (permissionDeniedOnce) {
                    "Microphone access was denied. Grant RECORD_AUDIO permission to capture live voice-over tracks."
                } else {
                    "Microphone permission (RECORD_AUDIO) is required only when you tap Record Voice-Over."
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (permissionDeniedOnce) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
            )
            Spacer(Modifier.height(10.dp))
        }

        // Live VU Meter Waveform
        val barColor = if (recorderState.isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                .padding(8.dp)
        ) {
            val levels = recorderState.recentLevels
            if (levels.isEmpty()) {
                drawLine(
                    color = barColor.copy(alpha = 0.3f),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 2f
                )
            } else {
                val stepW = size.width / 40f
                val midY = size.height / 2f
                levels.forEachIndexed { idx, amp ->
                    val h = (amp * size.height * 0.9f).coerceAtLeast(4f)
                    drawRect(
                        color = barColor,
                        topLeft = Offset(idx * stepW, midY - h / 2f),
                        size = Size((stepW * 0.65f).coerceAtLeast(3f), h)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!recorderState.isRecording) {
                Button(
                    onClick = {
                        if (hasMicPermission) {
                            onStartRecording()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("start_voiceover_record_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (hasMicPermission) "Start Voice-Over Recording" else "Allow Mic & Record")
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Text(
                        text = "REC ${FormatUtils.formatDurationMs(recorderState.elapsedMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Button(
                    onClick = onStopRecording,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("stop_voiceover_record_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Stop & Insert")
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = onCancelRecording,
                    modifier = Modifier.testTag("cancel_voiceover_record_button")
                ) {
                    Text("Discard")
                }
            }
        }
    }
}
