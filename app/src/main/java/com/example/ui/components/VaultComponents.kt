package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch

private fun findFragmentActivity(context: Context): FragmentActivity? {
    var cur: Context? = context
    while (cur is ContextWrapper) {
        if (cur is FragmentActivity) return cur
        cur = cur.baseContext
    }
    return cur as? FragmentActivity
}

fun canUseBiometrics(context: Context): Boolean {
    return runCatching {
        val mgr = BiometricManager.from(context)
        val res = mgr.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK,
        )
        res == BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)
}

fun launchBiometricPrompt(
    activity: FragmentActivity,
    title: String = "Unlock Private Vault",
    subtitle: String = "Use fingerprint or face to view locked media",
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    runCatching {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                        onError(errString.toString())
                    }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }.onFailure { err ->
        onError(err.localizedMessage ?: "Biometric unlock unavailable on this device.")
    }
}

@Composable
fun VaultPinDialog(
    isSettingUp: Boolean,
    biometricEnabled: Boolean,
    onSetPin: suspend (String) -> Unit,
    onVerifyPin: suspend (String) -> Boolean,
    onBiometricUnlocked: () -> Unit,
    onDismiss: () -> Unit,
    getLockoutRemainingMs: suspend () -> Long = { 0L },
    titleOverride: String? = null,
) {
    val context = LocalContext.current
    val activity = remember(context) { findFragmentActivity(context) }
    val scope = rememberCoroutineScope()
    val biometricsAvailable = remember { !isSettingUp && biometricEnabled && canUseBiometrics(context) }

    var pin by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lockoutRemainingSec by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        if (!isSettingUp) {
            val ms = getLockoutRemainingMs()
            if (ms > 0L) {
                lockoutRemainingSec = ((ms + 999L) / 1000L).toInt()
            }
        }
        if (biometricsAvailable && activity != null && lockoutRemainingSec == 0) {
            launchBiometricPrompt(
                activity = activity,
                onSuccess = onBiometricUnlocked,
                onError = { errorMsg = it },
            )
        }
    }

    LaunchedEffect(lockoutRemainingSec) {
        if (lockoutRemainingSec > 0) {
            kotlinx.coroutines.delay(1000L)
            lockoutRemainingSec = (lockoutRemainingSec - 1).coerceAtLeast(0)
        }
    }

    fun submitDigit(digit: String) {
        if (lockoutRemainingSec > 0) return
        if (pin.length >= 4) return
        errorMsg = null
        pin += digit
        if (pin.length == 4) {
            val entered = pin
            if (isSettingUp) {
                if (firstPin == null) {
                    firstPin = entered
                    pin = ""
                } else if (firstPin == entered) {
                    scope.launch {
                        onSetPin(entered)
                        onDismiss()
                    }
                } else {
                    errorMsg = "PINs did not match. Try again."
                    firstPin = null
                    pin = ""
                }
            } else {
                scope.launch {
                    val ok = onVerifyPin(entered)
                    if (ok) {
                        onDismiss()
                    } else {
                        val ms = getLockoutRemainingMs()
                        if (ms > 0L) {
                            lockoutRemainingSec = ((ms + 999L) / 1000L).toInt()
                            errorMsg = "Too many wrong attempts. Try again in ${lockoutRemainingSec}s."
                        } else {
                            errorMsg = "Incorrect PIN"
                        }
                        pin = ""
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                text = titleOverride ?: when {
                    isSettingUp && firstPin == null -> "Create Vault PIN"
                    isSettingUp -> "Confirm Vault PIN"
                    else -> "Unlock Private Vault"
                },
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isSettingUp) "Enter a 4-digit PIN to protect private videos and audio."
                    else "Enter your 4-digit PIN to access locked files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                // 4 PIN Dots
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < pin.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                        )
                    }
                }
                if (lockoutRemainingSec > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Locked for ${lockoutRemainingSec}s after too many wrong attempts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                } else errorMsg?.let { err ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(18.dp))
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                )
                rows.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        r.forEach { d ->
                            KeypadButton(label = d, onClick = { submitDigit(d) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    if (biometricsAvailable && activity != null) {
                        IconButton(
                            onClick = {
                                launchBiometricPrompt(activity, onSuccess = onBiometricUnlocked, onError = { errorMsg = it })
                            },
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("vault_biometric_btn"),
                        ) {
                            Icon(Icons.Rounded.Fingerprint, "Fingerprint unlock", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
                        }
                    } else {
                        Spacer(Modifier.size(56.dp))
                    }
                    KeypadButton(label = "0", onClick = { submitDigit("0") })
                    IconButton(
                        onClick = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Backspace, "Backspace")
                    }
                }
            }
        },
        confirmButton = {
            if (biometricsAvailable && activity != null) {
                OutlinedButton(
                    onClick = { launchBiometricPrompt(activity, onSuccess = onBiometricUnlocked, onError = { errorMsg = it }) },
                ) {
                    Icon(Icons.Rounded.Fingerprint, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Biometric")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun KeypadButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .size(56.dp)
            .testTag("vault_key_$label"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Bilingual (English + Urdu) safety dialog shown after verifying current PIN/biometric
 * before removing the Vault PIN. Never lets the user delete the key while encrypted files remain.
 */
@Composable
fun VaultRemovePinSafetyDialog(
    encryptedFileCount: Int,
    hasPersistedData: Boolean,
    isBusy: Boolean,
    progressFraction: Float,
    progressLabel: String,
    errorText: String?,
    onRestoreAllAndRemovePin: () -> Unit,
    onExportBackupAndRemovePin: () -> Unit,
    onConfirmEmptyRemovePin: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hasFiles = encryptedFileCount > 0 || hasPersistedData
    val safeProgress = if (progressFraction.isFinite()) progressFraction.coerceIn(0f, 1f) else 0f

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            Text(
                text = if (hasFiles) "Protect Vault Files Before Removing PIN" else "Remove Vault PIN?",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (hasFiles) {
                    Text(
                        text = if (encryptedFileCount > 0) {
                            "Your Vault currently holds $encryptedFileCount encrypted file(s). Removing the PIN never deletes your encryption key while files exist, so you must first restore all files to the public library or export an encrypted backup."
                        } else {
                            "Encrypted Vault data exists on this device. Please restore your files or export an encrypted backup before removing the PIN so nothing becomes unreachable."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "خبردار: آپ کے والٹ میں انکرپٹڈ فائلیں محفوظ ہیں۔ پن ہٹانے سے پہلے تمام فائلیں لائبریری میں واپس لائیں یا انکرپٹڈ بیک اپ محفوظ کریں۔ انکرپٹڈ فائلیں موجود ہوتے ہوئے خفیہ کلید کبھی حذف نہیں کی جاتی۔",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        text = "Your Vault is empty. Remove the PIN lock? You can set a new PIN anytime later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "آپ کا والٹ خالی ہے۔ کیا آپ پن لاک ہٹانا چاہتے ہیں؟ آپ بعد میں کبھی بھی نیا پن لگا سکتے ہیں۔",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (isBusy) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = progressLabel.ifBlank { "Working..." },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { safeProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (hasFiles && !isBusy) {
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onRestoreAllAndRemovePin,
                        enabled = encryptedFileCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_remove_restore_all_btn"),
                    ) {
                        Text(
                            text = "Restore all files & remove PIN",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onExportBackupAndRemovePin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_remove_backup_btn"),
                    ) {
                        Text(
                            text = "Export backup & remove PIN",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!hasFiles && !isBusy) {
                Button(
                    onClick = onConfirmEmptyRemovePin,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("vault_remove_empty_confirm_btn"),
                ) {
                    Text("Remove PIN", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
            ) {
                Text("Cancel")
            }
        },
    )
}

/**
 * Shown when encrypted Vault files exist on disk without an active PIN (for example after
 * clearing PIN or interrupted state), preventing silent lockout.
 */
@Composable
fun VaultMissingPinRecoveryDialog(
    encryptedFileCount: Int,
    isBusy: Boolean,
    progressFraction: Float,
    progressLabel: String,
    errorText: String?,
    onSetNewPin: () -> Unit,
    onRestoreAllFiles: () -> Unit,
    onExportBackup: () -> Unit,
    onDismiss: () -> Unit,
) {
    val safeProgress = if (progressFraction.isFinite()) progressFraction.coerceIn(0f, 1f) else 0f
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = { Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                text = "Vault Recovery Required",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (encryptedFileCount > 0) {
                        "Encrypted Vault data ($encryptedFileCount item(s)) was found without a PIN lock. Choose how to protect or recover your files:"
                    } else {
                        "Encrypted Vault data was found without a PIN lock. Set a new PIN, restore your files, or export a backup:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "والٹ میں انکرپٹڈ فائلیں موجود ہیں لیکن کوئی پن سیٹ نہیں ہے۔ اپنی فائلیں محفوظ رکھنے کے لیے نیا پن لگائیں، لائبریری میں واپس لائیں، یا بیک اپ بنائیں۔",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isBusy) {
                    Text(
                        text = progressLabel.ifBlank { "Restoring..." },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { safeProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (!isBusy) {
                    Button(
                        onClick = onSetNewPin,
                        modifier = Modifier.fillMaxWidth().testTag("vault_recovery_set_pin_btn"),
                    ) {
                        Text("Set a new PIN", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onRestoreAllFiles,
                        enabled = encryptedFileCount > 0,
                        modifier = Modifier.fillMaxWidth().testTag("vault_recovery_restore_btn"),
                    ) {
                        Text("Restore all files to library", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onExportBackup,
                        modifier = Modifier.fillMaxWidth().testTag("vault_recovery_backup_btn"),
                    ) {
                        Text("Export encrypted backup", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Close")
            }
        },
    )
}

