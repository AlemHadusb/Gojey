package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DashboardSummary
import com.example.security.AuthStage
import com.example.security.SecurityUiState
import com.example.ui.GojeySplashScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.GojeyEqubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name matches Gojey Equb Tigrinya branding`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ጎጀይ ዕቁብ", appName)
    }

    @Test
    fun `splash screen displays official Gojey Equb logo and Tigrinya title`() {
        composeRule.setContent {
            GojeyEqubTheme {
                GojeySplashScreen()
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gojey_splash_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("splash_official_logo").assertIsDisplayed()
        composeRule.onNodeWithText("ጎጀይ ዕቁብ").assertIsDisplayed()
    }

    @Test
    fun `login screen renders official logo 4-digit PIN input PIN reset button and developer footer offline`() {
        composeRule.setContent {
            GojeyEqubTheme {
                AuthGateScreen(
                    securityState = SecurityUiState(authStage = AuthStage.LOCKED_LOGIN, isPinConfigured = true),
                    authError = null,
                    onCompleteFirstPinSetup = { _, _ -> },
                    onLoginWithPin = {},
                    onBiometricSuccess = {},
                    onOpenPinReset = {},
                    onCancelPinReset = {},
                    onBiometricAuthorizedForPinReset = {},
                    onResetPinAfterBiometric = { _, _ -> },
                    onResetPinWithCurrentPin = { _, _, _ -> },
                    onClearError = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("login_official_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("login_password_input").assertIsDisplayed()
        composeRule.onNodeWithTag("open_pin_reset_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("የመተግበሪያ ኣዳላዊ (Developer)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Name: Alem Hadush").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dev_phone_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dev_phone_2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dev_telegram").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `first install screen renders numeric 4-digit PIN inputs and rejects non-numeric or short PIN`() {
        var submittedPin: String? = null
        composeRule.setContent {
            GojeyEqubTheme {
                AuthGateScreen(
                    securityState = SecurityUiState(authStage = AuthStage.FIRST_INSTALL_SETUP_PIN),
                    authError = null,
                    onCompleteFirstPinSetup = { pin, _ -> submittedPin = pin },
                    onLoginWithPin = {},
                    onBiometricSuccess = {},
                    onOpenPinReset = {},
                    onCancelPinReset = {},
                    onBiometricAuthorizedForPinReset = {},
                    onResetPinAfterBiometric = { _, _ -> },
                    onResetPinWithCurrentPin = { _, _, _ -> },
                    onClearError = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("new_password_input").performScrollTo().performTextInput("12a4")
        composeRule.onNodeWithTag("save_new_password_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(null, submittedPin)
        composeRule.onNodeWithTag("auth_error_text").performScrollTo().assertIsDisplayed()

        // Short PIN rejected
        composeRule.onNodeWithTag("new_password_input").performScrollTo().performTextInput("123")
        composeRule.onNodeWithTag("confirm_password_input").performScrollTo().performTextInput("123")
        composeRule.onNodeWithTag("save_new_password_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(null, submittedPin)

        // Valid 4-digit PIN accepted
        composeRule.onNodeWithTag("new_password_input").performScrollTo().performTextInput("4")
        composeRule.onNodeWithTag("confirm_password_input").performScrollTo().performTextInput("4")
        composeRule.onNodeWithTag("save_new_password_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("1234", submittedPin)
    }

    @Test
    fun `pin reset screen renders numeric PIN inputs and validates 4-digit rule`() {
        var resetPin: String? = null
        composeRule.setContent {
            GojeyEqubTheme {
                AuthGateScreen(
                    securityState = SecurityUiState(
                        authStage = AuthStage.PIN_RESET,
                        isPinConfigured = true,
                        pinResetAuthorized = true
                    ),
                    authError = null,
                    onCompleteFirstPinSetup = { _, _ -> },
                    onLoginWithPin = {},
                    onBiometricSuccess = {},
                    onOpenPinReset = {},
                    onCancelPinReset = {},
                    onBiometricAuthorizedForPinReset = {},
                    onResetPinAfterBiometric = { pin, _ -> resetPin = pin },
                    onResetPinWithCurrentPin = { _, _, _ -> },
                    onClearError = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pin_reset_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reset_new_pin_input").performScrollTo().performTextInput("5678")
        composeRule.onNodeWithTag("reset_confirm_pin_input").performScrollTo().performTextInput("5678")
        composeRule.onNodeWithTag("pin_reset_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("5678", resetPin)
    }

    @Test
    fun `settings screen uses 4-digit numeric PIN fields for change PIN and reset PIN`() {
        var changedPin: String? = null
        composeRule.setContent {
            GojeyEqubTheme {
                SettingsScreen(
                    securityState = SecurityUiState(authStage = AuthStage.AUTHENTICATED, isPinConfigured = true),
                    onChangePin = { _, newPin, _ -> changedPin = newPin },
                    onOpenPinResetFlow = {},
                    onBiometricPinResetAuthorized = {},
                    onToggleBiometric = { _, _ -> },
                    onUpdateAutoLock = { _, _ -> },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_current_password").performScrollTo().performTextInput("1234")
        composeRule.onNodeWithTag("settings_new_password").performScrollTo().performTextInput("9090")
        composeRule.onNodeWithTag("settings_confirm_password").performScrollTo().performTextInput("9090")
        composeRule.onNodeWithTag("settings_change_password_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("9090", changedPin)
        composeRule.onNodeWithTag("settings_open_pin_reset_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dashboard screen displays official Gojey Equb logo and title`() {
        composeRule.setContent {
            GojeyEqubTheme {
                DashboardScreen(
                    summary = DashboardSummary(),
                    onNavigateTab = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_official_logo").assertIsDisplayed()
        composeRule.onNodeWithText("ጎጀይ ዕቁብ").assertIsDisplayed()
    }
}
