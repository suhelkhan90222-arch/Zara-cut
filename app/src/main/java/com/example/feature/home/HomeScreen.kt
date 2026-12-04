package com.example.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.FormatUtils
import com.example.core.design.MilestoneBadge
import com.example.core.design.StudioCard
import com.example.core.design.StudioEmptyState
import com.example.core.design.StudioSectionHeader
import com.example.core.design.TechChip
import com.example.core.model.StudioModule
import com.example.core.model.VideoProject

@Composable
fun HomeScreen(
    onCreateProject: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenProjectWorkspace: (String) -> Unit,
    onNavigateModule: (StudioModule) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when (val state = uiState) {
        HomeUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.tertiary)
            }
        }

        is HomeUiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                StudioEmptyState(
                    title = "Unable to load studio",
                    description = state.message
                )
            }
        }

        is HomeUiState.Ready -> {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .testTag("home_screen_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    HeroStudioBanner(
                        creatorName = state.preferences.creatorName,
                        projectCount = state.totalProjectCount,
                        onCreateProject = onCreateProject,
                        onOpenProjects = onOpenProjects
                    )
                }

                if (state.pendingRecoveries.isNotEmpty()) {
                    items(state.pendingRecoveries, key = { "recovery_${it.id}" }) { recoveryProject ->
                        RecoveryBannerCard(
                            project = recoveryProject,
                            onRecover = { onOpenProjectWorkspace(recoveryProject.id) },
                            onDismiss = { viewModel.dismissRecovery(recoveryProject.id) }
                        )
                    }
                }

                item {
                    StudioSectionHeader(
                        title = "Recent Projects",
                        subtitle = "${state.totalProjectCount} non-destructive local timelines",
                        trailing = {
                            if (state.totalProjectCount > 0) {
                                TextButton(
                                    onClick = onOpenProjects,
                                    modifier = Modifier.testTag("home_view_all_projects_button")
                                ) {
                                    Text(stringResource(R.string.action_view_all_projects))
                                }
                            }
                        }
                    )
                }

                if (state.recentProjects.isEmpty()) {
                    item {
                        StudioEmptyState(
                            title = stringResource(R.string.empty_projects_title),
                            description = stringResource(R.string.empty_projects_desc),
                            action = {
                                Button(
                                    onClick = onCreateProject,
                                    modifier = Modifier.testTag("empty_create_project_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.action_new_project))
                                }
                            }
                        )
                    }
                } else {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.recentProjects, key = { it.id }) { project ->
                                RecentProjectCard(
                                    project = project,
                                    onClick = { onOpenProjectWorkspace(project.id) }
                                )
                            }
                        }
                    }
                }

                item {
                    StudioSectionHeader(
                        title = "Studio Modules",
                        subtitle = "Complete 12-module workspace architecture"
                    )
                }

                val modules = StudioModule.entries.filter { it != StudioModule.HOME }
                items(modules.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { module ->
                            ModuleTileCard(
                                module = module,
                                onClick = { onNavigateModule(module) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HeroStudioBanner(
    creatorName: String,
    projectCount: Int,
    onCreateProject: () -> Unit,
    onOpenProjects: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 800.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_hero_1796340810079),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MilestoneBadge(text = "MILESTONE 1 ACTIVE", isActive = true)
                TechChip(label = "$projectCount PROJECTS")
            }

            Text(
                text = "Welcome back, $creatorName",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = "Precision non-destructive video workspace ready offline. Start a new timeline or organize existing projects.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onCreateProject,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_new_project_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Project", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onOpenProjects,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_my_projects_button")
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("My Projects", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RecoveryBannerCard(
    project: VideoProject,
    onRecover: () -> Unit,
    onDismiss: () -> Unit
) {
    StudioCard(
        accentBorder = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recovery_banner_${project.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Autosave Recovery Available",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "\"${project.title}\" has an unclosed session snapshot.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_recovery_${project.id}")
            ) {
                Text("Dismiss")
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onRecover,
                modifier = Modifier.testTag("recover_project_${project.id}")
            ) {
                Text("Recover")
            }
        }
    }
}

@Composable
private fun RecentProjectCard(
    project: VideoProject,
    onClick: () -> Unit
) {
    StudioCard(
        onClick = onClick,
        modifier = Modifier
            .width(236.dp)
            .testTag("recent_project_card_${project.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MovieCreation,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(30.dp)
            )
            TechChip(
                label = project.aspectRatio.label,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            )
            TechChip(
                label = FormatUtils.formatDurationMs(project.durationMs),
                accent = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = project.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${project.resolution.label} • ${project.frameRate} FPS • ${FormatUtils.formatTimestamp(project.updatedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ModuleTileCard(
    module: StudioModule,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = moduleIcon(module)
    val tint: Color = if (module.isReadyInM1) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    StudioCard(
        onClick = onClick,
        accentBorder = module.isReadyInM1,
        modifier = modifier.testTag("module_tile_${module.routeKey}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
            MilestoneBadge(
                text = module.milestoneTag,
                isActive = module.isReadyInM1
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = module.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = module.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun moduleIcon(module: StudioModule): ImageVector = when (module) {
    StudioModule.HOME -> Icons.Rounded.MovieCreation
    StudioModule.NEW_PROJECT -> Icons.Rounded.Add
    StudioModule.VIDEO_EDITOR -> Icons.Rounded.Videocam
    StudioModule.AI_STUDIO -> Icons.Rounded.AutoAwesome
    StudioModule.AI_VIDEO_GENERATOR -> Icons.Rounded.VideoLibrary
    StudioModule.AUDIO_STUDIO -> Icons.Rounded.GraphicEq
    StudioModule.TEMPLATES -> Icons.Rounded.Style
    StudioModule.EFFECTS_LIBRARY -> Icons.Rounded.AutoFixHigh
    StudioModule.MY_PROJECTS -> Icons.Rounded.Folder
    StudioModule.BRAND_KIT -> Icons.Rounded.Brush
    StudioModule.CLOUD_PROJECTS -> Icons.Rounded.CloudQueue
    StudioModule.PROFILE_SETTINGS -> Icons.Rounded.Settings
}
