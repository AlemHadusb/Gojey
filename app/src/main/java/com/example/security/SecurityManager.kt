package com.example.security

import android.content.Context
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.gojeySecurityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gojey_security_prefs"
)

enum class AuthStage {
    LOADING,
    FIRST_INSTALL_SETUP_PIN,
    LOCKED_LOGIN,
    PIN_RESET,
    AUTHENTICATED
}

data class SecurityUiState(
    val authStage: AuthStage = AuthStage.LOADING,
    val biometricEnabled: Boolean = false,
    val autoLockTimeoutSeconds: Long = 300L,
    val isPinConfigured: Boolean = false,
    val pinResetAuthorized: Boolean = false
)

sealed class SecurityResult {
    data object Success : SecurityResult()
    data class Error(val messageTigrinya: String) : SecurityResult()
}

class SecurityManager(private val context: Context) {

    companion object {
        private val KEY_SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        private val KEY_PWD_HASH = stringPreferencesKey("admin_pwd_hash")
        private val KEY_PWD_SALT = stringPreferencesKey("admin_pwd_salt")
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        private val KEY_AUTO_LOCK_SECONDS = longPreferencesKey("auto_lock_seconds")
    }

    private val mutex = Mutex()
    private val _securityState = MutableStateFlow(SecurityUiState())
    val securityState: StateFlow<SecurityUiState> = _securityState.asStateFlow()

    @Volatile
    private var lastActivityElapsedMs: Long = SystemClock.elapsedRealtime()

    @Volatile
    private var pinResetAuthorizedByBiometric: Boolean = false

    @Volatile
    private var pinResetReturnStage: AuthStage = AuthStage.LOCKED_LOGIN

    suspend fun ensureInitialized() {
        mutex.withLock {
            val prefs = context.gojeySecurityDataStore.data.first()
            val setupCompleted = prefs[KEY_SETUP_COMPLETED] ?: false
            val biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false
            val autoLock = prefs[KEY_AUTO_LOCK_SECONDS] ?: 300L

            val currentStage = _securityState.value.authStage
            val nextStage = when {
                !setupCompleted -> AuthStage.FIRST_INSTALL_SETUP_PIN
                currentStage == AuthStage.AUTHENTICATED -> AuthStage.AUTHENTICATED
                currentStage == AuthStage.PIN_RESET -> AuthStage.PIN_RESET
                else -> AuthStage.LOCKED_LOGIN
            }

            _securityState.value = SecurityUiState(
                authStage = nextStage,
                biometricEnabled = biometricEnabled,
                autoLockTimeoutSeconds = autoLock,
                isPinConfigured = setupCompleted,
                pinResetAuthorized = nextStage == AuthStage.PIN_RESET && pinResetAuthorizedByBiometric
            )
        }
    }

