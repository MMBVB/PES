package com.pes.app

import androidx.test.platform.app.InstrumentationRegistry
import com.pes.feature.settings.data.DataStoreSettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class SettingsPersistenceTest {
    @Test
    fun digitPreferenceIsPersistedByDataStore() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = DataStoreSettingsRepository(context)

        repository.setPersianDigits(false)
        assertFalse(repository.settings.first().usePersianDigits)

        repository.setPersianDigits(true)
        assertTrue(repository.settings.first().usePersianDigits)
    }
}
