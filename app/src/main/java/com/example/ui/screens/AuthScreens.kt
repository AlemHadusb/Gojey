package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.security.AuthStage
import com.example.security.BiometricAuthHelper
import com.example.security.PasswordHasher
import com.example.security.SecurityUiState
import com.example.ui.components.GojeyCard
import com.example.ui.components.GojeyPinField
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright

@Composable
fun AuthGateScreen(
    securityState: SecurityUiState,
    authError: String?,
    onCompleteFirstPinSetup: (String, String) -> Unit,
    onLoginWithPin: (String) -> Unit,
    onBiometricSuccess: () -> Unit,
    onOpenPinReset: () -> Unit,
    onCancelPinReset: () -> Unit,
    onBiometricAuthorizedForPinReset: () -> Unit,
    onResetPinAfterBiometric: (String, String) -> Unit,
    onResetPinWithCurrentPin: (String, String, String) -> Unit,
    onClearError: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricHardwareReady = remember(context) { BiometricAuthHelper.isBiometricAvailable(context) }
    var biometricPromptError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        EmeraldDeep,
                        EmeraldPrimary,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(144.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    GoldBright.copy(alpha = 0.28f),
                                    Color.Transparent
                                )
                            )
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_gojey_official_logo),
                        contentDescription = "ጎጀይ ዕቁብ",
                        modifier = Modifier
                            .size(128.dp)
                            .testTag("login_official_logo"),
                        contentScale = ContentScale.Fit
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ጎጀይ ዕቁብ",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ምሉእ ብምሉእ ካብ ኢንተርኔት ወፃኢ (100% Offline) ዝሰርሕ ስርዓት",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFF5E7B8),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))

                when (securityState.authStage) {
                    AuthStage.FIRST_INSTALL_SETUP_PIN -> {
                        FirstInstallSetupPinCard(
                            errorMessage = authError,
                            onSubmit = onCompleteFirstPinSetup,
                            onInputChanged = onClearError
                        )
                    }
                    AuthStage.LOCKED_LOGIN -> {
                        val showBiometric = securityState.biometricEnabled && biometricHardwareReady && activity != null
                        LaunchedEffect(showBiometric) {
                            if (showBiometric && activity != null) {
                                BiometricAuthHelper.authenticate(
                                    activity = activity,
                                    onSuccess = onBiometricSuccess,
                                    onErrorOrFallback = { msg -> biometricPromptError = msg }
                                )
                            }
                        }
                        RegularLoginCard(
                            errorMessage = authError ?: biometricPromptError,
                            biometricAvailableAndEnabled = showBiometric,
                            onLoginPin = { pin ->
                                biometricPromptError = null
                                onLoginWithPin(pin)
                            },
                            onTriggerBiometric = {
                                if (activity != null) {
                                    biometricPromptError = null
                                    BiometricAuthHelper.authenticate(
                                        activity = activity,
                                        onSuccess = onBiometricSuccess,
                                        onErrorOrFallback = { msg -> biometricPromptError = msg }
                                    )
                                }
                            },
                            onOpenPinReset = {
                                biometricPromptError = null
                                onOpenPinReset()
                            },
                            onInputChanged = {
                                biometricPromptError = null
                                onClearError()
                            }
                        )
                    }
                    AuthStage.PIN_RESET -> {
                        val canUseBiometricReset = securityState.biometricEnabled && biometricHardwareReady && activity != null
                        BackHandler(enabled = true) {
                            biometricPromptError = null
                            onCancelPinReset()
                        }
                        PinResetCard(
                            errorMessage = authError ?: biometricPromptError,
                            biometricResetAvailable = canUseBiometricReset,
                            biometricVerified = securityState.pinResetAuthorized,
                            onTriggerBiometricVerify = {
                                if (activity != null) {
                                    biometricPromptError = null
                                    BiometricAuthHelper.authenticate(
                                        activity = activity,
                                        onSuccess = onBiometricAuthorizedForPinReset,
                                        onErrorOrFallback = { msg -> biometricPromptError = msg }
                                    )
                                }
                            },
                            onSubmitBiometricReset = onResetPinAfterBiometric,
                            onSubmitCurrentPinReset = onResetPinWithCurrentPin,
                            onCancel = {
                                biometricPromptError = null
                                onCancelPinReset()
                            },
                            onInputChanged = {
                                biometricPromptError = null
                                onClearError()
                            }
                        )
                    }
                    else -> Unit
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            DeveloperFooterCard(modifier = Modifier.widthIn(max = 520.dp))
        }
    }
}

