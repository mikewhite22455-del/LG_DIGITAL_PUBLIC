package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.ExchangeAffiliateCatalog
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import com.example.viewmodel.NiceHashArbitrageUiState
import java.util.Locale

const val NICEHASH_MY_MARKETPLACE_URL = "https://www.nicehash.com/marketplace"
const val NICEHASH_MARKETPLACE_BASE_URL = "https://www.nicehash.com/marketplace"
const val NICEHASH_ALGORITHM_BASE_URL = "https://www.nicehash.com/algorithm"
const val NICEHASH_EASYMINING_URL = "https://www.nicehash.com/easymining"
const val NICEHASH_MINING_URL = "https://www.nicehash.com/mining"

private val VERIFIED_NICEHASH_ALGO_SLUGS = setOf(
    "scrypt", "sha256", "x11", "neoscrypt", "daggerhashimoto", "equihash",
    "sha256asicboost", "zhash", "randomxmonero", "eaglesong", "kawpow",
    "beamv3", "octopus", "autolykos", "etchash", "verushash", "kheavyhash",
    "nexapow", "alephium"
)

fun niceHashMarketplaceUrlForAlgo(algorithm: String?): String {
    val slug = algorithm.orEmpty()
        .trim()
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "")
    return if (slug in VERIFIED_NICEHASH_ALGO_SLUGS) {
        "$NICEHASH_ALGORITHM_BASE_URL/$slug"
    } else {
        NICEHASH_MARKETPLACE_BASE_URL
    }
}

fun normalizeNiceHashWebUrl(raw: String?): String {
    val url = raw.orEmpty().trim()
    if (url.isBlank() || !url.startsWith("https://www.nicehash.com/")) {
        return NICEHASH_MARKETPLACE_BASE_URL
    }
    return when {
        url.startsWith("https://www.nicehash.com/my/easymining") -> NICEHASH_EASYMINING_URL
        url.startsWith("https://www.nicehash.com/my/marketplace") -> NICEHASH_MARKETPLACE_BASE_URL
        url.startsWith("https://www.nicehash.com/my/mining") ||
            url.startsWith("https://www.nicehash.com/my/rigs") -> NICEHASH_MINING_URL
        url.startsWith("https://www.nicehash.com/marketplace/") -> {
            val slug = url.removePrefix("https://www.nicehash.com/marketplace/")
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore('/')
            niceHashMarketplaceUrlForAlgo(slug)
        }
        else -> url
    }
}

fun niceHashVirtualPackageBuyUrl(
    packageId: String?,
    coinSymbol: String?,
    isTeam: Boolean,
    explicitUrl: String? = null
): String {
    if (!explicitUrl.isNullOrBlank() && explicitUrl.startsWith("https://www.nicehash.com/")) {
        return normalizeNiceHashWebUrl(explicitUrl)
    }
    return NICEHASH_EASYMINING_URL
}

/**
 * Returns the configured NiceHash affiliate URL from Secrets/BuildConfig when active,
 * otherwise normalizes and returns the official NiceHash destination URL.
 */
fun resolvedNiceHashAffiliateUrl(fallbackUrl: String = NICEHASH_MARKETPLACE_BASE_URL): String {
    val activeAffiliate = ExchangeAffiliateCatalog.miningPoolPartners
        .firstOrNull { it.id == "nicehash" }
        ?.takeIf { it.isAffiliateActive }
        ?.targetUrl
    return activeAffiliate ?: normalizeNiceHashWebUrl(fallbackUrl)
}

/** Crisp vector NiceHash yellow-on-charcoal emblem mark. */
@Composable
fun NiceHashMarkLogo(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.ic_nicehash_mark),
        contentDescription = "NiceHash Logo",
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape((size.value * 0.22f).dp))
            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.45f), RoundedCornerShape((size.value * 0.22f).dp))
    )
}

