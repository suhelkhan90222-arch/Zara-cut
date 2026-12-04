package com.example.feature.audio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.FormatUtils
import com.example.core.design.MilestoneBadge
import com.example.core.design.StudioCard
import com.example.core.design.TechChip
import com.example.core.model.AudioEqPreset
import com.example.core.model.AudioReverbPreset
import com.example.core.model.MediaKind
import com.example.domain.timeline.TimelineSerializer
import com.example.feature.projects.ProjectsUiState
import com.example.feature.projects.ProjectsViewModel
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioStudioScreen(
    onOpenProjectInEditor: (String) -> Unit,
    onCreateProject: () -> Unit,
    projectsViewModel: ProjectsViewModel = hiltViewModel()
) {
    val projectsUi by projectsViewModel.uiState.collectAsStateWithLifecycle()
    val projects = (projectsUi as? ProjectsUiState.Success)?.projects.orEmpty()
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedEqPreset by remember { mutableStateOf(AudioEqPreset.VOICE_CLARITY) }
    val json = remember { Json { ignoreUnknownKeys = true } }
    val tabs = listOf("Mix & Waveforms", "5-Band EQ", "Reverb & Ducking")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard(accentBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "ZaraCut Audio Studio",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    MilestoneBadge(text = "M5 ACTIVE", isActive = true)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Real MediaExtractor PCM waveforms, energy-onset beat detection, 5-band Equalizer, PresetReverb, volume keyframes, auto-ducking, and live AAC Voice-Over recording.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("audio_studio_tab_$index")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    StudioCard {
                        Text("Audio Engine Capabilities", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TechChip(label = "PCM Waveform Decode")
                            TechChip(label = "Energy-Onset BPM")
                            TechChip(label = "Fade In / Out")
                            TechChip(label = "Volume Keyframes")
                            TechChip(label = "Audio Trim & Split")
                            TechChip(label = "Snap-to-Beat")
                            TechChip(label = "AAC Voice-Over Mic")
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Voice-Overs record at 44.1 kHz AAC (.m4a) with live VU metering and auto-ducking on background music.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                1 -> {
                    StudioCard {
                        Text("5-Band Equalizer Curve (${selectedEqPreset.label})", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        EqCurvePreviewCanvas(bandsDb = selectedEqPreset.bandsDb)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudioEqPreset.entries.filter { it != AudioEqPreset.CUSTOM }.forEach { preset ->
                                FilterChip(
                                    selected = selectedEqPreset == preset,
                                    onClick = { selectedEqPreset = preset },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                    }
                }

                else -> {
                    StudioCard {
                        Text("Spatial Reverb, Echo & Auto-Ducking", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AudioReverbPreset.entries.forEach { preset ->
                                TechChip(label = preset.label)
                            }
                            TechChip(label = "Noise & Hum Filter")
                            TechChip(label = "Dialogue Auto-Ducking")
                            TechChip(label = "Peak Normalize")
                        }
                    }
                }
            }

            StudioCard {
                Text("Project Audio Tracks (${projects.size})", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                if (projects.isEmpty()) {
                    Text(
                        text = "Create a project to import audio, detect beats, or record a Voice-Over track.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onCreateProject,
                        modifier = Modifier.testTag("audio_studio_create_project_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("New Project")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        projects.take(6).forEach { project ->
                            val timeline = remember(project.id, project.timelineManifestJson) {
                                TimelineSerializer.deserializeOrMigrate(project, json)
                            }
                            val audioClips = timeline.tracks.flatMap { it.clips }
                                .filter { it.mediaKind == MediaKind.AUDIO || (it.mediaKind == MediaKind.VIDEO && !it.isAudioDetached) }
                            val totalBeats = audioClips.sumOf { it.beatTimestampsMs.size }
                            val voCount = audioClips.count { it.isVoiceOver }

                            StudioCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(project.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${audioClips.size} sound clip(s) • $voCount VO • $totalBeats beats • ${FormatUtils.formatDurationMs(project.durationMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenProjectInEditor(project.id) },
                                        modifier = Modifier.testTag("audio_studio_open_${project.id}")
                                    ) {
                                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Open Mix")
                                    }
                                }
                                if (audioClips.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        audioClips.take(3).forEach { clip ->
                                            val pct = (clip.volume * 100).roundToInt()
                                            TechChip(label = "${clip.displayName.take(14)} ${pct}%")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqCurvePreviewCanvas(bandsDb: List<Float>) {
    val lineColor = MaterialTheme.colorScheme.tertiary
    val zeroLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        val midY = size.height / 2f
        drawLine(zeroLineColor, Offset(0f, midY), Offset(size.width, midY), 1.5f)
        val path = Path()
        bandsDb.forEachIndexed { idx, db ->
            val x = (idx.toFloat() / (bandsDb.size - 1).coerceAtLeast(1)) * size.width
            val norm = ((db + 12f) / 24f).coerceIn(0f, 1f)
            val y = (1f - norm) * size.height
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(color = lineColor, radius = 5f, center = Offset(x, y))
        }
        drawPath(path, lineColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
    }
}
