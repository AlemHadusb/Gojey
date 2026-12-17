package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.security.AuthStage
import com.example.security.PasswordHasher
import com.example.security.SecurityManager
import com.example.security.SecurityResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityAndHashTest {

    @Test
    fun `pbkdf2 uses unique random salt and verifies 4 digit PIN securely`() {
        val salt1 = PasswordHasher.generateSaltBase64()
        val salt2 = PasswordHasher.generateSaltBase64()
        assertNotEquals(salt1, salt2)

        val hash1 = PasswordHasher.hashToBase64("4829", salt1)
        val hash2 = PasswordHasher.hashToBase64("4829", salt2)
        assertNotEquals(hash1, hash2)

        assertTrue(PasswordHasher.verifyPassword("4829", salt1, hash1))
        assertFalse(PasswordHasher.verifyPassword("9284", salt1, hash1))
    }

    @Test
    fun `validatePin accepts only 4 numeric digits 0-9 and rejects everything else`() {
        assertTrue(PasswordHasher.validatePin("0000").isValid)
        assertTrue(PasswordHasher.validatePin("4829").isValid)
        assertTrue(PasswordHasher.validatePin("9012").isValid)

        // Too short or too long
        assertFalse(PasswordHasher.validatePin("").isValid)
        assertFalse(PasswordHasher.validatePin("1").isValid)
        assertFalse(PasswordHasher.validatePin("123").isValid)
        assertFalse(PasswordHasher.validatePin("12345").isValid)

        // Letters, symbols, spaces, non-ASCII digits
        assertFalse(PasswordHasher.validatePin("12a4").isValid)
        assertFalse(PasswordHasher.validatePin("abcd").isValid)
        assertFalse(PasswordHasher.validatePin("12@4").isValid)
        assertFalse(PasswordHasher.validatePin("12-4").isValid)
        assertFalse(PasswordHasher.validatePin("12 4").isValid)
        assertFalse(PasswordHasher.validatePin(" 123").isValid)
        assertFalse(PasswordHasher.validatePin("MomLove@1").isValid)
        assertFalse(PasswordHasher.validatePin("፩፪፫፬").isValid)
    }

    @Test
    fun `first login setup, login, change PIN, biometric toggle, and PIN reset enforce 4 digit numeric PIN`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val security = SecurityManager(context)
        security.ensureInitialized()
        assertEquals(AuthStage.FIRST_INSTALL_SETUP_PIN, security.securityState.value.authStage)

        // Reject invalid first-login PIN formats
        assertTrue(security.completeFirstPinSetup("123", "123") is SecurityResult.Error)
        assertTrue(security.completeFirstPinSetup("12345", "12345") is SecurityResult.Error)
        assertTrue(security.completeFirstPinSetup("12a4", "12a4") is SecurityResult.Error)
        assertTrue(security.completeFirstPinSetup("12@4", "12@4") is SecurityResult.Error)
        assertTrue(security.completeFirstPinSetup("12 4", "12 4") is SecurityResult.Error)
        assertTrue(security.completeFirstPinSetup("MomLove@1", "MomLove@1") is SecurityResult.Error)
        assertTrue(security.completeFirstPinSetup("4829", "4820") is SecurityResult.Error)

        // Valid 4-digit PIN setup succeeds
        val setupOk = security.completeFirstPinSetup("4829", "4829")
        assertTrue(setupOk is SecurityResult.Success)
        assertEquals(AuthStage.AUTHENTICATED, security.securityState.value.authStage)

        // Stored preferences must NOT contain plain-text PIN
        val prefsFile = context.filesDir.resolve("datastore/gojey_security_prefs.preferences_pb")
        if (prefsFile.exists()) {
            val rawBytes = prefsFile.readBytes().toString(Charsets.UTF_8)
            assertFalse(rawBytes.contains("4829"))
        }

        // Logout & test login rules
        security.lockSession()
        assertEquals(AuthStage.LOCKED_LOGIN, security.securityState.value.authStage)
        assertTrue(security.loginWithPin("482") is SecurityResult.Error)
        assertTrue(security.loginWithPin("48290") is SecurityResult.Error)
        assertTrue(security.loginWithPin("48a9") is SecurityResult.Error)
        assertTrue(security.loginWithPin("48 9") is SecurityResult.Error)
        assertTrue(security.loginWithPin("0000") is SecurityResult.Error)
        assertTrue(security.loginWithPin("4829") is SecurityResult.Success)

        // Biometric toggle requires valid 4-digit current PIN
        assertTrue(security.setBiometricEnabled(true, "12a4") is SecurityResult.Error)
        assertTrue(security.setBiometricEnabled(true, "0000") is SecurityResult.Error)
        assertTrue(security.setBiometricEnabled(true, "4829") is SecurityResult.Success)

        // Change PIN rules
        assertTrue(security.changePin("4829", "123", "123") is SecurityResult.Error)
        assertTrue(security.changePin("4829", "12a4", "12a4") is SecurityResult.Error)
        assertTrue(security.changePin("4829", "4829", "4829") is SecurityResult.Error)
        assertTrue(security.changePin("4829", "7391", "7391") is SecurityResult.Success)

        security.lockSession()
        assertTrue(security.loginWithPin("4829") is SecurityResult.Error)
        assertTrue(security.loginWithPin("7391") is SecurityResult.Success)

        // PIN reset requires proper authentication (biometric or current PIN)
        security.lockSession()
        security.openPinResetScreen()
        assertEquals(AuthStage.PIN_RESET, security.securityState.value.authStage)
        // Unauthenticated biometric reset must fail
        assertTrue(security.resetPinAfterBiometric("5193", "5193") is SecurityResult.Error)

        // Current-PIN verified reset rejects invalid formats and succeeds on valid 4-digit PIN
        assertTrue(security.resetPinWithCurrentPin("7391", "51a3", "51a3") is SecurityResult.Error)
        assertTrue(security.resetPinWithCurrentPin("0000", "5193", "5193") is SecurityResult.Error)
        assertTrue(security.resetPinWithCurrentPin("7391", "5193", "5193") is SecurityResult.Success)
        assertEquals(AuthStage.AUTHENTICATED, security.securityState.value.authStage)

        // Biometric-authorized PIN reset succeeds only after authorization
        security.lockSession()
        security.openPinResetScreen()
        security.onBiometricAuthorizedForPinReset()
        assertTrue(security.resetPinAfterBiometric("24 8", "24 8") is SecurityResult.Error)
        assertTrue(security.resetPinAfterBiometric("2468", "2468") is SecurityResult.Success)

        security.lockSession()
        assertTrue(security.loginWithPin("2468") is SecurityResult.Success)
    }
}
