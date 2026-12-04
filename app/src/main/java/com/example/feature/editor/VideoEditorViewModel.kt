package com.example.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.TextureView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.media.AndroidAudioEffectsController
import com.example.core.media.AudioWaveformExtractor
import com.example.core.media.MediaMetadataReader
import com.example.core.media.VoiceOverRecorder
import com.example.core.media.VoiceOverRecorderState
import com.example.core.model.AudioEffectsSpec
import com.example.core.model.AudioEqSpec
import com.example.core.model.ClipBlendMode
import com.example.core.model.ColorGradingSpec
import com.example.core.model.EasingCurve
import com.example.core.model.MaskSpec
import com.example.core.model.MediaKind
import com.example.core.model.SpeedCurvePreset
import com.example.core.model.StickerClipStyle
import com.example.core.model.TextClipStyle
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineState
import com.example.core.model.TrackType
import com.example.core.model.TransitionSpec
import com.example.core.model.VideoProject
import com.example.core.model.WaveformAnalysis
import com.example.domain.repository.PreferencesRepository
import com.example.domain.repository.ProjectRepository
import com.example.domain.timeline.SubtitleAndLutCodec
import com.example.domain.timeline.TimelineAudioOperations
import com.example.domain.timeline.TimelineClipOperations
import com.example.domain.timeline.TimelineEffectsOperations
import com.example.domain.timeline.TimelineOperations
import com.example.domain.timeline.TimelineSerializer
import com.example.domain.timeline.UndoRedoStack
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs

enum class PreviewQualityMode(val label: String) {
    STANDARD("HD Preview"),
    PROXY("Proxy 540p")
}

enum class ClipToolTab(val label: String) {
    TRIM("Trim & Duration"),
    SPEED("Speed & Curve"),
    TRANSFORM("Transform & Crop"),
    ACTIONS("Clip Actions")
}

enum class EffectsSheetKind(val label: String) {
    TEXT_CAPTIONS("Text & Captions"),
    STICKERS("Stickers & Shapes"),
    TRANSITIONS("Transitions"),
    COLOR_FILTERS("Filters & Color"),
    COMPOSITING_KEYFRAMES("Mask & Keyframes"),
    AUDIO_STUDIO("Audio Studio")
}

