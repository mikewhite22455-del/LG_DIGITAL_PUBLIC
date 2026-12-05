package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.TwoMinersAccountSnapshot
import com.example.data.remote.TwoMinersPoolLiveStat
import com.example.data.remote.TwoMinersPublicClient
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.domain.models.MarketTicker
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.LgColors
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import kotlinx.coroutines.launch
import java.util.Locale

private val TwoMinersTeal = Color(0xFF00C2A8)

/**
 * Live 2Miners Hub inside Research -> Miner:
 * 1. Live 2Miners Wallet & Worker Monitor (paste any 2Miners payout address for ZEC, KAS, ETC, RVN, ERG, FLUX, CKB)
 * 2. Live 2Miners Public Pool Stats Board (pool hashrate, miners online, block height, 64-block luck %, CAD/USD daily payout)
 */
@Composable
fun TwoMinersLiveHubSection(
    tickers: List<MarketTicker>,
    selectedFiat: BaseFiatCurrency,
    usdToCadRate: Double,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val client = remember { TwoMinersPublicClient() }
    val fx = if (selectedFiat == BaseFiatCurrency.CAD) usdToCadRate.takeIf { it in 0.8..2.5 } ?: 1.38 else 1.0

    val saved = remember { TwoMinersPublicClient.loadSavedWallet(context) }
    var walletCoin by remember { mutableStateOf(saved?.coinCode ?: "ZEC") }
    var walletAddress by remember { mutableStateOf(saved?.address ?: "") }
    var accountLoading by remember { mutableStateOf(false) }
    var accountError by remember { mutableStateOf<String?>(null) }
    var accountSnap by remember { mutableStateOf<TwoMinersAccountSnapshot?>(null) }

    var poolsLoading by remember { mutableStateOf(false) }
    var poolsError by remember { mutableStateOf<String?>(null) }
    var poolStats by remember { mutableStateOf<List<TwoMinersPoolLiveStat>>(emptyList()) }

    fun loadPools() {
        scope.launch {
            poolsLoading = true
            poolsError = null
            client.fetchAllPoolStats(tickers)
                .onSuccess { list -> poolStats = list }
                .onFailure { err -> poolsError = err.localizedMessage ?: "2Miners pools unavailable" }
            poolsLoading = false
        }
    }

    fun loadAccount(coin: String, addr: String, saveOnSuccess: Boolean) {
        if (addr.trim().length < 12) {
            accountError = "Enter a valid $coin wallet address mined on 2Miners."
            return
        }
        scope.launch {
            accountLoading = true
            accountError = null
            client.fetchAccount(coin, addr)
                .onSuccess { snap ->
                    accountSnap = snap
                    if (saveOnSuccess) TwoMinersPublicClient.saveWallet(context, coin, addr)
                }
                .onFailure { err ->
                    accountError = err.localizedMessage ?: "No active 2Miners stats found for this $coin address."
                }
            accountLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadPools()
        if (walletAddress.length >= 12) {
            loadAccount(walletCoin, walletAddress, saveOnSuccess = false)
        }
    }

    val coinPriceUsd = remember(tickers, poolStats, walletCoin) {
        tickers.firstOrNull { it.symbol.equals(walletCoin, ignoreCase = true) }?.priceUsd?.takeIf { it > 0.0 }
            ?: poolStats.firstOrNull { it.meta.code.equals(walletCoin, ignoreCase = true) }?.coinPriceUsd
            ?: 0.0
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("twominers_live_hub_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. LIVE 2MINERS WALLET & WORKER MONITOR
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(TwoMinersTeal)
                        )
                        Text(
                            text = "2MINERS LIVE API · READ-ONLY",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TwoMinersTeal
                        )
                    }
                    Text(
                        text = "2Miners Wallet & Worker Monitor",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = NiceHashColors.InkWhite
                    )
                }
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri("https://2miners.com/") } },
                    border = BorderStroke(1.dp, TwoMinersTeal.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 38.dp)
                ) {
                    Text(
                        text = "2Miners",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = TwoMinersTeal
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open 2Miners",
                        tint = TwoMinersTeal,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Coin Picker Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TwoMinersPublicClient.SUPPORTED_COINS.forEach { meta ->
                    val sel = walletCoin == meta.code
                    FilterChip(
                        selected = sel,
                        onClick = { walletCoin = meta.code },
                        leadingIcon = { NiceHashCoinLogoBadge(symbol = meta.code, size = 18.dp) },
                        label = {
                            Text(
                                text = meta.code,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TwoMinersTeal,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite
                        ),
                        modifier = Modifier.testTag("twominers_wallet_coin_${meta.code.lowercase(Locale.US)}")
                    )
                }
            }

            OutlinedTextField(
                value = walletAddress,
                onValueChange = { walletAddress = it.trim() },
                label = { Text("Your $walletCoin 2Miners Wallet Address") },
                placeholder = { Text("Paste public $walletCoin payout address…") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TwoMinersTeal,
                    unfocusedBorderColor = NiceHashColors.BorderHairline,
                    focusedTextColor = NiceHashColors.InkWhite,
                    unfocusedTextColor = NiceHashColors.InkWhite,
                    focusedLabelColor = TwoMinersTeal,
                    unfocusedLabelColor = NiceHashColors.InkMuted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("twominers_wallet_address_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { loadAccount(walletCoin, walletAddress, saveOnSuccess = true) },
                    enabled = !accountLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TwoMinersTeal,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("twominers_track_wallet_button")
                ) {
                    if (accountLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = NiceHashColors.Charcoal
                        )
                    } else {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (accountLoading) "Syncing…" else "Track Live Wallet",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp
                    )
                }
                if (accountSnap != null || walletAddress.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            TwoMinersPublicClient.clearWallet(context)
                            walletAddress = ""
                            accountSnap = null
                            accountError = null
                        },
                        border = BorderStroke(1.dp, NiceHashColors.BorderHairline),
                        modifier = Modifier.heightIn(min = 46.dp)
                    ) {
                        Text("Clear", color = NiceHashColors.InkSecondary, fontSize = 12.sp)
                    }
                }
            }

            accountError?.let { err ->
                Text(
                    text = err,
                    fontFamily = DmMonoFontFamily,
                    fontSize = 11.sp,
                    color = NiceHashColors.LossRed
                )
            }

            // LIVE ACCOUNT SNAPSHOT
            accountSnap?.let { snap ->
                val reward24hFiat = snap.reward24hCoin * coinPriceUsd * fx
                val unpaidFiat = snap.unpaidBalanceCoin * coinPriceUsd * fx
                val payoutPct = if (snap.minPayoutCoin > 0.0) {
                    (snap.unpaidBalanceCoin / snap.minPayoutCoin).toFloat().coerceIn(0f, 1f)
                } else 0f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NiceHashColors.Charcoal)
                        .border(1.dp, TwoMinersTeal.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${snap.coinCode} · ${snap.workersOnline} Online / ${snap.workersOffline} Offline",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TwoMinersTeal
                        )
                        Text(
                            text = "24h: ${NiceHashProfitLabEngine.formatFiatAmount(reward24hFiat, selectedFiat)}",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = NiceHashColors.Yellow
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Current", snap.currentHashrateLabel, TwoMinersTeal, Modifier.weight(1f))
                        MetricTile("24h Avg", snap.avgHashrateLabel, LgColors.Gold, Modifier.weight(1f))
                        MetricTile(
                            "Unpaid",
                            NiceHashProfitLabEngine.formatFiatAmount(unpaidFiat, selectedFiat),
                            NiceHashColors.ProfitTeal,
                            Modifier.weight(1f)
                        )
                    }
                    // Payout Progress Bar
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Payout Progress (${"%.4f".format(Locale.US, snap.unpaidBalanceCoin)} / ${snap.minPayoutCoin} ${snap.coinCode})",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 10.sp,
                                color = NiceHashColors.InkSecondary
                            )
                            Text(
                                text = "${(payoutPct * 100f).toInt()}%",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = TwoMinersTeal
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2B2F36))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(payoutPct.coerceAtLeast(0.03f))
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(TwoMinersTeal)
                            )
                        }
                    }

                    if (snap.workers.isNotEmpty()) {
                        Text(
                            text = "WORKERS (${snap.workers.size})",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = NiceHashColors.InkMuted
                        )
                        val isSol = TwoMinersPublicClient.SUPPORTED_COINS
                            .firstOrNull { it.code == snap.coinCode }
                            ?.benchmarkUnit?.contains("Sol", ignoreCase = true) == true
                        snap.workers.take(8).forEach { w ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NiceHashColors.CardElevated)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (w.offline) NiceHashColors.LossRed else TwoMinersTeal)
                                    )
                                    Text(
                                        text = w.name,
                                        fontFamily = DmMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = NiceHashColors.InkWhite
                                    )
                                }
                                Text(
                                    text = TwoMinersPublicClient.formatHashrate(w.currentHashrate, isSol),
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = if (w.offline) NiceHashColors.LossRed else TwoMinersTeal
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. LIVE 2MINERS MULTI-COIN POOL BOARD
        NiceHashBrandedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LIVE 2MINERS POOLS (${poolStats.size})",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = TwoMinersTeal
                    )
                    Text(
                        text = "Real-time pool hashrate, active miners, 64-block luck & 1% PPLNS daily payout (${selectedFiat.code})",
                        fontFamily = NiceHashFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.InkSecondary
                    )
                }
                OutlinedButton(
                    onClick = { loadPools() },
                    enabled = !poolsLoading,
                    border = BorderStroke(1.dp, TwoMinersTeal.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 38.dp)
                ) {
                    if (poolsLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = TwoMinersTeal)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh 2Miners pools", tint = TwoMinersTeal, modifier = Modifier.size(15.dp))
                    }
                }
            }

            poolsError?.let { err ->
                Text(err, fontFamily = DmMonoFontFamily, fontSize = 11.sp, color = NiceHashColors.LossRed)
            }

            if (poolStats.isEmpty() && poolsLoading) {
                Text(
                    text = "Connecting to 2Miners public API (ZEC, KAS, ETC, RVN, ERG, FLUX, CKB)…",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.sp,
                    color = NiceHashColors.InkMuted
                )
            } else {
                poolStats.forEach { stat ->
                    val dailyFiat = stat.estDailyUsdForBenchmark * fx
                    val lucky = stat.luckPct <= 105.0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NiceHashColors.CardElevated)
                            .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(12.dp))
                            .clickable { runCatching { uriHandler.openUri(stat.poolUrl) } }
                            .padding(11.dp)
                            .testTag("twominers_pool_card_${stat.meta.code.lowercase(Locale.US)}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NiceHashCoinLogoBadge(symbol = stat.meta.code, size = 30.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${stat.meta.name} (${stat.meta.code}) · ${stat.meta.algorithm}",
                                    fontFamily = NiceHashFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = NiceHashColors.InkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${stat.poolHashrateLabel} · ${stat.minersTotal} miners · Blk #${stat.blockHeight}",
                                    fontFamily = DmMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = NiceHashColors.InkSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${NiceHashProfitLabEngine.formatFiatAmount(dailyFiat, selectedFiat)}/d",
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = NiceHashColors.Yellow
                                )
                                Text(
                                    text = "Luck ${"%.0f".format(Locale.US, stat.luckPct)}%",
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (lucky) TwoMinersTeal else NiceHashColors.LossRed
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ref: ${stat.meta.benchmarkLabel} · 1.0% PPLNS · Min ${stat.meta.minPayoutCoin} ${stat.meta.code}",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 9.5.sp,
                                color = NiceHashColors.InkMuted
                            )
                            Text(
                                text = "Open Pool ↗",
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = TwoMinersTeal
                            )
                        }
                    }
                }
            }
        }
    }
}
