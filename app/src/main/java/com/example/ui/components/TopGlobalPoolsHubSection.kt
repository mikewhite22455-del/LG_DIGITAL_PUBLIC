package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ExchangeAffiliateCatalog
import com.example.data.remote.ViaBtcPublicClient
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.engine.PoolProfitCompareEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.domain.models.MarketTicker
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.LgColors
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import kotlinx.coroutines.launch
import java.util.Locale

private val ViaBtcTeal = Color(0xFF1CE8D0)

private data class GlobalPoolRankItem(
    val rank: Int,
    val name: String,
    val sharePct: Double,
    val feeLabel: String,
    val payoutStyle: String,
    val topCoins: String,
    val url: String,
    val hasLiveApi: Boolean = false
)

private fun resolvedViaBtcPartnerUrl(): String =
    ExchangeAffiliateCatalog.miningPoolPartners
        .firstOrNull { it.id == "viabtc" }
        ?.targetUrl
        ?: "https://www.viabtc.com/signup?refer=2383321"

private val BIGGEST_GLOBAL_POOLS: List<GlobalPoolRankItem>
    get() = listOf(
        GlobalPoolRankItem(1, "Foundry USA", 30.4, "0–1% FPPS", "Institutional FPPS", "BTC", "https://foundrydigital.com/foundry-usa-pool/"),
        GlobalPoolRankItem(2, "AntPool", 23.1, "2.5–4% FPPS", "FPPS / PPLNS", "BTC · LTC+DOGE · KAS · ETC · ZEC", "https://www.antpool.com/"),
        GlobalPoolRankItem(3, "ViaBTC", 13.4, "2% PPLNS · 4% PPS+", "PPS+ · Hourly Auto-Convert", "BTC · LTC+DOGE · KAS · BCH · ETC · ZEC · CKB", resolvedViaBtcPartnerUrl(), hasLiveApi = true),
        GlobalPoolRankItem(4, "F2Pool", 11.2, "2.5–4% PPS+", "PPS+ Daily", "BTC · LTC+DOGE · KAS · ETC · CKB · ZEC", "https://www.f2pool.com/"),
        GlobalPoolRankItem(5, "NiceHash", 6.8, "2% Seller · 3% Buyer", "Real-Time BTC Marketplace", "25+ Algos · Paid in BTC", resolvedNiceHashAffiliateUrl(NICEHASH_MARKETPLACE_BASE_URL), hasLiveApi = true),
        GlobalPoolRankItem(6, "SpiderPool", 4.9, "2.0% FPPS", "FPPS", "BTC · BCH · LTC+DOGE", "https://www.spiderpool.com/"),
        GlobalPoolRankItem(7, "Luxor Mining", 3.6, "2.5% FPPS", "FPPS + Hashprice", "BTC · LTC+DOGE · ZEC · DASH", "https://mining.luxor.tech/"),
        GlobalPoolRankItem(8, "Braiins Pool", 2.8, "2.0% FPPS (0% BOS+)", "FPPS · Stratum V2", "BTC", "https://braiins.com/pool"),
        GlobalPoolRankItem(9, "2Miners", 1.9, "1% PPLNS · 1.5% SOLO", "Altcoin PPLNS + BTC Payouts", "ZEC · KAS · ETC · RVN · ERG · FLUX · CKB", "https://2miners.com/", hasLiveApi = true)
    )

private data class ViaBtcCoinMeta(
    val coin: String,
    val title: String,
    val algo: String,
    val stratum: String,
    val poolUrl: String,
    val note: String
)

