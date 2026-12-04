package com.example.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class AudioFadeSpec(
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L
)

@Serializable
data class AudioKeyframe(
    val id: String = "akf_${UUID.randomUUID().toString().take(8)}",
    val timeOffsetMs: Long,
    val volume: Float = 1.0f, // 0f..2f
    val easing: EasingCurve = EasingCurve.LINEAR
)

@Serializable
enum class AudioEqPreset(val label: String, val bandsDb: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    VOICE_CLARITY("Voice Clarity", listOf(-4f, -1f, 3f, 5f, 2f)),
    BASS_BOOST("Bass Boost", listOf(7f, 4f, 0f, 0f, 1f)),
    TREBLE_CRISP("Treble Crisp", listOf(-1f, 0f, 1f, 5f, 7f)),
    PODCAST_WARM("Podcast Warm", listOf(3f, 2f, 1f, 4f, -1f)),
    CINEMA_SUB("Cinema Sub", listOf(6f, 2f, -1f, 2f, 3f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f))
}

@Serializable
data class AudioEqSpec(
    val preset: AudioEqPreset = AudioEqPreset.FLAT,
    val band60HzDb: Float = 0f,
    val band230HzDb: Float = 0f,
    val band910HzDb: Float = 0f,
    val band3600HzDb: Float = 0f,
    val band14000HzDb: Float = 0f
) {
    val isDefault: Boolean
        get() = preset == AudioEqPreset.FLAT &&
            band60HzDb == 0f &&
            band230HzDb == 0f &&
            band910HzDb == 0f &&
            band3600HzDb == 0f &&
            band14000HzDb == 0f

    fun bandsList(): List<Float> = listOf(
        band60HzDb.coerceIn(-12f, 12f),
        band230HzDb.coerceIn(-12f, 12f),
        band910HzDb.coerceIn(-12f, 12f),
        band3600HzDb.coerceIn(-12f, 12f),
        band14000HzDb.coerceIn(-12f, 12f)
    )

    companion object {
        fun fromPreset(preset: AudioEqPreset): AudioEqSpec {
            val b = preset.bandsDb
            return AudioEqSpec(
                preset = preset,
                band60HzDb = b.getOrElse(0) { 0f },
                band230HzDb = b.getOrElse(1) { 0f },
                band910HzDb = b.getOrElse(2) { 0f },
                band3600HzDb = b.getOrElse(3) { 0f },
                band14000HzDb = b.getOrElse(4) { 0f }
            )
        }
    }
}

@Serializable
enum class AudioReverbPreset(val label: String) {
    NONE("Dry / None"),
    SMALL_ROOM("Small Room"),
    STUDIO_HALL("Studio Hall"),
    CONCERT_ARENA("Arena"),
    SLAPBACK_ECHO("Slapback Echo"),
    CINEMA_AMBIENCE("Cinema Ambience")
}

@Serializable
data class AudioEffectsSpec(
    val noiseReductionStrength: Float = 0f, // 0f..1f
    val reverbPreset: AudioReverbPreset = AudioReverbPreset.NONE,
    val reverbWetMix: Float = 0f,           // 0f..1f
    val echoDelayMs: Long = 0L,             // 0..600ms
    val echoFeedback: Float = 0f,           // 0f..0.75f
    val duckOtherTracksWhenActive: Boolean = false,
    val duckAmount: Float = 0.65f,          // 0.1f..0.9f reduction
    val normalizePeak: Boolean = false
) {
    val hasEffects: Boolean
        get() = noiseReductionStrength > 0.01f ||
            reverbPreset != AudioReverbPreset.NONE ||
            echoDelayMs > 0L ||
            duckOtherTracksWhenActive ||
            normalizePeak
}

data class WaveformAnalysis(
    val peaks: List<Float>,
    val beatTimestampsMs: List<Long>,
    val estimatedBpm: Int,
    val hasAudioTrack: Boolean
)
