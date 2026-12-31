package com.pes.feature.settings.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pesSettingsDataStore by preferencesDataStore(name = "pes_settings")

class DataStoreSettingsRepository(context: Context) : SettingsRepository {
    private val dataStore = context.applicationContext.pesSettingsDataStore

    override val settings: Flow<UserSettings> = dataStore.data.map { preferences ->
        UserSettings(usePersianDigits = preferences[USE_PERSIAN_DIGITS] ?: true)
    }

    override suspend fun setPersianDigits(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[USE_PERSIAN_DIGITS] = enabled }
    }

    private companion object {
        val USE_PERSIAN_DIGITS = booleanPreferencesKey("use_persian_digits")
    }
}
