package com.example.core.media

import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import com.example.core.model.AudioEffectsSpec
import com.example.core.model.AudioEqSpec
import com.example.core.model.AudioReverbPreset
import kotlin.math.roundToInt

class AndroidAudioEffectsController {

    private var attachedSessionId: Int = -1
    private var equalizer: Equalizer? = null
    private var presetReverb: PresetReverb? = null

    fun applyForSession(
        audioSessionId: Int,
        eqSpec: AudioEqSpec,
        effectsSpec: AudioEffectsSpec
    ) {
        if (audioSessionId <= 0) return
        if (attachedSessionId != audioSessionId) {
            release()
            attachedSessionId = audioSessionId
            runCatching {
                equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
            }
            runCatching {
                presetReverb = PresetReverb(0, audioSessionId).apply { enabled = false }
            }
        }

        applyEqualizer(eqSpec, effectsSpec.noiseReductionStrength)
        applyReverb(effectsSpec.reverbPreset, effectsSpec.reverbWetMix)
    }

    private fun applyEqualizer(eqSpec: AudioEqSpec, noiseReductionStrength: Float) {
        val eq = equalizer ?: return
        runCatching {
            val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val desiredDb = eqSpec.bandsList()

            val shouldEnable = !eqSpec.isDefault || noiseReductionStrength > 0.02f
            eq.enabled = shouldEnable
            if (!shouldEnable) return

            for (bandIdx in 0 until numBands) {
                val mappedIdx = ((bandIdx.toFloat() / maxOf(1, numBands - 1)) * (desiredDb.size - 1))
                    .roundToInt()
                    .coerceIn(0, desiredDb.lastIndex)
                var gainDb = desiredDb[mappedIdx]
                // Mild rumble high-pass + hiss de-ess attenuation when noise reduction is enabled
                if (noiseReductionStrength > 0.02f) {
                    if (bandIdx == 0) gainDb -= noiseReductionStrength * 6f
                    if (bandIdx == numBands - 1) gainDb -= noiseReductionStrength * 4.5f
                }
                val targetMb = (gainDb * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(bandIdx.toShort(), targetMb)
            }
        }
    }

    private fun applyReverb(preset: AudioReverbPreset, wetMix: Float) {
        val reverb = presetReverb ?: return
        runCatching {
            val mappedPreset = when (preset) {
                AudioReverbPreset.NONE -> PresetReverb.PRESET_NONE
                AudioReverbPreset.SMALL_ROOM -> PresetReverb.PRESET_SMALLROOM
                AudioReverbPreset.STUDIO_HALL -> PresetReverb.PRESET_MEDIUMHALL
                AudioReverbPreset.CONCERT_ARENA -> PresetReverb.PRESET_LARGEHALL
                AudioReverbPreset.SLAPBACK_ECHO -> PresetReverb.PRESET_PLATE
                AudioReverbPreset.CINEMA_AMBIENCE -> PresetReverb.PRESET_LARGEROOM
            }
            val active = preset != AudioReverbPreset.NONE && wetMix > 0.02f
            reverb.preset = mappedPreset
            reverb.enabled = active
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        presetReverb = null
        attachedSessionId = -1
    }
}
