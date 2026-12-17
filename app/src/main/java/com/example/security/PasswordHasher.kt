package com.example.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PasswordStrengthResult(
    val isValid: Boolean,
    val errorMessageTigrinya: String? = null
)

object PasswordHasher {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun generateSaltBase64(): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashToBase64(password: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            val hash = factory.generateSecret(spec).encoded
            Base64.encodeToString(hash, Base64.NO_WRAP)
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return try {
            val actualBytes = Base64.decode(hashToBase64(password, saltBase64), Base64.NO_WRAP)
            val expectedBytes = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            MessageDigest.isEqual(actualBytes, expectedBytes)
        } catch (_: Exception) {
            false
        }
    }

    const val PIN_LENGTH = 4

    fun isValidFourDigitPin(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }

    fun validatePin(pin: String): PasswordStrengthResult {
        if (pin.isEmpty()) {
            return PasswordStrengthResult(
                isValid = false,
                errorMessageTigrinya = "በጃኹም 4 ቁፅርታት (0-9) ዘለዎ PIN የእትዉ"
            )
        }
        if (pin.any { it.isWhitespace() }) {
            return PasswordStrengthResult(
                isValid = false,
                errorMessageTigrinya = "ባዶ ቦታ (Space) ኣይፍቀድን፤ 4 ቁፅርታት (0-9) ጥራይ የእትዉ"
            )
        }
        if (pin.any { it !in '0'..'9' }) {
            return PasswordStrengthResult(
                isValid = false,
                errorMessageTigrinya = "ፊደላትን ምልክታትን ኣይፍቀዱን፤ ቁፅርታት (0-9) ጥራይ የእትዉ"
            )
        }
        if (pin.length != PIN_LENGTH) {
            return PasswordStrengthResult(
                isValid = false,
                errorMessageTigrinya = "PIN ብትኽክል 4 ቁፅርታት (0-9) ክኸውን ኣለዎ"
            )
        }
        return PasswordStrengthResult(isValid = true)
    }
}
