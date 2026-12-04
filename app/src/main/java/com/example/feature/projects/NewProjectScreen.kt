package com.example.feature.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.StudioCard
import com.example.core.design.TechChip
import com.example.core.model.AspectRatioPreset
import com.example.core.model.FrameRatePreset
import com.example.core.model.ResolutionPreset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewProjectScreen(
    onProjectCreated: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProjectsViewModel = hiltViewModel()
) {
    val prefs by viewModel.studioPreferences.collectAsStateWithLifecycle()

    var title by rememberSaveable { mutableStateOf("Untitled Project") }
    var selectedRatio by rememberSaveable { mutableStateOf(AspectRatioPreset.RATIO_9_16) }
    var selectedResolution by rememberSaveable { mutableStateOf(ResolutionPreset.RES_1080P) }
    var selectedFps by rememberSaveable { mutableIntStateOf(30) }
    var defaultsLoaded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(prefs, defaultsLoaded) {
        if (!defaultsLoaded) {
            selectedRatio = prefs.defaultAspectRatio
            selectedResolution = prefs.defaultResolution
            selectedFps = prefs.defaultFrameRate
            defaultsLoaded = true
        }
    }

    val isTitleValid = title.trim().isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            StudioCard(accentBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Canvas Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${selectedRatio.platformHint} • ${selectedResolution.label} • $selectedFps FPS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TechChip(label = selectedRatio.label)
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val ratioFloat = selectedRatio.widthRatio.toFloat() / selectedRatio.heightRatio.toFloat()
                    Surface(
                        modifier = Modifier
                            .height(120.dp)
                            .aspectRatio(ratioFloat),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MovieCreation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Project Title") },
                placeholder = { Text("e.g., Documentary Cut 01") },
                singleLine = true,
                isError = !isTitleValid,
                supportingText = if (!isTitleValid) {
                    { Text("Please enter a project title") }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_project_title_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Aspect Ratio",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AspectRatioPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedRatio == preset,
                            onClick = { selectedRatio = preset },
                            label = { Text("${preset.label} (${preset.platformHint})") },
                            modifier = Modifier.testTag("aspect_chip_${preset.name}")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Target Resolution",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResolutionPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedResolution == preset,
                            onClick = { selectedResolution = preset },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("resolution_chip_${preset.name}")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Frame Rate",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FrameRatePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedFps == preset.fps,
                            onClick = { selectedFps = preset.fps },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("fps_chip_${preset.fps}")
                        )
                    }
                }
            }

            Button(
                onClick = {
                    viewModel.createProject(
                        title = title,
                        aspectRatio = selectedRatio,
                        resolution = selectedResolution,
                        frameRate = selectedFps,
                        onCreated = onProjectCreated
                    )
                },
                enabled = isTitleValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("create_project_submit_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Create Project & Open Workspace")
            }
        }
    }
}
