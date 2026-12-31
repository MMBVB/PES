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
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.onNodeWithText("اولویت امروز").assertIsDisplayed()
    }

    @Test fun bottomNavigationOpensLifeAndProgress() {
        composeRule.onNodeWithText("زندگی").performClick()
        composeRule.onNodeWithText("حوزه‌های زندگی").assertIsDisplayed()
        composeRule.onNodeWithText("پیشرفت").performClick()
        composeRule.onNodeWithText("پیشرفت من").assertIsDisplayed()
    }

    @Test fun chatShowsLocalOnlyMessagesWithoutAssistantReply() {
        composeRule.onNodeWithText("گفت‌وگو").performClick()
        composeRule.onNodeWithText("هوش مصنوعی هنوز متصل نیست").assertIsDisplayed()
        composeRule.onNodeWithText("پیامت را بنویس…").performTextInput("سلام PES")
        composeRule.onNodeWithContentDescription("ارسال پیام").performClick()
        composeRule.onNodeWithText("سلام PES").assertIsDisplayed()
        composeRule.onNodeWithText("پیام فقط در همین نشست ثبت شد؛ اتصال دستیار هوشمند هنوز فعال نیست.").assertIsDisplayed()
    }

    @Test fun profileCanBeOpenedFromHome() {
        composeRule.onNodeWithContentDescription("پروفایل").performClick()
        composeRule.onNodeWithText("پروفایل من").assertIsDisplayed()
        composeRule.onNodeWithText("نام نمایشی").assertIsDisplayed()
    }
}
