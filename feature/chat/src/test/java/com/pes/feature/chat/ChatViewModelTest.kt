package com.pes.feature.chat

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ChatViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private class FakeBackend(private val events: () -> List<ChatBackendEvent>) : ChatBackendClient {
        var lastConversation: String? = null
        var lastMessage: String? = null
        var lastMode: String? = null
        var lastMemoryContext: List<String> = emptyList()
        val clientMessageIds = mutableListOf<String?>()
        var historyItems: List<BackendMessage> = emptyList()
        override fun stream(message: String, conversationId: String?, mode: String, clientMessageId: String?, memoryContext: List<String>): kotlinx.coroutines.flow.Flow<ChatBackendEvent> = flow {
            lastMessage = message; lastConversation = conversationId; lastMode = mode; lastMemoryContext = memoryContext
            clientMessageIds += clientMessageId
            events().forEach { emit(it) }
        }
        override suspend fun history(conversationId: String) = Result.success(historyItems)
        override suspend fun deleteConversation(conversationId: String) = Result.success(Unit)
    }

    @Test fun approvedMemoryContextIsPassedToBackend() = runTest(dispatcher) {
        val backend = FakeBackend { listOf(ChatBackendEvent.Completed("c", "m")) }
        val provider = MemoryContextProvider { listOf("Prefers concise Persian explanations") }
        val vm = ChatViewModel(backend, memoryContextProvider = provider)
        vm.updateDraft("توضیح بده"); vm.sendMessage(); advanceUntilIdle()
        assertEquals(listOf("Prefers concise Persian explanations"), backend.lastMemoryContext)
    }

    @Test fun streamsRealDeltasAndPreservesConversationId() = runTest(dispatcher) {
        val backend = FakeBackend { listOf(ChatBackendEvent.Delta("سلا"), ChatBackendEvent.Delta("م"), ChatBackendEvent.Completed("c-1", "model-x")) }
        val savedState = SavedStateHandle()
        val vm = ChatViewModel(backend, savedState)
        vm.updateDraft("سلام"); vm.sendMessage(); advanceUntilIdle()
        val assistant = vm.uiState.value.messages.last()
        assertEquals("سلام", assistant.text)
        assertEquals(ChatMessageStatus.COMPLETED, assistant.status)
        assertEquals("c-1", vm.uiState.value.conversationId)
        assertEquals("c-1", savedState.get<String>("conversation_id"))
        assertEquals("سلام", backend.lastMessage)
    }

    @Test fun incompleteStreamIsFailedNotCompleted() = runTest(dispatcher) {
        val vm = ChatViewModel(FakeBackend { listOf(ChatBackendEvent.Delta("نیمه"), ChatBackendEvent.Failed("incomplete_stream")) })
        vm.updateDraft("test"); vm.sendMessage(); advanceUntilIdle()
        assertEquals(ChatMessageStatus.FAILED, vm.uiState.value.messages.last().status)
    }

    @Test fun emptyResponseCannotCompleteWithoutDone() = runTest(dispatcher) {
        val vm = ChatViewModel(FakeBackend { emptyList() })
        vm.updateDraft("test"); vm.sendMessage(); advanceUntilIdle()
        assertEquals(ChatMessageStatus.FAILED, vm.uiState.value.messages.last().status)
    }

    @Test fun blankMessageIsIgnored() = runTest(dispatcher) {
        val vm = ChatViewModel(FakeBackend { emptyList() })
        vm.updateDraft("  "); vm.sendMessage(); advanceUntilIdle()
        assertTrue(vm.uiState.value.messages.isEmpty())
    }

    @Test fun conversationIdIsSavedAsSoonAsStreamStarts() = runTest(dispatcher) {
        val savedState = SavedStateHandle()
        val vm = ChatViewModel(FakeBackend { listOf(ChatBackendEvent.Started("started-c"), ChatBackendEvent.Failed("incomplete_stream")) }, savedState)
        vm.updateDraft("hello"); vm.sendMessage(); advanceUntilIdle()
        assertEquals("started-c", savedState.get<String>("conversation_id"))
        assertEquals("started-c", vm.uiState.value.conversationId)
    }

    @Test fun savedStateRestoresConversationAndMode() = runTest(dispatcher) {
        val handle = SavedStateHandle(mapOf("conversation_id" to "restored-c", "mode" to "analyst"))
        val vm = ChatViewModel(FakeBackend { emptyList() }, handle)
        assertEquals("restored-c", vm.uiState.value.conversationId)
        assertEquals("analyst", vm.uiState.value.mode)
    }

    @Test fun restoredInterruptedTurnCanRetryWithSameIdAndMode() = runTest(dispatcher) {
        val backend = FakeBackend { listOf(ChatBackendEvent.Completed("restored-c", "model")) }
        backend.historyItems = listOf(BackendMessage("server-user-id", "user", "retry after restore", "2026-12-31T00:00:00Z", clientMessageId = "client-user-id"))
        val handle = SavedStateHandle(mapOf("conversation_id" to "restored-c", "mode" to "analyst"))
        val vm = ChatViewModel(backend, handle)
        vm.loadHistory(); advanceUntilIdle()
        assertNotNull(vm.uiState.value.errorMessage)
        vm.retryLastMessage(); advanceUntilIdle()
        assertEquals("client-user-id", backend.clientMessageIds.last())
        assertEquals("analyst", backend.lastMode)
    }

    @Test fun accountSwitchClearsPreviousAccountConversationId() = runTest(dispatcher) {
        val handle = SavedStateHandle(mapOf(
            "conversation_id" to "account-a-conversation",
            "account_namespace" to "account-a",
            "mode" to "analyst"
        ))
        val vm = ChatViewModel(FakeBackend { emptyList() }, handle)
        vm.bindAccount("account-a")
        assertEquals("account-a-conversation", vm.uiState.value.conversationId)

        vm.bindAccount("account-b")
        assertNull(vm.uiState.value.conversationId)
        assertNull(handle.get<String>("conversation_id"))
        assertEquals("account-b", handle.get<String>("account_namespace"))
        assertEquals("companion", vm.uiState.value.mode)
        assertTrue(vm.uiState.value.messages.isEmpty())
    }

    @Test fun sameAccountBindingPreservesConversationForHistoryRestore() = runTest(dispatcher) {
        val handle = SavedStateHandle(mapOf(
            "conversation_id" to "account-a-conversation",
            "account_namespace" to "account-a"
        ))
        val vm = ChatViewModel(FakeBackend { emptyList() }, handle)
        vm.bindAccount("account-a")
        assertEquals("account-a-conversation", vm.uiState.value.conversationId)
    }

    @Test fun memoryContextCancellationStopsBeforeBackendRequest() = runTest(dispatcher) {
        val backend = FakeBackend { listOf(ChatBackendEvent.Completed("unexpected", "model")) }
        val vm = ChatViewModel(
            backend,
            memoryContextProvider = MemoryContextProvider {
                throw kotlinx.coroutines.CancellationException("account switched")
            }
        )
        vm.updateDraft("private prompt")
        vm.sendMessage()
        advanceUntilIdle()
        assertNull(backend.lastMessage)
        assertFalse(vm.uiState.value.isSending)
    }

    @Test fun logoutClearsVisibleStateButKeepsOpaqueConversationId() = runTest(dispatcher) {
        val handle = SavedStateHandle(mapOf("conversation_id" to "private-c", "mode" to "analyst"))
        val vm = ChatViewModel(FakeBackend { emptyList() }, handle)
        vm.forgetConversationLocally()
        assertEquals("private-c", vm.uiState.value.conversationId)
        assertEquals("private-c", handle.get<String>("conversation_id"))
        assertTrue(vm.uiState.value.messages.isEmpty())
        assertEquals("companion", vm.uiState.value.mode)
    }

    @Test fun selectedModeIsPassedToBackend() = runTest(dispatcher) {
        val backend = FakeBackend { listOf(ChatBackendEvent.Completed("c", "m")) }
        val vm = ChatViewModel(backend)
        vm.setMode("analyst")
        vm.updateDraft("تحلیل کن"); vm.sendMessage(); advanceUntilIdle()
        assertEquals("analyst", backend.lastMode)
    }

    @Test fun retryPreservesOriginalMode() = runTest(dispatcher) {
        var attempts = 0
        val backend = FakeBackend {
            attempts++
            if (attempts == 1) listOf(ChatBackendEvent.Failed("temporary"))
            else listOf(ChatBackendEvent.Completed("c", "m"))
        }
        val vm = ChatViewModel(backend)
        vm.setMode("analyst")
        vm.updateDraft("تحلیل کن"); vm.sendMessage(); advanceUntilIdle()
        vm.setMode("coach")
        vm.retryLastMessage(); advanceUntilIdle()
        assertEquals("analyst", backend.lastMode)
        assertEquals(2, backend.clientMessageIds.size)
        assertEquals(backend.clientMessageIds[0], backend.clientMessageIds[1])
    }

    @Test fun unknownModeIsIgnored() = runTest(dispatcher) {
        val backend = FakeBackend { listOf(ChatBackendEvent.Completed("c", "m")) }
        val vm = ChatViewModel(backend)
        vm.setMode("admin")
        assertEquals("companion", vm.uiState.value.mode)
    }

    @Test fun duplicateSendWhileSendingIsIgnored() = runTest(dispatcher) {
        val vm = ChatViewModel(FakeBackend { listOf(ChatBackendEvent.Completed("c", "m")) })
        vm.updateDraft("one"); vm.sendMessage(); vm.sendMessage(); advanceUntilIdle()
        assertEquals(2, vm.uiState.value.messages.size)
    }
}
