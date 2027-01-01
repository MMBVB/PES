package com.pes.app.auth

import androidx.compose.ui.test.assertIsDisplayed
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.pes.app.MainActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import java.io.File

/** Exercises the real browser-based Authorization Code + PKCE round trip against CI Keycloak. */
@RunWith(AndroidJUnit4::class)
class LiveKeycloakLoginTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun userCanSignInThroughKeycloakBrowserAndReturnToApp() {
        val arguments = InstrumentationRegistry.getArguments()
        val username = arguments.getString("pes.oidc.username")
        val password = arguments.getString("pes.oidc.password")
        org.junit.Assume.assumeTrue(
            "Live Keycloak credentials are supplied only by the dedicated CI job",
            !username.isNullOrBlank() && !password.isNullOrBlank()
        )
        assertTrue("CI test username must not be blank", username!!.isNotBlank())
        assertTrue("CI test password must not be blank", password!!.isNotBlank())

        // Verify the exact custom-scheme redirect can be resolved before opening
        // the browser; this separates manifest routing failures from Keycloak failures.
        val redirectIntent = Intent(Intent.ACTION_VIEW, Uri.parse("com.pes.evolution:/oauth2redirect"))
        val redirectHandlers = composeRule.activity.packageManager.queryIntentActivities(
            redirectIntent,
            PackageManager.MATCH_DEFAULT_ONLY
        )
        assertTrue(
            "AppAuth redirect URI is not registered to RedirectUriReceiverActivity: " +
                redirectHandlers.map { it.activityInfo.name },
            redirectHandlers.any { it.activityInfo.name == "net.openid.appauth.RedirectUriReceiverActivity" }
        )

        composeRule.onNodeWithText("گفت‌وگو").performClick()
        composeRule.onNodeWithText("ورود").performClick()

        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        fun visibleUi(): String = runCatching {
            // Keep the hierarchy in the instrumentation app's private cache. Recent
            // Android versions do not guarantee that /sdcard is readable here.
            val dump = File(
                InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
                "pes-keycloak-login-window.xml"
            )
            device.dumpWindowHierarchy(dump)
            dump.readText().take(12_000)
        }.getOrElse { "Unable to capture browser hierarchy: $it" }

        // A fresh emulator may launch Chrome's first-run welcome flow before the
        // AppAuth Custom Tab. Complete only the browser's local onboarding so the
        // test reaches the real Keycloak page; no account or sync is enabled.
        repeat(4) {
            val firstRunAction = listOf(
                "Accept & continue",
                "Accept and continue",
                "Use without an account",
                "No thanks"
            ).firstNotNullOfOrNull { label ->
                device.wait(Until.findObject(By.textContains(label)), TimeUnit.SECONDS.toMillis(2))
            }
            if (firstRunAction == null) return@repeat
            firstRunAction.click()
            device.waitForIdle(1_500)
        }

        val usernameSelector = By.res("username")
        val passwordSelector = By.res("password")
        val usernameField = device.wait(Until.findObject(usernameSelector), TimeUnit.SECONDS.toMillis(45))
            ?: device.wait(Until.findObjects(By.clazz("android.widget.EditText")), TimeUnit.SECONDS.toMillis(10)).orEmpty().getOrNull(0)
        assertNotNull("Keycloak username field did not appear. Browser UI: ${visibleUi()}", usernameField)
        usernameField!!.setText(username)

        val passwordField = device.wait(Until.findObject(passwordSelector), TimeUnit.SECONDS.toMillis(10))
            ?: device.wait(Until.findObjects(By.clazz("android.widget.EditText")), TimeUnit.SECONDS.toMillis(10)).orEmpty().getOrNull(1)
        assertNotNull("Keycloak password field did not appear; visible UI: ${visibleUi()}", passwordField)
        passwordField!!.setText(password)

        val submit = device.wait(Until.findObject(By.res("kc-login")), TimeUnit.SECONDS.toMillis(10))
            ?: device.wait(Until.findObject(By.text("Sign In")), TimeUnit.SECONDS.toMillis(5))
            ?: device.wait(Until.findObject(By.text("Sign in")), TimeUnit.SECONDS.toMillis(5))
        assertNotNull("Keycloak sign-in button did not appear; visible UI: ${visibleUi()}", submit)
        submit!!.click()

        // Compose has no active hierarchy while the browser Custom Tab is in
        // front. Wait for the app's authenticated UI through UiAutomator first,
        // then assert through Compose once MainActivity is resumed again.
        val authenticatedUiReturned = device.wait(
            Until.hasObject(By.text("نشست امن فعال است")),
            TimeUnit.SECONDS.toMillis(60)
        )
        assertTrue("Authenticated app UI did not return from Keycloak. Visible UI: ${visibleUi()}", authenticatedUiReturned)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("نشست امن فعال است").assertIsDisplayed()

        composeRule.onNodeWithText("پیامت را بنوی…").performTextInput("PES_CI_E2E_PING")
        composeRule.onNodeWithContentDescription("ارسال پیام").performClick()
        composeRule.waitUntil(60_000) {
            composeRule.onAllNodesWithText("PES_CI_E2E_OK").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("PES_CI_E2E_OK").assertIsDisplayed()
        composeRule.onNodeWithText("متصل · gpt-4.1-mini").assertIsDisplayed()

        Thread.sleep(65_000)
        composeRule.onNodeWithText("پیامت را بنوی…").performTextInput("PES_CI_REFRESH_PING")
        composeRule.onNodeWithContentDescription("ارسال پیام").performClick()
        composeRule.waitUntil(60_000) {
            composeRule.onAllNodesWithText("PES_CI_E2E_OK").fetchSemanticsNodes().size >= 2
        }

        composeRule.onNodeWithText("خروج").performClick()
        val signedOutUiReturned = device.wait(
            Until.hasObject(By.text("ورود")),
            TimeUnit.SECONDS.toMillis(30)
        )
        assertTrue("Signed-out app UI did not return. Visible UI: ${visibleUi()}", signedOutUiReturned)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ورود").assertIsDisplayed()
    }
}
