package com.example.data.repository

import com.example.core.model.AspectRatioPreset
import com.example.core.model.ResolutionPreset
import com.example.core.model.StudioPreferences
import com.example.data.local.PreferencesDataStore
import com.example.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalPreferencesRepository @Inject constructor(
    private val dataStore: PreferencesDataStore
) : PreferencesRepository {
    override val preferences: Flow<StudioPreferences> = dataStore.preferencesFlow

    override suspend fun updateCreatorName(name: String) = dataStore.setCreatorName(name)

    override suspend fun updateDefaultAspectRatio(ratio: AspectRatioPreset) =
        dataStore.setDefaultAspectRatio(ratio)

    override suspend fun updateDefaultResolution(resolution: ResolutionPreset) =
        dataStore.setDefaultResolution(resolution)

    override suspend fun updateDefaultFrameRate(fps: Int) = dataStore.setDefaultFrameRate(fps)

    override suspend fun updateHapticFeedback(enabled: Boolean) =
        dataStore.setHapticFeedback(enabled)

    override suspend fun updateAutosaveEnabled(enabled: Boolean) =
        dataStore.setAutosaveEnabled(enabled)
}
