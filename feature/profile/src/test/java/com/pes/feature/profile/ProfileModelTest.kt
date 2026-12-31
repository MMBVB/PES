package com.pes.feature.profile

import com.pes.feature.profile.data.UserProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileModelTest {
    @Test fun profileCompletenessRequiresDisplayName() {
        assertFalse(UserProfile().isComplete)
        assertTrue(UserProfile(displayName = "سارا").isComplete)
    }
}
