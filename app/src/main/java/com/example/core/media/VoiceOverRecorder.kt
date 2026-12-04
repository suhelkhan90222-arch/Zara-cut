package com.example.core.media

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import com.example.core.model.MediaKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class VoiceOverRecorderState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val liveAmplitude: Float = 0f,
    val recentLevels: List<Float> = emptyList(),
    val errorMessage: String? = null
)

@Singleton
class VoiceOverRecorder @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _state = MutableStateFlow(VoiceOverRecorderState())
    val state: StateFlow<VoiceOverRecorderState> = _state.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L
    private var meterJob: Job? = null

    fun startRecording(scope: CoroutineScope): Result<Unit> = runCatching {
        if (_state.value.isRecording) return@runCatching
        val dir = File(context.filesDir, "voiceovers").apply { mkdirs() }
        val file = File(dir, "vo_${UUID.randomUUID().toString().take(8)}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mediaRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44_100)
            setAudioEncodingBitRate(128_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }

        recorder = mediaRecorder
        outputFile = file
        startTimeMs = System.currentTimeMillis()
        _state.value = VoiceOverRecorderState(isRecording = true)

        meterJob?.cancel()
        meterJob = scope.launch(Dispatchers.Main.immediate) {
            val history = ArrayDeque<Float>(40)
            while (isActive && _state.value.isRecording) {
                val amp = runCatching {
                    ((recorder?.maxAmplitude ?: 0) / 32_767f).coerceIn(0f, 1f)
                }.getOrDefault(0f)
                if (history.size >= 40) history.removeFirst()
                history.addLast(amp.coerceAtLeast(0.05f))
                _state.value = _state.value.copy(
                    elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L),
                    liveAmplitude = amp,
                    recentLevels = history.toList()
                )
                delay(70L)
            }
        }
    }.onFailure { err ->
        cleanupInternal()
        _state.value = VoiceOverRecorderState(
            isRecording = false,
            errorMessage = err.localizedMessage ?: "Microphone unavailable."
        )
    }

    fun stopRecording(): ExtractedMediaInfo? {
        val currentFile = outputFile
        val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(500L)
        meterJob?.cancel()
        meterJob = null

        val stoppedCleanly = runCatching {
            recorder?.stop()
        }.isSuccess
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
        _state.value = VoiceOverRecorderState(isRecording = false)

        if (!stoppedCleanly || currentFile == null || !currentFile.exists() || currentFile.length() == 0L) {
            runCatching { currentFile?.delete() }
            return null
        }

        return ExtractedMediaInfo(
            uriString = Uri.fromFile(currentFile).toString(),
            displayName = "Voice-Over (${(elapsed / 1000f).let { String.format("%.1fs", it) }})",
            mediaKind = MediaKind.AUDIO,
            durationMs = elapsed,
            width = 0,
            height = 0
        )
    }

    fun cancelRecording() {
        val file = outputFile
        meterJob?.cancel()
        meterJob = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
        runCatching { file?.delete() }
        _state.value = VoiceOverRecorderState(isRecording = false)
    }

    private fun cleanupInternal() {
        meterJob?.cancel()
        meterJob = null
        runCatching { recorder?.release() }
        recorder = null
        runCatching { outputFile?.delete() }
        outputFile = null
    }
}
