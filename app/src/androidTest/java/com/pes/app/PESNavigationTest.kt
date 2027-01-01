package com.pes.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

class PESNavigationTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @Test fun homeOpensSettingsAndBackReturnsToHome() {
        composeRule.onNodeWithContentDescription("تنظیمات").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("تنظیمات پایه").assertIsDisplayed()
        composeRule.onNodeWithText("ذخیره‌سازی محلی").assertExists()
        composeRule.onNodeWithText("اعلان‌ها").assertExists()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText("اولویت امروز").assertIsDisplayed()
        composeRule.onNodeWithText("درگاه AI · نیازمند ورود امن").assertIsDisplayed()
    }

    @Test fun bottomNavigationOpensLifeAndProgress() {
        composeRule.onNodeWithText("زندگی").performClick()
        composeRule.onNodeWithText("حوزه‌های زندگی").assertIsDisplayed()
        composeRule.onNodeWithText("پیشرفت").performClick()
        composeRule.onNodeWithText("پیشرفت من").assertIsDisplayed()
    }

    @Test fun chatShowsLocalOnlyMessagesWithoutAssistantReply() {
        composeRule.onNodeWithText("گفت‌وگو").performClick()
        composeRule.onNodeWithText("از همین‌جا شروع کن").assertIsDisplayed()
        composeRule.onNodeWithText("پیامت را بنویس…").performTextInput("سلام PES")
        composeRule.onNodeWithContentDescription("ارسال پیام").performClick()
        composeRule.onNodeWithText("سلام PES").assertIsDisplayed()
    }

    @Test fun profileCanBeOpenedFromHome() {
        composeRule.onNodeWithContentDescription("پروفایل").performClick()
        composeRule.onNodeWithText("پروفایل من").assertIsDisplayed()
        composeRule.onNodeWithText("نام نمایشی").assertIsDisplayed()
    }
}