data class VideoEditorUiState(
    val isLoading: Boolean = true,
    val project: VideoProject? = null,
    val timeline: TimelineState? = null,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val activeVisualClip: TimelineClip? = null,
    val activeOverlayClips: List<TimelineClip> = emptyList(),
    val activeStickerClips: List<TimelineClip> = emptyList(),
    val activeTextClips: List<TimelineClip> = emptyList(),
    val selectedClipIds: Set<String> = emptySet(),
    val selectedClip: TimelineClip? = null,
    val clipboardClip: TimelineClip? = null,
    val activeClipToolTab: ClipToolTab? = null,
    val activeEffectsSheet: EffectsSheetKind? = null,
    val activeAudioTab: AudioToolTab = AudioToolTab.MIX_FADE,
    val isMultiSelectMode: Boolean = false,
    val isFitPreview: Boolean = true,
    val previewQuality: PreviewQualityMode = PreviewQualityMode.STANDARD,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isAutosavePending: Boolean = false,
    val lastSavedAt: Long? = null,
    val thumbnails: Map<String, Bitmap> = emptyMap(),
    val waveforms: Map<String, WaveformAnalysis> = emptyMap(),
    val voiceOverState: VoiceOverRecorderState = VoiceOverRecorderState(),
    val isBusyMediaOp: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class VideoEditorViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val projectRepository: ProjectRepository,
    private val preferencesRepository: PreferencesRepository,
    private val mediaMetadataReader: MediaMetadataReader,
    private val audioWaveformExtractor: AudioWaveformExtractor,
    private val voiceOverRecorder: VoiceOverRecorder,
    private val json: Json
) : ViewModel() {

    private val _uiState = MutableStateFlow(VideoEditorUiState())
    val uiState: StateFlow<VideoEditorUiState> = _uiState.asStateFlow()

    private val undoRedoStack = UndoRedoStack<TimelineState>()
    private var autosaveJob: Job? = null
    private var playbackTickerJob: Job? = null
    private var loadedProjectId: String? = null

    private var videoPlayer: ExoPlayer? = null
    private var audioPlayer: ExoPlayer? = null
    private var voiceOverPlayer: ExoPlayer? = null
    private var currentVideoUri: String? = null
    private var currentAudioUri: String? = null
    private var currentVoiceOverUri: String? = null
    private var attachedTextureView: TextureView? = null

    private val videoAudioFx = AndroidAudioEffectsController()
    private val primaryAudioFx = AndroidAudioEffectsController()
    private val voiceOverAudioFx = AndroidAudioEffectsController()

    init {
        viewModelScope.launch {
            voiceOverRecorder.state.collect { voState ->
                _uiState.update { it.copy(voiceOverState = voState) }
            }
        }
    }

    fun loadProject(projectId: String?) {
        if (projectId == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "No project selected. Create or open a project first."
                )
            }
            return
        }
        if (loadedProjectId == projectId && _uiState.value.timeline != null) return
        loadedProjectId = projectId

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val project = projectRepository.getProject(projectId)
            if (project == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Project could not be found.")
                }
                return@launch
            }
            projectRepository.markRecoveryHandled(projectId)
            val timeline = TimelineSerializer.deserializeOrMigrate(project, json)
            undoRedoStack.clear()
            ensurePlayersInitialized()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    project = project,
                    timeline = timeline,
                    playheadMs = 0L,
                    activeVisualClip = TimelineOperations.activeVisualClipAt(timeline, 0L),
                    activeOverlayClips = TimelineOperations.activeOverlayVisualClipsAt(timeline, 0L),
                    activeStickerClips = TimelineOperations.activeStickerClipsAt(timeline, 0L),
                    activeTextClips = TimelineOperations.activeTextClipsAt(timeline, 0L),
                    selectedClip = null,
                    lastSavedAt = project.updatedAt,
                    canUndo = false,
                    canRedo = false
                )
            }
            preloadThumbnails(timeline)
            preloadAudioWaveforms(timeline)
            syncPlayersToPlayhead(playheadMs = 0L, shouldPlay = false)
        }
    }

    private fun ensurePlayersInitialized() {
        if (videoPlayer == null) {
            videoPlayer = ExoPlayer.Builder(appContext).build().apply {
                repeatMode = Player.REPEAT_MODE_OFF
                attachedTextureView?.let { setVideoTextureView(it) }
            }
        }
        if (audioPlayer == null) {
            audioPlayer = ExoPlayer.Builder(appContext).build().apply {
                repeatMode = Player.REPEAT_MODE_OFF
            }
        }
        if (voiceOverPlayer == null) {
            voiceOverPlayer = ExoPlayer.Builder(appContext).build().apply {
                repeatMode = Player.REPEAT_MODE_OFF
            }
        }
    }

    fun attachTextureView(textureView: TextureView) {
        attachedTextureView = textureView
        videoPlayer?.setVideoTextureView(textureView)
    }

    fun detachTextureView(textureView: TextureView) {
        if (attachedTextureView == textureView) {
            videoPlayer?.clearVideoTextureView(textureView)
            attachedTextureView = null
        }
    }

    fun pausePlayback() {
        if (!_uiState.value.isPlaying) return
        playbackTickerJob?.cancel()
        videoPlayer?.pause()
        audioPlayer?.pause()
        voiceOverPlayer?.pause()
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        val timeline = state.timeline ?: return
        if (state.isPlaying) {
            pausePlayback()
            return
        }
        val total = timeline.totalDurationMs
        if (total <= 0L) {
            _uiState.update { it.copy(statusMessage = "Import media to preview playback.") }
            return
        }
        val startAt = if (state.playheadMs >= total) 0L else state.playheadMs
        _uiState.update { it.copy(isPlaying = true, playheadMs = startAt) }
        syncPlayersToPlayhead(startAt, shouldPlay = true)
        startPlaybackTicker()
    }

    fun seekTo(targetMs: Long) {
        val timeline = _uiState.value.timeline ?: return
        val clamped = targetMs.coerceIn(0L, timeline.totalDurationMs.coerceAtLeast(0L))
        val wasPlaying = _uiState.value.isPlaying
        _uiState.update {
            it.copy(
                playheadMs = clamped,
                activeVisualClip = TimelineOperations.activeVisualClipAt(timeline, clamped),
                activeOverlayClips = TimelineOperations.activeOverlayVisualClipsAt(timeline, clamped),
                activeStickerClips = TimelineOperations.activeStickerClipsAt(timeline, clamped),
                activeTextClips = TimelineOperations.activeTextClipsAt(timeline, clamped)
            )
        }
        syncPlayersToPlayhead(clamped, shouldPlay = wasPlaying)
    }

    fun stepFrame(deltaFrames: Int) {
        pausePlayback()
        val timeline = _uiState.value.timeline ?: return
        val frameDurationMs = (1000L / timeline.frameRate.coerceAtLeast(1)).coerceAtLeast(16L)
        seekTo(_uiState.value.playheadMs + (deltaFrames * frameDurationMs))
    }

    private fun startPlaybackTicker() {
        playbackTickerJob?.cancel()
        playbackTickerJob = viewModelScope.launch {
            var lastTick = System.currentTimeMillis()
            while (isActive && _uiState.value.isPlaying) {
                delay(33L)
                val now = System.currentTimeMillis()
                val elapsed = (now - lastTick).coerceIn(1L, 120L)
                lastTick = now

                val state = _uiState.value
                val timeline = state.timeline ?: break
                val total = timeline.totalDurationMs
                val currentClip = TimelineOperations.activeVisualClipAt(timeline, state.playheadMs)
                val nextPlayhead = if (
                    currentClip != null &&
                    currentClip.mediaKind == MediaKind.VIDEO &&
                    !currentClip.isReversed &&
                    currentClip.speedCurvePreset == SpeedCurvePreset.NONE &&
                    videoPlayer?.isPlaying == true
                ) {
                    val clipRelative = (((videoPlayer?.currentPosition ?: 0L) - currentClip.trimStartMs) /
                        currentClip.effectiveSpeed).toLong()
                    (currentClip.timelineStartMs + clipRelative).coerceAtLeast(state.playheadMs)
                } else {
                    state.playheadMs + elapsed
                }

                if (nextPlayhead >= total) {
                    _uiState.update {
                        it.copy(
                            playheadMs = total,
                            isPlaying = false,
                            activeVisualClip = TimelineOperations.activeVisualClipAt(timeline, total),
                            activeOverlayClips = TimelineOperations.activeOverlayVisualClipsAt(timeline, total),
                            activeStickerClips = TimelineOperations.activeStickerClipsAt(timeline, total),
                            activeTextClips = TimelineOperations.activeTextClipsAt(timeline, total)
                        )
                    }
                    videoPlayer?.pause()
                    audioPlayer?.pause()
                    voiceOverPlayer?.pause()
                    break
                } else {
                    val nextVisual = TimelineOperations.activeVisualClipAt(timeline, nextPlayhead)
                    val previousVisual = state.activeVisualClip
                    _uiState.update {
                        it.copy(
                            playheadMs = nextPlayhead,
                            activeVisualClip = nextVisual,
                            activeOverlayClips = TimelineOperations.activeOverlayVisualClipsAt(timeline, nextPlayhead),
                            activeStickerClips = TimelineOperations.activeStickerClipsAt(timeline, nextPlayhead),
                            activeTextClips = TimelineOperations.activeTextClipsAt(timeline, nextPlayhead)
                        )
                    }
                    if (
                        nextVisual?.id != previousVisual?.id ||
                        nextVisual?.isReversed == true ||
                        nextVisual?.speedCurvePreset != SpeedCurvePreset.NONE
                    ) {
                        syncPlayersToPlayhead(nextPlayhead, shouldPlay = true)
                    } else {
                        updateVideoAudioMix(timeline, nextVisual, nextPlayhead)
                        syncAudioIfChanged(timeline, nextPlayhead, shouldPlay = true)
                    }
                }
            }
        }
    }

    private fun updateVideoAudioMix(timeline: TimelineState, visualClip: TimelineClip?, playheadMs: Long) {
        val player = videoPlayer ?: return
        if (visualClip == null || visualClip.mediaKind != MediaKind.VIDEO) return
        val ownerTrack = timeline.tracks.firstOrNull { it.id == visualClip.trackId }
        if (ownerTrack?.isMuted == true || visualClip.isAudioDetached) {
            player.volume = 0f
            return
        }
        val (isDucked, duckAmount) = TimelineAudioOperations.isClipDuckedAt(timeline, visualClip.id, playheadMs)
        player.volume = visualClip.evaluateEffectiveGainAt(playheadMs, isDucked, duckAmount).coerceIn(0f, 1f)
        videoAudioFx.applyForSession(player.audioSessionId, visualClip.audioEq, visualClip.audioEffects)
    }

    private fun syncPlayersToPlayhead(playheadMs: Long, shouldPlay: Boolean) {
        val timeline = _uiState.value.timeline ?: return
        val visualClip = TimelineOperations.activeVisualClipAt(timeline, playheadMs)

        if (visualClip != null && visualClip.mediaKind == MediaKind.VIDEO) {
            val player = videoPlayer
            if (player != null) {
                if (currentVideoUri != visualClip.mediaUri) {
                    currentVideoUri = visualClip.mediaUri
                    player.setMediaItem(MediaItem.fromUri(Uri.parse(visualClip.mediaUri)))
                    player.prepare()
                }
                val speed = visualClip.instantaneousSpeedAt(playheadMs).coerceIn(0.25f, 4.0f)
                player.setPlaybackParameters(PlaybackParameters(speed))
                updateVideoAudioMix(timeline, visualClip, playheadMs)
                val targetSourcePos = visualClip.sourcePositionAt(playheadMs)
                if (visualClip.isReversed) {
                    player.pause()
                    if (abs(player.currentPosition - targetSourcePos) > 45L) {
                        player.seekTo(targetSourcePos)
                    }
                } else {
                    if (abs(player.currentPosition - targetSourcePos) > 150L || !shouldPlay) {
                        player.seekTo(targetSourcePos)
                    }
                    if (shouldPlay) player.play() else player.pause()
                }
            }
        } else {
            videoPlayer?.pause()
        }

        syncAudioIfChanged(timeline, playheadMs, shouldPlay)
    }

    private fun syncAudioIfChanged(timeline: TimelineState, playheadMs: Long, shouldPlay: Boolean) {
        val activeAudioClips = timeline.tracks
            .sortedBy { it.orderIndex }
            .filter { !it.isMuted && it.type == TrackType.AUDIO }
            .flatMap { track ->
                track.clips.filter { playheadMs in it.timelineStartMs until it.timelineEndMs }
            }

        val voiceOverClip = activeAudioClips.firstOrNull { it.isVoiceOver || it.audioEffects.duckOtherTracksWhenActive }
            ?: activeAudioClips.getOrNull(1)
        val primaryMusicClip = activeAudioClips.firstOrNull { it.id != voiceOverClip?.id }

        syncSingleAudioPlayer(
            timeline = timeline,
            clip = primaryMusicClip,
            player = audioPlayer,
            currentUri = currentAudioUri,
            onUriChanged = { currentAudioUri = it },
            fxController = primaryAudioFx,
            playheadMs = playheadMs,
            shouldPlay = shouldPlay
        )
        syncSingleAudioPlayer(
            timeline = timeline,
            clip = voiceOverClip,
            player = voiceOverPlayer,
            currentUri = currentVoiceOverUri,
            onUriChanged = { currentVoiceOverUri = it },
            fxController = voiceOverAudioFx,
            playheadMs = playheadMs,
            shouldPlay = shouldPlay
        )
    }

    private fun syncSingleAudioPlayer(
        timeline: TimelineState,
        clip: TimelineClip?,
        player: ExoPlayer?,
        currentUri: String?,
        onUriChanged: (String?) -> Unit,
        fxController: AndroidAudioEffectsController,
        playheadMs: Long,
        shouldPlay: Boolean
    ) {
        if (player == null) return
        if (clip != null && !clip.isReversed) {
            if (currentUri != clip.mediaUri) {
                onUriChanged(clip.mediaUri)
                player.setMediaItem(MediaItem.fromUri(Uri.parse(clip.mediaUri)))
                player.prepare()
            }
            val speed = clip.instantaneousSpeedAt(playheadMs).coerceIn(0.25f, 4.0f)
            player.setPlaybackParameters(PlaybackParameters(speed))
            val (isDucked, duckAmount) = TimelineAudioOperations.isClipDuckedAt(timeline, clip.id, playheadMs)
            player.volume = clip.evaluateEffectiveGainAt(playheadMs, isDucked, duckAmount).coerceIn(0f, 1f)
            fxController.applyForSession(player.audioSessionId, clip.audioEq, clip.audioEffects)
            val targetSourcePos = clip.sourcePositionAt(playheadMs)
            if (abs(player.currentPosition - targetSourcePos) > 150L || !shouldPlay) {
                player.seekTo(targetSourcePos)
            }
            if (shouldPlay) player.play() else player.pause()
        } else {
            player.pause()
        }
    }

    fun importVisualMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val clips = uris.map { uri ->
                val info = mediaMetadataReader.inspectVisualMedia(uri)
                TimelineClip(
                    id = "clip_${UUID.randomUUID().toString().take(8)}",
                    trackId = "",
                    mediaUri = info.uriString,
                    displayName = info.displayName,
                    mediaKind = info.mediaKind,
                    sourceDurationMs = info.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = info.durationMs,
                    width = info.width,
                    height = info.height
                )
            }
            mutateTimeline("Imported ${clips.size} media item(s)") { current ->
                TimelineOperations.appendClipsToMatchingTrack(current, clips)
            }
            _uiState.value.timeline?.let {
                preloadThumbnails(it)
                preloadAudioWaveforms(it)
            }
        }
    }

    fun importAudioMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val clips = uris.map { uri ->
                val info = mediaMetadataReader.inspectAudioMedia(uri)
                val analysis = audioWaveformExtractor.extractWaveformAndBeats(info.uriString, info.durationMs)
                TimelineClip(
                    id = "clip_${UUID.randomUUID().toString().take(8)}",
                    trackId = "",
                    mediaUri = info.uriString,
                    displayName = info.displayName,
                    mediaKind = MediaKind.AUDIO,
                    sourceDurationMs = info.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = info.durationMs,
                    beatTimestampsMs = analysis.beatTimestampsMs
                )
            }
            mutateTimeline("Added ${clips.size} audio clip(s)") { current ->
                TimelineOperations.appendClipsToMatchingTrack(current, clips)
            }
            _uiState.value.timeline?.let { preloadAudioWaveforms(it) }
        }
    }

    fun replaceSelectedClipMedia(uri: Uri) {
        val target = targetClipForEditing() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyMediaOp = true) }
            val info = if (target.mediaKind == MediaKind.AUDIO) {
                mediaMetadataReader.inspectAudioMedia(uri)
            } else {
                mediaMetadataReader.inspectVisualMedia(uri)
            }
            _uiState.update { it.copy(isBusyMediaOp = false) }
            mutateTimeline("Replaced media with ${info.displayName}") { current ->
                TimelineClipOperations.replaceClipMedia(
                    state = current,
                    clipId = target.id,
                    newUri = info.uriString,
                    newDisplayName = info.displayName,
                    newMediaKind = info.mediaKind,
                    newSourceDurationMs = info.durationMs,
                    newWidth = info.width,
                    newHeight = info.height
                )
            }
            _uiState.value.timeline?.let { preloadThumbnails(it) }
        }
    }

    // --- M3 Clip Editing Actions ---

    fun openClipToolTab(tab: ClipToolTab?) {
        pausePlayback()
        _uiState.update { it.copy(activeClipToolTab = tab) }
    }

    fun splitSelectedOrActiveClipAtPlayhead() {
        pausePlayback()
        val timeline = _uiState.value.timeline ?: return
        val target = targetClipForEditing() ?: TimelineOperations.activeVisualClipAt(timeline, _uiState.value.playheadMs)
        if (target == null) {
            showStatus("Select a clip or position playhead over a clip to split.")
            return
        }
        val playhead = _uiState.value.playheadMs
        if (playhead <= target.timelineStartMs + 100L || playhead >= target.timelineEndMs - 100L) {
            showStatus("Move the playhead inside the clip to split it.")
            return
        }
        mutateTimeline("Split ${target.displayName}") { current ->
            TimelineClipOperations.splitClipAt(current, target.id, playhead)
        }
    }

    fun trimSelectedClip(newTrimStartMs: Long, newTrimEndMs: Long) {
        val target = targetClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineClipOperations.trimClip(current, target.id, newTrimStartMs, newTrimEndMs)
        }
    }

    fun setSelectedClipDuration(targetDurationMs: Long) {
        val target = targetClipForEditing() ?: return
        mutateTimeline("Updated clip duration") { current ->
            TimelineClipOperations.setClipDuration(current, target.id, targetDurationMs)
        }
    }

    fun duplicateSelectedClip() {
        val target = targetClipForEditing() ?: return
        mutateTimeline("Duplicated ${target.displayName}") { current ->
            TimelineClipOperations.duplicateClip(current, target.id)
        }
    }

    fun cutSelectedClip() {
        val target = targetClipForEditing() ?: return
        _uiState.update { it.copy(clipboardClip = target, selectedClipIds = emptySet(), selectedClip = null, activeClipToolTab = null) }
        mutateTimeline("Cut ${target.displayName} to clipboard") { current ->
            TimelineOperations.removeClips(current, setOf(target.id))
        }
    }

    fun copySelectedClip() {
        val target = targetClipForEditing() ?: return
        _uiState.update {
            it.copy(
                clipboardClip = target,
                statusMessage = "Copied ${target.displayName} to clipboard"
            )
        }
    }

    fun pasteClipAtPlayhead() {
        val clip = _uiState.value.clipboardClip ?: return
        val playhead = _uiState.value.playheadMs
        mutateTimeline("Pasted ${clip.displayName}") { current ->
            TimelineClipOperations.pasteClipAt(current, clip, playhead)
        }
    }

    fun mergeSelectedClips() {
        val selected = _uiState.value.selectedClipIds
        val current = _uiState.value.timeline ?: return
        val result = TimelineClipOperations.mergeClips(current, selected)
        if (!result.merged) {
            showStatus(result.message)
            return
        }
        applyTimelineUpdate(result.state, recordUndo = true, status = result.message)
        _uiState.update { state ->
            val firstSelected = selected.firstOrNull()
            val refreshed = state.timeline?.tracks?.flatMap { it.clips }?.firstOrNull { it.id == firstSelected }
            state.copy(
                selectedClipIds = refreshed?.let { setOf(it.id) } ?: emptySet(),
                selectedClip = refreshed
            )
        }
    }

    fun rearrangeSelectedClip(moveEarlier: Boolean) {
        val target = targetClipForEditing() ?: return
        mutateTimeline(if (moveEarlier) "Moved clip earlier" else "Moved clip later") { current ->
            TimelineClipOperations.rearrangeClipOrder(current, target.id, moveEarlier)
        }
    }

    fun updateSelectedClipSpeed(speed: Float) {
        val target = targetClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineClipOperations.updateClipSpeed(current, target.id, speed)
        }
    }

    fun updateSelectedClipSpeedCurve(preset: SpeedCurvePreset) {
        val target = targetClipForEditing() ?: return
        mutateTimeline("Applied ${preset.label} speed curve") { current ->
            TimelineClipOperations.updateClipSpeedCurve(current, target.id, preset)
        }
    }

    fun toggleReverseSelectedClip() {
        val target = targetClipForEditing() ?: return
        if (target.mediaKind != MediaKind.VIDEO && target.mediaKind != MediaKind.AUDIO) {
            showStatus("Reverse applies to video and audio clips.")
            return
        }
        val willReverse = !target.isReversed
        mutateTimeline(if (willReverse) "Reversed ${target.displayName}" else "Restored forward playback") { current ->
            TimelineClipOperations.toggleReverseClip(current, target.id)
        }
    }

    fun rotateSelectedClip90() {
        val target = targetClipForEditing() ?: return
        val nextAngle = (target.rotationDegrees + 90f) % 360f
        mutateTimeline("Rotated ${nextAngle.toInt()}°") { current ->
            TimelineClipOperations.updateClipTransform(current, target.id, rotationDegrees = nextAngle)
        }
    }

    fun toggleFlipHorizontal() {
        val target = targetClipForEditing() ?: return
        mutateTimeline("Flipped horizontally") { current ->
            TimelineClipOperations.updateClipTransform(current, target.id, flipHorizontal = !target.flipHorizontal)
        }
    }

    fun toggleFlipVertical() {
        val target = targetClipForEditing() ?: return
        mutateTimeline("Flipped vertically") { current ->
            TimelineClipOperations.updateClipTransform(current, target.id, flipVertical = !target.flipVertical)
        }
    }

    fun updateSelectedClipTransform(
        rotationDegrees: Float? = null,
        scale: Float? = null,
        offsetX: Float? = null,
        offsetY: Float? = null
    ) {
        val target = targetClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineClipOperations.updateClipTransform(
                state = current,
                clipId = target.id,
                rotationDegrees = rotationDegrees,
                scale = scale,
                offsetX = offsetX,
                offsetY = offsetY
            )
        }
    }

    fun updateSelectedClipCrop(left: Float, top: Float, right: Float, bottom: Float) {
        val target = targetClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineClipOperations.updateClipCrop(current, target.id, left, top, right, bottom)
        }
    }

    fun resetSelectedClipTransformAndCrop() {
        val target = targetClipForEditing() ?: return
        mutateTimeline("Reset transform & crop") { current ->
            TimelineClipOperations.resetClipTransformAndCrop(current, target.id)
        }
    }

    fun detachOrExtractAudioFromSelected(detachOriginal: Boolean) {
        val target = targetClipForEditing() ?: return
        if (target.mediaKind != MediaKind.VIDEO) {
            showStatus("Select a video clip to extract or detach audio.")
            return
        }
        val label = if (detachOriginal) "Detached audio to Audio track" else "Extracted audio copy to Audio track"
        mutateTimeline(label) { current ->
            TimelineClipOperations.detachOrExtractAudio(current, target.id, detachOriginal)
        }
    }

    fun insertFreezeFrameAtPlayhead() {
        pausePlayback()
        val timeline = _uiState.value.timeline ?: return
        val target = targetClipForEditing() ?: TimelineOperations.activeVisualClipAt(timeline, _uiState.value.playheadMs)
        if (target == null || target.mediaKind != MediaKind.VIDEO) {
            showStatus("Position the playhead on a video clip to insert a freeze frame.")
            return
        }
        val playhead = _uiState.value.playheadMs.coerceIn(target.timelineStartMs, target.timelineEndMs)
        val sourceTimeMs = target.sourcePositionAt(playhead)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyMediaOp = true) }
            val freezeInfo = mediaMetadataReader.extractFreezeFrameToPrivateFile(
                uriString = target.mediaUri,
                timeMs = sourceTimeMs,
                clipTitle = target.displayName
            )
            _uiState.update { it.copy(isBusyMediaOp = false) }
            if (freezeInfo == null) {
                showStatus("Could not decode frame for freeze frame.")
                return@launch
            }
            mutateTimeline("Inserted 2.0s freeze frame") { current ->
                TimelineClipOperations.insertFreezeFrameAt(
                    state = current,
                    targetClipId = target.id,
                    playheadMs = playhead,
                    freezeUri = freezeInfo.uriString,
                    freezeName = freezeInfo.displayName,
                    freezeWidth = freezeInfo.width,
                    freezeHeight = freezeInfo.height
                )
            }
        }
    }

    fun extractCurrentFrameToGallery() {
        pausePlayback()
        val timeline = _uiState.value.timeline ?: return
        val target = TimelineOperations.activeVisualClipAt(timeline, _uiState.value.playheadMs)
            ?: targetClipForEditing()
        if (target == null || target.mediaKind != MediaKind.VIDEO) {
            showStatus("Position playhead on a video clip to extract a frame.")
            return
        }
        val sourceTimeMs = target.sourcePositionAt(_uiState.value.playheadMs)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyMediaOp = true) }
            val result = mediaMetadataReader.extractFrameToGallery(
                uriString = target.mediaUri,
                timeMs = sourceTimeMs,
                titlePrefix = target.displayName
            )
            _uiState.update { it.copy(isBusyMediaOp = false) }
            result.onSuccess { path ->
                showStatus("Saved frame to $path")
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Frame extraction failed.")
            }
        }
    }

    // --- M4 Text, Captions, Stickers, Transitions, Color Grading, LUTs & Keyframes ---

    fun openEffectsSheet(kind: EffectsSheetKind?) {
        pausePlayback()
        _uiState.update { it.copy(activeEffectsSheet = kind, activeClipToolTab = null) }
    }

    fun importOverlayMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val playhead = _uiState.value.playheadMs
        viewModelScope.launch {
            val clips = uris.map { uri ->
                val info = mediaMetadataReader.inspectVisualMedia(uri)
                TimelineClip(
                    id = "clip_${UUID.randomUUID().toString().take(8)}",
                    trackId = "",
                    mediaUri = info.uriString,
                    displayName = info.displayName,
                    mediaKind = info.mediaKind,
                    sourceDurationMs = info.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = info.durationMs,
                    width = info.width,
                    height = info.height
                )
            }
            mutateTimeline("Added ${clips.size} PIP / overlay layer(s)") { current ->
                TimelineEffectsOperations.appendOverlayClips(current, clips, playhead)
            }
            _uiState.value.timeline?.let { preloadThumbnails(it) }
        }
    }

    fun addTextClip(style: TextClipStyle) {
        val playhead = _uiState.value.playheadMs
        val current = _uiState.value.timeline ?: return
        val (updated, created) = TimelineEffectsOperations.addTextClip(current, style, playhead)
        applyTimelineUpdate(updated, recordUndo = true, status = "Added text layer")
        _uiState.update { it.copy(selectedClipIds = setOf(created.id), selectedClip = created) }
    }

    fun updateSelectedTextStyle(style: TextClipStyle) {
        val selected = _uiState.value.selectedClip ?: return
        if (selected.mediaKind != MediaKind.TEXT) return
        mutateTimeline(null) { current ->
            TimelineEffectsOperations.updateTextStyle(current, selected.id, style)
        }
    }

    fun importSubtitlesFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyMediaOp = true) }
            val result = runCatching {
                val text = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Unable to read subtitle file.")
                val name = uri.lastPathSegment ?: "captions.srt"
                SubtitleAndLutCodec.parseSubtitles(text, name, "").getOrThrow()
            }
            _uiState.update { it.copy(isBusyMediaOp = false) }
            result.onSuccess { captions ->
                mutateTimeline("Imported ${captions.size} caption(s)") { current ->
                    TimelineEffectsOperations.importCaptionClips(current, captions)
                }
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Subtitle import failed.")
            }
        }
    }

    fun exportSubtitlesToUri(uri: Uri, asAss: Boolean) {
        val timeline = _uiState.value.timeline ?: return
        val allTextClips = timeline.tracks.flatMap { it.clips }.filter { it.mediaKind == MediaKind.TEXT }
        if (allTextClips.isEmpty()) {
            showStatus("Add text or import captions before exporting.")
            return
        }
        viewModelScope.launch {
            val content = if (asAss) {
                SubtitleAndLutCodec.exportAss(allTextClips)
            } else {
                SubtitleAndLutCodec.exportSrt(allTextClips)
            }
            runCatching {
                appContext.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
                    ?: throw IllegalStateException("Unable to write subtitle file.")
            }.onSuccess {
                showStatus(if (asAss) "Exported .ass subtitles" else "Exported .srt subtitles")
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Subtitle export failed.")
            }
        }
    }

    fun shiftCaptionsTiming(deltaMs: Long) {
        mutateTimeline("Shifted caption timing ${if (deltaMs >= 0) "+" else ""}${deltaMs}ms") { current ->
            TimelineEffectsOperations.shiftCaptionClips(current, deltaMs)
        }
    }

    fun addStickerClip(style: StickerClipStyle) {
        val playhead = _uiState.value.playheadMs
        val current = _uiState.value.timeline ?: return
        val (updated, created) = TimelineEffectsOperations.addStickerClip(current, style, playhead)
        applyTimelineUpdate(updated, recordUndo = true, status = "Added ${style.kind.label} sticker")
        _uiState.update { it.copy(selectedClipIds = setOf(created.id), selectedClip = created) }
    }

    fun updateSelectedStickerStyle(style: StickerClipStyle) {
        val selected = _uiState.value.selectedClip ?: return
        if (selected.mediaKind != MediaKind.STICKER) return
        mutateTimeline(null) { current ->
            TimelineEffectsOperations.updateStickerStyle(current, selected.id, style)
        }
    }

    fun updateSelectedTransition(spec: TransitionSpec) {
        val target = targetClipForEditing() ?: return
        mutateTimeline("Applied ${spec.type.label} transition") { current ->
            TimelineEffectsOperations.updateClipTransition(current, target.id, spec)
        }
    }

    fun applyTransitionToAllVisuals(spec: TransitionSpec) {
        mutateTimeline("Applied ${spec.type.label} to all visual clips") { current ->
            TimelineEffectsOperations.applyTransitionToAllVisualClips(current, spec)
        }
    }

    fun updateSelectedColorGrading(grading: ColorGradingSpec) {
        val target = targetClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineEffectsOperations.updateClipColorGrading(current, target.id, grading)
        }
    }

    fun importCubeLutFromUri(uri: Uri) {
        val target = targetClipForEditing()
        if (target == null) {
            showStatus("Select or position playhead over a visual clip first.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyMediaOp = true) }
            val result = runCatching {
                val content = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Unable to open LUT file.")
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "custom.cube"
                SubtitleAndLutCodec.parseCubeLut(content, name).getOrThrow()
            }
            _uiState.update { it.copy(isBusyMediaOp = false) }
            result.onSuccess { grading ->
                mutateTimeline("Applied LUT: ${grading.lutName}") { current ->
                    TimelineEffectsOperations.updateClipColorGrading(current, target.id, grading)
                }
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Failed to parse .cube LUT.")
            }
        }
    }

    fun saveCustomColorPreset(name: String, grading: ColorGradingSpec) {
        mutateTimeline("Saved preset \"$name\"") { current ->
            TimelineEffectsOperations.saveCustomColorPreset(current, name, grading)
        }
    }

    fun deleteCustomColorPreset(presetId: String) {
        mutateTimeline("Deleted custom preset") { current ->
            TimelineEffectsOperations.deleteCustomColorPreset(current, presetId)
        }
    }

    fun updateSelectedCompositing(
        opacity: Float? = null,
        blendMode: ClipBlendMode? = null,
        mask: MaskSpec? = null
    ) {
        val target = targetClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineEffectsOperations.updateClipCompositing(current, target.id, opacity, blendMode, mask)
        }
    }

    fun upsertKeyframeAtPlayhead(easing: EasingCurve) {
        val target = targetClipForEditing() ?: return
        val playhead = _uiState.value.playheadMs
        val currentEval = target.evaluateTransformAt(playhead)
        mutateTimeline("Saved keyframe at ${playhead - target.timelineStartMs}ms") { current ->
            TimelineEffectsOperations.upsertKeyframeAt(
                state = current,
                clipId = target.id,
                timelineTimeMs = playhead,
                scale = currentEval.scale,
                offsetX = currentEval.offsetX,
                offsetY = currentEval.offsetY,
                rotationDegrees = currentEval.rotationDegrees,
                opacity = currentEval.opacity,
                easing = easing
            )
        }
    }

    fun deleteKeyframe(keyframeId: String) {
        val target = targetClipForEditing() ?: return
        mutateTimeline("Removed keyframe") { current ->
            TimelineEffectsOperations.deleteKeyframe(current, target.id, keyframeId)
        }
    }

    // --- M5 Audio Studio, Waveforms, EQ, Ducking, Beats & Voice-Over ---

    fun openAudioStudioSheet(tab: AudioToolTab = AudioToolTab.MIX_FADE) {
        pausePlayback()
        _uiState.update {
            it.copy(
                activeEffectsSheet = EffectsSheetKind.AUDIO_STUDIO,
                activeAudioTab = tab,
                activeClipToolTab = null
            )
        }
    }

    fun selectAudioTab(tab: AudioToolTab) {
        _uiState.update { it.copy(activeAudioTab = tab) }
    }

    fun targetAudioClipForEditing(): TimelineClip? {
        val state = _uiState.value
        val timeline = state.timeline ?: return null
        val selected = resolvePrimarySelected(timeline, state.selectedClipIds)
        if (selected != null && (selected.mediaKind == MediaKind.AUDIO || selected.mediaKind == MediaKind.VIDEO)) {
            return selected
        }
        return TimelineOperations.activeAudioClipAt(timeline, state.playheadMs)
            ?: TimelineOperations.activeVisualClipAt(timeline, state.playheadMs)
                ?.takeIf { it.mediaKind == MediaKind.VIDEO }
    }

    fun updateSelectedAudioVolumeAndFade(
        volume: Float? = null,
        fadeInMs: Long? = null,
        fadeOutMs: Long? = null
    ) {
        val target = targetAudioClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineAudioOperations.updateAudioVolumeAndFade(current, target.id, volume, fadeInMs, fadeOutMs)
        }
    }

    fun upsertAudioKeyframeAtPlayhead(volume: Float, easing: EasingCurve) {
        val target = targetAudioClipForEditing() ?: return
        val playhead = _uiState.value.playheadMs
        mutateTimeline("Saved audio keyframe") { current ->
            TimelineAudioOperations.upsertAudioKeyframeAt(current, target.id, playhead, volume, easing)
        }
    }

    fun deleteAudioKeyframe(keyframeId: String) {
        val target = targetAudioClipForEditing() ?: return
        mutateTimeline("Deleted audio keyframe") { current ->
            TimelineAudioOperations.deleteAudioKeyframe(current, target.id, keyframeId)
        }
    }

    fun updateSelectedAudioEq(eqSpec: AudioEqSpec) {
        val target = targetAudioClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineAudioOperations.updateAudioEq(current, target.id, eqSpec)
        }
    }

    fun updateSelectedAudioEffects(effectsSpec: AudioEffectsSpec) {
        val target = targetAudioClipForEditing() ?: return
        mutateTimeline(null) { current ->
            TimelineAudioOperations.updateAudioEffects(current, target.id, effectsSpec)
        }
    }

    fun analyzeSelectedAudioWaveformAndBeats() {
        val target = targetAudioClipForEditing() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyMediaOp = true) }
            val analysis = audioWaveformExtractor.extractWaveformAndBeats(
                uriString = target.mediaUri,
                sourceDurationMs = target.sourceDurationMs
            )
            _uiState.update { state ->
                state.copy(
                    isBusyMediaOp = false,
                    waveforms = state.waveforms + (target.mediaUri to analysis)
                )
            }
            if (!analysis.hasAudioTrack) {
                showStatus("No embedded audio stream found in ${target.displayName}.")
            } else {
                mutateTimeline("Detected ${analysis.beatTimestampsMs.size} beats (${analysis.estimatedBpm} BPM)") { current ->
                    TimelineAudioOperations.setClipBeats(current, target.id, analysis.beatTimestampsMs)
                }
            }
        }
    }

    fun jumpToNextBeat() {
        val timeline = _uiState.value.timeline ?: return
        val nextBeat = TimelineAudioOperations.nextBeatAfter(timeline, _uiState.value.playheadMs)
        if (nextBeat == null) {
            showStatus("Analyze beats on an audio clip first.")
        } else {
            seekTo(nextBeat)
        }
    }

    fun startVoiceOverRecording() {
        pausePlayback()
        voiceOverRecorder.startRecording(viewModelScope).onFailure { err ->
            showStatus(err.localizedMessage ?: "Unable to start microphone recording.")
        }
    }

    fun stopAndInsertVoiceOverRecording() {
        val recorded = voiceOverRecorder.stopRecording()
        if (recorded == null) {
            showStatus("Recording was too short or empty.")
            return
        }
        val playhead = _uiState.value.playheadMs
        viewModelScope.launch {
            val analysis = audioWaveformExtractor.extractWaveformAndBeats(recorded.uriString, recorded.durationMs)
            _uiState.update { it.copy(waveforms = it.waveforms + (recorded.uriString to analysis)) }
            val current = _uiState.value.timeline ?: return@launch
            val (updated, created) = TimelineAudioOperations.addVoiceOverClip(
                state = current,
                uriString = recorded.uriString,
                displayName = recorded.displayName,
                durationMs = recorded.durationMs,
                playheadMs = playhead,
                beatTimestampsMs = analysis.beatTimestampsMs
            )
            applyTimelineUpdate(updated, recordUndo = true, status = "Inserted ${created.displayName} with Auto-Ducking")
            _uiState.update { it.copy(selectedClipIds = setOf(created.id), selectedClip = created) }
        }
    }

    fun cancelVoiceOverRecording() {
        voiceOverRecorder.cancelRecording()
        showStatus("Discarded voice-over recording.")
    }

    fun onMicPermissionDenied() {
        showStatus("Microphone permission is needed for Voice-Over recording.")
    }

    // --- Track & Timeline Controls ---

    fun addTrack(type: TrackType) {
        mutateTimeline("Added ${type.defaultLabel} track") { current ->
            TimelineOperations.addTrack(current, type)
        }
    }

    fun renameTrack(trackId: String, newName: String) {
        mutateTimeline(null) { current ->
            TimelineOperations.renameTrack(current, trackId, newName)
        }
    }

    fun toggleTrackVisibility(trackId: String) {
        mutateTimeline(null) { current ->
            TimelineOperations.toggleVisibility(current, trackId)
        }
    }

    fun toggleTrackLock(trackId: String) {
        mutateTimeline(null) { current ->
            TimelineOperations.toggleLock(current, trackId)
        }
    }

    fun toggleTrackMute(trackId: String) {
        mutateTimeline(null) { current ->
            TimelineOperations.toggleMute(current, trackId)
        }
    }

    fun reorderTrack(trackId: String, moveUp: Boolean) {
        mutateTimeline(null) { current ->
            TimelineOperations.reorderTrack(current, trackId, moveUp)
        }
    }

    fun toggleMagneticTimeline() {
        mutateTimeline(null) { current ->
            current.copy(isMagnetic = !current.isMagnetic)
        }
    }

    fun toggleSnapToClip() {
        mutateTimeline(null) { current ->
            current.copy(isSnapEnabled = !current.isSnapEnabled)
        }
    }

    fun adjustZoom(delta: Float) {
        val current = _uiState.value.timeline ?: return
        val nextZoom = (current.zoomScale + delta).coerceIn(0.5f, 4.0f)
        _uiState.update { it.copy(timeline = current.copy(zoomScale = nextZoom)) }
    }

    fun toggleMultiSelectMode() {
        _uiState.update { state ->
            val next = !state.isMultiSelectMode
            val nextSelectedIds = if (!next && state.selectedClipIds.size > 1) {
                setOf(state.selectedClipIds.last())
            } else {
                state.selectedClipIds
            }
            state.copy(
                isMultiSelectMode = next,
                selectedClipIds = nextSelectedIds,
                selectedClip = resolvePrimarySelected(state.timeline, nextSelectedIds)
            )
        }
    }

    fun selectClip(clipId: String) {
        _uiState.update { state ->
            val updated = if (state.isMultiSelectMode) {
                if (clipId in state.selectedClipIds) state.selectedClipIds - clipId
                else state.selectedClipIds + clipId
            } else {
                if (state.selectedClipIds == setOf(clipId)) emptySet() else setOf(clipId)
            }
            val primary = resolvePrimarySelected(state.timeline, updated)
            state.copy(
                selectedClipIds = updated,
                selectedClip = primary,
                activeClipToolTab = if (updated.isEmpty()) null else state.activeClipToolTab
            )
        }
    }

    fun moveClipTo(clipId: String, targetStartMs: Long) {
        val playhead = _uiState.value.playheadMs
        mutateTimeline(null) { current ->
            TimelineOperations.moveClip(current, clipId, targetStartMs, playhead)
        }
    }

    fun nudgeSelectedClips(deltaMs: Long) {
        val selected = _uiState.value.selectedClipIds
        if (selected.isEmpty()) return
        val playhead = _uiState.value.playheadMs
        mutateTimeline(null) { current ->
            var next = current
            for (clipId in selected) {
                val clip = next.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
                if (clip != null) {
                    next = TimelineOperations.moveClip(
                        next,
                        clipId,
                        (clip.timelineStartMs + deltaMs).coerceAtLeast(0L),
                        playhead
                    )
                }
            }
            next
        }
    }

    fun removeSelectedClips() {
        val selected = _uiState.value.selectedClipIds
        if (selected.isEmpty()) return
        mutateTimeline("Removed ${selected.size} clip(s)") { current ->
            TimelineOperations.removeClips(current, selected)
        }
        _uiState.update {
            it.copy(selectedClipIds = emptySet(), selectedClip = null, activeClipToolTab = null)
        }
    }

    fun undo() {
        val current = _uiState.value.timeline ?: return
        val previous = undoRedoStack.undo(current) ?: return
        applyTimelineUpdate(previous, recordUndo = false, status = "Undone")
    }

    fun redo() {
        val current = _uiState.value.timeline ?: return
        val next = undoRedoStack.redo(current) ?: return
        applyTimelineUpdate(next, recordUndo = false, status = "Redone")
    }

    fun togglePreviewFit() {
        _uiState.update { it.copy(isFitPreview = !it.isFitPreview) }
    }

    fun togglePreviewQuality() {
        _uiState.update {
            val next = if (it.previewQuality == PreviewQualityMode.STANDARD) {
                PreviewQualityMode.PROXY
            } else {
                PreviewQualityMode.STANDARD
            }
            it.copy(previewQuality = next)
        }
    }

    fun saveProjectExplicitly() {
        val project = _uiState.value.project ?: return
        val timeline = _uiState.value.timeline ?: return
        autosaveJob?.cancel()
        viewModelScope.launch {
            val encoded = TimelineSerializer.serialize(timeline, json)
            projectRepository.saveTimelineState(
                projectId = project.id,
                timelineJson = encoded,
                durationMs = timeline.totalDurationMs,
                isAutosave = false
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isAutosavePending = false,
                        lastSavedAt = System.currentTimeMillis(),
                        statusMessage = "Timeline saved."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.localizedMessage ?: "Save failed.") }
            }
        }
    }

    fun showStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun targetClipForEditing(): TimelineClip? {
        val state = _uiState.value
        val timeline = state.timeline ?: return null
        val selected = resolvePrimarySelected(timeline, state.selectedClipIds)
        if (selected != null) return selected
        return TimelineOperations.activeVisualClipAt(timeline, state.playheadMs)
    }

    private fun resolvePrimarySelected(timeline: TimelineState?, selectedIds: Set<String>): TimelineClip? {
        if (timeline == null || selectedIds.isEmpty()) return null
        val targetId = selectedIds.last()
        return timeline.tracks.flatMap { it.clips }.firstOrNull { it.id == targetId }
    }

    private fun mutateTimeline(status: String?, transform: (TimelineState) -> TimelineState) {
        val current = _uiState.value.timeline ?: return
        val next = transform(current)
        if (next == current) return
        applyTimelineUpdate(next, recordUndo = true, status = status)
    }

    private fun applyTimelineUpdate(
        next: TimelineState,
        recordUndo: Boolean,
        status: String?
    ) {
        val current = _uiState.value.timeline
        if (recordUndo && current != null) {
            undoRedoStack.record(current)
        }
        val playhead = _uiState.value.playheadMs.coerceIn(0L, next.totalDurationMs.coerceAtLeast(0L))
        _uiState.update { state ->
            val allIds = next.tracks.flatMap { it.clips }.map { it.id }.toSet()
            val validSelectedIds = state.selectedClipIds.intersect(allIds)
            state.copy(
                timeline = next,
                playheadMs = playhead,
                activeVisualClip = TimelineOperations.activeVisualClipAt(next, playhead),
                activeOverlayClips = TimelineOperations.activeOverlayVisualClipsAt(next, playhead),
                activeStickerClips = TimelineOperations.activeStickerClipsAt(next, playhead),
                activeTextClips = TimelineOperations.activeTextClipsAt(next, playhead),
                selectedClipIds = validSelectedIds,
                selectedClip = resolvePrimarySelected(next, validSelectedIds),
                canUndo = undoRedoStack.canUndo,
                canRedo = undoRedoStack.canRedo,
                isAutosavePending = true,
                statusMessage = status ?: state.statusMessage
            )
        }
        syncPlayersToPlayhead(playhead, shouldPlay = _uiState.value.isPlaying)
        scheduleAutosave(next)
    }

    private fun scheduleAutosave(timeline: TimelineState) {
        val projectId = _uiState.value.project?.id ?: return
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            if (!prefs.autosaveEnabled) return@launch
            delay(1_200L)
            val encoded = TimelineSerializer.serialize(timeline, json)
            projectRepository.saveTimelineState(
                projectId = projectId,
                timelineJson = encoded,
                durationMs = timeline.totalDurationMs,
                isAutosave = true
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isAutosavePending = false,
                        lastSavedAt = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    private fun preloadThumbnails(timeline: TimelineState) {
        val videoClips = timeline.tracks.flatMap { it.clips }
            .filter { it.mediaKind == MediaKind.VIDEO && !_uiState.value.thumbnails.containsKey(it.id) }
        if (videoClips.isEmpty()) return

        viewModelScope.launch {
            for (clip in videoClips) {
                val bmp = mediaMetadataReader.getCachedThumbnail(clip.mediaUri, clip.trimStartMs * 1000L)
                if (bmp != null) {
                    _uiState.update { state ->
                        state.copy(thumbnails = state.thumbnails + (clip.id to bmp))
                    }
                }
            }
        }
    }

    private fun preloadAudioWaveforms(timeline: TimelineState) {
        val audioCapableClips = timeline.tracks.flatMap { it.clips }
            .filter {
                (it.mediaKind == MediaKind.AUDIO || it.mediaKind == MediaKind.VIDEO) &&
                    !_uiState.value.waveforms.containsKey(it.mediaUri)
            }
        if (audioCapableClips.isEmpty()) return

        viewModelScope.launch {
            for (clip in audioCapableClips.distinctBy { it.mediaUri }) {
                val analysis = audioWaveformExtractor.extractWaveformAndBeats(clip.mediaUri, clip.sourceDurationMs)
                _uiState.update { state ->
                    state.copy(waveforms = state.waveforms + (clip.mediaUri to analysis))
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        playbackTickerJob?.cancel()
        autosaveJob?.cancel()
        voiceOverRecorder.cancelRecording()
        videoAudioFx.release()
        primaryAudioFx.release()
        voiceOverAudioFx.release()
        videoPlayer?.release()
        audioPlayer?.release()
        voiceOverPlayer?.release()
        videoPlayer = null
        audioPlayer = null
        voiceOverPlayer = null
    }
}
