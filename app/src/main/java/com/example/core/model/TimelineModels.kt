package com.example.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackType(val defaultLabel: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    TEXT("Text"),
    STICKER("Stickers"),
    OVERLAY("Overlay"),
    IMAGE("Images"),
    PIP("PIP")
}

@Serializable
enum class MediaKind {
    VIDEO,
    IMAGE,
    AUDIO,
    TEXT,
    STICKER
}

@Serializable
enum class SpeedCurvePreset(val label: String, val averageMultiplier: Float) {
    NONE("Normal", 1.0f),
    MONTAGE("Montage", 1.35f),
    HERO("Hero Moment", 0.85f),
    BULLET("Bullet Time", 0.65f),
    JUMP_CUT("Jump Cut", 1.55f),
    RAMP_IN("Ramp In", 1.15f),
    RAMP_OUT("Ramp Out", 1.15f);

    fun sampleMultipliers(): List<Float> = when (this) {
        NONE -> listOf(1f, 1f, 1f, 1f, 1f)
        MONTAGE -> listOf(0.8f, 1.8f, 2.2f, 1.2f, 0.9f)
        HERO -> listOf(1.4f, 1.0f, 0.35f, 1.0f, 1.4f)
        BULLET -> listOf(1.6f, 0.4f, 0.3f, 0.4f, 1.5f)
        JUMP_CUT -> listOf(1.0f, 2.5f, 1.0f, 2.5f, 1.0f)
        RAMP_IN -> listOf(0.4f, 0.7f, 1.1f, 1.6f, 2.0f)
        RAMP_OUT -> listOf(2.0f, 1.6f, 1.1f, 0.7f, 0.4f)
    }
}

@Serializable
data class SpeedControlPoint(
    val normalizedPosition: Float,
    val speedMultiplier: Float
)

