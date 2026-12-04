package com.example.core.media

import com.example.core.model.VideoProject

/**
 * Engine interface boundaries prepared in M1 so M2-M9 implementations plug cleanly
 * into the domain layer without rewriting project management or navigation.
 */
interface VideoTimelineEngine {
    val engineStatus: String
    suspend fun loadProject(project: VideoProject): Result<Unit>
}

interface ExportEngine {
    val supportedCodecs: List<String>
}

interface AiProviderGateway {
    val providerName: String
    val isConfigured: Boolean
}

class StagedMediaEnginePlaceholder : VideoTimelineEngine {
    override val engineStatus: String = "Media3 ExoPlayer & multi-track timeline scheduled for M2"

    override suspend fun loadProject(project: VideoProject): Result<Unit> = Result.success(Unit)
}
