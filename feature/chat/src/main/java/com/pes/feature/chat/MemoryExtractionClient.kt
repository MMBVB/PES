package com.pes.feature.chat

import com.pes.core.memory.MemoryCategory
import com.pes.core.memory.MemoryItem
import com.pes.core.memory.MemoryStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets
import java.time.Instant

fun interface MemoryCandidateExtractor {
    suspend fun extract(conversationId: String, sourceMessageIds: List<String>): Result<List<MemoryItem>>
}

/** Explicit, authenticated extraction request. Returned items are still candidates. */
class HttpMemoryCandidateExtractor(
    private val baseUrl: String,
    private val tokenProvider: SessionTokenProvider,
    private val allowLocalHttp: Boolean = false
) : MemoryCandidateExtractor {
    override suspend fun extract(
        conversationId: String,
        sourceMessageIds: List<String>
    ): Result<List<MemoryItem>> = runCatching {
        require(conversationId.isNotBlank())
        require(sourceMessageIds.size <= 100 && sourceMessageIds.distinct().size == sourceMessageIds.size)
        val token = tokenProvider.getAccessToken()?.takeIf(String::isNotBlank)
            ?: error("authentication_not_configured")
        val base = URI(baseUrl.trim().trimEnd('/'))
        val secure = base.scheme.equals("https", true)
        val local = allowLocalHttp && base.scheme.equals("http", true) &&
            (base.host.equals("localhost", true) || base.host == "10.0.2.2")
        require((secure || local) && !base.host.isNullOrBlank()) { "secure_backend_url_required" }
        val target = base.resolve("/v1/memory/candidates")
        require(target.scheme == base.scheme && target.host == base.host && target.port == base.port) {
            "unsafe_backend_target"
        }
        withContext(Dispatchers.IO) {
            val connection = target.toURL().openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.requestMethod = "POST"
                connection.connectTimeout = 10_000
                connection.readTimeout = 45_000
                connection.doOutput = true
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("Accept", "application/json")
                val payload = JSONObject()
                    .put("conversation_id", conversationId)
                    .put("source_message_ids", JSONArray(sourceMessageIds))
                    .toString()
                connection.outputStream.use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
                val status = connection.responseCode
                if (status !in 200..299) error("memory_extraction_http_$status")
                val root = JSONObject(connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() })
                check(root.optBoolean("requires_user_approval") && !root.optBoolean("stored")) {
                    "memory_extraction_contract_invalid"
                }
                val array = root.optJSONArray("candidates") ?: JSONArray()
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val sensitivity = item.optString("sensitivity")
                    if (sensitivity != "non_sensitive") return@mapNotNull null
                    val category = when (item.optString("category")) {
                        "goal" -> MemoryCategory.GOAL
                        "preference" -> MemoryCategory.PREFERENCE
                        "decision" -> MemoryCategory.DECISION
                        "project" -> MemoryCategory.PROJECT
                        "experience" -> MemoryCategory.EXPERIENCE
                        "helpful_strategy" -> MemoryCategory.HELPFUL_STRATEGY
                        else -> return@mapNotNull null
                    }
                    val sources = item.optJSONArray("source_message_ids") ?: return@mapNotNull null
                    val sourceIds = (0 until sources.length()).mapNotNull { sourceIndex ->
                        sources.optString(sourceIndex).takeIf(String::isNotBlank)
                    }.distinct()
                    if (sourceIds.isEmpty() || sourceIds.size > 8) return@mapNotNull null
                    if (sourceMessageIds.isNotEmpty() && sourceIds.any { it !in sourceMessageIds }) {
                        return@mapNotNull null
                    }
                    val content = item.optString("content").trim()
                    if (content.length !in 3..500) return@mapNotNull null
                    val confidence = item.optDouble("confidence", 0.5)
                        .takeIf { it.isFinite() && it in 0.0..1.0 } ?: return@mapNotNull null
                    val createdAt = runCatching { Instant.parse(item.optString("created_at")).toEpochMilli() }
                        .getOrDefault(System.currentTimeMillis())
                    MemoryItem(
                        id = item.optString("id").takeIf(String::isNotBlank)
                            ?: java.util.UUID.randomUUID().toString(),
                        category = category,
                        content = content,
                        status = MemoryStatus.CANDIDATE,
                        createdAtEpochMs = createdAt,
                        sourceConversationId = conversationId,
                        sourceMessageIds = sourceIds,
                        confidence = confidence
                    )
                }
            } finally {
                connection.disconnect()
            }
        }
    }.onFailure { failure ->
        if (failure is CancellationException) throw failure
    }
}