@Serializable
data class TimelineClip(
    val id: String,
    val trackId: String,
    val mediaUri: String,
    val displayName: String,
    val mediaKind: MediaKind,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val timelineStartMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    // M3 non-destructive editing properties (with backward-compatible defaults)
    val speed: Float = 1.0f,
    val speedCurvePreset: SpeedCurvePreset = SpeedCurvePreset.NONE,
    val isReversed: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val scale: Float = 1.0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val isAudioDetached: Boolean = false,
    val volume: Float = 1.0f,
    // M4 non-destructive compositing, effects, text, stickers, transitions & keyframes
    val opacity: Float = 1.0f,
    val blendMode: ClipBlendMode = ClipBlendMode.NORMAL,
    val mask: MaskSpec = MaskSpec(),
    val transitionIn: TransitionSpec = TransitionSpec(),
    val colorGrading: ColorGradingSpec = ColorGradingSpec(),
    val textStyle: TextClipStyle? = null,
    val stickerStyle: StickerClipStyle? = null,
    val keyframes: List<ClipKeyframe> = emptyList(),
    // M5 non-destructive audio studio properties
    val isVoiceOver: Boolean = false,
    val audioFade: AudioFadeSpec = AudioFadeSpec(),
    val audioKeyframes: List<AudioKeyframe> = emptyList(),
    val audioEq: AudioEqSpec = AudioEqSpec(),
    val audioEffects: AudioEffectsSpec = AudioEffectsSpec(),
    val beatTimestampsMs: List<Long> = emptyList()
) {
    val sourceSpanMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)

    val effectiveSpeed: Float
        get() = when {
            mediaKind == MediaKind.IMAGE || mediaKind == MediaKind.TEXT || mediaKind == MediaKind.STICKER || isFreezeFrame -> 1.0f
            speedCurvePreset != SpeedCurvePreset.NONE -> speedCurvePreset.averageMultiplier
            else -> speed.coerceIn(0.25f, 4.0f)
        }

    val durationMs: Long
        get() = if (mediaKind == MediaKind.IMAGE || mediaKind == MediaKind.TEXT || mediaKind == MediaKind.STICKER || isFreezeFrame) {
            sourceSpanMs
        } else {
            (sourceSpanMs / effectiveSpeed).toLong().coerceAtLeast(100L)
        }

    val timelineEndMs: Long
        get() = timelineStartMs + durationMs

    val hasTransformOrCrop: Boolean
        get() = rotationDegrees != 0f ||
            flipHorizontal ||
            flipVertical ||
            scale != 1.0f ||
            offsetX != 0f ||
            offsetY != 0f ||
            cropLeft > 0f ||
            cropTop > 0f ||
            cropRight < 1f ||
            cropBottom < 1f

    fun instantaneousSpeedAt(timelineTimeMs: Long): Float {
        if (mediaKind == MediaKind.IMAGE || mediaKind == MediaKind.TEXT || mediaKind == MediaKind.STICKER || isFreezeFrame) return 1.0f
        if (speedCurvePreset == SpeedCurvePreset.NONE) return speed.coerceIn(0.25f, 4.0f)
        val samples = speedCurvePreset.sampleMultipliers()
        val progress = ((timelineTimeMs - timelineStartMs).toFloat() / durationMs.toFloat())
            .coerceIn(0f, 1f)
        val scaledIndex = progress * (samples.size - 1)
        val low = scaledIndex.toInt().coerceIn(0, samples.lastIndex)
        val high = (low + 1).coerceIn(0, samples.lastIndex)
        val fraction = scaledIndex - low
        return samples[low] + (samples[high] - samples[low]) * fraction
    }

    fun sourcePositionAt(timelineTimeMs: Long): Long {
        val progress = ((timelineTimeMs - timelineStartMs).toFloat() / durationMs.toFloat())
            .coerceIn(0f, 1f)
        val mappedProgress = if (isReversed) 1f - progress else progress
        val span = (trimEndMs - trimStartMs).coerceAtLeast(0L)
        return (trimStartMs + (span * mappedProgress).toLong())
            .coerceIn(trimStartMs, trimEndMs.coerceAtLeast(trimStartMs))
    }

    fun evaluateTransformAt(timelineTimeMs: Long): EvaluatedClipTransform {
        if (keyframes.isEmpty()) {
            return EvaluatedClipTransform(
                scale = scale,
                offsetX = offsetX,
                offsetY = offsetY,
                rotationDegrees = rotationDegrees,
                opacity = opacity.coerceIn(0f, 1f)
            )
        }
        val sorted = keyframes.sortedBy { it.timeOffsetMs }
        val localMs = (timelineTimeMs - timelineStartMs).coerceIn(0L, durationMs)
        if (localMs <= sorted.first().timeOffsetMs) {
            val first = sorted.first()
            return EvaluatedClipTransform(first.scale, first.offsetX, first.offsetY, first.rotationDegrees, first.opacity.coerceIn(0f, 1f))
        }
        if (localMs >= sorted.last().timeOffsetMs) {
            val last = sorted.last()
            return EvaluatedClipTransform(last.scale, last.offsetX, last.offsetY, last.rotationDegrees, last.opacity.coerceIn(0f, 1f))
        }
        val nextIndex = sorted.indexOfFirst { it.timeOffsetMs >= localMs }.coerceAtLeast(1)
        val startKf = sorted[nextIndex - 1]
        val endKf = sorted[nextIndex]
        val span = (endKf.timeOffsetMs - startKf.timeOffsetMs).coerceAtLeast(1L).toFloat()
        val rawT = ((localMs - startKf.timeOffsetMs) / span).coerceIn(0f, 1f)
        val easedT = endKf.easing.transform(rawT)
        fun lerp(a: Float, b: Float) = a + (b - a) * easedT
        return EvaluatedClipTransform(
            scale = lerp(startKf.scale, endKf.scale),
            offsetX = lerp(startKf.offsetX, endKf.offsetX),
            offsetY = lerp(startKf.offsetY, endKf.offsetY),
            rotationDegrees = lerp(startKf.rotationDegrees, endKf.rotationDegrees),
            opacity = lerp(startKf.opacity, endKf.opacity).coerceIn(0f, 1f)
        )
    }

    fun evaluateEffectiveGainAt(
        timelineTimeMs: Long,
        isDuckedByDialogue: Boolean = false,
        duckReduction: Float = 0.65f
    ): Float {
        val localMs = (timelineTimeMs - timelineStartMs).coerceIn(0L, durationMs)
        val baseGain = if (audioKeyframes.isEmpty()) {
            volume.coerceIn(0f, 2f)
        } else {
            val sorted = audioKeyframes.sortedBy { it.timeOffsetMs }
            when {
                localMs <= sorted.first().timeOffsetMs -> sorted.first().volume.coerceIn(0f, 2f)
                localMs >= sorted.last().timeOffsetMs -> sorted.last().volume.coerceIn(0f, 2f)
                else -> {
                    val nextIdx = sorted.indexOfFirst { it.timeOffsetMs >= localMs }.coerceAtLeast(1)
                    val startKf = sorted[nextIdx - 1]
                    val endKf = sorted[nextIdx]
                    val span = (endKf.timeOffsetMs - startKf.timeOffsetMs).coerceAtLeast(1L).toFloat()
                    val t = endKf.easing.transform(((localMs - startKf.timeOffsetMs) / span).coerceIn(0f, 1f))
                    (startKf.volume + (endKf.volume - startKf.volume) * t).coerceIn(0f, 2f)
                }
            }
        }

        val fadeInFactor = if (audioFade.fadeInMs > 0L && localMs < audioFade.fadeInMs) {
            (localMs.toFloat() / audioFade.fadeInMs.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val remainingMs = (durationMs - localMs).coerceAtLeast(0L)
        val fadeOutFactor = if (audioFade.fadeOutMs > 0L && remainingMs < audioFade.fadeOutMs) {
            (remainingMs.toFloat() / audioFade.fadeOutMs.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val normalizeBoost = if (audioEffects.normalizePeak) 1.18f else 1.0f
        val duckMultiplier = if (isDuckedByDialogue && !audioEffects.duckOtherTracksWhenActive) {
            (1f - duckReduction.coerceIn(0.05f, 0.95f))
        } else {
            1f
        }
        return (baseGain * fadeInFactor * fadeOutFactor * normalizeBoost * duckMultiplier).coerceIn(0f, 1.5f)
    }
}

@Serializable
data class TimelineTrack(
    val id: String,
    val name: String,
    val type: TrackType,
    val orderIndex: Int,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val isMuted: Boolean = false,
    val clips: List<TimelineClip> = emptyList()
)

@Serializable
data class TimelineState(
    val schemaVersion: Int = 2,
    val projectId: String,
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
    val resolution: ResolutionPreset = ResolutionPreset.RES_1080P,
    val frameRate: Int = 30,
    val isMagnetic: Boolean = true,
    val isSnapEnabled: Boolean = true,
    val zoomScale: Float = 1.0f,
    val tracks: List<TimelineTrack> = emptyList(),
    val customColorPresets: List<SavedColorPreset> = emptyList()
) {
    val totalDurationMs: Long
        get() = tracks.flatMap { it.clips }.maxOfOrNull { it.timelineEndMs } ?: 0L

    companion object {
        fun defaultForProject(project: VideoProject): TimelineState = TimelineState(
            projectId = project.id,
            aspectRatio = project.aspectRatio,
            resolution = project.resolution,
            frameRate = project.frameRate,
            tracks = listOf(
                TimelineTrack(
                    id = "track_v1",
                    name = "V1 Main Video",
                    type = TrackType.VIDEO,
                    orderIndex = 0
                ),
                TimelineTrack(
                    id = "track_o1",
                    name = "O1 Overlay / PIP",
                    type = TrackType.OVERLAY,
                    orderIndex = 1
                ),
                TimelineTrack(
                    id = "track_t1",
                    name = "T1 Text & Captions",
                    type = TrackType.TEXT,
                    orderIndex = 2
                ),
                TimelineTrack(
                    id = "track_a1",
                    name = "A1 Audio",
                    type = TrackType.AUDIO,
                    orderIndex = 3
                )
            )
        )
    }
}
