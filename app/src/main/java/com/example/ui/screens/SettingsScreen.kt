package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.security.BiometricAuthHelper
import com.example.security.PasswordHasher
import com.example.security.SecurityUiState
import com.example.ui.components.GojeyCard
import com.example.ui.components.GojeyPinField

@Composable
fun SettingsScreen(
    securityState: SecurityUiState,
    onChangePin: (current: String, newPin: String, confirmPin: String) -> Unit,
    onOpenPinResetFlow: () -> Unit,
    onBiometricPinResetAuthorized: () -> Unit,
    onToggleBiometric: (enabled: Boolean, currentPin: String) -> Unit,
    onUpdateAutoLock: (seconds: Long, currentPin: String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricSupported = remember(context) { BiometricAuthHelper.isBiometricAvailable(context) }

    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var changePinLocalError by remember { mutableStateOf<String?>(null) }

    var pendingActionAuthDialog by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var pendingActionTitle by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "ቅንብራት ድሕንነት",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "ንዝኾነ ስሱዕ ለውጢ ድሕንነት 4-ቁፅሪ PIN ኣድሚን የድሊ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Change 4-Digit PIN Card
        item {
            GojeyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LockReset, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("4-ቁፅሪ PIN ቀይር (Change PIN)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                GojeyPinField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it
                        changePinLocalError = null
                    },
                    label = "ናይ ሕዚ 4-ቁፅሪ PIN",
                    testTag = "settings_current_password",
                    imeAction = ImeAction.Next
                )
                Spacer(modifier = Modifier.height(10.dp))
                GojeyPinField(
                    value = newPin,
                    onValueChange = {
                        newPin = it
                        changePinLocalError = null
                    },
                    label = "ሓዱሽ 4-ቁፅሪ PIN",
                    testTag = "settings_new_password",
                    imeAction = ImeAction.Next
                )
                Spacer(modifier = Modifier.height(10.dp))
                GojeyPinField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = it
                        changePinLocalError = null
                    },
                    label = "ሓዱሽ 4-ቁፅሪ PIN ኣረጋግፅ",
                    testTag = "settings_confirm_password",
                    imeAction = ImeAction.Done
                )
                if (!changePinLocalError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = changePinLocalError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("settings_pin_error")
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val currCheck = PasswordHasher.validatePin(currentPin)
                        val newCheck = PasswordHasher.validatePin(newPin)
                        val confCheck = PasswordHasher.validatePin(confirmPin)
                        when {
                            !currCheck.isValid -> changePinLocalError = currCheck.errorMessageTigrinya
                            !newCheck.isValid -> changePinLocalError = newCheck.errorMessageTigrinya
                            !confCheck.isValid -> changePinLocalError = confCheck.errorMessageTigrinya
                            newPin != confirmPin -> changePinLocalError = "ሓዱሽ PINን መረጋገፂኡን ኣይተመዓራረዩን"
                            newPin == currentPin -> changePinLocalError = "ሓዱሽ PIN ካብ ናይ ቅድም ክፍለ ኣለዎ"
                            else -> {
                                changePinLocalError = null
                                onChangePin(currentPin, newPin, confirmPin)
                                currentPin = ""
                                newPin = ""
                                confirmPin = ""
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_change_password_button")
                ) {
                    Text("4-ቁፅሪ PIN ቀይር")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (securityState.biometricEnabled && biometricSupported && activity != null) {
                            BiometricAuthHelper.authenticate(
                                activity = activity,
                                onSuccess = onBiometricPinResetAuthorized,
                                onErrorOrFallback = { onOpenPinResetFlow() }
                            )
                        } else {
                            onOpenPinResetFlow()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_open_pin_reset_button")
                ) {
                    Icon(Icons.Default.LockReset, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("PIN ዳግም ስራዕ (Reset PIN Screen)")
                }
            }
        }

        // Fingerprint Toggle Card
        item {
            GojeyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("ብኣሻራ ኣፃብዕቲ ምእታው", fontWeight = FontWeight.Bold)
                            Text(
                                text = if (!biometricSupported) {
                                    "ኣብዚ መሳርሒ ኣሻራ ኣፃብዕቲ ኣይተዳለወን፤ 4-ቁፅሪ PIN ይሰርሕ እዩ"
                                } else if (securityState.biometricEnabled) {
                                    "ተኸፊቱ ኣሎ"
                                } else {
                                    "ተዓፅዩ ኣሎ"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = securityState.biometricEnabled,
                        enabled = biometricSupported || securityState.biometricEnabled,
                        onCheckedChange = { wantEnabled ->
                            pendingActionTitle = if (wantEnabled) {
                                "ኣሻራ ኣፃብዕቲ ንምኽፋት 4-ቁፅሪ PIN የእትዉ"
                            } else {
                                "ኣሻራ ኣፃብዕቲ ንምዕፃው 4-ቁፅሪ PIN የእትዉ"
                            }
                            pendingActionAuthDialog = { pin ->
                                onToggleBiometric(wantEnabled, pin)
                            }
                        },
                        modifier = Modifier.testTag("biometric_switch")
                    )
                }
            }
        }

        // Automatic Session Lock Card
        item {
            val timeoutOptions = listOf(
                60L to "1 ደቒቓ",
                180L to "3 ደቒቓ",
                300L to "5 ደቒቓ",
                600L to "10 ደቒቓ",
                0L to "ኣይትዕፆ"
            )
            GojeyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("ራስ-ሰር መዕፀዊ (Auto Session Lock)", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(timeoutOptions) { (seconds, label) ->
                        FilterChip(
                            selected = securityState.autoLockTimeoutSeconds == seconds,
                            onClick = {
                                pendingActionTitle = "ግዜ Auto Lock ንምቕያር 4-ቁፅሪ PIN የእትዉ"
                                pendingActionAuthDialog = { pin ->
                                    onUpdateAutoLock(seconds, pin)
                                }
                            },
                            label = { Text(label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }

        // Logout Card
        item {
            OutlinedButton(
                onClick = onLogout,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("ውፃእ (Logout)")
            }
        }
    }

    pendingActionAuthDialog?.let { action ->
        var pin by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { pendingActionAuthDialog = null },
            title = { Text("ምርግጋፅ ኣድሚን", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pendingActionTitle)
                    GojeyPinField(
                        value = pin,
                        onValueChange = {
                            pin = it
                            dialogError = null
                        },
                        label = "4-ቁፅሪ PIN ኣድሚን",
                        testTag = "settings_auth_dialog_pin"
                    )
                    if (!dialogError.isNullOrBlank()) {
                        Text(
                            text = dialogError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val check = PasswordHasher.validatePin(pin)
                        if (!check.isValid) {
                            dialogError = check.errorMessageTigrinya
                        } else {
                            action(pin)
                            pendingActionAuthDialog = null
                        }
                    }
                ) {
                    Text("ኣረጋግፅ")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingActionAuthDialog = null }) { Text("ይትረፍ") }
            }
        )
    }
}
