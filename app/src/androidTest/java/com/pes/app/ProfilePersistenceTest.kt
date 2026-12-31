package com.pes.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pes.feature.profile.data.DataStoreProfileRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfilePersistenceTest {
    @Test fun profileIsPersistedLocally() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = DataStoreProfileRepository(context)
        repository.save("آرمان", "یادگیری و رشد")
        val profile = repository.profile.first()
        assertEquals("آرمان", profile.displayName)
        assertEquals("یادگیری و رشد", profile.about)
        check(profile.createdAt != null)
    }
}