    suspend fun completeFirstPinSetup(newPin: String, confirmPin: String): SecurityResult {
        return mutex.withLock {
            val prefs = context.gojeySecurityDataStore.data.first()
            val setupCompleted = prefs[KEY_SETUP_COMPLETED] ?: false
            if (setupCompleted) {
                return@withLock SecurityResult.Error("ናይ መጀመርታ PIN ቅድም ተፈጢሩ እዩ")
            }
            val pinCheck = PasswordHasher.validatePin(newPin)
            if (!pinCheck.isValid) {
                return@withLock SecurityResult.Error(pinCheck.errorMessageTigrinya ?: "PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            val confirmCheck = PasswordHasher.validatePin(confirmPin)
            if (!confirmCheck.isValid) {
                return@withLock SecurityResult.Error(confirmCheck.errorMessageTigrinya ?: "መረጋገፂ PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            if (newPin != confirmPin) {
                return@withLock SecurityResult.Error("ክልቲኦም PINታት ኣይተመዓራረዩን")
            }

            saveHashedPinLocked(newPin, initializeSetup = true)
            pinResetAuthorizedByBiometric = false
            lastActivityElapsedMs = SystemClock.elapsedRealtime()

            val updatedPrefs = context.gojeySecurityDataStore.data.first()
            _securityState.value = SecurityUiState(
                authStage = AuthStage.AUTHENTICATED,
                biometricEnabled = updatedPrefs[KEY_BIOMETRIC_ENABLED] ?: false,
                autoLockTimeoutSeconds = updatedPrefs[KEY_AUTO_LOCK_SECONDS] ?: 300L,
                isPinConfigured = true,
                pinResetAuthorized = false
            )
            SecurityResult.Success
        }
    }

    suspend fun loginWithPin(pin: String): SecurityResult {
        return mutex.withLock {
            val prefs = context.gojeySecurityDataStore.data.first()
            val setupCompleted = prefs[KEY_SETUP_COMPLETED] ?: false
            if (!setupCompleted) {
                return@withLock SecurityResult.Error("ቅድም ናይ መጀመርታ 4-ቁፅሪ PIN ፍጠሩ")
            }
            val pinCheck = PasswordHasher.validatePin(pin)
            if (!pinCheck.isValid) {
                return@withLock SecurityResult.Error(pinCheck.errorMessageTigrinya ?: "PIN 4 ቁፅርታት (0-9) ጥራይ ክኸውን ኣለዎ")
            }
            if (!verifyStoredPassword(prefs, pin)) {
                return@withLock SecurityResult.Error("ዝኣተወ 4-ቁፅሪ PIN ትኽክል ኣይኮነን")
            }
            pinResetAuthorizedByBiometric = false
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            _securityState.value = _securityState.value.copy(
                authStage = AuthStage.AUTHENTICATED,
                biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
                autoLockTimeoutSeconds = prefs[KEY_AUTO_LOCK_SECONDS] ?: 300L,
                isPinConfigured = true,
                pinResetAuthorized = false
            )
            SecurityResult.Success
        }
    }

    fun onBiometricUnlockSucceeded() {
        val current = _securityState.value
        if (current.isPinConfigured && current.biometricEnabled) {
            pinResetAuthorizedByBiometric = false
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            _securityState.value = current.copy(
                authStage = AuthStage.AUTHENTICATED,
                pinResetAuthorized = false
            )
        }
    }

    fun openPinResetScreen() {
        val current = _securityState.value
        if (current.isPinConfigured) {
            pinResetReturnStage = if (current.authStage == AuthStage.AUTHENTICATED) {
                AuthStage.AUTHENTICATED
            } else {
                AuthStage.LOCKED_LOGIN
            }
            pinResetAuthorizedByBiometric = false
            _securityState.value = current.copy(
                authStage = AuthStage.PIN_RESET,
                pinResetAuthorized = false
            )
        }
    }

    fun cancelPinReset() {
        pinResetAuthorizedByBiometric = false
        val current = _securityState.value
        val nextStage = if (current.isPinConfigured) {
            pinResetReturnStage
        } else {
            AuthStage.FIRST_INSTALL_SETUP_PIN
        }
        _securityState.value = current.copy(
            authStage = nextStage,
            pinResetAuthorized = false
        )
    }

    fun onBiometricAuthorizedForPinReset() {
        val current = _securityState.value
        if (current.isPinConfigured && current.biometricEnabled) {
            if (current.authStage != AuthStage.PIN_RESET) {
                pinResetReturnStage = if (current.authStage == AuthStage.AUTHENTICATED) {
                    AuthStage.AUTHENTICATED
                } else {
                    AuthStage.LOCKED_LOGIN
                }
            }
            pinResetAuthorizedByBiometric = true
            _securityState.value = current.copy(
                authStage = AuthStage.PIN_RESET,
                pinResetAuthorized = true
            )
        }
    }

    suspend fun resetPinAfterBiometric(newPin: String, confirmPin: String): SecurityResult {
        return mutex.withLock {
            val prefs = context.gojeySecurityDataStore.data.first()
            val setupCompleted = prefs[KEY_SETUP_COMPLETED] ?: false
            val biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false
            if (!setupCompleted || !biometricEnabled || !pinResetAuthorizedByBiometric) {
                return@withLock SecurityResult.Error("ቅድም ብኣሻራ ኣፃብዕቲ ወይ ብናይ ሕዚ PIN ኣረጋግፁ")
            }
            val pinCheck = PasswordHasher.validatePin(newPin)
            if (!pinCheck.isValid) {
                return@withLock SecurityResult.Error(pinCheck.errorMessageTigrinya ?: "PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            val confirmCheck = PasswordHasher.validatePin(confirmPin)
            if (!confirmCheck.isValid) {
                return@withLock SecurityResult.Error(confirmCheck.errorMessageTigrinya ?: "መረጋገፂ PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            if (newPin != confirmPin) {
                return@withLock SecurityResult.Error("ክልቲኦም PINታት ኣይተመዓራረዩን")
            }

            saveHashedPinLocked(newPin, initializeSetup = false)
            pinResetAuthorizedByBiometric = false
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            _securityState.value = SecurityUiState(
                authStage = AuthStage.AUTHENTICATED,
                biometricEnabled = biometricEnabled,
                autoLockTimeoutSeconds = prefs[KEY_AUTO_LOCK_SECONDS] ?: 300L,
                isPinConfigured = true,
                pinResetAuthorized = false
            )
            SecurityResult.Success
        }
    }

    suspend fun resetPinWithCurrentPin(
        currentPin: String,
        newPin: String,
        confirmPin: String
    ): SecurityResult {
        val result = changePin(currentPin, newPin, confirmPin)
        if (result is SecurityResult.Success) {
            mutex.withLock {
                pinResetAuthorizedByBiometric = false
                lastActivityElapsedMs = SystemClock.elapsedRealtime()
                _securityState.value = _securityState.value.copy(
                    authStage = AuthStage.AUTHENTICATED,
                    pinResetAuthorized = false
                )
            }
        }
        return result
    }

    suspend fun changePin(
        currentPin: String,
        newPin: String,
        confirmPin: String
    ): SecurityResult {
        return mutex.withLock {
            val prefs = context.gojeySecurityDataStore.data.first()
            val setupCompleted = prefs[KEY_SETUP_COMPLETED] ?: false
            val currentCheck = PasswordHasher.validatePin(currentPin)
            if (!currentCheck.isValid) {
                return@withLock SecurityResult.Error(currentCheck.errorMessageTigrinya ?: "ናይ ሕዚ PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            if (!setupCompleted || !verifyStoredPassword(prefs, currentPin)) {
                return@withLock SecurityResult.Error("ናይ ሕዚ 4-ቁፅሪ PIN ትኽክል ኣይኮነን")
            }
            val newCheck = PasswordHasher.validatePin(newPin)
            if (!newCheck.isValid) {
                return@withLock SecurityResult.Error(newCheck.errorMessageTigrinya ?: "ሓዱሽ PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            val confirmCheck = PasswordHasher.validatePin(confirmPin)
            if (!confirmCheck.isValid) {
                return@withLock SecurityResult.Error(confirmCheck.errorMessageTigrinya ?: "መረጋገፂ PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            if (newPin != confirmPin) {
                return@withLock SecurityResult.Error("ሓዱሽ PINን መረጋገፂኡን ኣይተመዓራረዩን")
            }
            if (newPin == currentPin) {
                return@withLock SecurityResult.Error("ሓዱሽ PIN ካብ ናይ ቅድም ክፍለ ኣለዎ")
            }

            saveHashedPinLocked(newPin, initializeSetup = false)
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            SecurityResult.Success
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean, currentPin: String): SecurityResult {
        return mutex.withLock {
            val prefs = context.gojeySecurityDataStore.data.first()
            val setupCompleted = prefs[KEY_SETUP_COMPLETED] ?: false
            val pinCheck = PasswordHasher.validatePin(currentPin)
            if (!pinCheck.isValid) {
                return@withLock SecurityResult.Error(pinCheck.errorMessageTigrinya ?: "PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            if (!setupCompleted || !verifyStoredPassword(prefs, currentPin)) {
                return@withLock SecurityResult.Error("4-ቁፅሪ PIN ኣድሚን ትኽክል ኣይኮነን")
            }
            context.gojeySecurityDataStore.edit { editPrefs ->
                editPrefs[KEY_BIOMETRIC_ENABLED] = enabled
            }
            _securityState.value = _securityState.value.copy(biometricEnabled = enabled)
            SecurityResult.Success
        }
    }

    suspend fun setAutoLockTimeoutSeconds(seconds: Long, currentPin: String): SecurityResult {
        return mutex.withLock {
            val prefs = context.gojeySecurityDataStore.data.first()
            val setupCompleted = prefs[KEY_SETUP_COMPLETED] ?: false
            val pinCheck = PasswordHasher.validatePin(currentPin)
            if (!pinCheck.isValid) {
                return@withLock SecurityResult.Error(pinCheck.errorMessageTigrinya ?: "PIN 4 ቁፅርታት ክኸውን ኣለዎ")
            }
            if (!setupCompleted || !verifyStoredPassword(prefs, currentPin)) {
                return@withLock SecurityResult.Error("4-ቁፅሪ PIN ኣድሚን ትኽክል ኣይኮነን")
            }
            val safeSeconds = seconds.coerceAtLeast(0L)
            context.gojeySecurityDataStore.edit { editPrefs ->
                editPrefs[KEY_AUTO_LOCK_SECONDS] = safeSeconds
            }
            _securityState.value = _securityState.value.copy(autoLockTimeoutSeconds = safeSeconds)
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            SecurityResult.Success
        }
    }

    fun lockSession() {
        pinResetAuthorizedByBiometric = false
        val current = _securityState.value
        val nextStage = if (current.isPinConfigured) {
            AuthStage.LOCKED_LOGIN
        } else {
            AuthStage.FIRST_INSTALL_SETUP_PIN
        }
        _securityState.value = current.copy(
            authStage = nextStage,
            pinResetAuthorized = false
        )
    }

    fun recordUserActivity() {
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
    }

    suspend fun checkAutoLockIfExpired() {
        val current = _securityState.value
        if (current.authStage != AuthStage.AUTHENTICATED) return
        val timeoutSec = current.autoLockTimeoutSeconds
        if (timeoutSec <= 0L) return
        val elapsedMs = SystemClock.elapsedRealtime() - lastActivityElapsedMs
        if (elapsedMs >= timeoutSec * 1000L) {
            lockSession()
        }
    }

    private suspend fun saveHashedPinLocked(pin: String, initializeSetup: Boolean) {
        val salt = PasswordHasher.generateSaltBase64()
        val hash = PasswordHasher.hashToBase64(pin, salt)
        val wrappedSalt = KeystoreCryptoHelper.encryptOrWrap(salt)
        val wrappedHash = KeystoreCryptoHelper.encryptOrWrap(hash)

        context.gojeySecurityDataStore.edit { editPrefs ->
            editPrefs[KEY_PWD_SALT] = wrappedSalt
            editPrefs[KEY_PWD_HASH] = wrappedHash
            if (initializeSetup) {
                editPrefs[KEY_SETUP_COMPLETED] = true
                if (editPrefs[KEY_AUTO_LOCK_SECONDS] == null) {
                    editPrefs[KEY_AUTO_LOCK_SECONDS] = 300L
                }
            }
        }
    }

    private fun verifyStoredPassword(prefs: Preferences, candidate: String): Boolean {
        val storedSaltWrapped = prefs[KEY_PWD_SALT] ?: return false
        val storedHashWrapped = prefs[KEY_PWD_HASH] ?: return false
        val salt = KeystoreCryptoHelper.decryptOrUnwrap(storedSaltWrapped) ?: return false
        val hash = KeystoreCryptoHelper.decryptOrUnwrap(storedHashWrapped) ?: return false
        return PasswordHasher.verifyPassword(candidate, salt, hash)
    }
}
