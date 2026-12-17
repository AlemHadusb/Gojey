package com.example.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

object BiometricAuthHelper {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun isBiometricAvailable(context: Context): Boolean {
        return try {
            val manager = BiometricManager.from(context)
            manager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Exception) {
            false
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onErrorOrFallback: (String) -> Unit
    ) {
        if (!isBiometricAvailable(activity)) {
            onErrorOrFallback("ኣሻራ ኣፃብዕቲ ኣብዚ መሳርሒ ኣይተዳለወን፤ ብ4-ቁፅሪ PIN ይእተዉ")
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onErrorOrFallback("ብኣሻራ ምእታው ኣይተዓወተን፤ ብ4-ቁፅሪ PIN ይእተዉ")
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onErrorOrFallback("ኣሻራ ኣይተፈልጠን፤ ደጊምካ ፈትን ወይ PIN ተጠቐም")
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("ጎጀይ ዕቁብ - መእተዊ ኣድሚን")
            .setSubtitle("ብኣሻራ ኣፃብዕቲ ኣረጋግፅ")
            .setNegativeButtonText("ብPIN እቶ")
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        prompt.authenticate(promptInfo)
    }
}
