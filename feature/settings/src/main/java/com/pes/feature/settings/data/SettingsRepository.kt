package com.pes.feature.settings.data

import kotlinx.coroutines.flow.Flow

data class UserSettings(val usePersianDigits: Boolean = true)

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun setPersianDigits(enabled: Boolean)
}
