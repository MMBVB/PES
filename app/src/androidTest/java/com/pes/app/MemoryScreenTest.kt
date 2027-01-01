package com.pes.app

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.mutableStateOf
import androidx.test.core.app.ApplicationProvider
import com.pes.core.memory.EncryptedMemoryStore
import com.pes.core.memory.MemoryCategory
import com.pes.core.memory.MemoryItem
import com.pes.feature.chat.MemoryCandidateExtractor
import com.pes.designsystem.theme.PESTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MemoryScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private fun candidate() = MemoryItem(
        id = "memory-ui-1",
        category = MemoryCategory.GOAL,
        content = "Learn software engineering",
        sourceConversationId = "conversation-ui-1",
        sourceMessageIds = listOf("message-ui-1"),
        confidence = 0.9
    )

    @Test fun extractionApprovalEditAndDeletionAreUserControlled() {
        val alias = "pes.test.memory.ui.${System.nanoTime()}"
        val store = EncryptedMemoryStore(
            ApplicationProvider.getApplicationContext(),
            alias,
            "test-memory-ui-${System.nanoTime()}.enc"
        )
        val extractor = MemoryCandidateExtractor { _, _ -> Result.success(listOf(candidate())) }
        val contextEnabled = mutableStateOf(false)

        composeRule.setContent {
            PESTheme {
                MemoryScreen(
                    store = store,
                    extractor = extractor,
                    conversationId = "conversation-ui-1",
                    sourceMessageIds = emptyList(),
                    memoryContextEnabled = contextEnabled.value,
                    onMemoryContextEnabledChange = { contextEnabled.value = it },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("با انتخاب استخراج، حداکثر ۴۰ پیام اخیر این گفت‌وگو برای ساخت پیشنهادها به Backend و ارائه‌دهنده هوش مصنوعی تنظیم‌شده ارسال می‌شود. هیچ موردی بدون تأیید تو ذخیره نمی‌شود.").assertIsDisplayed()
        composeRule.onNodeWithText("با اشتراک‌گذاری خروجی، محتوای حافظه در اختیار برنامه مقصد قرار می‌گیرد؛ رمزنگاری و نگهداری در آن برنامه تحت کنترل PES نیست.").assertIsDisplayed()
        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertIsOff()
        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).performClick()
        composeRule.waitForIdle()
        assertTrue(contextEnabled.value)
        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertIsOn()

        composeRule.onNodeWithText("پیشنهاد حافظه از گفت‌وگوی فعلی").performClick()
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Learn software engineering").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(store.search("software").isEmpty())
        composeRule.onNodeWithText("تأیید").performClick()
        composeRule.waitUntil(30_000) {
            runBlocking { store.confirmedMemories().any { it.id == "memory-ui-1" } }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("ویرایش").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(store.search("software").any { it.id == "memory-ui-1" })

        composeRule.onNodeWithText("ویرایش").performClick()
        composeRule.onNodeWithText("Learn software engineering").performClick()
        composeRule.onNodeWithText("Learn software engineering").performTextReplacement("Build useful software")
        composeRule.onNodeWithText("Build useful software").assertExists()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ذخیره").performClick()
        composeRule.waitUntil(30_000) {
            runBlocking { store.confirmedMemories().any { it.content == "Build useful software" } } ||
                composeRule.onAllNodesWithText("خطا:", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        val editedMemoryPersisted = runBlocking {
            store.confirmedMemories().any { it.content == "Build useful software" }
        }
        assertTrue("Memory edit did not persist; the UI surfaced an error or the save action did not complete.", editedMemoryPersisted)

        composeRule.onNodeWithText("حذف").performClick()
        composeRule.onNodeWithText("حذف حافظه؟").assertExists()
        composeRule.onAllNodesWithText("حذف")[1].performClick()
        composeRule.waitUntil(30_000) { runBlocking { store.list().isEmpty() } }
    }
}