private val VIABTC_COINS_META: List<ViaBtcCoinMeta>
    get() {
        val viaUrl = resolvedViaBtcPartnerUrl()
        return listOf(
            ViaBtcCoinMeta("BTC", "Bitcoin", "SHA-256", "stratum+tcp://btc.viabtc.io:3333", viaUrl, "2% PPLNS · 4% PPS+"),
            ViaBtcCoinMeta("LTC", "Litecoin + DOGE", "Scrypt Merged", "stratum+tcp://ltc.viabtc.io:3333", viaUrl, "Free DOGE merged payout"),
            ViaBtcCoinMeta("KAS", "Kaspa", "kHeavyHash", "stratum+tcp://kas.viabtc.io:3333", viaUrl, "2% PPLNS · 4% PPS+"),
            ViaBtcCoinMeta("BCH", "Bitcoin Cash", "SHA-256", "stratum+tcp://bch.viabtc.io:3333", viaUrl, "2% PPLNS · 4% PPS+"),
            ViaBtcCoinMeta("ETC", "Ethereum Classic", "Etchash", "stratum+tcp://etc.viabtc.io:3333", viaUrl, "2% PPLNS · 4% PPS+"),
            ViaBtcCoinMeta("ZEC", "Zcash", "Equihash", "stratum+tcp://zec.viabtc.io:3333", viaUrl, "2% PPLNS · 4% PPS+"),
            ViaBtcCoinMeta("CKB", "Nervos CKB", "Eaglesong", "stratum+tcp://ckb.viabtc.io:3333", viaUrl, "2% PPLNS · 4% PPS+"),
            ViaBtcCoinMeta("DASH", "Dash", "X11", "stratum+tcp://dash.viabtc.io:3333", viaUrl, "2% PPLNS · 4% PPS+")
        )
    }

/**
 * Top Global Pools Hub inside Research -> Miner:
 * 1. World's Biggest Pools Ranked by Hashrate Share & Best Payouts (Foundry USA, AntPool, ViaBTC, F2Pool, NiceHash, SpiderPool, Luxor, Braiins + 2Miners)
 * 2. ViaBTC Live Multi-Coin Payouts & Stratum Setup (via live ViaBtcPublicClient)
 * 3. Embedded 2Miners Live Altcoin Pool & Public Wallet Worker Monitor right underneath
 */
