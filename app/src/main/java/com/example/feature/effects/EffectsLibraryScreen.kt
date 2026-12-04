package com.example.feature.effects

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.MilestoneBadge
import com.example.core.design.StudioCard
import com.example.core.design.TechChip
import com.example.core.model.ClipBlendMode
import com.example.core.model.EasingCurve
import com.example.core.model.FilterPreset
import com.example.core.model.ShapeMaskType
import com.example.core.model.StickerAnimation
import com.example.core.model.TextAnimationType
import com.example.core.model.TransitionType
import com.example.feature.projects.ProjectsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectsLibraryScreen(
    onOpenProjectInEditor: (String) -> Unit,
    onCreateProject: () -> Unit,
    projectsViewModel: ProjectsViewModel = hiltViewModel()
) {
    val projectsUi by projectsViewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Transitions", "Color & LUTs", "Text & Captions", "Masks & Curves")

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
                    Text(
                        text = "ZaraCut Effects & Grading Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    MilestoneBadge(text = "M4 ACTIVE", isActive = true)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Browse real-time transitions, cinematic LUTs & color grading tools, caption animations, geometric masks, blend modes, and keyframe easing curves.",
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
                        modifier = Modifier.testTag("effects_lib_tab_$index")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    StudioCard {
                        Text(
                            text = "Transition Presets (${TransitionType.entries.size - 1})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TransitionType.entries.filter { it != TransitionType.NONE }.forEach { type ->
                                TechChip(label = type.label)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Supports custom transition duration (0.2s–2.5s), per-clip or Apply All inside the Video Editor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                1 -> {
                    StudioCard {
                        Text("Built-in Color Looks & .CUBE LUT Import", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterPreset.entries.forEach { preset ->
                                TechChip(label = preset.label)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Full Exposure, Contrast, Saturation, Temperature, Tint, Highlights, Shadows, Whites, Blacks, Clarity, Vignette, Film Grain, HSL Hue, Color Wheels, Before/After toggle, custom preset saving, and .cube LUT import.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                2 -> {
                    StudioCard {
                        Text("Text, Captions & Sticker Animations", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextAnimationType.entries.forEach { anim ->
                                TechChip(label = anim.label)
                            }
                            StickerAnimation.entries.filter { it != StickerAnimation.NONE }.forEach { anim ->
                                TechChip(label = "Sticker: ${anim.label}")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Includes .SRT & .ASS subtitle import/export, timing shift, gradient text, outline/shadow, and Karaoke/Typewriter animations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    StudioCard {
                        Text("Masks, Blend Modes & Keyframe Curves", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShapeMaskType.entries.forEach { mask -> TechChip(label = "Mask: ${mask.label}") }
                            ClipBlendMode.entries.forEach { mode -> TechChip(label = "Blend: ${mode.label}") }
                            EasingCurve.entries.forEach { curve -> TechChip(label = "Curve: ${curve.label}") }
                        }
                    }
                }
            }

            StudioCard {
                Text("Open a Project to Apply Effects", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                val projects = (projectsUi as? com.example.feature.projects.ProjectsUiState.Success)
                    ?.projects
                    .orEmpty()
                    .take(4)
                if (projects.isEmpty()) {
                    Button(
                        onClick = onCreateProject,
                        modifier = Modifier.testTag("effects_create_project_button")
                    ) {
                        Text("Create New Project")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        projects.forEach { project ->
                            OutlinedButton(
                                onClick = { onOpenProjectInEditor(project.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("effects_open_project_${project.id}")
                            ) {
                                Text("Edit \"${project.title}\" in Studio")
                            }
                        }
                    }
                }
            }
        }
    }
}
