package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.ui.theme.LocalAppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen themed App Lock gate supporting 4-digit PIN (salted PBKDF2)
 * and Android BiometricPrompt (fingerprint/face). Uses theme colors only.
 */
@Composable
fun AppLockOverlay(
    biometricEnabled: Boolean,
    onVerifyPin: suspend (String) -> Boolean,
    getLockoutRemainingMs: suspend () -> Long,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) {
        var cur: android.content.Context? = context
        while (cur is android.content.ContextWrapper) {
            if (cur is FragmentActivity) return@remember cur
            cur = cur.baseContext
        }
        cur as? FragmentActivity
    }
    val scope = rememberCoroutineScope()
    val theme = LocalAppTheme.current
    val biometricsAvailable = remember(context, biometricEnabled) {
        biometricEnabled && canUseBiometrics(context)
    }

    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lockoutRemainingSec by remember { mutableIntStateOf(0) }
    var biometricPromptShown by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        // Prevent dismissing App Lock with the system back button.
        activity?.moveTaskToBack(true)
    }

    LaunchedEffect(Unit) {
        val ms = getLockoutRemainingMs()
        if (ms > 0L) {
            lockoutRemainingSec = ((ms + 999L) / 1000L).toInt()
        }
        if (biometricsAvailable && activity != null && lockoutRemainingSec == 0 && !biometricPromptShown) {
            biometricPromptShown = true
            launchBiometricPrompt(
                activity = activity,
                title = "Unlock VeloPlay",
                subtitle = "Use fingerprint or face to open the app",
                onSuccess = onUnlocked,
                onError = { errorMsg = it },
            )
        }
    }

    LaunchedEffect(lockoutRemainingSec) {
        if (lockoutRemainingSec > 0) {
            delay(1000L)
            lockoutRemainingSec = (lockoutRemainingSec - 1).coerceAtLeast(0)
        }
    }

    fun submitDigit(digit: String) {
        if (lockoutRemainingSec > 0 || pin.length >= 4) return
        errorMsg = null
        pin += digit
        if (pin.length == 4) {
            val entered = pin
            scope.launch {
                val ok = onVerifyPin(entered)
                if (ok) {
                    pin = ""
                    onUnlocked()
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("app_lock_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(theme.colors.primaryContainer)
                    .border(1.5.dp, theme.colors.primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_veloplay_mark),
                    contentDescription = "VeloPlay",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(46.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = theme.colors.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "VeloPlay Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = theme.colors.onBackground,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Enter your 4-digit PIN or use biometric unlock.",
                style = MaterialTheme.typography.bodySmall,
                color = theme.colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { idx ->
                    val filled = idx < pin.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                if (filled) theme.colors.primary
                                else theme.colors.surfaceContainerHigh,
                            )
                            .border(1.5.dp, theme.colors.primary, CircleShape),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier.height(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (lockoutRemainingSec > 0) {
                    Text(
                        text = "Locked for ${lockoutRemainingSec}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.colors.error,
                        fontWeight = FontWeight.Bold,
                    )
                } else if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.colors.error,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
            )
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.padding(vertical = 6.dp),
                ) {
                    row.forEach { digit ->
                        AppLockDigitButton(
                            digit = digit,
                            onClick = { submitDigit(digit) },
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 6.dp),
            ) {
                if (biometricsAvailable && activity != null) {
                    IconButton(
                        onClick = {
                            if (lockoutRemainingSec == 0) {
                                launchBiometricPrompt(
                                    activity = activity,
                                    title = "Unlock VeloPlay",
                                    subtitle = "Use fingerprint or face to open the app",
                                    onSuccess = onUnlocked,
                                    onError = { errorMsg = it },
                                )
                            }
                        },
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(theme.colors.primaryContainer)
                            .testTag("app_lock_biometric_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Unlock with Biometric",
                            tint = theme.colors.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.size(64.dp))
                }
                AppLockDigitButton(
                    digit = "0",
                    onClick = { submitDigit("0") },
                )
                IconButton(
                    onClick = {
                        if (pin.isNotEmpty()) {
                            pin = pin.dropLast(1)
                            errorMsg = null
                        }
                    },
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("app_lock_backspace_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        tint = theme.colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppLockDigitButton(
    digit: String,
    onClick: () -> Unit,
) {
    val theme = LocalAppTheme.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = theme.colors.surfaceContainerHigh,
        contentColor = theme.colors.onSurface,
        modifier = Modifier
            .size(64.dp)
            .testTag("app_lock_key_$digit"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
