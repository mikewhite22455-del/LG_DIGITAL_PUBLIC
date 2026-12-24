package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.BiometricAuthManager
import com.example.core.BiometricCapability
import com.example.ui.components.CyberFrameCard
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.LgCircuitBackground
import com.example.ui.components.StatusPill
import com.example.ui.theme.LgColors

@Composable
fun BiometricLockScreen(
    activity: FragmentActivity?,
    onUnlocked: (usedFallbackWithoutLock: Boolean) -> Unit,
    onPromptActiveChange: (Boolean) -> Unit,
    requireDeviceAuth: Boolean = false,
    onClose: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var capability by remember { mutableStateOf(BiometricAuthManager.checkCapability(context)) }
    var strongEnrolled by remember { mutableStateOf(BiometricAuthManager.hasStrongBiometricsEnrolled(context)) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var autoPromptTriggered by remember { mutableStateOf(false) }

    fun launchPrompt() {
        if (activity == null) {
            feedbackIsError = true
            feedbackMessage = "Unable to access FragmentActivity host for biometric prompt."
            return
        }
        val current = BiometricAuthManager.checkCapability(activity)
        capability = current
        strongEnrolled = BiometricAuthManager.hasStrongBiometricsEnrolled(activity)
        if (current != BiometricCapability.READY) {
            feedbackIsError = true
            feedbackMessage = current.detailMessage
            return
        }
        feedbackMessage = null
        onPromptActiveChange(true)
        BiometricAuthManager.authenticate(
            activity = activity,
            title = if (requireDeviceAuth) "Unlock Exchange Credentials" else "Unlock Trading Dashboard",
            subtitle = "Use supported biometrics or device PIN",
            confirmationRequired = requireDeviceAuth,
            onSuccess = {
                onPromptActiveChange(false)
                onUnlocked(false)
            },
            onError = { code, msg ->
                onPromptActiveChange(false)
                feedbackIsError = code != 10 && code != 13
                feedbackMessage = when (code) {
                    7 -> "Too many attempts. Wait 30 seconds and try again."
                    13, 10 -> "Verification canceled. Tap below when ready to unlock."
                    9 -> "Biometrics locked by system. Use device PIN/Pattern to unlock."
                    else -> msg.ifBlank { "Biometric verification interrupted." }
                }
            },
            onFailed = {
                feedbackIsError = true
                feedbackMessage = "Biometric not recognized. Please try again."
            }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                capability = BiometricAuthManager.checkCapability(context)
                strongEnrolled = BiometricAuthManager.hasStrongBiometricsEnrolled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (!autoPromptTriggered && capability == BiometricCapability.READY && activity != null) {
            autoPromptTriggered = true
            launchPrompt()
        }
    }

    val ready = capability == BiometricCapability.READY
    val accent = if (ready) LgColors.Turquoise else LgColors.Gold

    LgCircuitBackground(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
                .testTag("biometric_lock_screen"),
            contentAlignment = Alignment.Center
        ) {
            CyberFrameCard(
                title = "LG DIGITAL VAULT",
                modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StatusPill(
                        text = if (strongEnrolled) "BIOMETRIC GUARD ACTIVE" else "DEVICE SECURITY GATE",
                        color = accent
                    )
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(LgColors.Turquoise.copy(alpha = 0.12f))
                            .border(2.dp, LgColors.Gold.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_user_lg_coin),
                            contentDescription = "LG Digital secure vault emblem",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(76.dp)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (requireDeviceAuth) "Exchange Credentials Locked" else "LG Digital Vault Locked",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = if (requireDeviceAuth) {
                                "Verify using your registered biometrics or device PIN before viewing or editing exchange credentials. Free tools remain available without a device lock."
                            } else {
                                "Authenticate with supported biometrics or Device PIN to access your trading dashboard, strategies, and vault."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = LgColors.ElevatedSlate.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (ready) Icons.Filled.Fingerprint else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = capability.statusLabel,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = capability.detailMessage,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    feedbackMessage?.let { message ->
                        val tone = if (feedbackIsError) LgColors.Crimson else LgColors.Gold
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = tone.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, tone.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = message,
                                modifier = Modifier.padding(10.dp),
                                color = tone,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    GoldMetallicButton(
                        text = if (ready) "Unlock with Biometrics" else "Retry Biometric Check",
                        onClick = { launchPrompt() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("biometric_unlock_button")
                    )
                    if (capability == BiometricCapability.NOT_ENROLLED || capability == BiometricCapability.NO_HARDWARE) {
                        FilledTonalButton(
                            onClick = { BiometricAuthManager.openBiometricEnrollment(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("biometric_enroll_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 8.dp).size(18.dp)
                            )
                            Text("Set Up Device PIN / Biometrics")
                        }
                    }
                    if (!requireDeviceAuth && BiometricAuthManager.canContinueWithoutDeviceLock(context)) {
                        OutlinedButton(
                            onClick = { onUnlocked(true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("biometric_bypass_no_lock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 8.dp).size(18.dp)
                            )
                            Text("Continue (No Device Lock Configured)")
                        }
                    }
                    onClose?.let { close ->
                        OutlinedButton(onClick = close, modifier = Modifier.fillMaxWidth()) {
                            Text("Back")
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Protected by AndroidX BiometricPrompt",
                        color = LgColors.InkMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
