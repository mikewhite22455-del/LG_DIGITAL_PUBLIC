package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.core.SupportDiagnostics
import com.example.core.AccountDeletionUiState
import com.example.domain.models.ConnectedExchange
import com.example.ui.components.GlassPanelCard
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.LegalAndDisclosureDialog
import com.example.ui.components.LegalDisclosureTab
import com.example.ui.components.LgCircuitBackground
import com.example.ui.components.StatusPill
import com.example.ui.theme.LgBrandFontFamily
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle

/**
 * Dedicated Android Command Secure Settings screen managing hardware BiometricPrompt lock,
 * auto-lock behavior, direct exchange API health polling, encrypted Exchange API Key access,
 * and in-app Privacy Policy & Non-Custodial Risk Disclosures.
 */
@Composable
fun SecureSettingsScreen(
    configuredExchangeCount: Int,
    statusMessage: String?,
    biometricLockEnabled: Boolean,
    autoLockOnBackground: Boolean,
    autoVerifyExchangesEnabled: Boolean,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleAutoLockBackground: (Boolean) -> Unit,
    onToggleAutoVerifyExchanges: (Boolean) -> Unit,
    onOpenExchangeConfig: () -> Unit,
    onClose: () -> Unit,
    isSignedIn: Boolean = false,
    onDeleteAllAccountAndData: () -> Unit = {},
    accountDeletionState: AccountDeletionUiState = AccountDeletionUiState(),
    reauthenticationUsesPassword: Boolean = false,
    isReauthenticating: Boolean = false,
    onReauthenticateForDeletion: (String?) -> Unit = {},
    needsSignOutForLocalCleanup: Boolean = false,
    onSignOutForLocalCleanup: () -> Unit = {}
) {
    BackHandler { if (!accountDeletionState.isRunning && !isReauthenticating) onClose() }

    val context = LocalContext.current
    val supportedExchanges = remember {
        ConnectedExchange.supportedSingleExchanges
    }
    val supportedExchangeNames = supportedExchanges.joinToString(", ") { it.displayName }
    var updateOpenError by remember { mutableStateOf<String?>(null) }
    var diagnosticsFeedback by remember { mutableStateOf<String?>(null) }

    var showLegalDisclosureDialog by remember { mutableStateOf(false) }
    var legalInitialTab by remember { mutableStateOf(LegalDisclosureTab.PRIVACY) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showReauthenticationDialog by remember { mutableStateOf(false) }
    var reauthenticationPassword by remember { mutableStateOf("") }

    LgCircuitBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("secure_settings_screen")
        ) {
            Surface(
                color = LgColors.PanelSlate.copy(alpha = 0.96f),
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onClose,
                                enabled = !accountDeletionState.isRunning && !isReauthenticating,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("secure_settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.settings_close_content_desc),
                                    tint = LgColors.Turquoise
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_title),
                                    fontFamily = LgBrandFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    letterSpacing = 1.6.sp,
                                    color = LgColors.GoldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.settings_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.Turquoise,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        StatusPill(
                            text = if (biometricLockEnabled) "LOCKED VAULT" else "ANDROID COMMAND",
                            color = if (biometricLockEnabled) LgColors.Turquoise else LgColors.GoldBright
                        )
                    }
                    HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.45f), thickness = 1.dp)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!statusMessage.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LgColors.Turquoise.copy(alpha = 0.14f))
                                .border(1.dp, LgColors.Turquoise.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("secure_settings_status_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = LgColors.Turquoise,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = LgColors.InkPrimary
                            )
                        }
                    }

                    // 1. Direct Exchange API Vault Card
                    GlassPanelCard(
                        highlightBorder = LgColors.Turquoise.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Key,
                                        contentDescription = null,
                                        tint = LgColors.GoldBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "DIRECT EXCHANGE API VAULT",
                                        style = TabLabelTextStyle,
                                        color = LgColors.GoldBright
                                    )
                                }
                                StatusPill(
                                    text = "$configuredExchangeCount / ${supportedExchanges.size} LINKED",
                                    color = if (configuredExchangeCount > 0) LgColors.Turquoise else LgColors.GoldBright
                                )
                            }

                            Text(
                                text = "Store API keys for $supportedExchangeNames strictly on-device with AndroidKeyStore AES-256-GCM encryption.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LgColors.InkSecondary
                            )

                            GoldMetallicButton(
                                text = "MANAGE EXCHANGE API KEYS",
                                onClick = onOpenExchangeConfig,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("secure_settings_open_exchange_config_button")
                            )
                        }
                    }

                    // 2. Device Security & Automation Preferences Card
                    GlassPanelCard(
                        highlightBorder = LgColors.Gold.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = LgColors.GoldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "DEVICE SECURITY & AUTOMATION",
                                    style = TabLabelTextStyle,
                                    color = LgColors.GoldBright
                                )
                            }

                            SettingsToggleRow(
                                icon = Icons.Filled.Fingerprint,
                                title = "Biometric Dashboard Lock",
                                subtitle = "Require fingerprint, face, or device PIN to open LG Digital",
                                checked = biometricLockEnabled,
                                onCheckedChange = onToggleBiometricLock,
                                tag = "secure_settings_biometric_switch"
                            )

                            HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.25f))

                            SettingsToggleRow(
                                icon = Icons.Filled.Lock,
                                title = "Auto-Lock on Background (15s)",
                                subtitle = "Re-lock dashboard automatically after switching apps",
                                checked = autoLockOnBackground,
                                enabled = biometricLockEnabled,
                                onCheckedChange = onToggleAutoLockBackground,
                                tag = "secure_settings_autolock_switch"
                            )

                            HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.25f))

                            SettingsToggleRow(
                                icon = Icons.Filled.Refresh,
                                title = "Auto-Verify Exchange APIs (30s)",
                                subtitle = "Keep status fresh for $supportedExchangeNames",
                                checked = autoVerifyExchangesEnabled,
                                onCheckedChange = onToggleAutoVerifyExchanges,
                                tag = "secure_settings_autoverify_switch"
                            )
                        }
                    }

                    // App version and public release downloads
                    GlassPanelCard(
                        highlightBorder = LgColors.Gold.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "APP VERSION & UPDATES",
                                style = TabLabelTextStyle,
                                color = LgColors.GoldBright
                            )
                            Text(
                                text = "LG Digital ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LgColors.InkPrimary,
                                modifier = Modifier.testTag("secure_settings_app_version")
                            )
                            Text(
                                text = "View the latest public Android release and download instructions in your browser.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LgColors.InkSecondary
                            )
                            GoldMetallicButton(
                                text = "LATEST RELEASE & DOWNLOAD",
                                onClick = {
                                    updateOpenError = null
                                    try {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://github.com/mikewhite22455-del/LG_DIGITAL_PUBLIC/releases/latest")
                                            ).addCategory(Intent.CATEGORY_BROWSABLE)
                                        )
                                    } catch (_: ActivityNotFoundException) {
                                        updateOpenError = "No browser is available to open the release page."
                                    } catch (_: SecurityException) {
                                        updateOpenError = "The release page could not be opened on this device."
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("secure_settings_latest_release_button")
                            )
                            updateOpenError?.let { message ->
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LgColors.Crimson,
                                    modifier = Modifier.testTag("secure_settings_update_error")
                                )
                            }
                        }
                    }

                    // 2B. 1-Tap Support & Diagnostics
                    GlassPanelCard(
                        highlightBorder = LgColors.Gold.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_support_diagnostics_title),
                                style = TabLabelTextStyle,
                                color = LgColors.GoldBright
                            )
                            Text(
                                text = stringResource(R.string.settings_support_diagnostics_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = LgColors.InkSecondary
                            )
                            GoldMetallicButton(
                                text = stringResource(R.string.settings_send_diagnostics_button),
                                onClick = {
                                    val snapshot = SupportDiagnostics.collect(
                                        context = context,
                                        configuredExchangeCount = configuredExchangeCount,
                                        cloudSyncSignedIn = isSignedIn,
                                        biometricLockEnabled = biometricLockEnabled,
                                        autoVerifyExchangesEnabled = autoVerifyExchangesEnabled,
                                        lastStatusNote = statusMessage
                                    )
                                    val openedMail = SupportDiagnostics.openDiagnosticsEmail(context, snapshot)
                                    diagnosticsFeedback = if (openedMail) {
                                        "Opened email draft to support@lg-digital.ca (no API secrets included)."
                                    } else {
                                        "No email app found — diagnostics copied to clipboard. Paste into an email to support@lg-digital.ca."
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("secure_settings_send_diagnostics_button")
                            )
                            OutlinedButton(
                                onClick = {
                                    val snapshot = SupportDiagnostics.collect(
                                        context = context,
                                        configuredExchangeCount = configuredExchangeCount,
                                        cloudSyncSignedIn = isSignedIn,
                                        biometricLockEnabled = biometricLockEnabled,
                                        autoVerifyExchangesEnabled = autoVerifyExchangesEnabled,
                                        lastStatusNote = statusMessage
                                    )
                                    val copied = SupportDiagnostics.copyReportToClipboard(
                                        context = context,
                                        reportText = SupportDiagnostics.buildReportText(snapshot)
                                    )
                                    diagnosticsFeedback = if (copied) {
                                        "Diagnostics copied to clipboard (version, Android OS, and connection state only)."
                                    } else {
                                        "Unable to access clipboard on this device."
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("secure_settings_copy_diagnostics_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.settings_copy_diagnostics_cd),
                                    tint = LgColors.Turquoise,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_copy_diagnostics_button),
                                    color = LgColors.Turquoise,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            diagnosticsFeedback?.let { feedback ->
                                Text(
                                    text = feedback,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.Turquoise,
                                    modifier = Modifier.testTag("secure_settings_diagnostics_feedback")
                                )
                            }
                        }
                    }

                    // 3. Legal, Privacy & Play Policy Disclosures
                    GlassPanelCard(
                        highlightBorder = LgColors.Turquoise.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "PRIVACY & COMPLIANCE",
                                style = TabLabelTextStyle,
                                color = LgColors.Turquoise
                            )

                            OutlinedButton(
                                onClick = {
                                    legalInitialTab = LegalDisclosureTab.PRIVACY
                                    showLegalDisclosureDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("secure_settings_privacy_disclosure_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = LgColors.GoldBright,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "PRIVACY POLICY & DATA SAFETY",
                                    color = LgColors.GoldBright,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    legalInitialTab = LegalDisclosureTab.TERMS_RISK
                                    showLegalDisclosureDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("secure_settings_terms_risk_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Gavel,
                                    contentDescription = null,
                                    tint = LgColors.Turquoise,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "TERMS & NON-CUSTODIAL RISK DISCLOSURE",
                                    color = LgColors.Turquoise,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            HorizontalDivider(color = LgColors.Crimson.copy(alpha = 0.35f))

                            Text(
                                text = "ACCOUNT & DATA DELETION",
                                style = TabLabelTextStyle,
                                color = LgColors.Crimson
                            )
                            Text(
                                text = if (isSignedIn) {
                                    "Delete your signed-in cloud account and synced data, then remove saved API credentials, local ledgers, mining settings, alerts, watchlists and custom profiles."
                                } else {
                                    "Permanently wipe all on-device encrypted exchange API keys, paper ledger, open orders, alerts, watchlists, and custom profiles."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = LgColors.InkSecondary
                            )
                            accountDeletionState.message?.let { message ->
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (accountDeletionState.completed) LgColors.Turquoise else LgColors.InkPrimary,
                                    modifier = Modifier.testTag("account_deletion_status")
                                )
                            }
                            if (accountDeletionState.completed) {
                                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().testTag("account_deletion_done")) {
                                    Text("DONE")
                                }
                            }
                            if (needsSignOutForLocalCleanup) {
                                Text(
                                    text = "A different account is signed in. Sign out of it to finish the earlier local cleanup. This does not delete that account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LgColors.InkPrimary
                                )
                                OutlinedButton(
                                    onClick = onSignOutForLocalCleanup,
                                    enabled = !accountDeletionState.isRunning && !isReauthenticating,
                                    modifier = Modifier.fillMaxWidth().testTag("account_deletion_sign_out_current")
                                ) {
                                    Text(if (isReauthenticating) "SIGNING OUT…" else "SIGN OUT CURRENT ACCOUNT")
                                }
                            }
                            if (accountDeletionState.requiresReauthentication) {
                                OutlinedButton(
                                    onClick = {
                                        if (reauthenticationUsesPassword) showReauthenticationDialog = true
                                        else onReauthenticateForDeletion(null)
                                    },
                                    enabled = !accountDeletionState.isRunning && !isReauthenticating,
                                    modifier = Modifier.fillMaxWidth().testTag("account_deletion_reauthenticate")
                                ) {
                                    Text(if (isReauthenticating) "VERIFYING ACCOUNT…" else "VERIFY THE SAME ACCOUNT")
                                }
                            }
                            Button(
                                onClick = { showDeleteAccountDialog = true },
                                enabled = !accountDeletionState.isRunning && !isReauthenticating &&
                                    !accountDeletionState.requiresReauthentication && !accountDeletionState.completed &&
                                    !needsSignOutForLocalCleanup,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LgColors.Crimson.copy(alpha = 0.2f),
                                    contentColor = LgColors.Crimson
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .border(1.dp, LgColors.Crimson.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                                    .testTag("secure_settings_delete_account_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteForever,
                                    contentDescription = "Delete account and all data",
                                    tint = LgColors.Crimson,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = when {
                                        accountDeletionState.isRunning -> "DELETING…"
                                        accountDeletionState.retryLocalCleanup -> "RETRY LOCAL CLEANUP"
                                        isSignedIn -> "DELETE ACCOUNT & DATA"
                                        else -> "WIPE LOCAL DATA & KEYS"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showLegalDisclosureDialog) {
        LegalAndDisclosureDialog(
            initialTab = legalInitialTab,
            onDismiss = { showLegalDisclosureDialog = false }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            containerColor = LgColors.PanelSlate,
            titleContentColor = LgColors.Crimson,
            textContentColor = LgColors.InkPrimary,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = LgColors.Crimson
                )
            },
            title = {
                Text(
                    text = when {
                        accountDeletionState.retryLocalCleanup -> "Finish Local Cleanup?"
                        isSignedIn -> "Delete Account & Cloud Data?"
                        else -> "Wipe On-Device Data?"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This action permanently erases:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• Saved API credentials and mining account settings\n• Local ledgers, trade history and paper orders\n• Watchlists, alerts and custom profiles" +
                            if (isSignedIn && !accountDeletionState.retryLocalCleanup) {
                                "\n• Your cloud sign-in account, synced data and complimentary membership grant"
                            } else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.InkSecondary
                    )
                    Text(
                        text = "This does not move funds or cancel orders on $supportedExchangeNames, cancel Google Play subscriptions, or remove files you exported. " +
                            if (isSignedIn && !accountDeletionState.retryLocalCleanup) {
                                "If cloud deletion fails, your sign-in and local data are kept so you can retry. Account verification may be required."
                            } else {
                                "No additional cloud account will be deleted."
                            },
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.Turquoise
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAllAccountAndData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Crimson,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("PERMANENTLY DELETE", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAccountDialog = false },
                    modifier = Modifier.testTag("cancel_delete_account_button")
                ) {
                    Text("Cancel", color = LgColors.Gold)
                }
            }
        )
    }

    if (showReauthenticationDialog) {
        AlertDialog(
            onDismissRequest = {
                reauthenticationPassword = ""
                showReauthenticationDialog = false
            },
            title = { Text("Verify your current account") },
            text = {
                OutlinedTextField(
                    value = reauthenticationPassword,
                    onValueChange = { reauthenticationPassword = it },
                    label = { Text("Current account password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.testTag("account_deletion_password")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val password = reauthenticationPassword
                        reauthenticationPassword = ""
                        showReauthenticationDialog = false
                        onReauthenticateForDeletion(password)
                    },
                    enabled = reauthenticationPassword.isNotBlank()
                ) { Text("Verify account") }
            },
            dismissButton = {
                TextButton(onClick = {
                    reauthenticationPassword = ""
                    showReauthenticationDialog = false
                }) { Text("Cancel") }
            }
        )
    }

    if (accountDeletionState.isRunning) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (accountDeletionState.userId == null) "Clearing local data" else "Deleting account data") },
            text = { Text("Please keep the app open while deletion is checked. Any incomplete step will be shown here.") },
            confirmButton = {},
            modifier = Modifier.testTag("account_deletion_progress")
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) LgColors.Turquoise else LgColors.InkSecondary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) LgColors.InkPrimary else LgColors.InkSecondary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkSecondary
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LgColors.ObsidianBg,
                checkedTrackColor = LgColors.Turquoise,
                uncheckedThumbColor = LgColors.Gold,
                uncheckedTrackColor = LgColors.ElevatedSlate
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
