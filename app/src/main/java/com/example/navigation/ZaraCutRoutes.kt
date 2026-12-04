package com.example.navigation

import kotlinx.serialization.Serializable

sealed interface ZaraCutRoute {
    @Serializable
    data object Home : ZaraCutRoute

    @Serializable
    data object NewProject : ZaraCutRoute

    @Serializable
    data class VideoEditor(val projectId: String? = null) : ZaraCutRoute

    @Serializable
    data object AiStudio : ZaraCutRoute

    @Serializable
    data object AiVideoGenerator : ZaraCutRoute

    @Serializable
    data object AudioStudio : ZaraCutRoute

    @Serializable
    data object Templates : ZaraCutRoute

    @Serializable
    data object EffectsLibrary : ZaraCutRoute

    @Serializable
    data object MyProjects : ZaraCutRoute

    @Serializable
    data object BrandKit : ZaraCutRoute

    @Serializable
    data object CloudProjects : ZaraCutRoute

    @Serializable
    data object ProfileSettings : ZaraCutRoute
}
