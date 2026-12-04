package com.example.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class AspectRatioPreset(
    val label: String,
    val platformHint: String,
    val widthRatio: Int,
    val heightRatio: Int
) {
    RATIO_9_16("9:16", "Reels / Shorts", 9, 16),
    RATIO_16_9("16:9", "YouTube / Cinema", 16, 9),
    RATIO_1_1("1:1", "Square Social", 1, 1),
    RATIO_4_5("4:5", "Portrait Feed", 4, 5)
}

@Serializable
enum class ResolutionPreset(
    val label: String,
    val shortEdgePx: Int
) {
    RES_720P("720p HD", 720),
    RES_1080P("1080p FHD", 1080),
    RES_1440P("1440p 2K", 1440)
}

enum class FrameRatePreset(val fps: Int, val label: String) {
    FPS_24(24, "24 FPS Cinema"),
    FPS_25(25, "25 FPS PAL"),
    FPS_30(30, "30 FPS Standard"),
    FPS_50(50, "50 FPS Smooth"),
    FPS_60(60, "60 FPS Pro")
}

enum class ProjectSortOrder(val label: String) {
    LAST_EDITED("Last Edited"),
    NAME_ASC("Name A–Z"),
    DURATION_DESC("Duration")
}

@Serializable
data class TimelineManifest(
    val schemaVersion: Int = 1,
    val projectId: String,
    val aspectRatio: AspectRatioPreset,
    val resolution: ResolutionPreset,
    val frameRate: Int,
    val trackCount: Int = 2
)

@Serializable
data class PortableProjectFile(
    val formatVersion: Int = 1,
    val title: String,
    val aspectRatio: AspectRatioPreset,
    val resolution: ResolutionPreset,
    val frameRate: Int,
    val durationMs: Long,
    val timelineManifestJson: String
)

data class VideoProject(
    val id: String,
    val title: String,
    val aspectRatio: AspectRatioPreset,
    val resolution: ResolutionPreset,
    val frameRate: Int,
    val durationMs: Long,
    val thumbnailPath: String?,
    val timelineManifestJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val hasPendingRecovery: Boolean,
    val isCloudSynced: Boolean
)

data class ProjectVersion(
    val id: String,
    val projectId: String,
    val label: String,
    val snapshotJson: String,
    val createdAt: Long
)

data class StudioPreferences(
    val creatorName: String = "Creator",
    val defaultAspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
    val defaultResolution: ResolutionPreset = ResolutionPreset.RES_1080P,
    val defaultFrameRate: Int = 30,
    val hapticFeedbackEnabled: Boolean = true,
    val autosaveEnabled: Boolean = true
)

enum class StudioModule(
    val routeKey: String,
    val title: String,
    val subtitle: String,
    val milestoneTag: String,
    val isReadyInM1: Boolean
) {
    HOME("home", "Home", "Studio overview and recent timelines", "M1 Active", true),
    NEW_PROJECT("new_project", "New Project", "Configure canvas, FPS, and resolution", "M1 Active", true),
    VIDEO_EDITOR("video_editor", "Video Editor", "Multi-track timeline and Media3 preview", "M2 Active", true),
    AI_STUDIO("ai_studio", "AI Studio", "AI assistant, scripts, captions, and translation", "M7", false),
    AI_VIDEO_GENERATOR("ai_video_generator", "AI Video Generator", "Script-to-video and visual generation", "M9", false),
    AUDIO_STUDIO("audio_studio", "Audio Studio", "Waveforms, EQ, ducking, beats & voice-over", "M5 Active", true),
    TEMPLATES("templates", "Templates", "Reels, Shorts, and cinematic presets", "M10", false),
    EFFECTS_LIBRARY("effects_library", "Effects Library", "Transitions, LUTs, color grading, and stickers", "M4 Active", true),
    MY_PROJECTS("my_projects", "My Projects", "Search, organize, recover, and back up timelines", "M1 Active", true),
    BRAND_KIT("brand_kit", "Brand Kit", "Logos, brand colors, watermarks, and fonts", "M10", false),
    CLOUD_PROJECTS("cloud_projects", "Cloud Projects", "Firebase sync, backup, and AI credits", "M11", false),
    PROFILE_SETTINGS("profile_settings", "Profile & Settings", "Studio defaults, storage, and milestones", "M1 Active", true)
}