/** Authentic NiceHash wordmark lockup: yellow mark + "Nice" (white) + "Hash" (signature yellow) in Open Sans Bold. */
@Composable
fun NiceHashWordmark(
    markSize: Dp = 30.dp,
    fontSize: TextUnit = 20.sp,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NiceHashMarkLogo(size = markSize)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = NiceHashColors.InkWhite,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = fontSize,
                            letterSpacing = (-0.4).sp
                        )
                    ) {
                        append("Nice")
                    }
                    withStyle(
                        SpanStyle(
                            color = NiceHashColors.Yellow,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = fontSize,
                            letterSpacing = (-0.4).sp
                        )
                    ) {
                        append("Hash")
                    }
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    color = NiceHashColors.YellowBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Branded pill or button linking directly to NiceHash with official-style logo mark + Open Sans font. */
@Composable
fun NiceHashBrandedLinkButton(
    text: String,
    url: String,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    compact: Boolean = false,
    testTagName: String? = null
) {
    val uriHandler = LocalUriHandler.current
    val safeUrl = remember(url) {
        if (url.startsWith("https://www.nicehash.com/")) resolvedNiceHashAffiliateUrl(url) else url
    }
    val baseMod = if (testTagName != null) modifier.testTag(testTagName) else modifier

    if (compact) {
        Row(
            modifier = baseMod
                .clip(RoundedCornerShape(999.dp))
                .background(if (filled) NiceHashColors.Yellow else NiceHashColors.Charcoal)
                .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                .clickable { runCatching { uriHandler.openUri(safeUrl) } }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            NiceHashMarkLogo(size = 16.dp)
            Text(
                text = text,
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = if (filled) NiceHashColors.Charcoal else NiceHashColors.Yellow,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open NiceHash",
                tint = if (filled) NiceHashColors.Charcoal else NiceHashColors.Yellow,
                modifier = Modifier.size(13.dp)
            )
        }
    } else if (filled) {
        Button(
            onClick = { runCatching { uriHandler.openUri(safeUrl) } },
            colors = ButtonDefaults.buttonColors(
                containerColor = NiceHashColors.Yellow,
                contentColor = NiceHashColors.Charcoal
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = baseMod.heightIn(min = 48.dp)
        ) {
            NiceHashMarkLogo(size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = NiceHashColors.Charcoal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open NiceHash",
                tint = NiceHashColors.Charcoal,
                modifier = Modifier.size(15.dp)
            )
        }
    } else {
        OutlinedButton(
            onClick = { runCatching { uriHandler.openUri(safeUrl) } },
            border = BorderStroke(1.2.dp, NiceHashColors.Yellow.copy(alpha = 0.75f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = NiceHashColors.Charcoal.copy(alpha = 0.88f),
                contentColor = NiceHashColors.Yellow
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = baseMod.heightIn(min = 48.dp)
        ) {
            NiceHashMarkLogo(size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = NiceHashColors.Yellow,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open NiceHash",
                tint = NiceHashColors.Yellow,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/** Coin logo avatar with NiceHash-styled dark ring for crisp contrast on dark charcoal cards. */
@Composable
fun NiceHashCoinLogoBadge(
    symbol: String,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val primarySym = symbol.trim().uppercase(Locale.US).substringBefore("/").ifBlank { "BTC" }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(NiceHashColors.Charcoal)
            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        CoinAvatar(symbol = primarySym, size = size - 2.dp)
    }
}

/** NiceHash signature charcoal + amber-gold gradient card container. */
@Composable
fun NiceHashBrandedCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        NiceHashColors.CardDark,
                        NiceHashColors.Charcoal,
                        Color(0xFF1F1B12L)
                    )
                )
            )
            .border(
                width = if (highlightBorder) 1.5.dp else 1.dp,
                color = if (highlightBorder) NiceHashColors.Yellow.copy(alpha = 0.85f)
                else NiceHashColors.Yellow.copy(alpha = 0.35f),
                shape = shape
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/**
 * Prominent Home Screen middle preview & launch card advertising the
 * "NiceHash Mining Profit Optimizing Toolkit" with NiceHash logo, coin logos,
 * live top optimizer snapshot, and branded NiceHash links.
 */
@Composable
fun NiceHashToolkitHomePreviewCard(
    state: NiceHashArbitrageUiState,
    onOpenNiceHashToolkitTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fresh = marketQuotesFresh(state.optimizerScannedAtMs)
    val topBuyer = state.buyerOptimizerTop10.firstOrNull()?.takeIf { fresh }
    val topSeller = state.sellerOptimizerTop10.firstOrNull()?.takeIf { fresh }
    val featuredCoins = listOf("BTC", "LTC", "DOGE", "KAS", "ZEC", "XMR", "RVN")

    NiceHashBrandedCard(
        modifier = modifier.testTag("home_adaptive_miner_preview_card"),
        highlightBorder = true
    ) {
        Text(
            text = "ADAPTIVE MINER",
            fontFamily = NiceHashFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp,
            letterSpacing = 1.1.sp,
            color = NiceHashColors.Yellow
        )
        // Header with authentic NiceHash logo lockup & badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NiceHashWordmark(
                markSize = 36.dp,
                fontSize = 21.sp,
                subtitle = "NICEHASH-POWERED MINING INTELLIGENCE"
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(NiceHashColors.Yellow.copy(alpha = 0.16f))
                    .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "CHECKOUT ON",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = NiceHashColors.Yellow
                )
            }
        }

        Text(
            text = "Mine smarter with Adaptive Miner: physical-vs-rental Strategy Lab, Buyer Lab (how-to, rival book, variance), Virtual Mining Studio, market quotes, TOU electricity, and ACTUAL/ESTIMATE/STALE tags — live checkout opens official NiceHash with spend caps (no private order API).",
            fontFamily = NiceHashFontFamily,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = NiceHashColors.InkSecondary
        )

        // Coin logo showcase strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            featuredCoins.forEach { sym ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(NiceHashColors.CardElevated)
                        .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(999.dp))
                        .padding(start = 4.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    NiceHashCoinLogoBadge(symbol = sym, size = 20.dp)
                    Text(
                        text = sym,
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NiceHashColors.InkWhite
                    )
                }
            }
        }

        // Live 2-tile Optimizer Preview (Top Buyer Edge + Top Seller Paying)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NiceHashColors.CardElevated.copy(alpha = 0.85f))
                    .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "MINIMUM BID",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 9.5.sp,
                    color = NiceHashColors.InkMuted
                )
                if (topBuyer != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NiceHashCoinLogoBadge(symbol = topBuyer.ticker, size = 22.dp)
                        Text(
                            text = topBuyer.title,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = NiceHashColors.InkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val edgeTxt = "Min ${topBuyer.minPriceBtc} BTC/${topBuyer.unit}/d"
                    Text(
                        text = edgeTxt,
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = NiceHashColors.Yellow
                    )
                } else {
                    Text(
                        text = "BTC · KAS · LTC",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = NiceHashColors.InkWhite
                    )
                    Text(
                        text = "Sample fee lab",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.Yellow
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NiceHashColors.CardElevated.copy(alpha = 0.85f))
                    .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "SELLER RATE",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 9.5.sp,
                    color = NiceHashColors.InkMuted
                )
                if (topSeller != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NiceHashCoinLogoBadge(symbol = topSeller.primaryCoin, size = 22.dp)
                        Text(
                            text = topSeller.title,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = NiceHashColors.InkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Paying ${topSeller.payingBtc}",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = NiceHashColors.YellowBright
                    )
                } else {
                    Text(
                        text = "ASIC · GPU · CPU",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = NiceHashColors.InkWhite
                    )
                    Text(
                        text = "Top-10 live scan",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.ProfitTeal
                    )
                }
            }
        }

        // Primary CTA: Open Dedicated NiceHash Toolkit Tab
        Button(
            onClick = onOpenNiceHashToolkitTab,
            colors = ButtonDefaults.buttonColors(
                containerColor = NiceHashColors.Yellow,
                contentColor = NiceHashColors.Charcoal
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("home_open_nicehash_toolkit_tab_button")
        ) {
            NiceHashMarkLogo(size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Open NiceHash Profit Optimizing Toolkit",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = NiceHashColors.Charcoal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open NiceHash Tab",
                tint = NiceHashColors.Charcoal,
                modifier = Modifier.size(16.dp)
            )
        }

        // Secondary Branded Direct Link to NiceHash Marketplace
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NiceHashBrandedLinkButton(
                text = "Buy Hashrate on NiceHash",
                url = NICEHASH_MY_MARKETPLACE_URL,
                filled = false,
                modifier = Modifier.weight(1f),
                testTagName = "home_nicehash_direct_buy_link"
            )
            NiceHashBrandedLinkButton(
                text = "EasyMining",
                url = NICEHASH_EASYMINING_URL,
                filled = false,
                compact = true,
                testTagName = "home_nicehash_easymining_link"
            )
        }
    }
}
