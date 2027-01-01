package com.pes.feature.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicReference

/** Supplies a short-lived access token issued by a configured OIDC provider. */
fun interface SessionTokenProvider { suspend fun getAccessToken(): String? }

sealed interface ChatBackendEvent {
    data class Started(val conversationId: String) : ChatBackendEvent
    data class Delta(val text: String) : ChatBackendEvent
    data class Completed(val conversationId: String, val model: String, val inputTokens: Int? = null, val outputTokens: Int? = null, val costUsdEstimate: Double? = null) : ChatBackendEvent
    data class Failed(val code: String, val httpStatus: Int? = null) : ChatBackendEvent
}

data class BackendMessage(val id: String, val role: String, val content: String, val createdAt: String, val provider: String? = null, val model: String? = null, val inputTokens: Int? = null, val outputTokens: Int? = null, val costUsdEstimate: Double? = null, val clientMessageId: String? = null)
interface ChatBackendClient {
    fun stream(message: String, conversationId: String?, mode: String = "companion", clientMessageId: String? = null, memoryContext: List<String> = emptyList()): Flow<ChatBackendEvent>
    suspend fun history(conversationId: String): Result<List<BackendMessage>>
    suspend fun deleteConversation(conversationId: String): Result<Unit>
}

@OptIn(ExperimentalCoroutinesApi::class)
class HttpChatBackendClient(
    private val baseUrl: String,
    private val tokenProvider: SessionTokenProvider,
    private val allowLocalHttp: Boolean = false,
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 60_000
) : ChatBackendClient {
    private fun validatedBase(): URI {
        val uri = URI(baseUrl.trim().trimEnd('/'))
        val secure = uri.scheme.equals("https", true)
        val localDevelopment = allowLocalHttp && uri.scheme.equals("http", true) && (uri.host.equals("localhost", true) || uri.host == "10.0.2.2")
        require((secure || localDevelopment) && !uri.host.isNullOrBlank()) { "secure_backend_url_required" }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) { "invalid_backend_url" }
        return uri
    }

    private suspend fun authorizedConnection(path: String, method: String): HttpURLConnection {
        val token = tokenProvider.getAccessToken()?.takeIf { it.isNotBlank() } ?: error("authentication_not_configured")
        val target = validatedBase().resolve(path)
        val base = validatedBase()
        require(target.scheme.equals(base.scheme, true) && target.host.equals(base.host, true) && target.port == base.port) { "unsafe_backend_target" }
        return withContext(Dispatchers.IO) {
            (target.toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = method
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }
        }
    }

    override fun stream(message: String, conversationId: String?, mode: String, clientMessageId: String?, memoryContext: List<String>): Flow<ChatBackendEvent> = callbackFlow {
        if (message.length > 16_000) { trySend(ChatBackendEvent.Failed("message_too_large")); close(); return@callbackFlow }
        val token = try { tokenProvider.getAccessToken() } catch (_: Exception) { null }
        if (token.isNullOrBlank()) { trySend(ChatBackendEvent.Failed("authentication_not_configured")); close(); return@callbackFlow }
        val uri = try { validatedBase().resolve("/v1/chat/stream") } catch (_: Exception) {
            trySend(ChatBackendEvent.Failed("invalid_backend_url")); close(); return@callbackFlow
        }
        val active = AtomicReference<HttpURLConnection?>(null)
        val worker = launch(Dispatchers.IO) {
            try {
                val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "POST"; connectTimeout = connectTimeoutMs; readTimeout = readTimeoutMs
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                active.set(connection)
                val payload = JSONObject().apply {
                    put("conversation_id", conversationId ?: JSONObject.NULL)
                    put("client_message_id", clientMessageId ?: JSONObject.NULL)
                    put("message", message)
                    put("history", org.json.JSONArray()); put("mode", mode); put("stream", true)
                    put("memory_context", org.json.JSONArray(memoryContext.take(5).map { it.take(500) }))
                }.toString()
                connection.outputStream.use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
                val status = connection.responseCode
                if (status !in 200..299) { trySend(ChatBackendEvent.Failed("http_$status", status)); return@launch }
                var terminal = false
                var eventName = "message"
                var data = StringBuilder()
                var totalEventChars = 0
                fun dispatch() {
                    if (data.isEmpty()) return
                    val raw = data.toString().removeSuffix("\n")
                    data = StringBuilder()
                    totalEventChars = 0
                    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return
                    when (eventName) {
                        "message" -> when (obj.optString("type")) {
                            "start" -> trySend(ChatBackendEvent.Started(obj.optString("conversation_id")))
                            "delta" -> obj.optString("content").takeIf { it.isNotEmpty() }?.let { trySend(ChatBackendEvent.Delta(it)) }
                            "done" -> {
                                terminal = true
                                trySend(ChatBackendEvent.Completed(
                                    obj.optString("conversation_id"), obj.optString("model"),
                                    obj.takeIf { it.has("input_tokens") && !it.isNull("input_tokens") }?.optInt("input_tokens"),
                                    obj.takeIf { it.has("output_tokens") && !it.isNull("output_tokens") }?.optInt("output_tokens"),
                                    obj.takeIf { it.has("cost_usd_estimate") && !it.isNull("cost_usd_estimate") }?.optDouble("cost_usd_estimate")
                                ))
                            }
                            "error" -> { terminal = true; trySend(ChatBackendEvent.Failed(obj.optString("code", "stream_failed"))) }
                        }
                        "error" -> { terminal = true; trySend(ChatBackendEvent.Failed(obj.optString("code", "stream_failed"))) }
                    }
                    eventName = "message"
                }
                connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.length > 128_000) throw IllegalStateException("sse_event_too_large")
                        if (line.isEmpty()) dispatch()
                        else if (line.startsWith("data:")) { totalEventChars += line.length; if (totalEventChars > 250_000) throw IllegalStateException("sse_response_too_large"); data.append(line.removePrefix("data:").trimStart()).append('\n') }
                        else if (line.startsWith("event:")) eventName = line.removePrefix("event:").trim()
                        if (terminal) break
                    }
                }
                if (!terminal) trySend(ChatBackendEvent.Failed("incomplete_stream"))
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { trySend(ChatBackendEvent.Failed("network_or_stream_error")) }
            finally { active.getAndSet(null)?.disconnect(); close() }
        }
        awaitClose { worker.cancel(); active.getAndSet(null)?.disconnect() }
    }

    override suspend fun history(conversationId: String): Result<List<BackendMessage>> = runCatching {
        val encoded = URLEncoder.encode(conversationId, StandardCharsets.UTF_8.name())
        withContext(Dispatchers.IO) {
            val c = authorizedConnection("/v1/conversations/$encoded/messages", "GET")
            try {
                val status = c.responseCode
                if (status !in 200..299) error("history_http_$status")
                val root = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                val array = root.optJSONArray("messages") ?: org.json.JSONArray()
                (0 until array.length()).map { i -> array.getJSONObject(i).let { BackendMessage(
                    it.optString("id"), it.optString("role"), it.optString("content"), it.optString("created_at"),
                    it.optString("provider").takeIf(String::isNotBlank), it.optString("model").takeIf(String::isNotBlank),
                    it.takeIf { row -> row.has("input_tokens") && !row.isNull("input_tokens") }?.optInt("input_tokens"),
                    it.takeIf { row -> row.has("output_tokens") && !row.isNull("output_tokens") }?.optInt("output_tokens"),
                    it.takeIf { row -> row.has("cost_usd_estimate") && !row.isNull("cost_usd_estimate") }?.optDouble("cost_usd_estimate"),
                    it.takeIf { row -> row.has("client_message_id") && !row.isNull("client_message_id") }
                        ?.optString("client_message_id")?.takeIf(String::isNotBlank)
                ) } }
            } finally { c.disconnect() }
        }
    }

    override suspend fun deleteConversation(conversationId: String): Result<Unit> = runCatching {
        val encoded = URLEncoder.encode(conversationId, StandardCharsets.UTF_8.name())
        withContext(Dispatchers.IO) {
            val c = authorizedConnection("/v1/conversations/$encoded", "DELETE")
            try { if (c.responseCode !in 200..299) error("delete_failed_${c.responseCode}") } finally { c.disconnect() }
        }
    }
}
