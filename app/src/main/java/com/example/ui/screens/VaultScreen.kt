package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.BiometricAuthManager
import com.example.core.BiometricCapability
import com.example.core.ExchangeAffiliateCatalog
import com.example.core.Formatters
import com.example.core.TradeCsvExporter
import com.example.core.TraderInviteManager
import com.example.data.local.PayoutRuleEntity
import com.example.ui.components.CoinAvatar
import com.example.ui.components.CoinDropdownSelector
import com.example.ui.components.CyberFrameCard
import com.example.ui.components.ExchangeLogo
import com.example.ui.components.GlassPanelCard
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.InviteTraderSheet
import com.example.ui.components.MetricTile
import com.example.ui.components.PartnerBrand
import com.example.ui.components.PartnerBrandLogo
import com.example.ui.components.PartnerBrandWordmark
import com.example.ui.components.SectionHeader
import com.example.ui.components.SocialMediaLinksBar
import com.example.ui.components.StatusPill
import com.example.ui.components.TradingViewBrandMark
import com.example.ui.components.circuitTextFieldBackdrop
import com.example.ui.theme.LgColors
import com.example.ui.theme.LgThemeState
import com.example.viewmodel.TradeUiState
import com.example.viewmodel.VaultUiState

@Composable
fun VaultScreen(
    vaultState: VaultUiState,
    onSavePriceTrigger: (String, Double, Boolean) -> Unit,
    onDeletePriceTrigger: (String) -> Unit,
    onSavePayoutRule: (PayoutRuleEntity) -> Unit,
    onResetPortfolio: () -> Unit,
    onRemoveWatchlist: (String) -> Unit,
    onAddWatchWallet: (String, String, String) -> Unit,
    onRemoveWatchWallet: (Long) -> Unit,
    onOpenHelpSheet: () -> Unit,
    biometricLockEnabled: Boolean = true,
    autoLockOnBackground: Boolean = true,
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onToggleAutoLockBackground: (Boolean) -> Unit = {},
    onLockDashboardNow: () -> Unit = {},
    memberSession: MemberSession? = null,
    onOpenWelcomeSignIn: () -> Unit = {},
    membershipProfile: MembershipBillingProfile = MembershipBillingProfile(),
    onOpenMembershipBilling: () -> Unit = {},
    onOpenExchangeConfig: () -> Unit = {},
    tradeState: TradeUiState? = null,
    onRefreshLiveBalance: () -> Unit = {}
) {
    val context = LocalContext.current
    val biometricCapability = remember { BiometricAuthManager.checkCapability(context) }
    val rule = vaultState.payoutRule
    val circuitFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = LgColors.Turquoise,
        unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.55f),
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent
    )
    var autoSweepText by remember(rule.autoSweepUsd) { mutableStateOf(rule.autoSweepUsd.toInt().toString()) }
    var targetCoin by remember(rule.targetCoin) { mutableStateOf(rule.targetCoin) }
    var minPayoutText by remember(rule.minPayoutThresholdUsd) { mutableStateOf(rule.minPayoutThresholdUsd.toInt().toString()) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var walletLabel by remember { mutableStateOf("") }
    var walletNetwork by remember { mutableStateOf("Ethereum") }
    var walletAddress by remember { mutableStateOf("") }
    var showInviteSheet by remember { mutableStateOf(false) }
    var inviteProfile by remember { mutableStateOf(TraderInviteManager.getProfile(context)) }

    if (showInviteSheet) {
        InviteTraderSheet(
            onDismiss = {
                showInviteSheet = false
                inviteProfile = TraderInviteManager.getProfile(context)
            }
        )
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            TradeCsvExporter.writeCsvToUri(context, uri, vaultState.tradeLog)
                .onSuccess { summary ->
                    statusBanner = "Exported ${summary.rowCount} trade(s) to CSV · Net Realized P&L ${Formatters.formatUsd(summary.netRealizedPnlUsd)}"
                }
                .onFailure { err ->
                    statusBanner = "CSV export failed: ${err.localizedMessage ?: "Unable to write file"}"
                }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        statusBanner?.let { msg ->
            item {
                GlassPanelCard(highlightBorder = LgColors.Turquoise.copy(alpha = 0.6f)) {
                    Text(msg, color = LgColors.Turquoise, modifier = Modifier.padding(12.dp))
                }
            }
        }

        // 1. Push Alerts & Triggers (matches Image 6 left pane)
        item {
            CyberFrameCard(title = "PUSH ALERTS & TRIGGERS") {
                Text("ALERT CHANNELS", style = MaterialTheme.typography.labelMedium, color = LgColors.InkMuted)
                ChannelToggleRow(
                    icon = Icons.Filled.NotificationsActive,
                    label = "Push Alerts",
                    checked = rule.pushAlertsEnabled,
                    onCheckedChange = { onSavePayoutRule(rule.copy(pushAlertsEnabled = it)) }
                )
                ChannelToggleRow(
                    icon = Icons.Filled.Email,
                    label = "Email Alerts",
                    checked = rule.emailAlertsEnabled,
                    onCheckedChange = { onSavePayoutRule(rule.copy(emailAlertsEnabled = it)) }
                )
                ChannelToggleRow(
                    icon = Icons.Filled.Webhook,
                    label = "Webhook API",
                    checked = rule.webhookEnabled,
                    onCheckedChange = { onSavePayoutRule(rule.copy(webhookEnabled = it)) }
                )

                Text("ACTIVE PRICE TRIGGERS", style = MaterialTheme.typography.labelMedium, color = LgColors.InkMuted)
                vaultState.priceTriggers.forEach { trig ->
                    var priceInput by remember(trig.symbol, trig.targetPriceUsd) {
                        mutableStateOf(if (trig.targetPriceUsd > 0) trig.targetPriceUsd.toInt().toString() else "")
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LgColors.ElevatedSlate.copy(alpha = 0.65f))
                            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CoinAvatar(trig.symbol, size = 26.dp)
                                Text("${trig.symbol} Trigger", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                text = if (trig.enabled) "Active" else "Paused",
                                color = if (trig.enabled) LgColors.Turquoise else LgColors.InkMuted
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = priceInput,
                                onValueChange = { priceInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Target USD") },
                                singleLine = true,
                                colors = circuitFieldColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .circuitTextFieldBackdrop(drawBorder = false)
                            )
                            IconButton(
                                onClick = {
                                    val px = priceInput.toDoubleOrNull() ?: trig.targetPriceUsd
                                    onSavePriceTrigger(trig.symbol, px, true)
                                    statusBanner = "Saved ${trig.symbol} alert at ${Formatters.formatUsd(px)}"
                                },
                                modifier = Modifier.testTag("save_trigger_${trig.symbol}")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = "Save trigger", tint = LgColors.Turquoise)
                            }
                            IconButton(
                                onClick = { onDeletePriceTrigger(trig.symbol) },
                                modifier = Modifier.testTag("delete_trigger_${trig.symbol}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove trigger", tint = LgColors.Crimson)
                            }
                        }
                    }
                }
            }
        }

        // 2. Payouts & Settlement (matches Image 6 middle pane)
        item {
            CyberFrameCard(title = "PAYOUTS & SETTLEMENT") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = autoSweepText,
                        onValueChange = { autoSweepText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Auto-Sweep $") },
                        singleLine = true,
                        colors = circuitFieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .circuitTextFieldBackdrop(drawBorder = false)
                    )
                    OutlinedTextField(
                        value = minPayoutText,
                        onValueChange = { minPayoutText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Min Payout $") },
                        singleLine = true,
                        colors = circuitFieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .circuitTextFieldBackdrop(drawBorder = false)
                    )
                }

                CoinDropdownSelector(
                    selectedSymbol = targetCoin,
                    symbols = (listOf("BTC", "ETH", "SOL", "USDC", "USDT", "XRP", "LTC") + com.example.core.ExchangeCoinCatalogStore.snapshot.allKrakenEnabledSymbols()).distinct(),
                    onSelectSymbol = { targetCoin = it },
                    label = "Target Settlement Coin",
                    testTag = "vault_settlement_coin_dropdown",
                    showCatalogScope = true
                )

                GoldMetallicButton(
                    text = "SAVE PAYOUT RULE",
                    onClick = {
                        val updated = rule.copy(
                            autoSweepUsd = autoSweepText.toDoubleOrNull() ?: rule.autoSweepUsd,
                            targetCoin = targetCoin,
                            minPayoutThresholdUsd = minPayoutText.toDoubleOrNull() ?: rule.minPayoutThresholdUsd
                        )
                        onSavePayoutRule(updated)
                        statusBanner = "Payout sweep saved: ${Formatters.formatUsd(updated.autoSweepUsd)} -> ${updated.targetCoin}"
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_payout_rule_button")
                )

                Text("EXCHANGE API CONNECTIONS", style = MaterialTheme.typography.labelMedium, color = LgColors.InkMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LgColors.ElevatedSlate.copy(alpha = 0.65f))
                        .border(1.dp, LgColors.Turquoise.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PartnerBrandWordmark("Kraken", logoSize = 20.dp, fontSize = 13.sp)
                            PartnerBrandWordmark("Coinbase", logoSize = 20.dp, fontSize = 13.sp)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PartnerBrandWordmark("NDAX Canada", logoSize = 20.dp, fontSize = 13.sp)
                        }
                        Text("3 Spot Venues · Read-Only Feeds & Optional Trade-Only Keys", style = MaterialTheme.typography.labelSmall, color = LgColors.InkSecondary)
                    }
                    StatusPill("Active", LgColors.Turquoise)
                }
            }
        }

        // 3. Portfolio Equity, Audit & Security (switches immediately between Live & Paper mode)
        item {
            val isLiveMode = tradeState?.isLiveMode == true
            CyberFrameCard(
                title = if (isLiveMode) {
                    "LIVE PORTFOLIO · ${tradeState?.liveExecutionRoute?.shortBadge ?: "EXCHANGE"}"
                } else {
                    "AUDIT, RECORDS & SECURITY"
                }
            ) {
                if (isLiveMode && tradeState != null) {
                    SectionHeader(
                        title = "Live ${tradeState.liveExecutionRoute.shortBadge} Equity",
                        subtitle = when {
                            tradeState.isSyncingLiveBalance -> "Syncing live balances..."
                            tradeState.liveAccountSnapshot?.isConfigured == false -> "Connect API keys to sync live balance"
                            tradeState.liveBalanceError != null -> tradeState.liveBalanceError
                            else -> tradeState.liveAccountSnapshot?.statusMessage?.ifBlank { "Live exchange balance active" } ?: "Live exchange balance active"
                        },
                        trailing = {
                            OutlinedButton(
                                onClick = onRefreshLiveBalance,
                                modifier = Modifier.testTag("vault_sync_live_balance_button")
                            ) {
                                Text("Sync", color = LgColors.Turquoise)
                            }
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Live Equity", Formatters.formatUsd(tradeState.liveEquityUsd), LgColors.Turquoise, Modifier.weight(1f))
                        MetricTile("Live Budget", Formatters.formatUsd(tradeState.liveAvailableCashUsd), LgColors.GoldBright, Modifier.weight(1f))
                        MetricTile("Spot Assets", "${tradeState.liveAccountSnapshot?.holdings?.size ?: 0}", LgColors.CyanGlow, Modifier.weight(1f))
                    }
                } else {
                    SectionHeader(
                        title = "Paper Vault Equity",
                        subtitle = "Local Room SQLite ledger",
                        trailing = {
                            OutlinedButton(
                                onClick = onResetPortfolio,
                                modifier = Modifier.testTag("reset_portfolio_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = "Reset paper portfolio")
                            }
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Total Equity", Formatters.formatUsd(vaultState.totalPortfolioEquityUsd), LgColors.Turquoise, Modifier.weight(1f))
                        MetricTile("USD Cash", Formatters.formatUsd(vaultState.account.usdBalance), LgColors.Gold, Modifier.weight(1f))
                        MetricTile("Drawdown", "${"%.2f".format(vaultState.currentDrawdownPct)}%", LgColors.Crimson, Modifier.weight(1f))
                    }
                }

                Text("ACCOUNT SECURITY", style = MaterialTheme.typography.labelMedium, color = LgColors.InkMuted)
                GoldMetallicButton(
                    text = "EXCHANGE CONFIGURATION (AES-256 VAULT)",
                    onClick = onOpenExchangeConfig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_open_exchange_config_button")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = LgColors.Turquoise)
                        Column {
                            Text("Biometric Dashboard Lock", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = biometricCapability.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (biometricCapability == BiometricCapability.READY) LgColors.Turquoise else LgColors.Gold
                            )
                        }
                    }
                    Switch(
                        checked = biometricLockEnabled,
                        onCheckedChange = onToggleBiometricLock,
                        colors = SwitchDefaults.colors(checkedThumbColor = LgColors.ObsidianBg, checkedTrackColor = LgColors.Turquoise),
                        modifier = Modifier.testTag("vault_biometric_lock_switch")
                    )
                }
                if (biometricLockEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-Lock After Background (15s)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = autoLockOnBackground,
                            onCheckedChange = onToggleAutoLockBackground,
                            colors = SwitchDefaults.colors(checkedThumbColor = LgColors.ObsidianBg, checkedTrackColor = LgColors.Turquoise),
                            modifier = Modifier.testTag("vault_autolock_switch")
                        )
                    }
                    OutlinedButton(
                        onClick = onLockDashboardNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("vault_lock_now_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
                        Text("Lock Trading Dashboard Now")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("API Key Rotation Reminders", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = rule.apiKeyRotationReminder,
                        onCheckedChange = { onSavePayoutRule(rule.copy(apiKeyRotationReminder = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = LgColors.ObsidianBg, checkedTrackColor = LgColors.Turquoise)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("IP Whitelisting Guard", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = rule.ipWhitelistingEnabled,
                        onCheckedChange = { onSavePayoutRule(rule.copy(ipWhitelistingEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = LgColors.ObsidianBg, checkedTrackColor = LgColors.Turquoise)
                    )
                }
            }
        }

        if (vaultState.holdings.isNotEmpty()) {
            item { SectionHeader("Open Paper Holdings") }
            items(vaultState.holdings, key = { it.symbol }) { h ->
                GlassPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CoinAvatar(h.symbol, size = 34.dp)
                            Column {
                                Text(h.symbol, style = MaterialTheme.typography.titleMedium)
                                Text("Avg ${Formatters.formatUsd(h.avgEntryPrice)}", style = MaterialTheme.typography.bodyMedium, color = LgColors.InkSecondary)
                            }
                        }
                        Text("${Formatters.formatQty(h.quantity)} ${h.symbol}", style = MaterialTheme.typography.labelLarge, color = LgColors.CyanGlow)
                    }
                }
            }
        }

        if (vaultState.watchlist.isNotEmpty()) {
            item { SectionHeader("Research Watchlist") }
            items(vaultState.watchlist, key = { it.symbol }) { w ->
                GlassPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CoinAvatar(w.symbol, size = 28.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${w.symbol} · ${w.regimeLabel}", style = MaterialTheme.typography.titleMedium)
                                Text("24h Proj ${Formatters.formatUsd(w.projected24hUsd)} · ${w.notes}", style = MaterialTheme.typography.bodyMedium, color = LgColors.InkSecondary)
                            }
                        }
                        IconButton(onClick = { onRemoveWatchlist(w.symbol) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove watchlist item", tint = LgColors.InkMuted)
                        }
                    }
                }
            }
        }

        if (vaultState.tradeLog.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent Trade & Payout Audit Log",
                    subtitle = "${vaultState.tradeLog.size} recorded fill(s)",
                    trailing = {
                        OutlinedButton(
                            onClick = { csvExportLauncher.launch(TradeCsvExporter.defaultFileName()) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("vault_export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Export trade and P&L history to CSV",
                                tint = LgColors.GoldBright,
                                modifier = Modifier.size(16.dp).padding(end = 4.dp)
                            )
                            Text("Export CSV", color = LgColors.GoldBright)
                        }
                    }
                )
            }
            items(vaultState.tradeLog.take(10), key = { "tl_${it.id}" }) { tl ->
                GlassPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CoinAvatar(tl.symbol, size = 28.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${tl.side} ${tl.symbol} · ${Formatters.formatUsd(tl.notionalUsd)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${tl.strategyId} · ${Formatters.formatTimeShort(tl.timestampMs)}", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
                            }
                        }
                        if (tl.side == "SELL") {
                            StatusPill(
                                text = Formatters.formatUsd(tl.pnlUsd),
                                color = if (tl.pnlUsd >= 0) LgColors.Turquoise else LgColors.Crimson
                            )
                        } else {
                            StatusPill("FILLED", LgColors.CyanGlow)
                        }
                    }
                }
            }
        }

        // 3a-invite. Invite a Trader Community Share Loop
        item {
            CyberFrameCard(title = "INVITE A TRADER · PERSONAL PASS") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "YOUR INVITE CODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkMuted
                        )
                        Text(
                            text = inviteProfile.inviteCode,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = LgColors.GoldBright,
                            modifier = Modifier.testTag("vault_invite_code_text")
                        )
                    }
                    StatusPill(inviteProfile.ambassadorTier.uppercase(), LgColors.Turquoise)
                }
                Text(
                    text = "Share your personal LG Digital invite link or branded 1080×1350 welcome card in Discord, Telegram, or X. Friends get instant access to Paper Mode & the 7-Point Risk Checklist.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            inviteProfile = TraderInviteManager.copyInviteLink(context)
                            statusBanner = "Copied invite link (${inviteProfile.inviteCode}) to clipboard."
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vault_copy_invite_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy personal invite link",
                            tint = LgColors.Turquoise,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("Copy Link", color = LgColors.Turquoise, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { showInviteSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vault_open_invite_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("Share Card", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3b. Crypto Tax & Cold-Storage Affiliate Partners
        item {
            val partnerUriHandler = LocalUriHandler.current
            CyberFrameCard(title = "CRYPTO TAX & COLD-STORAGE PARTNERS") {
                Text(
                    text = "Import your 1-tap LG Digital CSV ledger for automated CRA/IRS crypto taxes, or move long-term gains off exchanges into offline hardware wallets.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LgColors.InkSecondary
                )

                Text(
                    text = "CRYPTO TAX REPORTING (IMPORT YOUR CSV)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = LgColors.Turquoise
                )
                ExchangeAffiliateCatalog.taxPartners.forEach { partner ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                            .border(
                                width = 1.dp,
                                color = LgColors.Turquoise.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = partner.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = LgColors.InkPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusPill(partner.badge, LgColors.Turquoise)
                        }
                        Text(
                            text = partner.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = LgColors.InkMuted
                        )
                        OutlinedButton(
                            onClick = { runCatching { partnerUriHandler.openUri(partner.targetUrl) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("partner_tax_${partner.id}")
                        ) {
                            Text(
                                text = "Open ${partner.displayName}",
                                color = LgColors.Turquoise,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open ${partner.displayName} in browser",
                                tint = LgColors.Turquoise,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "OFFLINE COLD-STORAGE WALLETS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = LgColors.GoldBright
                )
                ExchangeAffiliateCatalog.walletPartners.forEach { partner ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                            .border(
                                width = 1.dp,
                                color = LgColors.Gold.copy(alpha = 0.38f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = partner.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = LgColors.GoldBright,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusPill(partner.badge, LgColors.GoldBright)
                        }
                        Text(
                            text = partner.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = LgColors.InkMuted
                        )
                        OutlinedButton(
                            onClick = { runCatching { partnerUriHandler.openUri(partner.targetUrl) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("partner_wallet_${partner.id}")
                        ) {
                            Text(
                                text = "Shop ${partner.displayName}",
                                color = LgColors.GoldBright,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open ${partner.displayName} official store",
                                tint = LgColors.GoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Text(
                    text = ExchangeAffiliateCatalog.ECOSYSTEM_DISCLOSURE_TEXT,
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
        }

        // 3c. Canadian CAD On-Ramps, Pro Charting & Trader OpSec Security Stack
        item {
            val opsecUriHandler = LocalUriHandler.current
            CyberFrameCard(title = "CANADIAN ON-RAMPS & TRADER OPSEC STACK") {
                Text(
                    text = "Fund smoothly in CAD with Canadian-regulated on-ramps, chart multi-timeframe setups, and harden your accounts with air-gapped signers, hardware FIDO2 2FA, and Swiss VPN protection.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LgColors.InkSecondary
                )

                Text(
                    text = "CANADIAN CAD ON-RAMPS & PRO CHARTING",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = LgColors.Turquoise
                )
                (ExchangeAffiliateCatalog.canadianOnRampPartners + ExchangeAffiliateCatalog.chartingPartners).forEach { partner ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                            .border(
                                width = 1.dp,
                                color = LgColors.Turquoise.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (partner.id == "tradingview") {
                                TradingViewBrandMark(
                                    iconSize = 22.dp,
                                    showWordmark = true,
                                    modifier = Modifier.weight(1f)
                                )
                            } else if (PartnerBrand.resolve(partner.displayName) != null) {
                                PartnerBrandWordmark(
                                    name = partner.displayName,
                                    logoSize = 24.dp,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Text(
                                    text = partner.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LgColors.InkPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.size(6.dp))
                            StatusPill(partner.badge, LgColors.Turquoise)
                        }
                        Text(
                            text = partner.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = LgColors.InkMuted
                        )
                        OutlinedButton(
                            onClick = { runCatching { opsecUriHandler.openUri(partner.targetUrl) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("partner_canadian_${partner.id}")
                        ) {
                            if (PartnerBrand.resolve(partner.displayName) != null) {
                                PartnerBrandLogo(name = partner.displayName, size = 18.dp)
                                Spacer(Modifier.size(8.dp))
                            }
                            Text(
                                text = "Open ${partner.displayName}",
                                color = LgColors.Turquoise,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open ${partner.displayName} in browser",
                                tint = LgColors.Turquoise,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "TRADER OPSEC & HARDWARE SECURITY",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = LgColors.GoldBright
                )
                ExchangeAffiliateCatalog.opsecPartners.forEach { partner ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                            .border(
                                width = 1.dp,
                                color = LgColors.Gold.copy(alpha = 0.38f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = partner.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = LgColors.GoldBright,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusPill(partner.badge, LgColors.GoldBright)
                        }
                        Text(
                            text = partner.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = LgColors.InkMuted
                        )
                        OutlinedButton(
                            onClick = { runCatching { opsecUriHandler.openUri(partner.targetUrl) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("partner_opsec_${partner.id}")
                        ) {
                            Text(
                                text = "Explore ${partner.displayName}",
                                color = LgColors.GoldBright,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open ${partner.displayName} official site",
                                tint = LgColors.GoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Text(
                    text = ExchangeAffiliateCatalog.SECURITY_ONRAMP_DISCLOSURE_TEXT,
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
        }

        // 4. Watch-Only Cold Wallet Tracker
        item {
            CyberFrameCard(title = "WATCH-ONLY COLD WALLETS") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = LgColors.Gold)
                    Text(
                        text = "Public addresses only — private keys are never stored on device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LgColors.InkSecondary
                    )
                }
                OutlinedTextField(
                    value = walletLabel,
                    onValueChange = { walletLabel = it },
                    label = { Text("Label (e.g. Ledger Main)") },
                    singleLine = true,
                    colors = circuitFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .circuitTextFieldBackdrop(drawBorder = false)
                )
                val networkSym = when (walletNetwork) {
                    "Bitcoin" -> "BTC"
                    "Ethereum" -> "ETH"
                    "Solana" -> "SOL"
                    else -> "ETH"
                }
                CoinDropdownSelector(
                    selectedSymbol = networkSym,
                    symbols = listOf("BTC", "ETH", "SOL"),
                    onSelectSymbol = { sym ->
                        walletNetwork = when (sym) {
                            "BTC" -> "Bitcoin"
                            "SOL" -> "Solana"
                            else -> "Ethereum"
                        }
                    },
                    label = "Cold Wallet Coin / Network",
                    displayLabelFor = { sym ->
                        when (sym) {
                            "BTC" -> "BTC · Bitcoin Network"
                            "ETH" -> "ETH · Ethereum Network"
                            "SOL" -> "SOL · Solana Network"
                            else -> sym
                        }
                    },
                    testTag = "vault_wallet_network_dropdown",
                    showCatalogScope = false
                )
                OutlinedTextField(
                    value = walletAddress,
                    onValueChange = { walletAddress = it },
                    label = { Text("Public Address") },
                    singleLine = true,
                    colors = circuitFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .circuitTextFieldBackdrop(drawBorder = false)
                )
                Button(
                    onClick = {
                        onAddWatchWallet(walletLabel, walletNetwork, walletAddress)
                        walletLabel = ""
                        walletAddress = ""
                    },
                    enabled = walletLabel.isNotBlank() && walletAddress.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text("Add Watch Address")
                }
            }
        }

        items(vaultState.watchWallets, key = { it.id }) { w ->
            val netSym = when (w.network.lowercase()) {
                "bitcoin" -> "BTC"
                "ethereum" -> "ETH"
                "solana" -> "SOL"
                else -> w.network.take(3).uppercase()
            }
            GlassPanelCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CoinAvatar(netSym, size = 28.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${w.label} (${w.network})", style = MaterialTheme.typography.titleMedium)
                            Text(w.address, style = MaterialTheme.typography.labelSmall, color = LgColors.CyanGlow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { onRemoveWatchWallet(w.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove watch address", tint = LgColors.InkMuted)
                    }
                }
            }
        }

        // 5. Support & Walkthrough Launch Card (matches Image 2)
        item {
            CyberFrameCard(title = "SUPPORT & WALKTHROUGH") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = LgColors.Gold, modifier = Modifier.size(32.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Need help navigating the desk?", style = MaterialTheme.typography.titleMedium)
                        Text("Open the interactive 3-card Support & Walkthrough hub.", style = MaterialTheme.typography.bodyMedium, color = LgColors.InkSecondary)
                    }
                }
                GoldMetallicButton(
                    text = "OPEN HELP & WALKTHROUGH",
                    onClick = onOpenHelpSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_help_hub_button")
                )
            }
        }

        // 6. Member Session, Membership & Billing, Welcome Screen & Social Media Links
        item {
            CyberFrameCard(title = "MEMBERSHIP, BILLING & SOCIAL") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = memberSession?.let { "${it.displayName} (${it.provider})" } ?: "LG Digital Member",
                            style = MaterialTheme.typography.titleMedium,
                            color = LgColors.GoldBright
                        )
                        Text(
                            text = if (membershipProfile.isEnrolled) {
                                "Google Play: ${membershipProfile.tier.title} (${membershipProfile.billingCycle.label}) · Ref ${membershipProfile.memberId}"
                            } else {
                                "Starter Desk (Free) · Upgrade or restore anytime via Google Play."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkSecondary
                        )
                    }
                    StatusPill(
                        text = if (membershipProfile.isEnrolled) membershipProfile.tier.title.uppercase() else "STARTER",
                        color = if (!membershipProfile.isEnrolled || membershipProfile.tier == MembershipTier.STARTER) LgColors.Turquoise else LgColors.GoldBright
                    )
                }
                GoldMetallicButton(
                    text = if (membershipProfile.isEnrolled) "MANAGE GOOGLE PLAY PLAN" else "UPGRADE VIA GOOGLE PLAY",
                    onClick = onOpenMembershipBilling,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_open_membership_billing_button")
                )
                OutlinedButton(
                    onClick = onOpenWelcomeSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("vault_open_welcome_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Login,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp).padding(end = 4.dp)
                    )
                    Text("Welcome & Sign In", maxLines = 1)
                }
                Text("CONNECT ON SOCIAL MEDIA", style = MaterialTheme.typography.labelMedium, color = LgColors.Gold)
                SocialMediaLinksBar(compact = false)
            }
        }
    }
}

@Composable
private fun ChannelToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.6f))
            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = LgColors.CyanGlow, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = LgColors.InkPrimary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = LgColors.ObsidianBg, checkedTrackColor = LgColors.Turquoise)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpWalkthroughSheet(
    onDismiss: () -> Unit,
    onAskAiHelp: (String) -> Unit,
    onOpenFullWalkthrough: () -> Unit = {}
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LgColors.PanelSlate
    ) {
        HelpWalkthroughContent(
            onAskAiHelp = { prompt ->
                onDismiss()
                onAskAiHelp(prompt)
            },
            onOpenFullWalkthrough = {
                onDismiss()
                onOpenFullWalkthrough()
            }
        )
    }
}

@Composable
fun HelpWalkthroughContent(
    onAskAiHelp: (String) -> Unit,
    onOpenFullWalkthrough: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var walkthroughStep by remember { mutableStateOf(0) }
    val uriHandler = LocalUriHandler.current
    val steps = remember {
        listOf(
            "1. Practice Risk-Free First" to "LG Digital starts in Paper Mode with simulated USD/CAD funds. Test trades, strategies, and charts with zero real money or API keys.",
            "2. Search 3 Exchanges" to "Tap any coin picker to browse live markets across Kraken Pro, Coinbase Advanced, and NDAX Canada.",
            "3. Connect Trade-Only Keys" to "Ready for live trading? Create an API key on your exchange with Withdrawals OFF, then scan its QR code or paste it into our AES-256 hardware vault.",
            "4. Built-In Safety Guards" to "Set your max order size, Stop-Loss / Take-Profit, and Exit-Only Drawdown Lock (pauses new buys during dips while keeping protective exits active).",
            "5. Ask the AI Copilot" to "Tap the floating AI chat button on any tab to ask plain-English questions about a coin, chart trend, or risk setting before you trade.",
            "6. Export & Sync Anytime" to "View trade receipts in Account, export clean CSV ledgers with one tap, or sign in with Google to back up your settings."
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CyberFrameCard(title = "CONTACT") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Email,
                    contentDescription = "Support contact email",
                    tint = LgColors.Gold,
                    modifier = Modifier.size(36.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("LG Digital Desk Support", style = MaterialTheme.typography.titleMedium, color = LgColors.InkPrimary)
                    Text("8 Compatible Exchanges · Plain-English Guides & Support", style = MaterialTheme.typography.bodyMedium, color = LgColors.InkSecondary)
                }
            }
            SocialMediaLinksBar(compact = true)
        }

        CyberFrameCard(title = "QUICK START GUIDE") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_walkthrough_bot),
                    contentDescription = "LG Digital interactive walkthrough guide",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, LgColors.Gold.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(steps[walkthroughStep].first, style = MaterialTheme.typography.titleMedium, color = LgColors.CyanGlow)
                    Text(steps[walkthroughStep].second, style = MaterialTheme.typography.bodyMedium, color = LgColors.InkSecondary)
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                steps.indices.chunked(3).forEach { rowIdx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowIdx.forEach { idx ->
                            FilterChip(
                                selected = walkthroughStep == idx,
                                onClick = { walkthroughStep = idx },
                                label = { Text("Step ${idx + 1}") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            GoldMetallicButton(
                text = "OPEN FULL STEP-BY-STEP GUIDE",
                onClick = onOpenFullWalkthrough,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("walkthrough_open_full_guide_button")
            )
            OutlinedButton(
                onClick = { runCatching { uriHandler.openUri("https://lg-digital.ca/how-it-works") } },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("walkthrough_open_website_link")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = LgColors.GoldBright,
                    modifier = Modifier.padding(end = 6.dp).size(18.dp)
                )
                Text("Watch Short Video Guides on lg-digital.ca", color = LgColors.GoldBright)
            }
        }

        CyberFrameCard(title = "SUPPORT") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = LgColors.CyanGlow)
                Text(
                    text = "Ask AI Copilot for a live system check and strategy walkthrough.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LgColors.InkSecondary
                )
            }
            GoldMetallicButton(
                text = "GET HELP",
                onClick = {
                    onAskAiHelp("Give me a quick guided walkthrough of my active LG Digital desk, current risk guard settings, and how to test a paper trade safely.")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("help_get_help_button")
            )
            OutlinedButton(
                onClick = { runCatching { uriHandler.openUri("https://lg-digital.ca/#concierge") } },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("help_book_concierge_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Book a live 1-on-1 human setup call on lg-digital.ca",
                    tint = LgColors.Turquoise,
                    modifier = Modifier.padding(end = 6.dp).size(18.dp)
                )
                Text("Book 1-on-1 Live Setup Call · lg-digital.ca", color = LgColors.Turquoise)
            }
            Text(
                text = "Optional live human video onboarding for exchange API setup, risk guards, or ASIC hardware planning. We never ask for passwords, seed phrases, or withdrawal permissions.",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
