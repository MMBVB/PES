package com.pes.feature.profile.data

import kotlinx.coroutines.flow.Flow
import java.time.Instant

data class UserProfile(
    val displayName: String = "",
    val about: String = "",
    val createdAt: Instant? = null
) {
    val isComplete: Boolean get() = displayName.isNotBlank()
}

interface ProfileRepository {
    val profile: Flow<UserProfile>
    suspend fun save(displayName: String, about: String)
}
