package com.example.feature.settings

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.MilestoneBadge
import com.example.core.design.StudioCard
import com.example.core.design.StudioSectionHeader
import com.example.core.design.TechChip
import com.example.core.model.AspectRatioPreset
import com.example.core.model.FrameRatePreset
import com.example.core.model.ResolutionPreset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var nameDraft by rememberSaveable { mutableStateOf("") }
    var initialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.preferences.creatorName, initialized) {
        if (!initialized) {
            nameDraft = state.preferences.creatorName
            initialized = true
        }
    }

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
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            StudioSectionHeader(
                title = "Creator Profile & Defaults",
                subtitle = "Stored locally via Jetpack DataStore • Offline-ready"
            )

            StudioCard(accentBorder = true) {
                Text(
                    text = "Creator Identity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_creator_name_input")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.updateCreatorName(nameDraft)
                        onShowMessage("Creator profile updated.")
                    },
                    modifier = Modifier.testTag("settings_save_name_button")
                ) {
                    Text("Save Name")
                }
            }

            StudioCard {
                Text(
                    text = "Default Project Preset",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Aspect Ratio",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AspectRatioPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.preferences.defaultAspectRatio == preset,
                            onClick = { viewModel.updateDefaultAspectRatio(preset) },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("default_ratio_${preset.name}")
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Resolution",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ResolutionPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.preferences.defaultResolution == preset,
                            onClick = { viewModel.updateDefaultResolution(preset) },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("default_res_${preset.name}")
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Frame Rate",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FrameRatePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.preferences.defaultFrameRate == preset.fps,
                            onClick = { viewModel.updateDefaultFrameRate(preset.fps) },
                            label = { Text("${preset.fps} FPS") },
                            modifier = Modifier.testTag("default_fps_${preset.fps}")
                        )
                    }
                }
            }

            StudioCard {
                Text(
                    text = "Workspace Behavior",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Timeline Haptic Feedback",
                    subtitle = "Subtle tactile confirmation on snap and project actions",
                    checked = state.preferences.hapticFeedbackEnabled,
                    onCheckedChange = viewModel::updateHapticFeedback,
                    testTag = "settings_haptics_switch"
                )
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Non-Destructive Autosave",
                    subtitle = "Continuously safeguard timeline manifests for crash recovery",
                    checked = state.preferences.autosaveEnabled,
                    onCheckedChange = viewModel::updateAutosaveEnabled,
                    testTag = "settings_autosave_switch"
                )
            }

            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Local Storage & Roadmap",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    MilestoneBadge(text = "M1 FOUNDATION", isActive = true)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TechChip(label = "${state.projectCount} PROJECTS")
                    TechChip(
                        label = "${state.estimatedManifestBytes} B MANIFESTS",
                        accent = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Media3 playback/timeline (M2), AI Studio & Firebase AI Logic (M7–M9), and Firebase Auth/Firestore cloud sync (M11) are scheduled in upcoming milestones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
