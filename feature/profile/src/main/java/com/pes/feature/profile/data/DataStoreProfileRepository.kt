package com.pes.feature.profile.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

private val Context.pesProfileDataStore by preferencesDataStore(name = "pes_profile")

class DataStoreProfileRepository(context: Context) : ProfileRepository {
    private val dataStore = context.applicationContext.pesProfileDataStore

    override val profile: Flow<UserProfile> = dataStore.data.map { preferences ->
        UserProfile(
            displayName = preferences[DISPLAY_NAME].orEmpty(),
            about = preferences[ABOUT].orEmpty(),
            createdAt = preferences[CREATED_AT]?.let(Instant::ofEpochMilli)
        )
    }

    override suspend fun save(displayName: String, about: String) {
        dataStore.edit { preferences ->
            if (preferences[CREATED_AT] == null) {
                preferences[CREATED_AT] = System.currentTimeMillis()
            }
            preferences[DISPLAY_NAME] = displayName
            preferences[ABOUT] = about
        }
    }

    private companion object {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val ABOUT = stringPreferencesKey("about")
        val CREATED_AT = longPreferencesKey("created_at")
    }
}