@Composable
private fun FirstInstallSetupPinCard(
    errorMessage: String?,
    onSubmit: (String, String) -> Unit,
    onInputChanged: () -> Unit
) {
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val pinCheck = remember(newPin) { PasswordHasher.validatePin(newPin) }
    val activeError = localError ?: errorMessage

    GojeyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = "ድሕንነት ኣድሚን",
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ናይ መጀመርታ ምእታው - 4-ቁፅሪ PIN ፍጠር",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "ንመጀመርታ ግዜ ናብ ጎጀይ ዕቁብ ንምእታው ብትኽክል 4 ቁፅርታት (0-9) ዘለዎ PIN ኣድሚን ፍጠሩ። ፊደላት፣ ምልክታትን ባዶ ቦታን ኣይፍቀዱን።",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        GojeyPinField(
            value = newPin,
            onValueChange = {
                newPin = it
                localError = null
                onInputChanged()
            },
            label = "ሓዱሽ 4-ቁፅሪ PIN",
            testTag = "new_password_input",
            imeAction = ImeAction.Next
        )
        Spacer(modifier = Modifier.height(12.dp))
        GojeyPinField(
            value = confirmPin,
            onValueChange = {
                confirmPin = it
                localError = null
                onInputChanged()
            },
            label = "ሓዱሽ 4-ቁፅሪ PIN ደጊምካ ኣረጋግፅ",
            testTag = "confirm_password_input",
            imeAction = ImeAction.Done,
            onDone = {
                val validation = PasswordHasher.validatePin(newPin)
                if (!validation.isValid) {
                    localError = validation.errorMessageTigrinya
                } else if (newPin != confirmPin) {
                    localError = "ክልቲኦም PINታት ኣይተመዓራረዩን"
                } else {
                    onSubmit(newPin, confirmPin)
                }
            }
        )

        if (newPin.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (pinCheck.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (pinCheck.isValid) "ትኽክለኛ 4-ቁፅሪ PIN እዩ" else (pinCheck.errorMessageTigrinya ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (pinCheck.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
        }
        if (!activeError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = activeError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("auth_error_text")
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                val validation = PasswordHasher.validatePin(newPin)
                if (!validation.isValid) {
                    localError = validation.errorMessageTigrinya
                } else if (newPin != confirmPin) {
                    localError = "ክልቲኦም PINታት ኣይተመዓራረዩን"
                } else {
                    localError = null
                    onSubmit(newPin, confirmPin)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_new_password_button")
        ) {
            Text("4-ቁፅሪ PIN ኣቅምጥ እሞ እቶ")
        }
    }
}

@Composable
private fun RegularLoginCard(
    errorMessage: String?,
    biometricAvailableAndEnabled: Boolean,
    onLoginPin: (String) -> Unit,
    onTriggerBiometric: () -> Unit,
    onOpenPinReset: () -> Unit,
    onInputChanged: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val activeError = localError ?: errorMessage

    GojeyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "መእተዊ",
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "መእተዊ ኣድሚን (4-ቁፅሪ PIN)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        GojeyPinField(
            value = pin,
            onValueChange = {
                pin = it
                localError = null
                onInputChanged()
            },
            label = "4-ቁፅሪ PIN",
            testTag = "login_password_input",
            imeAction = ImeAction.Done,
            onDone = {
                val check = PasswordHasher.validatePin(pin)
                if (!check.isValid) {
                    localError = check.errorMessageTigrinya
                } else {
                    onLoginPin(pin)
                }
            }
        )
        if (!activeError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = activeError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("auth_error_text")
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                val check = PasswordHasher.validatePin(pin)
                if (!check.isValid) {
                    localError = check.errorMessageTigrinya
                } else {
                    localError = null
                    onLoginPin(pin)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("login_submit_button")
        ) {
            Text("እቶ")
        }
        if (biometricAvailableAndEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onTriggerBiometric,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("biometric_login_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "ኣሻራ ኣፃብዕቲ",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("ብኣሻራ ኣፃብዕቲ እቶ")
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(
            onClick = onOpenPinReset,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_pin_reset_button")
        ) {
            Icon(
                imageVector = Icons.Default.LockReset,
                contentDescription = "PIN ዳግም ስራዕ",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("PIN ዳግም ስራዕ (Reset PIN)")
        }
    }
}

@Composable
private fun PinResetCard(
    errorMessage: String?,
    biometricResetAvailable: Boolean,
    biometricVerified: Boolean,
    onTriggerBiometricVerify: () -> Unit,
    onSubmitBiometricReset: (String, String) -> Unit,
    onSubmitCurrentPinReset: (String, String, String) -> Unit,
    onCancel: () -> Unit,
    onInputChanged: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val activeError = localError ?: errorMessage

    GojeyCard(modifier = Modifier.testTag("pin_reset_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.LockReset,
                    contentDescription = "PIN ዳግም ስራዕ",
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PIN ዳግም ስራዕ (PIN Reset)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(
                onClick = onCancel,
                modifier = Modifier.height(48.dp).testTag("pin_reset_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "ተመለስ",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("ተመለስ")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "ንውሕስነት ዳታ ሓዱሽ 4-ቁፅሪ PIN (0-9) ንምስራዕ ቅድም ብኣሻራ ኣፃብዕቲ ወይ ብናይ ሕዚ 4-ቁፅሪ PIN ኣረጋግፁ።",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (biometricResetAvailable && !biometricVerified) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onTriggerBiometricVerify,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pin_reset_biometric_button")
            ) {
                Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("ብኣሻራ ኣፃብዕቲ ኣረጋግፅ")
            }
        }

        if (biometricVerified) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ኣሻራ ተረጋጊፁ፤ ሓዱሽ 4-ቁፅሪ PIN የእትዉ",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(12.dp))
            GojeyPinField(
                value = currentPin,
                onValueChange = {
                    currentPin = it
                    localError = null
                    onInputChanged()
                },
                label = "ናይ ሕዚ 4-ቁፅሪ PIN",
                testTag = "reset_current_pin_input",
                imeAction = ImeAction.Next
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        GojeyPinField(
            value = newPin,
            onValueChange = {
                newPin = it
                localError = null
                onInputChanged()
            },
            label = "ሓዱሽ 4-ቁፅሪ PIN",
            testTag = "reset_new_pin_input",
            imeAction = ImeAction.Next
        )
        Spacer(modifier = Modifier.height(12.dp))
        GojeyPinField(
            value = confirmPin,
            onValueChange = {
                confirmPin = it
                localError = null
                onInputChanged()
            },
            label = "ሓዱሽ 4-ቁፅሪ PIN ኣረጋግፅ",
            testTag = "reset_confirm_pin_input",
            imeAction = ImeAction.Done
        )

        if (!activeError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = activeError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("auth_error_text")
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                val newCheck = PasswordHasher.validatePin(newPin)
                val confirmCheck = PasswordHasher.validatePin(confirmPin)
                if (!biometricVerified) {
                    val currentCheck = PasswordHasher.validatePin(currentPin)
                    if (!currentCheck.isValid) {
                        localError = currentCheck.errorMessageTigrinya
                        return@Button
                    }
                }
                if (!newCheck.isValid) {
                    localError = newCheck.errorMessageTigrinya
                } else if (!confirmCheck.isValid) {
                    localError = confirmCheck.errorMessageTigrinya
                } else if (newPin != confirmPin) {
                    localError = "ክልቲኦም PINታት ኣይተመዓራረዩን"
                } else {
                    localError = null
                    if (biometricVerified) {
                        onSubmitBiometricReset(newPin, confirmPin)
                    } else {
                        onSubmitCurrentPinReset(currentPin, newPin, confirmPin)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("pin_reset_submit_button")
        ) {
            Text("ሓዱሽ PIN ኣቅምጥ")
        }
    }
}

@Composable
fun DeveloperFooterCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "የመተግበሪያ ኣዳላዊ (Developer)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Name: Alem Hadush",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = GoldBright.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DeveloperContactChip(
                    icon = Icons.Default.Phone,
                    label = "+251 985 00 5583",
                    testTag = "dev_phone_1",
                    onClick = {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+251985005583"))
                        runCatching { context.startActivity(intent) }
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
                DeveloperContactChip(
                    icon = Icons.Default.Phone,
                    label = "+251 777 66 5583",
                    testTag = "dev_phone_2",
                    onClick = {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+251777665583"))
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            DeveloperContactChip(
                icon = Icons.AutoMirrored.Filled.Send,
                label = "T.me/AlemHadush",
                testTag = "dev_telegram",
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/AlemHadush"))
                    runCatching { context.startActivity(intent) }
                }
            )
        }
    }
}

@Composable
private fun DeveloperContactChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
