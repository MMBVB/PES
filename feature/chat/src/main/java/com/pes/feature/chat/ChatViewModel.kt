package com.pes.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

fun interface MemoryContextProvider {
    suspend fun relevantMemories(query: String): List<String>
}

enum class ChatRole { USER, ASSISTANT }
enum class ChatMessageStatus { PENDING, STREAMING, COMPLETED, FAILED, CANCELLED }
sealed interface ChatMessagePart { data class Text(val value: String) : ChatMessagePart; data class Notice(val value: String) : ChatMessagePart; data class Code(val value: String, val language: String? = null) : ChatMessagePart }
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val text: String,
    val status: ChatMessageStatus = ChatMessageStatus.COMPLETED,
    val parts: List<ChatMessagePart> = listOf(ChatMessagePart.Text(text)),
    val createdAt: Instant = Instant.now(),
    val model: String? = null,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val costUsdEstimate: Double? = null,
    val clientMessageId: String? = null
)
private val supportedChatModes = setOf("companion", "analyst", "coach", "researcher", "executor")
private fun safeChatMode(value: String?): String = value?.takeIf { it in supportedChatModes } ?: "companion"

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val draft: String = "",
    val isSending: Boolean = false,
    val connectionLabel: String = "اتصال هوش مصنوعی پیکربندی نشده",
    val errorMessage: String? = null,
    val conversationId: String? = null,
    val mode: String = "companion"
)

