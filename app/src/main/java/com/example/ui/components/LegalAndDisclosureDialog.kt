package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.remote.ReviewTrading
import com.example.ui.theme.LgBrandFontFamily
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle

enum class LegalDisclosureTab(val label: String, val icon: ImageVector) {
    PRIVACY("Privacy", Icons.Filled.PrivacyTip),
    TERMS_RISK("Terms & Risk", Icons.Filled.Gavel),
    PLAY_COMPLIANCE("Safety", Icons.Filled.VerifiedUser)
}

@Composable
fun LegalAndDisclosureDialog(
    initialTab: LegalDisclosureTab = LegalDisclosureTab.PRIVACY,
    onDismiss: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    val uriHandler = LocalUriHandler.current
    val liveSpotCandidate = ReviewTrading.playSpotCandidate

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = LgColors.PanelSlate,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, LgColors.Gold.copy(alpha = 0.72f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 620.dp)
                .testTag("legal_disclosure_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LEGAL, PRIVACY & SAFETY",
                            fontFamily = LgBrandFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            letterSpacing = 1.4.sp,
                            color = LgColors.GoldBright
                        )
                        Text(
                            text = "LG Digital · Non-Custodial Android Command",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.Turquoise
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("legal_disclosure_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close legal disclosure",
                            tint = LgColors.GoldBright
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegalDisclosureTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        FilterChip(
                            selected = selected,
                            onClick = { activeTab = tab },
                            leadingIcon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (selected) LgColors.GoldBright else LgColors.Turquoise,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(tab.label, style = TabLabelTextStyle, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.24f),
                                selectedLabelColor = LgColors.GoldBright
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("legal_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.35f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (activeTab) {
                        LegalDisclosureTab.PRIVACY -> {
                            DisclosureSection(
                                heading = "On-Device Encrypted Storage",
                                body = "Exchange API credentials are encrypted locally using Android Keystore and AES-256-GCM. They are used to authenticate direct requests to the provider you select and are not copied into LG Digital's Firebase profile or workspace. Android app backup is disabled.",
                                accent = LgColors.Turquoise
                            )
                            DisclosureSection(
                                heading = "Biometric Hardware Lock",
                                body = "LG Digital uses AndroidX BiometricPrompt to gate dashboard access and sensitive API key actions. Biometric templates remain strictly inside the Android OS secure enclave and are never readable by LG Digital.",
                                accent = LgColors.GoldBright
                            )
                            DisclosureSection(
                                heading = "Camera QR Scanner (100% On-Device)",
                                body = "Camera access is optional and used exclusively when you launch the QR credential scanner. QR decoding runs locally via on-device ML Kit; no camera frames, images, or video are recorded or uploaded.",
                                accent = LgColors.Turquoise
                            )
                            DisclosureSection(
                                heading = "Network & Exchange Connectivity",
                                body = if (liveSpotCandidate)
                                    "Market searches and optional exchange or mining connections send the relevant query, account identifier or public wallet address to the named provider. If you explicitly start Spot Autopilot, order instructions are sent directly to your selected exchange. Saved connections can refresh until you remove them."
                                else "Market searches and optional exchange or mining connections send the relevant query, account identifier or public wallet address to the named provider. The public app uses exchange connections for read-only views. Saved connections can refresh until you remove them.",
                                accent = LgColors.GoldBright
                            )
                            DisclosureSection(
                                heading = "Optional Account, Cloud Sync & AI",
                                body = "Google sign-in uses Firebase account identity. Optional Cloud Sync stores your profile, paper portfolio, watchlists, alerts and strategy settings. AI sends your message, recent conversation and selected public market context to Google's paid Gemini service; it does not automatically attach private holdings or exchange credentials. An AI response report sends the excerpt you confirm, a random report ID and the chat feature name for moderation.",
                                accent = LgColors.Turquoise
                            )
                            DisclosureSection(
                                heading = "Security, Billing & Scanner Data",
                                body = "Google security, Play Billing and barcode SDKs process identifiers, operation events and diagnostic information. The reCAPTCHA installation path also processes some installed-app information for abuse prevention. QR images stay on your device. Google Play handles payment details; LG Digital uses purchase status and tokens for paid access. See the privacy policy for recipients and retention.",
                                accent = LgColors.GoldBright
                            )
                            DisclosureSection(
                                heading = "Data Deletion Control",
                                body = "Use Secure Settings for account and local-data deletion. Cloud deletion can require a recent sign-in; a failed cloud request must be retried or sent through the deletion page. Uninstalling clears app-local data but does not delete your cloud account, cancel a Google Play subscription or delete an exchange account.",
                                accent = LgColors.Turquoise
                            )
                        }

                        LegalDisclosureTab.TERMS_RISK -> {
                            DisclosureSection(
                                heading = if (liveSpotCandidate) "Paper Mode & Opt-In Spot Trading" else "Paper Research & Read-Only Accounts",
                                body = if (liveSpotCandidate)
                                    "LG Digital provides market analysis, Paper Mode and opt-in Spot Autopilot for eligible Kraken Pro, Coinbase Advanced and NDAX accounts. Only verified, available spot pairs quoted in CAD or USD participate; availability depends on your exchange, account and region. LG Digital sends orders, while your exchange executes them and holds your assets. LG Digital does not hold, withdraw or transfer funds or operate a cryptocurrency wallet. Your exchange accounts remain under your control."
                                else "The public LG Digital app provides market analysis, paper simulations and optional read-only exchange views. It cannot submit or cancel real exchange orders, hold cryptocurrency, transfer funds or operate a cryptocurrency wallet. Your exchange accounts remain under your control.",
                                accent = LgColors.GoldBright
                            )
                            DisclosureSection(
                                heading = "Market Volatility & Financial Disclaimer",
                                body = "AI analysis discusses trading strategies, position-sizing concepts and risk management. It can be inaccurate and does not replace advice from a qualified professional. Cryptocurrency trading and mining carry substantial risk of financial loss. Simulated results do not predict real returns.",
                                accent = LgColors.Crimson
                            )
                            DisclosureSection(
                                heading = if (liveSpotCandidate) "Separate Paper & Live Sessions" else "Paper Simulation Only",
                                body = if (liveSpotCandidate)
                                    "Paper Mode uses simulated funds. Live Spot Autopilot requires verified Google sign-in, account checks, notifications and your explicit START LIVE consent. Each new buy uses at most 50% of the available cash in its quote currency, including estimated fees; there is no daily cap. Monitoring runs for up to five hours and can stop because of Android limits, connectivity, permissions or expiry. Software-based exits are not guaranteed. Stopping does not close positions or cancel submitted orders."
                                else "Balances, orders and risk controls in the public trading desk are simulations. Supplying exchange credentials does not enable live execution. Background monitoring follows Android's service limits and does not protect real funds or place real-money exits.",
                                accent = LgColors.Turquoise
                            )
                            DisclosureSection(
                                heading = "Free and Paid Features",
                                body = "Paper Mode and public tools can be used without a cloud account. Some advanced features require an eligible membership. Android purchases use Google Play. The app also contains partner promotions and links to independently operated services.",
                                accent = LgColors.GoldBright
                            )
                        }

                        LegalDisclosureTab.PLAY_COMPLIANCE -> {
                            DisclosureSection(
                                heading = "No Real-Money Gambling or Wagering",
                                body = "The Sports Leagues module provides mathematical probability, implied odds, de-vig, and Kelly Criterion stake calculators for analytical and educational use only. LG Digital does not accept bets, process wagers, or facilitate real-money gambling.",
                                accent = LgColors.Turquoise
                            )
                            DisclosureSection(
                                heading = "No On-Device Cryptocurrency Mining",
                                body = "The Universal Miner tab shows external PoW profitability estimates, NiceHash × ViaBTC educational compare (gross/fees/electricity in USD/CAD), optional read-only worker demos, virtual package scanner (Hashpower Rentals / EasyMining toggle), and, for Pro / Elite / Founder members, Marketplace Profit Optimizer rankings plus virtual hashrate-rent math. LG Digital never mines on your phone, never buys hashpower for you, and never auto-switches pools — real hashrate buys stay on NiceHash.",
                                accent = LgColors.GoldBright
                            )
                            DisclosureSection(
                                heading = "Least-Privilege Permissions",
                                body = if (liveSpotCandidate)
                                    "Camera access for QR scanning is optional. Live Spot Autopilot requires Android notifications and uses a visible dataSync foreground service with a Stop all control. Billing and security SDKs have their own platform permissions. The app does not request broad storage, SMS, contacts, call-log or location permissions."
                                else "Camera access for QR scanning and Android notification permission are optional. Background monitoring uses a visible dataSync foreground service with a Pause control. Billing and security SDKs have their own platform permissions. The app does not request broad storage, SMS, contacts, call-log or location permissions.",
                                accent = LgColors.Turquoise
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                val webLegalUrl = when (activeTab) {
                    LegalDisclosureTab.PRIVACY -> "https://lg-digital.ca/privacy"
                    LegalDisclosureTab.TERMS_RISK -> "https://lg-digital.ca/terms"
                    LegalDisclosureTab.PLAY_COMPLIANCE -> "https://lg-digital.ca/delete-account"
                }
                val webLegalLabel = when (activeTab) {
                    LegalDisclosureTab.PRIVACY -> "Open Privacy Policy on lg-digital.ca"
                    LegalDisclosureTab.TERMS_RISK -> "Open Terms & Risk on lg-digital.ca"
                    LegalDisclosureTab.PLAY_COMPLIANCE -> "Open Data Deletion Portal on lg-digital.ca"
                }
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(webLegalUrl) } },
                    border = BorderStroke(1.dp, LgColors.Turquoise.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("legal_disclosure_open_web_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = LgColors.Turquoise,
                        modifier = Modifier.size(16.dp).padding(end = 6.dp)
                    )
                    Text(webLegalLabel, color = LgColors.Turquoise, fontWeight = FontWeight.SemiBold)
                }

                GoldMetallicButton(
                    text = "UNDERSTOOD · CLOSE",
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("legal_disclosure_confirm_button")
                )
            }
        }
    }
}

@Composable
private fun DisclosureSection(
    heading: String,
    body: String,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.ObsidianBg.copy(alpha = 0.78f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = heading.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = LgColors.InkPrimary
        )
    }
}
