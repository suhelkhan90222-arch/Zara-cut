package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.design.MilestoneBadge
import com.example.core.design.ZaraCutBrandMark
import com.example.core.design.ZaraCutTheme
import com.example.core.model.StudioModule
import com.example.feature.audio.AudioStudioScreen
import com.example.feature.editor.VideoEditorScreen
import com.example.feature.effects.EffectsLibraryScreen
import com.example.feature.home.HomeScreen
import com.example.feature.home.moduleIcon
import com.example.feature.projects.MyProjectsScreen
import com.example.feature.projects.NewProjectScreen
import com.example.feature.settings.ProfileSettingsScreen
import com.example.feature.workspace.StagedModuleScreen
import com.example.navigation.ZaraCutRoute
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            ZaraCutTheme {
                ZaraCutAppShell(widthSizeClass = windowSizeClass.widthSizeClass)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZaraCutAppShell(widthSizeClass: WindowWidthSizeClass) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val useNavRail = widthSizeClass == WindowWidthSizeClass.Expanded

    val currentModule = remember(currentDestination) {
        when {
            currentDestination == null -> StudioModule.HOME
            currentDestination.hasRoute<ZaraCutRoute.Home>() -> StudioModule.HOME
            currentDestination.hasRoute<ZaraCutRoute.NewProject>() -> StudioModule.NEW_PROJECT
            currentDestination.hasRoute<ZaraCutRoute.VideoEditor>() -> StudioModule.VIDEO_EDITOR
            currentDestination.hasRoute<ZaraCutRoute.AiStudio>() -> StudioModule.AI_STUDIO
            currentDestination.hasRoute<ZaraCutRoute.AiVideoGenerator>() -> StudioModule.AI_VIDEO_GENERATOR
            currentDestination.hasRoute<ZaraCutRoute.AudioStudio>() -> StudioModule.AUDIO_STUDIO
            currentDestination.hasRoute<ZaraCutRoute.Templates>() -> StudioModule.TEMPLATES
            currentDestination.hasRoute<ZaraCutRoute.EffectsLibrary>() -> StudioModule.EFFECTS_LIBRARY
            currentDestination.hasRoute<ZaraCutRoute.MyProjects>() -> StudioModule.MY_PROJECTS
            currentDestination.hasRoute<ZaraCutRoute.BrandKit>() -> StudioModule.BRAND_KIT
            currentDestination.hasRoute<ZaraCutRoute.CloudProjects>() -> StudioModule.CLOUD_PROJECTS
            currentDestination.hasRoute<ZaraCutRoute.ProfileSettings>() -> StudioModule.PROFILE_SETTINGS
            else -> StudioModule.HOME
        }
    }

    val navigateToModule: (StudioModule) -> Unit = { module ->
        scope.launch { drawerState.close() }
        val route: ZaraCutRoute = when (module) {
            StudioModule.HOME -> ZaraCutRoute.Home
            StudioModule.NEW_PROJECT -> ZaraCutRoute.NewProject
            StudioModule.VIDEO_EDITOR -> ZaraCutRoute.VideoEditor()
            StudioModule.AI_STUDIO -> ZaraCutRoute.AiStudio
            StudioModule.AI_VIDEO_GENERATOR -> ZaraCutRoute.AiVideoGenerator
            StudioModule.AUDIO_STUDIO -> ZaraCutRoute.AudioStudio
            StudioModule.TEMPLATES -> ZaraCutRoute.Templates
            StudioModule.EFFECTS_LIBRARY -> ZaraCutRoute.EffectsLibrary
            StudioModule.MY_PROJECTS -> ZaraCutRoute.MyProjects
            StudioModule.BRAND_KIT -> ZaraCutRoute.BrandKit
            StudioModule.CLOUD_PROJECTS -> ZaraCutRoute.CloudProjects
            StudioModule.PROFILE_SETTINGS -> ZaraCutRoute.ProfileSettings
        }
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isInEditor = currentModule == StudioModule.VIDEO_EDITOR

    val scaffoldContent: @Composable () -> Unit = {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isInEditor) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            if (!useNavRail) {
                                if (currentModule == StudioModule.HOME) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_drawer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Menu,
                                            contentDescription = stringResource(R.string.cd_open_navigation)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { navController.popBackStack() },
                                        modifier = Modifier.testTag("top_bar_back_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = stringResource(R.string.cd_back)
                                        )
                                    }
                                }
                            }
                        },
                        title = {
                            if (currentModule == StudioModule.HOME) {
                                ZaraCutBrandMark()
                            } else {
                                Text(
                                    text = currentModule.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            if (currentModule != StudioModule.NEW_PROJECT) {
                                IconButton(
                                    onClick = { navigateToModule(StudioModule.NEW_PROJECT) },
                                    modifier = Modifier.testTag("top_bar_new_project_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.cd_new_project),
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && !isInEditor) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        StudioModule.entries.forEach { module ->
                            NavigationRailItem(
                                selected = currentModule == module,
                                onClick = { navigateToModule(module) },
                                icon = { Icon(moduleIcon(module), contentDescription = module.title) },
                                label = {
                                    Text(
                                        text = module.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }

                ZaraCutNavHost(
                    navController = navController,
                    onNavigateModule = navigateToModule,
                    onShowMessage = showMessage,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (useNavRail) {
        scaffoldContent()
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.width(304.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp, horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ZaraCutBrandMark(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        Spacer(Modifier.height(8.dp))
                        StudioModule.entries.forEach { module ->
                            NavigationDrawerItem(
                                selected = currentModule == module,
                                onClick = { navigateToModule(module) },
                                icon = {
                                    Icon(
                                        imageVector = moduleIcon(module),
                                        contentDescription = null
                                    )
                                },
                                label = {
                                    Text(
                                        text = module.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                badge = {
                                    MilestoneBadge(
                                        text = module.milestoneTag,
                                        isActive = module.isReadyInM1
                                    )
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    selectedIconColor = MaterialTheme.colorScheme.tertiary,
                                    selectedTextColor = MaterialTheme.colorScheme.onBackground
                                ),
                                modifier = Modifier.testTag("drawer_item_${module.routeKey}")
                            )
                        }
                    }
                }
            },
            content = scaffoldContent
        )
    }
}

@Composable
private fun ZaraCutNavHost(
    navController: NavHostController,
    onNavigateModule: (StudioModule) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = ZaraCutRoute.Home,
        enterTransition = { fadeIn(animationSpec = tween(220)) },
        exitTransition = { fadeOut(animationSpec = tween(180)) },
        modifier = modifier
    ) {
        composable<ZaraCutRoute.Home> {
            HomeScreen(
                onCreateProject = { onNavigateModule(StudioModule.NEW_PROJECT) },
                onOpenProjects = { onNavigateModule(StudioModule.MY_PROJECTS) },
                onOpenProjectWorkspace = { projectId ->
                    navController.navigate(ZaraCutRoute.VideoEditor(projectId))
                },
                onNavigateModule = onNavigateModule
            )
        }

        composable<ZaraCutRoute.NewProject> {
            NewProjectScreen(
                onProjectCreated = { projectId ->
                    navController.navigate(ZaraCutRoute.VideoEditor(projectId)) {
                        popUpTo<ZaraCutRoute.NewProject> { inclusive = true }
                    }
                }
            )
        }

        composable<ZaraCutRoute.MyProjects> {
            MyProjectsScreen(
                onCreateProject = { onNavigateModule(StudioModule.NEW_PROJECT) },
                onOpenProjectWorkspace = { projectId ->
                    navController.navigate(ZaraCutRoute.VideoEditor(projectId))
                },
                onShowMessage = onShowMessage
            )
        }

        composable<ZaraCutRoute.VideoEditor> { entry ->
            val route = entry.toRoute<ZaraCutRoute.VideoEditor>()
            VideoEditorScreen(
                projectId = route.projectId,
                onBack = { navController.popBackStack() },
                onCreateProject = { onNavigateModule(StudioModule.NEW_PROJECT) },
                onOpenProjects = { onNavigateModule(StudioModule.MY_PROJECTS) }
            )
        }

        composable<ZaraCutRoute.AiStudio> {
            StagedModuleScreen(
                module = StudioModule.AI_STUDIO,
                plannedCapabilities = listOf(
                    "AI Video Assistant with editable project plans (requires user confirmation)",
                    "AI Script Writer for YouTube, Shorts, Reels, and Educational content",
                    "Auto Captions, Hindi/English translation, and SRT/ASS export"
                ),
                onBackHome = { navController.popBackStack() }
            )
        }

        composable<ZaraCutRoute.AiVideoGenerator> {
            StagedModuleScreen(
                module = StudioModule.AI_VIDEO_GENERATOR,
                plannedCapabilities = listOf(
                    "Provider-independent Script-to-Video scene planner",
                    "Text-to-image, image-to-video, and AI thumbnail generation",
                    "AI background removal, segmentation, and video enhancement"
                ),
                onBackHome = { navController.popBackStack() }
            )
        }

        composable<ZaraCutRoute.AudioStudio> {
            AudioStudioScreen(
                onOpenProjectInEditor = { projectId ->
                    navController.navigate(ZaraCutRoute.VideoEditor(projectId))
                },
                onCreateProject = { onNavigateModule(StudioModule.NEW_PROJECT) }
            )
        }

        composable<ZaraCutRoute.Templates> {
            StagedModuleScreen(
                module = StudioModule.TEMPLATES,
                plannedCapabilities = listOf(
                    "Reels, Shorts, Documentary, and Festival templates",
                    "Replace media/text/music while keeping non-destructive edits",
                    "Save and reuse personal template presets"
                ),
                onBackHome = { navController.popBackStack() }
            )
        }

        composable<ZaraCutRoute.EffectsLibrary> {
            EffectsLibraryScreen(
                onOpenProjectInEditor = { projectId ->
                    navController.navigate(ZaraCutRoute.VideoEditor(projectId))
                },
                onCreateProject = { onNavigateModule(StudioModule.NEW_PROJECT) }
            )
        }

        composable<ZaraCutRoute.BrandKit> {
            StagedModuleScreen(
                module = StudioModule.BRAND_KIT,
                plannedCapabilities = listOf(
                    "Save brand logos, custom fonts, watermarks, and color palettes",
                    "Reusable intro/outro sequences and custom text style presets"
                ),
                onBackHome = { navController.popBackStack() }
            )
        }

        composable<ZaraCutRoute.CloudProjects> {
            StagedModuleScreen(
                module = StudioModule.CLOUD_PROJECTS,
                plannedCapabilities = listOf(
                    "Google Sign-In via Firebase Authentication",
                    "Cloud Firestore project metadata sync and AI credit management",
                    "Explicit user consent controls before uploading private media"
                ),
                onBackHome = { navController.popBackStack() }
            )
        }

        composable<ZaraCutRoute.ProfileSettings> {
            ProfileSettingsScreen(onShowMessage = onShowMessage)
        }
    }
}