class ChatViewModel(
    private val backend: ChatBackendClient,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val memoryContextProvider: MemoryContextProvider = MemoryContextProvider { emptyList() }
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChatUiState(
        conversationId = savedStateHandle.get<String>("conversation_id"),
        mode = safeChatMode(savedStateHandle.get<String>("mode"))
    ))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()
    private var requestJob: Job? = null
    private var lastUserText: String? = null
    private var lastUserMessageId: String? = null
    private var lastClientMessageId: String? = null
    private var lastMode: String = safeChatMode(savedStateHandle.get<String>("mode"))

    fun updateDraft(value: String) { if (!_uiState.value.isSending) _uiState.value = _uiState.value.copy(draft = value, errorMessage = null) }
    fun setMode(value: String) {
        if (value in supportedChatModes && !_uiState.value.isSending) {
            savedStateHandle["mode"] = value
            _uiState.value = _uiState.value.copy(mode = value)
        }
    }

    fun sendMessage() {
        val state = _uiState.value
        val text = state.draft.trim()
        if (text.isEmpty() || state.isSending) return
        lastUserText = text
        lastMode = state.mode
        val clientMessageId = UUID.randomUUID().toString()
        val userMessage = ChatMessage(id = clientMessageId, role = ChatRole.USER, text = text,
            status = ChatMessageStatus.PENDING, clientMessageId = clientMessageId)
        lastUserMessageId = userMessage.id
        lastClientMessageId = clientMessageId
        savedStateHandle["last_user_text"] = text
        savedStateHandle["last_client_message_id"] = clientMessageId
        _uiState.value = state.copy(messages = state.messages + userMessage, draft = "", isSending = true, errorMessage = null, connectionLabel = "در حال ارسال…")
        startRequest(text, state.conversationId, userMessage.id, state.mode, clientMessageId)
    }

    fun retryLastMessage() {
        val state = _uiState.value
        val text = lastUserText ?: savedStateHandle.get<String>("last_user_text") ?: return
        val clientMessageId = lastClientMessageId ?: savedStateHandle.get<String>("last_client_message_id")
        if (state.isSending) return
        _uiState.value = state.copy(messages = state.messages.filterNot { it.role == ChatRole.ASSISTANT && it.status != ChatMessageStatus.COMPLETED }.map { if (it.id == lastUserMessageId) it.copy(status = ChatMessageStatus.PENDING) else it }, isSending = true, errorMessage = null)
        startRequest(text, state.conversationId, lastUserMessageId, lastMode, clientMessageId)
    }

    private fun startRequest(text: String, conversationId: String?, userMessageId: String?, mode: String, clientMessageId: String?) {
        val assistantId = UUID.randomUUID().toString()
        _uiState.value = _uiState.value.copy(messages = _uiState.value.messages + ChatMessage(id = assistantId, role = ChatRole.ASSISTANT, text = "", status = ChatMessageStatus.PENDING, parts = emptyList()))
        requestJob = viewModelScope.launch {
            var received = false
            var completed = false
            var completedConversationId: String? = null
            try {
                val memoryContext = try {
                    memoryContextProvider.relevantMemories(text).take(5).map { it.take(500) }
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                backend.stream(text, conversationId, mode, clientMessageId, memoryContext).collect { event ->
                    when (event) {
                        is ChatBackendEvent.Started -> {
                            savedStateHandle["conversation_id"] = event.conversationId
                            _uiState.value = _uiState.value.copy(conversationId = event.conversationId)
                        }
                        is ChatBackendEvent.Delta -> {
                            received = true
                            updateAssistant(assistantId) { it.copy(text = it.text + event.text, status = ChatMessageStatus.STREAMING, parts = listOf(ChatMessagePart.Text(it.text + event.text))) }
                            _uiState.value = _uiState.value.copy(connectionLabel = "در حال دریافت پاسخ…")
                        }
                        is ChatBackendEvent.Completed -> {
                            completed = true
                            completedConversationId = event.conversationId
                            savedStateHandle["conversation_id"] = event.conversationId
                            userMessageId?.let { id -> updateAssistant(id) { it.copy(status = ChatMessageStatus.COMPLETED) } }
                            _uiState.value = _uiState.value.copy(conversationId = event.conversationId, connectionLabel = "متصل · ${event.model}")
                            updateAssistant(assistantId) { it.copy(
                                status = ChatMessageStatus.COMPLETED, model = event.model,
                                inputTokens = event.inputTokens, outputTokens = event.outputTokens,
                                costUsdEstimate = event.costUsdEstimate
                            ) }
                        }
                        is ChatBackendEvent.Failed -> {
                            userMessageId?.let { id -> updateAssistant(id) { it.copy(status = ChatMessageStatus.FAILED) } }
                            updateAssistant(assistantId) { it.copy(status = ChatMessageStatus.FAILED, parts = if (received) listOf(ChatMessagePart.Notice("پاسخ ناقص دریافت شد و کامل محسوب نمی‌شود.")) else emptyList()) }
                            _uiState.value = _uiState.value.copy(errorMessage = userMessage(event.code), connectionLabel = "ارتباط ناموفق")
                        }
                    }
                }
                if (!completed && _uiState.value.messages.firstOrNull { it.id == assistantId }?.status != ChatMessageStatus.FAILED) {
                    userMessageId?.let { id -> updateAssistant(id) { it.copy(status = ChatMessageStatus.FAILED) } }
                    updateAssistant(assistantId) { it.copy(status = ChatMessageStatus.FAILED) }
                    _uiState.value = _uiState.value.copy(errorMessage = "پاسخ کامل از سرور دریافت نشد.", connectionLabel = "ارتباط ناموفق")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                updateAssistant(assistantId) { it.copy(status = ChatMessageStatus.CANCELLED, parts = emptyList(), text = "") }
                userMessageId?.let { id -> updateAssistant(id) { it.copy(status = ChatMessageStatus.CANCELLED) } }
                throw e
            } catch (_: Exception) {
                updateAssistant(assistantId) { it.copy(status = ChatMessageStatus.FAILED, parts = emptyList(), text = "") }
                userMessageId?.let { id -> updateAssistant(id) { it.copy(status = ChatMessageStatus.FAILED) } }
                _uiState.value = _uiState.value.copy(errorMessage = "ارتباط با سرور برقرار نشد.", connectionLabel = "آفلاین")
            } finally {
                _uiState.value = _uiState.value.copy(isSending = false)
                completedConversationId?.let { id ->
                    viewModelScope.launch {
                        backend.history(id).onSuccess { history ->
                            if (!_uiState.value.isSending && _uiState.value.conversationId == id && history.isNotEmpty()) {
                                _uiState.value = _uiState.value.copy(messages = history.map { item ->
                                    ChatMessage(id = item.id, role = if (item.role == "user") ChatRole.USER else ChatRole.ASSISTANT,
                                        text = item.content, status = ChatMessageStatus.COMPLETED,
                                        model = item.model, inputTokens = item.inputTokens,
                                        outputTokens = item.outputTokens, costUsdEstimate = item.costUsdEstimate,
                                        clientMessageId = item.clientMessageId)
                                })
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateAssistant(id: String, transform: (ChatMessage) -> ChatMessage) {
        _uiState.value = _uiState.value.copy(messages = _uiState.value.messages.map { if (it.id == id) transform(it) else it })
    }
    private fun userMessage(code: String) = when { code == "authentication_not_configured" -> "برای استفاده از گفت‌وگو، ورود امن هنوز پیکربندی نشده است."; code == "http_401" -> "نشست ورود معتبر نیست؛ دوباره وارد شو."; code == "http_403" -> "اجازه دسترسی به این مکالمه را نداری."; code == "http_500" || code == "http_502" || code == "http_503" -> "سرویس هوش مصنوعی موقتاً در دسترس نیست."; code == "incomplete_stream" -> "ارتباط پیش از تکمیل پاسخ قطع شد."; else -> "ارسال یا دریافت پیام ناموفق بود ($code)." }

    fun cancelRequest() { requestJob?.cancel(); requestJob = null }
    fun loadHistory() {
        val id = _uiState.value.conversationId ?: return
        val accountNamespace = savedStateHandle.get<String>("account_namespace")
        viewModelScope.launch {
            backend.history(id).onSuccess { history ->
                if (savedStateHandle.get<String>("account_namespace") != accountNamespace ||
                    savedStateHandle.get<String>("conversation_id") != id) return@onSuccess
                val restoredMessages = history.map { item -> ChatMessage(
                    id = item.id, role = if (item.role == "user") ChatRole.USER else ChatRole.ASSISTANT,
                    text = item.content, status = ChatMessageStatus.COMPLETED, model = item.model,
                    inputTokens = item.inputTokens, outputTokens = item.outputTokens,
                    costUsdEstimate = item.costUsdEstimate, clientMessageId = item.clientMessageId
                ) }
                val last = history.lastOrNull()
                if (last?.role == "user") {
                    lastUserText = last.content
                    lastUserMessageId = last.id
                    lastClientMessageId = last.clientMessageId
                    savedStateHandle["last_user_text"] = last.content
                    last.clientMessageId?.let { savedStateHandle["last_client_message_id"] = it }
                } else {
                    lastUserText = null
                    lastUserMessageId = null
                    lastClientMessageId = null
                    savedStateHandle.remove<String>("last_user_text")
                    savedStateHandle.remove<String>("last_client_message_id")
                }
                _uiState.value = _uiState.value.copy(messages = restoredMessages,
                    errorMessage = if (last?.role == "user") "درخواست قبلی کامل نشد؛ می‌توانی دوباره تلاش کنی." else null)
            }.onFailure { _uiState.value = _uiState.value.copy(errorMessage = "بارگذاری تاریخچه ناموفق بود.") }
        }
    }
    fun clearConversation() {
        cancelRequest()
        val id = _uiState.value.conversationId
        lastUserText = null
        lastUserMessageId = null
        lastClientMessageId = null
        lastMode = "companion"
        savedStateHandle.remove<String>("last_user_text")
        savedStateHandle.remove<String>("last_client_message_id")
        savedStateHandle.remove<String>("conversation_id")
        savedStateHandle["mode"] = "companion"
        _uiState.value = ChatUiState()
        if (id != null) viewModelScope.launch { backend.deleteConversation(id) }
    }

    /**
     * Binds the ViewModel to the authenticated account. A different OIDC namespace
     * invalidates the previous account's conversation ID and any in-flight request.
     */
    fun bindAccount(accountNamespace: String) {
        require(accountNamespace.isNotBlank())
        val previous = savedStateHandle.get<String>("account_namespace")
        if (previous == accountNamespace) return
        cancelRequest()
        lastUserText = null
        lastUserMessageId = null
        lastClientMessageId = null
        lastMode = "companion"
        savedStateHandle["account_namespace"] = accountNamespace
        savedStateHandle.remove<String>("conversation_id")
        savedStateHandle.remove<String>("last_user_text")
        savedStateHandle.remove<String>("last_client_message_id")
        savedStateHandle["mode"] = "companion"
        _uiState.value = ChatUiState()
    }

    /** Clears only local session state (e.g. logout); remote history remains owner-scoped on the backend. */
    fun forgetConversationLocally() {
        cancelRequest()
        val retainedConversationId = _uiState.value.conversationId
        lastUserText = null
        lastUserMessageId = null
        lastClientMessageId = null
        lastMode = "companion"
        savedStateHandle.remove<String>("last_user_text")
        savedStateHandle.remove<String>("last_client_message_id")
        savedStateHandle["mode"] = "companion"
        // Keep only the opaque conversation ID so the same account can restore its owner-scoped history after login.
        _uiState.value = ChatUiState(conversationId = retainedConversationId)
    }

    companion object {
        fun factory(backend: ChatBackendClient, memoryContextProvider: MemoryContextProvider = MemoryContextProvider { emptyList() }): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ChatViewModel(backend, memoryContextProvider = memoryContextProvider) as T
        }
    }
}
