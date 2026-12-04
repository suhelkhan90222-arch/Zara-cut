package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AspectRatioPreset
import com.example.core.model.ResolutionPreset
import com.example.core.model.StudioPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.studioPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zaracut_studio_prefs"
)

@Singleton
class PreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val CREATOR_NAME = stringPreferencesKey("creator_name")
        val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTOSAVE_ENABLED = booleanPreferencesKey("autosave_enabled")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioPreferencesDataStore.data.map { prefs ->
        StudioPreferences(
            creatorName = prefs[Keys.CREATOR_NAME]?.takeIf { it.isNotBlank() } ?: "Creator",
            defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT_RATIO]
                ?.let { name -> AspectRatioPreset.entries.firstOrNull { it.name == name } }
                ?: AspectRatioPreset.RATIO_9_16,
            defaultResolution = prefs[Keys.DEFAULT_RESOLUTION]
                ?.let { name -> ResolutionPreset.entries.firstOrNull { it.name == name } }
                ?: ResolutionPreset.RES_1080P,
            defaultFrameRate = prefs[Keys.DEFAULT_FPS] ?: 30,
            hapticFeedbackEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            autosaveEnabled = prefs[Keys.AUTOSAVE_ENABLED] ?: true
        )
    }

    suspend fun setCreatorName(name: String) {
        context.studioPreferencesDataStore.edit { it[Keys.CREATOR_NAME] = name.trim().ifEmpty { "Creator" } }
    }

    suspend fun setDefaultAspectRatio(ratio: AspectRatioPreset) {
        context.studioPreferencesDataStore.edit { it[Keys.DEFAULT_ASPECT_RATIO] = ratio.name }
    }

    suspend fun setDefaultResolution(resolution: ResolutionPreset) {
        context.studioPreferencesDataStore.edit { it[Keys.DEFAULT_RESOLUTION] = resolution.name }
    }

    suspend fun setDefaultFrameRate(fps: Int) {
        context.studioPreferencesDataStore.edit { it[Keys.DEFAULT_FPS] = fps }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.studioPreferencesDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAutosaveEnabled(enabled: Boolean) {
        context.studioPreferencesDataStore.edit { it[Keys.AUTOSAVE_ENABLED] = enabled }
    }
}
