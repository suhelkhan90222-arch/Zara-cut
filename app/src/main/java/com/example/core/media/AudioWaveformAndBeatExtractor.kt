package com.example.core.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.LruCache
import com.example.core.model.WaveformAnalysis
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

interface AudioWaveformExtractor {
    suspend fun extractWaveformAndBeats(uriString: String, sourceDurationMs: Long): WaveformAnalysis
    fun getCached(uriString: String): WaveformAnalysis?
}

@Singleton
class AndroidAudioWaveformExtractor @Inject constructor(
    @ApplicationContext private val context: Context
) : AudioWaveformExtractor {

    private val cache = object : LruCache<String, WaveformAnalysis>(32) {}

    override fun getCached(uriString: String): WaveformAnalysis? = cache.get(uriString)

    override suspend fun extractWaveformAndBeats(
        uriString: String,
        sourceDurationMs: Long
    ): WaveformAnalysis = withContext(Dispatchers.IO) {
        cache.get(uriString)?.let { return@withContext it }

        val decoded = decodePcmEnergyFrames(uriString, sourceDurationMs)
        cache.put(uriString, decoded)
        decoded
    }

    private fun decodePcmEnergyFrames(uriString: String, fallbackDurationMs: Long): WaveformAnalysis {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, Uri.parse(uriString), null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex == -1 || audioFormat == null) {
                return WaveformAnalysis(
                    peaks = emptyList(),
                    beatTimestampsMs = emptyList(),
                    estimatedBpm = 0,
                    hasAudioTrack = false
                )
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                fallbackDurationMs * 1000L
            }
            val durationMs = (durationUs / 1000L).coerceAtLeast(fallbackDurationMs).coerceAtLeast(200L)

            val decoder = MediaCodec.createDecoderByType(mime).also { codec = it }
            decoder.configure(audioFormat, null, null, 0)
            decoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var isEosInput = false
            var isEosOutput = false
            // Cap decoded analysis window to ~120 seconds of source audio for snappy memory-safe decoding
            val maxAnalyzeUs = minOf(durationUs.coerceAtLeast(1_000_000L), 120_000_000L)
            val stepUs = if (durationUs > maxAnalyzeUs) durationUs / 96L else 0L

            val energyFrames = mutableListOf<Pair<Long, Float>>()
            var decodedFramesCount = 0

            while (!isEosOutput && decodedFramesCount < 6_000) {
                if (!isEosInput) {
                    val inIdx = decoder.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                isEosInput = true
                            } else {
                                val ptsUs = extractor.sampleTime
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                                if (stepUs > 250_000L && ptsUs + stepUs < durationUs) {
                                    extractor.seekTo(ptsUs + stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                                } else {
                                    extractor.advance()
                                }
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(bufferInfo, 5_000L)
                if (outIdx >= 0) {
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        isEosOutput = true
                    }
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size >= 2) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val count = shortBuf.remaining()
                        if (count > 0) {
                            var sumSq = 0.0
                            val stride = max(1, count / 128)
                            var sampled = 0
                            var i = 0
                            while (i < count) {
                                val norm = shortBuf.get(i).toFloat() / 32768f
                                sumSq += (norm * norm)
                                sampled++
                                i += stride
                            }
                            val rms = if (sampled > 0) sqrt(sumSq / sampled).toFloat().coerceIn(0f, 1f) else 0f
                            val tsMs = (bufferInfo.presentationTimeUs / 1000L).coerceIn(0L, durationMs)
                            energyFrames.add(tsMs to rms)
                            decodedFramesCount++
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && isEosInput) {
                    decodedFramesCount++
                }
            }

            if (energyFrames.isEmpty()) {
                return WaveformAnalysis(
                    peaks = emptyList(),
                    beatTimestampsMs = emptyList(),
                    estimatedBpm = 0,
                    hasAudioTrack = false
                )
            }
            return WaveformAndBeatAnalyzer.analyzeEnergyFrames(energyFrames, durationMs)
        } catch (_: Exception) {
            return WaveformAnalysis(
                peaks = emptyList(),
                beatTimestampsMs = emptyList(),
                estimatedBpm = 0,
                hasAudioTrack = false
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}

object WaveformAndBeatAnalyzer {

    fun analyzeEnergyFrames(
        energyFrames: List<Pair<Long, Float>>,
        durationMs: Long,
        targetBuckets: Int = 96
    ): WaveformAnalysis {
        if (energyFrames.isEmpty() || durationMs <= 0L) {
            return WaveformAnalysis(emptyList(), emptyList(), 0, hasAudioTrack = false)
        }
        val bucketCount = targetBuckets.coerceIn(16, 160)
        val bucketPeaks = FloatArray(bucketCount)
        for ((tsMs, rms) in energyFrames) {
            val idx = ((tsMs.toFloat() / durationMs.toFloat()) * (bucketCount - 1))
                .roundToInt()
                .coerceIn(0, bucketCount - 1)
            if (rms > bucketPeaks[idx]) {
                bucketPeaks[idx] = rms
            }
        }
        val maxPeak = bucketPeaks.maxOrNull()?.coerceAtLeast(0.05f) ?: 1f
        val normalizedPeaks = bucketPeaks.map { (it / maxPeak).coerceIn(0.04f, 1f) }

        // Detect energy-flux beat onsets directly from decoded frames
        val sortedFrames = energyFrames.sortedBy { it.first }
        val beats = mutableListOf<Long>()
        val windowSize = 6
        var lastBeatMs = -500L
        for (i in sortedFrames.indices) {
            val (tsMs, energy) = sortedFrames[i]
            val startIdx = max(0, i - windowSize)
            val localSlice = sortedFrames.subList(startIdx, i + 1)
            val localMean = localSlice.map { it.second }.average().toFloat()
            val prevEnergy = if (i > 0) sortedFrames[i - 1].second else 0f
            val onsetFlux = energy - prevEnergy
            val isPeak = energy > localMean * 1.32f && energy > 0.16f && onsetFlux > 0.04f
            if (isPeak && tsMs - lastBeatMs >= 280L) {
                beats.add(tsMs)
                lastBeatMs = tsMs
            }
        }

        val estimatedBpm = if (beats.size >= 2) {
            val intervals = beats.zipWithNext { a, b -> b - a }.filter { it in 280L..1_500L }
            if (intervals.isNotEmpty()) {
                val avgIntervalMs = intervals.average()
                (60_000.0 / avgIntervalMs).roundToInt().coerceIn(45, 220)
            } else {
                0
            }
        } else {
            0
        }

        return WaveformAnalysis(
            peaks = normalizedPeaks,
            beatTimestampsMs = beats,
            estimatedBpm = estimatedBpm,
            hasAudioTrack = true
        )
    }
}
