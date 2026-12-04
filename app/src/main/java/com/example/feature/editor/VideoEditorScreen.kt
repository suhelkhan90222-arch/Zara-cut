package com.example.feature.editor

import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.FormatUtils
import com.example.core.design.MilestoneBadge
import com.example.core.design.StudioEmptyState
import com.example.core.design.TechChip
import com.example.core.model.MediaKind
import com.example.core.model.TimelineTrack
import com.example.core.model.TrackType

@Composable
fun VideoEditorScreen(
    projectId: String?,
    onBack: () -> Unit,
    onCreateProject: () -> Unit,
    onOpenProjects: () -> Unit,
    viewModel: VideoEditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val horizontalScroll = rememberScrollState()

    var trackPendingRename by remember { mutableStateOf<TimelineTrack?>(null) }
    var trackNameDraft by remember { mutableStateOf("") }
    var addTrackMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(projectId) {
        viewModel.loadProject(projectId)
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatus()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.pausePlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.pausePlayback()
        }
    }

    val visualPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        viewModel.importVisualMedia(uris)
    }

    val overlayPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        viewModel.importOverlayMedia(uris)
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.importAudioMedia(uris)
    }

    val replaceVisualLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.replaceSelectedClipMedia(uri)
    }

    val replaceAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.replaceSelectedClipMedia(uri)
    }

    val subtitleImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importSubtitlesFromUri(uri)
    }

    val srtExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) viewModel.exportSubtitlesToUri(uri, asAss = false)
    }

    val assExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportSubtitlesToUri(uri, asAss = true)
    }

    val cubeLutImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importCubeLutFromUri(uri)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            EditorTopBar(
                title = uiState.project?.title ?: "Video Editor",
                canUndo = uiState.canUndo,
                canRedo = uiState.canRedo,
                isAutosavePending = uiState.isAutosavePending,
                hasProject = uiState.timeline != null,
                onBack = onBack,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onSave = viewModel::saveProjectExplicitly,
                onExportClick = {
                    viewModel.showStatus("Media3 Transformer export engine is scheduled for Milestone 6 (M6).")
                }
            )
        },
        bottomBar = {
            if (uiState.timeline != null) {
                EditorBottomToolbar(
                    hasSelection = uiState.selectedClipIds.isNotEmpty(),
                    hasClipboard = uiState.clipboardClip != null,
                    selectedCount = uiState.selectedClipIds.size,
                    onImportMedia = {
                        visualPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onImportPipOverlay = {
                        overlayPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onImportAudio = {
                        audioPickerLauncher.launch(arrayOf("audio/*"))
                    },
                    onSplit = viewModel::splitSelectedOrActiveClipAtPlayhead,
                    onOpenClipTool = { tab ->
                        if (uiState.selectedClip != null || uiState.activeVisualClip != null) {
                            viewModel.openClipToolTab(tab)
                        } else {
                            viewModel.showStatus("Tap a clip on the timeline to edit it.")
                        }
                    },
                    onOpenEffectsSheet = viewModel::openEffectsSheet,
                    onOpenAudioSheet = viewModel::openAudioStudioSheet,
                    onPaste = viewModel::pasteClipAtPlayhead,
                    onStagedToolClick = { toolName, milestone ->
                        viewModel.showStatus("$toolName tools are scheduled for $milestone.")
                    },
                    onNudgeLeft = { viewModel.nudgeSelectedClips(-500L) },
                    onNudgeRight = { viewModel.nudgeSelectedClips(500L) },
                    onDeleteSelected = viewModel::removeSelectedClips
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.timeline == null || uiState.project == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        StudioEmptyState(
                            title = "No Timeline Loaded",
                            description = uiState.errorMessage
                                ?: "Create a new project or pick one from My Projects.",
                            action = {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = onCreateProject) {
                                        Text("New Project")
                                    }
                                    TextButton(onClick = onOpenProjects) {
                                        Text("My Projects")
                                    }
                                }
                            }
                        )
                    }
                }

                else -> {
                    val timeline = uiState.timeline!!
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (uiState.isBusyMediaOp) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        // CENTER: Multi-layer M4 Video/Overlay/Sticker/Text Preview Stage
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.44f)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            MultiLayerPreviewStage(
                                uiState = uiState,
                                onAttachTextureView = viewModel::attachTextureView,
                                onDetachTextureView = viewModel::detachTextureView
                            )

                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    onClick = viewModel::togglePreviewQuality,
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                                ) {
                                    TechChip(label = uiState.previewQuality.label)
                                }
                                Surface(
                                    onClick = viewModel::togglePreviewFit,
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AspectRatio,
                                        contentDescription = "Toggle preview fit or fill",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.padding(6.dp).size(16.dp)
                                    )
                                }
                            }
                        }

                        PlaybackTransportBar(
                            playheadMs = uiState.playheadMs,
                            totalDurationMs = timeline.totalDurationMs,
                            frameRate = timeline.frameRate,
                            isPlaying = uiState.isPlaying,
                            onJumpStart = { viewModel.seekTo(0L) },
                            onStepBack = { viewModel.stepFrame(-1) },
                            onTogglePlay = viewModel::togglePlayPause,
                            onStepForward = { viewModel.stepFrame(1) },
                            onJumpEnd = { viewModel.seekTo(timeline.totalDurationMs) }
                        )

                        TimelineControlsStrip(
                            timeline = timeline,
                            isMultiSelectMode = uiState.isMultiSelectMode,
                            addTrackExpanded = addTrackMenuExpanded,
                            onZoomOut = { viewModel.adjustZoom(-0.25f) },
                            onZoomIn = { viewModel.adjustZoom(0.25f) },
                            onToggleMagnetic = viewModel::toggleMagneticTimeline,
                            onToggleSnap = viewModel::toggleSnapToClip,
                            onToggleMultiSelect = viewModel::toggleMultiSelectMode,
                            onToggleAddTrackMenu = { addTrackMenuExpanded = !addTrackMenuExpanded },
                            onDismissAddTrackMenu = { addTrackMenuExpanded = false },
                            onAddTrack = { type ->
                                addTrackMenuExpanded = false
                                viewModel.addTrack(type)
                            }
                        )

                        MultiTrackTimelineArea(
                            timeline = timeline,
                            playheadMs = uiState.playheadMs,
                            selectedClipIds = uiState.selectedClipIds,
                            thumbnails = uiState.thumbnails,
                            waveforms = uiState.waveforms,
                            horizontalScroll = horizontalScroll,
                            onSeekMs = viewModel::seekTo,
                            onSelectClip = viewModel::selectClip,
                            onMoveClip = viewModel::moveClipTo,
                            onToggleVisibility = viewModel::toggleTrackVisibility,
                            onToggleLock = viewModel::toggleTrackLock,
                            onToggleMute = viewModel::toggleTrackMute,
                            onRenameTrackRequest = { track ->
                                trackNameDraft = track.name
                                trackPendingRename = track
                            },
                            onReorderTrack = viewModel::reorderTrack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.56f)
                        )
                    }
                }
            }
        }
    }

    val editingClip = uiState.selectedClip ?: uiState.activeVisualClip
    val activeToolTab = uiState.activeClipToolTab
    if (activeToolTab != null && editingClip != null) {
        ClipToolsModalSheet(
            clip = editingClip,
            selectedCount = uiState.selectedClipIds.size,
            hasClipboard = uiState.clipboardClip != null,
            activeTab = activeToolTab,
            onSelectTab = viewModel::openClipToolTab,
            onDismiss = { viewModel.openClipToolTab(null) },
            onTrim = viewModel::trimSelectedClip,
            onSetDuration = viewModel::setSelectedClipDuration,
            onSplit = viewModel::splitSelectedOrActiveClipAtPlayhead,
            onCut = viewModel::cutSelectedClip,
            onCopy = viewModel::copySelectedClip,
            onPaste = viewModel::pasteClipAtPlayhead,
            onDuplicate = viewModel::duplicateSelectedClip,
            onMerge = viewModel::mergeSelectedClips,
            onRearrangeEarlier = { viewModel.rearrangeSelectedClip(moveEarlier = true) },
            onRearrangeLater = { viewModel.rearrangeSelectedClip(moveEarlier = false) },
            onSpeedChange = viewModel::updateSelectedClipSpeed,
            onSpeedCurveSelect = viewModel::updateSelectedClipSpeedCurve,
            onToggleReverse = viewModel::toggleReverseSelectedClip,
            onRotate90 = viewModel::rotateSelectedClip90,
            onFlipH = viewModel::toggleFlipHorizontal,
            onFlipV = viewModel::toggleFlipVertical,
            onUpdateTransform = viewModel::updateSelectedClipTransform,
            onUpdateCrop = viewModel::updateSelectedClipCrop,
            onResetTransform = viewModel::resetSelectedClipTransformAndCrop,
            onInsertFreezeFrame = viewModel::insertFreezeFrameAtPlayhead,
            onExtractFrameToGallery = viewModel::extractCurrentFrameToGallery,
            onReplaceMedia = {
                if (editingClip.mediaKind == MediaKind.AUDIO) {
                    replaceAudioLauncher.launch(arrayOf("audio/*"))
                } else {
                    replaceVisualLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                }
            },
            onDetachAudio = { viewModel.detachOrExtractAudioFromSelected(detachOriginal = true) },
            onExtractAudioCopy = { viewModel.detachOrExtractAudioFromSelected(detachOriginal = false) },
            onDelete = viewModel::removeSelectedClips
        )
    }

    val timelineSnapshot = uiState.timeline
    when (uiState.activeEffectsSheet) {
        EffectsSheetKind.TEXT_CAPTIONS -> {
            val hasText = timelineSnapshot?.tracks?.any { t -> t.clips.any { it.mediaKind == MediaKind.TEXT } } == true
            TextAndCaptionsModalSheet(
                selectedTextClip = uiState.selectedClip,
                hasCaptionsOrText = hasText,
                onDismiss = { viewModel.openEffectsSheet(null) },
                onAddTextClip = viewModel::addTextClip,
                onUpdateTextStyle = viewModel::updateSelectedTextStyle,
                onImportSubtitles = { subtitleImportLauncher.launch(arrayOf("*/*")) },
                onExportSrt = { srtExportLauncher.launch("${uiState.project?.title ?: "captions"}.srt") },
                onExportAss = { assExportLauncher.launch("${uiState.project?.title ?: "captions"}.ass") },
                onShiftCaptions = viewModel::shiftCaptionsTiming
            )
        }
        EffectsSheetKind.STICKERS -> {
            StickersAndShapesModalSheet(
                selectedStickerClip = uiState.selectedClip,
                onDismiss = { viewModel.openEffectsSheet(null) },
                onAddSticker = viewModel::addStickerClip,
                onUpdateSticker = viewModel::updateSelectedStickerStyle
            )
        }
        EffectsSheetKind.TRANSITIONS -> {
            TransitionsModalSheet(
                targetClip = editingClip,
                onDismiss = { viewModel.openEffectsSheet(null) },
                onApplyTransition = viewModel::updateSelectedTransition,
                onApplyToAll = viewModel::applyTransitionToAllVisuals
            )
        }
        EffectsSheetKind.COLOR_FILTERS -> {
            ColorGradingAndLutModalSheet(
                targetClip = editingClip,
                customPresets = timelineSnapshot?.customColorPresets.orEmpty(),
                onDismiss = { viewModel.openEffectsSheet(null) },
                onUpdateGrading = viewModel::updateSelectedColorGrading,
                onImportCubeLut = { cubeLutImportLauncher.launch(arrayOf("*/*")) },
                onSaveCustomPreset = viewModel::saveCustomColorPreset,
                onDeleteCustomPreset = viewModel::deleteCustomColorPreset
            )
        }
        EffectsSheetKind.COMPOSITING_KEYFRAMES -> {
            CompositingAndKeyframesModalSheet(
                targetClip = uiState.selectedClip ?: editingClip,
                playheadMs = uiState.playheadMs,
                onDismiss = { viewModel.openEffectsSheet(null) },
                onAddPipOverlay = {
                    viewModel.openEffectsSheet(null)
                    overlayPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onUpdateCompositing = viewModel::updateSelectedCompositing,
                onAddOrUpdateKeyframe = viewModel::upsertKeyframeAtPlayhead,
                onDeleteKeyframe = viewModel::deleteKeyframe
            )
        }
        EffectsSheetKind.AUDIO_STUDIO -> {
            val audioTarget = viewModel.targetAudioClipForEditing()
            AudioToolsModalSheet(
                targetClip = audioTarget,
                playheadMs = uiState.playheadMs,
                waveform = audioTarget?.let { uiState.waveforms[it.mediaUri] },
                activeTab = uiState.activeAudioTab,
                voiceOverState = uiState.voiceOverState,
                onSelectTab = viewModel::selectAudioTab,
                onDismiss = { viewModel.openEffectsSheet(null) },
                onImportAudio = {
                    viewModel.openEffectsSheet(null)
                    audioPickerLauncher.launch(arrayOf("audio/*"))
                },
                onUpdateVolumeAndFade = viewModel::updateSelectedAudioVolumeAndFade,
                onUpsertAudioKeyframe = viewModel::upsertAudioKeyframeAtPlayhead,
                onDeleteAudioKeyframe = viewModel::deleteAudioKeyframe,
                onUpdateEq = viewModel::updateSelectedAudioEq,
                onUpdateEffects = viewModel::updateSelectedAudioEffects,
                onAnalyzeBeats = viewModel::analyzeSelectedAudioWaveformAndBeats,
                onJumpNextBeat = viewModel::jumpToNextBeat,
                onSplitAtPlayhead = viewModel::splitSelectedOrActiveClipAtPlayhead,
                onStartVoiceOver = viewModel::startVoiceOverRecording,
                onStopVoiceOver = viewModel::stopAndInsertVoiceOverRecording,
                onCancelVoiceOver = viewModel::cancelVoiceOverRecording,
                onMicPermissionDenied = viewModel::onMicPermissionDenied
            )
        }
        null -> Unit
    }

    trackPendingRename?.let { track ->
        AlertDialog(
            onDismissRequest = { trackPendingRename = null },
            title = { Text("Rename Track") },
            text = {
                OutlinedTextField(
                    value = trackNameDraft,
                    onValueChange = { trackNameDraft = it },
                    singleLine = true,
                    label = { Text("Track Name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameTrack(track.id, trackNameDraft)
                        trackPendingRename = null
                    },
                    enabled = trackNameDraft.trim().isNotEmpty()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { trackPendingRename = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EditorTopBar(
    title: String,
    canUndo: Boolean,
    canRedo: Boolean,
    isAutosavePending: Boolean,
    hasProject: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onExportClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("editor_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isAutosavePending) "Autosaving…" else "Saved locally",
                style = MaterialTheme.typography.labelSmall,
                color = if (isAutosavePending) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier.testTag("editor_undo_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
        }

        IconButton(
            onClick = onRedo,
            enabled = canRedo,
            modifier = Modifier.testTag("editor_redo_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
        }

        IconButton(
            onClick = onSave,
            enabled = hasProject,
            modifier = Modifier.testTag("editor_save_button")
        ) {
            Icon(Icons.Rounded.Save, contentDescription = "Save project")
        }

        Button(
            onClick = onExportClick,
            enabled = hasProject,
            modifier = Modifier
                .padding(end = 4.dp)
                .testTag("editor_export_button")
        ) {
            Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Export", maxLines = 1)
        }
    }
}

@Composable
private fun PlaybackTransportBar(
    playheadMs: Long,
    totalDurationMs: Long,
    frameRate: Int,
    isPlaying: Boolean,
    onJumpStart: () -> Unit,
    onStepBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onStepForward: () -> Unit,
    onJumpEnd: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${FormatUtils.formatTimecodeWithFrames(playheadMs, frameRate)} / ${FormatUtils.formatTimecodeWithFrames(totalDurationMs, frameRate)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onJumpStart,
                modifier = Modifier.testTag("editor_jump_start_button")
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Jump to start")
            }
            IconButton(
                onClick = onStepBack,
                modifier = Modifier.testTag("editor_step_back_button")
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous frame")
            }
            Surface(
                onClick = onTogglePlay,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("editor_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            IconButton(
                onClick = onStepForward,
                modifier = Modifier.testTag("editor_step_forward_button")
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next frame")
            }
            IconButton(
                onClick = onJumpEnd,
                modifier = Modifier.testTag("editor_jump_end_button")
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Jump to end")
            }
        }
    }
}

@Composable
private fun TimelineControlsStrip(
    timeline: com.example.core.model.TimelineState,
    isMultiSelectMode: Boolean,
    addTrackExpanded: Boolean,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onToggleMagnetic: () -> Unit,
    onToggleSnap: () -> Unit,
    onToggleMultiSelect: () -> Unit,
    onToggleAddTrackMenu: () -> Unit,
    onDismissAddTrackMenu: () -> Unit,
    onAddTrack: (TrackType) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(onClick = onZoomOut, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out timeline", modifier = Modifier.size(18.dp))
        }
        Text(
            text = "${String.format("%.1f", timeline.zoomScale)}x",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(onClick = onZoomIn, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in timeline", modifier = Modifier.size(18.dp))
        }

        FilterChip(
            selected = timeline.isMagnetic,
            onClick = onToggleMagnetic,
            leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp)) },
            label = { Text("Magnetic") },
            modifier = Modifier.testTag("toggle_magnetic_chip")
        )

        FilterChip(
            selected = timeline.isSnapEnabled,
            onClick = onToggleSnap,
            label = { Text("Snap") },
            modifier = Modifier.testTag("toggle_snap_chip")
        )

        FilterChip(
            selected = isMultiSelectMode,
            onClick = onToggleMultiSelect,
            leadingIcon = {
                Icon(
                    imageVector = if (isMultiSelectMode) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            },
            label = { Text("Multi") },
            modifier = Modifier.testTag("toggle_multiselect_chip")
        )

        Box {
            FilterChip(
                selected = false,
                onClick = onToggleAddTrackMenu,
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("Track") },
                modifier = Modifier.testTag("add_track_chip")
            )
            DropdownMenu(
                expanded = addTrackExpanded,
                onDismissRequest = onDismissAddTrackMenu
            ) {
                TrackType.entries.forEach { type ->
                    DropdownMenuItem(
                        text = { Text("Add ${type.defaultLabel} Track") },
                        onClick = { onAddTrack(type) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorBottomToolbar(
    hasSelection: Boolean,
    hasClipboard: Boolean,
    selectedCount: Int,
    onImportMedia: () -> Unit,
    onImportPipOverlay: () -> Unit,
    onImportAudio: () -> Unit,
    onSplit: () -> Unit,
    onOpenClipTool: (ClipToolTab) -> Unit,
    onOpenEffectsSheet: (EffectsSheetKind) -> Unit,
    onOpenAudioSheet: (AudioToolTab) -> Unit,
    onPaste: () -> Unit,
    onStagedToolClick: (String, String) -> Unit,
    onNudgeLeft: () -> Unit,
    onNudgeRight: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        if (hasSelection || hasClipboard) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (hasSelection) {
                    MilestoneBadge(text = if (selectedCount > 1) "$selectedCount SELECTED" else "CLIP SELECTED", isActive = true)
                    TextButton(onClick = onSplit, modifier = Modifier.testTag("quick_split_button")) {
                        Text("Split")
                    }
                    TextButton(onClick = { onOpenClipTool(ClipToolTab.TRIM) }, modifier = Modifier.testTag("quick_trim_button")) {
                        Text("Trim")
                    }
                    TextButton(onClick = { onOpenClipTool(ClipToolTab.SPEED) }, modifier = Modifier.testTag("quick_speed_button")) {
                        Text("Speed")
                    }
                    TextButton(onClick = { onOpenClipTool(ClipToolTab.TRANSFORM) }, modifier = Modifier.testTag("quick_transform_button")) {
                        Text("Crop/Rot")
                    }
                    TextButton(onClick = { onOpenEffectsSheet(EffectsSheetKind.COMPOSITING_KEYFRAMES) }, modifier = Modifier.testTag("quick_keyframes_button")) {
                        Text("Mask/KF")
                    }
                    TextButton(onClick = { onOpenAudioSheet(AudioToolTab.MIX_FADE) }, modifier = Modifier.testTag("quick_audio_mix_button")) {
                        Text("Audio Mix")
                    }
                    TextButton(onClick = { onOpenClipTool(ClipToolTab.ACTIONS) }, modifier = Modifier.testTag("quick_actions_button")) {
                        Text("More")
                    }
                    TextButton(onClick = onNudgeLeft, modifier = Modifier.testTag("nudge_left_button")) {
                        Text("-0.5s")
                    }
                    TextButton(onClick = onNudgeRight, modifier = Modifier.testTag("nudge_right_button")) {
                        Text("+0.5s")
                    }
                    IconButton(onClick = onDeleteSelected, modifier = Modifier.testTag("delete_clip_button")) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete selected clips",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (hasClipboard) {
                    TextButton(onClick = onPaste, modifier = Modifier.testTag("quick_paste_button")) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Paste")
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolbarButton(
                icon = Icons.Rounded.PhotoLibrary,
                label = "Media",
                isActive = true,
                onClick = onImportMedia,
                testTag = "toolbar_media_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.Layers,
                label = "Overlay",
                isActive = true,
                onClick = onImportPipOverlay,
                testTag = "toolbar_overlay_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.MusicNote,
                label = "Audio",
                isActive = true,
                onClick = onImportAudio,
                testTag = "toolbar_audio_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.GraphicEq,
                label = "Audio Mix",
                isActive = true,
                onClick = { onOpenAudioSheet(AudioToolTab.MIX_FADE) },
                testTag = "toolbar_audio_mix_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.Mic,
                label = "Voice-Over",
                isActive = true,
                onClick = { onOpenAudioSheet(AudioToolTab.VOICE_OVER) },
                testTag = "toolbar_voiceover_button"
            )
            ToolbarButton(
                icon = Icons.AutoMirrored.Rounded.CallSplit,
                label = "Split",
                isActive = true,
                onClick = onSplit,
                testTag = "toolbar_split_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.ContentCut,
                label = "Trim",
                isActive = true,
                onClick = { onOpenClipTool(ClipToolTab.TRIM) },
                testTag = "toolbar_trim_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.Speed,
                label = "Speed",
                isActive = true,
                onClick = { onOpenClipTool(ClipToolTab.SPEED) },
                testTag = "toolbar_speed_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.CropRotate,
                label = "Transform",
                isActive = true,
                onClick = { onOpenClipTool(ClipToolTab.TRANSFORM) },
                testTag = "toolbar_transform_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.Tune,
                label = "Clip Ops",
                isActive = true,
                onClick = { onOpenClipTool(ClipToolTab.ACTIONS) },
                testTag = "toolbar_clip_ops_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.TextFields,
                label = "Text",
                isActive = true,
                onClick = { onOpenEffectsSheet(EffectsSheetKind.TEXT_CAPTIONS) },
                testTag = "toolbar_text_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.EmojiEmotions,
                label = "Stickers",
                isActive = true,
                onClick = { onOpenEffectsSheet(EffectsSheetKind.STICKERS) },
                testTag = "toolbar_stickers_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.AutoFixHigh,
                label = "Keyframes",
                isActive = true,
                onClick = { onOpenEffectsSheet(EffectsSheetKind.COMPOSITING_KEYFRAMES) },
                testTag = "toolbar_effects_button"
            )
            ToolbarButton(
                icon = Icons.AutoMirrored.Rounded.CompareArrows,
                label = "Transitions",
                isActive = true,
                onClick = { onOpenEffectsSheet(EffectsSheetKind.TRANSITIONS) },
                testTag = "toolbar_transitions_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.FilterVintage,
                label = "Filters",
                isActive = true,
                onClick = { onOpenEffectsSheet(EffectsSheetKind.COLOR_FILTERS) },
                testTag = "toolbar_filters_button"
            )
            ToolbarButton(
                icon = Icons.Rounded.AutoAwesome,
                label = "AI Tools",
                isActive = false,
                onClick = { onStagedToolClick("AI Studio Tools", "M7–M9") },
                testTag = "toolbar_ai_button"
            )
        }
    }
}

@Composable
private fun ToolbarButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = Modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