@Composable
fun TopGlobalPoolsHubSection(
    tickers: List<MarketTicker>,
    selectedFiat: BaseFiatCurrency,
    usdToCadRate: Double,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val viaClient = remember { ViaBtcPublicClient() }
    val fx = if (selectedFiat == BaseFiatCurrency.CAD) usdToCadRate.takeIf { it in 0.8..2.5 } ?: 1.38 else 1.0

    var viaLoading by remember { mutableStateOf(false) }
    var viaError by remember { mutableStateOf<String?>(null) }
    var viaQuotes by remember { mutableStateOf<List<PoolProfitCompareEngine.ViaBtcCoinQuote>>(emptyList()) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    fun loadViaBtc() {
        scope.launch {
            viaLoading = true
            viaError = null
            viaClient.fetchCoinQuotes()
                .onSuccess { viaQuotes = it }
                .onFailure { viaError = it.message ?: "Unable to reach ViaBTC public API." }
            viaLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadViaBtc()
    }

    val quoteByCoin = remember(viaQuotes) {
        viaQuotes.associateBy { it.coin.uppercase(Locale.US) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_global_pools_hub_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1) WORLD'S BIGGEST POOLS LEADERBOARD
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
                                .background(ViaBtcTeal)
                        )
                        Text(
                            text = "BIGGEST GLOBAL POOLS FIRST · BEST PAYOUTS",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = ViaBtcTeal
                        )
                    }
                    Text(
                        text = "Top Global Mining Pools & ViaBTC Live",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = NiceHashColors.InkWhite
                    )
                    Text(
                        text = "World's largest pools ranked first (Foundry USA, AntPool, ViaBTC, F2Pool, NiceHash) + 2Miners altcoins below.",
                        fontFamily = NiceHashFontFamily,
                        fontSize = 11.5.sp,
                        color = NiceHashColors.InkMuted
                    )
                }

                Button(
                    onClick = { loadViaBtc() },
                    enabled = !viaLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ViaBtcTeal,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("viabtc_refresh_button")
                ) {
                    if (viaLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = NiceHashColors.Charcoal
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh ViaBTC", modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (viaLoading) "Sync" else "Sync",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BIGGEST_GLOBAL_POOLS.forEach { pool ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NiceHashColors.CardElevated)
                            .border(
                                width = 1.dp,
                                color = if (pool.rank <= 3) NiceHashColors.Yellow.copy(alpha = 0.45f) else NiceHashColors.BorderHairline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { runCatching { uriHandler.openUri(pool.url) } }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("global_pool_rank_${pool.rank}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "#${pool.rank}",
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = if (pool.rank <= 3) NiceHashColors.Yellow else NiceHashColors.InkMuted
                                )
                                PartnerBrandWordmark(
                                    name = pool.name,
                                    logoSize = 24.dp,
                                    fontSize = 13.5.sp
                                )
                                if (pool.hasLiveApi) {
                                    Text(
                                        text = "LIVE API",
                                        fontFamily = DmMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = ViaBtcTeal,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(ViaBtcTeal.copy(alpha = 0.14f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${pool.feeLabel} · ${pool.payoutStyle}",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 10.sp,
                                color = NiceHashColors.Yellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pool.topCoins,
                                fontFamily = NiceHashFontFamily,
                                fontSize = 10.5.sp,
                                color = NiceHashColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${"%.1f".format(Locale.US, pool.sharePct)}%",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (pool.rank <= 3) ViaBtcTeal else NiceHashColors.InkWhite
                            )
                            Text(
                                text = "share",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 9.sp,
                                color = NiceHashColors.InkMuted
                            )
                        }
                    }
                }
            }
        }

        // 2) VIABTC LIVE MULTI-COIN PAYOUTS & STRATUM SETUP
        NiceHashBrandedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PartnerBrandWordmark(
                        name = "ViaBTC",
                        logoSize = 24.dp,
                        fontSize = 15.sp,
                        customSuffix = "LIVE DESK (${selectedFiat.code})"
                    )
                    Text(
                        text = "Live Payouts, LTC+DOGE Merged & Stratum URLs",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = NiceHashColors.InkSecondary
                    )
                }
                Button(
                    onClick = { runCatching { uriHandler.openUri(resolvedViaBtcPartnerUrl()) } },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ViaBtcTeal.copy(alpha = 0.16f),
                        contentColor = ViaBtcTeal
                    ),
                    border = BorderStroke(1.dp, ViaBtcTeal.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("viabtc_join_referral_button")
                ) {
                    Text(
                        text = if (viaQuotes.isNotEmpty()) "Join ViaBTC (${viaQuotes.size})" else "Join ViaBTC",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp
                    )
                }
            }

            copiedNotice?.let { msg ->
                Text(
                    text = msg,
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = ViaBtcTeal
                )
            }

            viaError?.let { err ->
                Text(
                    text = err,
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = NiceHashColors.LossRed
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VIABTC_COINS_META.forEach { meta ->
                    val live = quoteByCoin[meta.coin]
                    val fiatPerUnit = (live?.unitOutputUsd ?: 0.0) * fx
                    val unitLabel = live?.hashUnit?.ifBlank { "unit" } ?: "unit"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NiceHashColors.CardElevated)
                            .border(
                                width = 1.dp,
                                color = if (live != null) ViaBtcTeal.copy(alpha = 0.35f) else NiceHashColors.BorderHairline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp)
                            .testTag("viabtc_coin_card_${meta.coin.lowercase(Locale.US)}"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${meta.coin} · ${meta.title}",
                                    fontFamily = NiceHashFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = NiceHashColors.InkWhite
                                )
                                Text(
                                    text = "${meta.algo} · ${meta.note}",
                                    fontFamily = DmMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = NiceHashColors.InkMuted
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (fiatPerUnit > 0.0) {
                                        "${NiceHashProfitLabEngine.formatFiatAmount(fiatPerUnit, selectedFiat)}/$unitLabel/d"
                                    } else {
                                        "Live on sync"
                                    },
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = ViaBtcTeal
                                )
                                if (live != null && live.unitOutputCoin > 0.0) {
                                    Text(
                                        text = "${"%.6f".format(Locale.US, live.unitOutputCoin)} ${meta.coin}/$unitLabel",
                                        fontFamily = DmMonoFontFamily,
                                        fontSize = 9.5.sp,
                                        color = NiceHashColors.InkMuted
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = meta.stratum,
                                fontFamily = DmMonoFontFamily,
                                fontSize = 10.sp,
                                color = LgColors.InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(meta.stratum))
                                    copiedNotice = "Copied ${meta.coin} ViaBTC stratum URL"
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("viabtc_copy_stratum_${meta.coin.lowercase(Locale.US)}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy ${meta.coin} ViaBTC stratum URL",
                                    tint = NiceHashColors.Yellow,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { runCatching { uriHandler.openUri(meta.poolUrl) } },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("viabtc_open_${meta.coin.lowercase(Locale.US)}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open ${meta.coin} on ViaBTC",
                                    tint = ViaBtcTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3) ALSO INCLUDED ALONGSIDE: 2MINERS LIVE ALTCOIN POOLS & PUBLIC WALLET WORKER MONITOR
        TwoMinersLiveHubSection(
            tickers = tickers,
            selectedFiat = selectedFiat,
            usdToCadRate = usdToCadRate
        )
    }
}
