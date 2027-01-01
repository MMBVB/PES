package com.pes.core.memory

import java.util.UUID

enum class MemoryStatus { CANDIDATE, CONFIRMED, EXPIRED, DISPUTED }
enum class MemoryCategory { GOAL, PREFERENCE, DECISION, PROJECT, EXPERIENCE, HELPFUL_STRATEGY }
enum class MemorySensitivity { NON_SENSITIVE, SENSITIVE }
enum class MemoryUsageScope { CHAT_CONTEXT, PERSONALIZATION, SEARCH_ONLY }
enum class MemoryRetention { UNTIL_DELETED, ONE_YEAR, SIX_MONTHS }

data class MemoryItem(
    val id: String = UUID.randomUUID().toString(),
    val category: MemoryCategory,
    val content: String,
    val status: MemoryStatus = MemoryStatus.CANDIDATE,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val lastConfirmedAtEpochMs: Long? = null,
    val sourceConversationId: String,
    val sourceMessageIds: List<String>,
    val confidence: Double,
    val sensitivity: MemorySensitivity = MemorySensitivity.NON_SENSITIVE,
    val usageScope: MemoryUsageScope = MemoryUsageScope.CHAT_CONTEXT,
    val retention: MemoryRetention = MemoryRetention.UNTIL_DELETED,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    init {
        require(id.isNotBlank())
        require(content.isNotBlank() && content.length <= 500)
        require(sourceConversationId.isNotBlank())
        require(sourceMessageIds.isNotEmpty() && sourceMessageIds.size <= 8)
        require(sourceMessageIds.all(String::isNotBlank))
        require(confidence in 0.0..1.0)
        require(sensitivity == MemorySensitivity.NON_SENSITIVE) {
            "Sensitive memories are excluded by default in P4."
        }
    }

    fun approve(now: Long = System.currentTimeMillis()): MemoryItem {
        require(status == MemoryStatus.CANDIDATE) { "Only a candidate can be approved." }
        return copy(status = MemoryStatus.CONFIRMED, lastConfirmedAtEpochMs = now, updatedAtEpochMs = now)
    }

    fun revise(newContent: String, now: Long = System.currentTimeMillis()): MemoryItem {
        require(status == MemoryStatus.CONFIRMED) { "Only confirmed memories can be edited." }
        require(newContent.isNotBlank() && newContent.length <= 500)
        return copy(content = newContent.trim(), updatedAtEpochMs = now)
    }
}
