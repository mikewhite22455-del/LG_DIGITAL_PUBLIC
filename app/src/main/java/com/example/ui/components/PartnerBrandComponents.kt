package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.DmSansFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RussoOneFontFamily
import java.util.Locale

/**
 * Official-style brand metadata (bundled offline VectorDrawable mark, official brand colors,
 * and authentic wordmark lettering) for every cryptocurrency exchange, on-ramp, mining pool,
 * and ASIC hosting platform featured across LG Digital.
 */
enum class PartnerBrand(
    @DrawableRes val drawableRes: Int,
    val ringColor: Color,
    val isCircularMark: Boolean,
    val canonicalName: String
) {
    // Exchanges & On-Ramps
    KRAKEN(R.drawable.kraken_logo, Color(0xFF7132F5), false, "kraken"),
    COINBASE(R.drawable.ic_coinbase_logo, Color(0xFF0052FF), true, "coinbase"),
    NDAX(R.drawable.ic_ndax_logo, Color(0xFF00D4AA), false, "NDAX"),
    NEWTON(R.drawable.ic_newton_logo, Color(0xFF00D1B2), false, "newton"),
    BULL_BITCOIN(R.drawable.ic_bull_bitcoin_logo, Color(0xFFC8102E), false, "BULL BITCOIN"),
    COINGECKO(R.drawable.ic_coingecko_logo, Color(0xFF8DC63F), true, "CoinGecko"),

    // Mining Pools & Hashrate Marketplaces
    NICEHASH(R.drawable.ic_nicehash_mark, NiceHashColors.Yellow, false, "NiceHash"),
    VIABTC(R.drawable.ic_viabtc_logo, Color(0xFF00C5B8), false, "ViaBTC"),
    FOUNDRY_USA(R.drawable.ic_foundry_logo, Color(0xFFFF5C1C), false, "FOUNDRY USA"),
    ANTPOOL(R.drawable.ic_antpool_logo, Color(0xFF00C48C), false, "AntPool"),
    F2POOL(R.drawable.ic_f2pool_logo, Color(0xFF3B82F6), false, "f2pool"),
    TWO_MINERS(R.drawable.ic_twominers_logo, Color(0xFF00C2A8), false, "2MINERS"),
    BRAIINS(R.drawable.ic_braiins_logo, Color(0xFF7C69EF), false, "BRAIINS POOL"),
    LUXOR(R.drawable.ic_luxor_logo, Color(0xFFF5A623), false, "LUXOR"),
    SPIDERPOOL(R.drawable.ic_spiderpool_logo, Color(0xFF38BDF8), false, "SpiderPool"),
    HIVEOS(R.drawable.ic_hiveos_logo, Color(0xFFFF9900), false, "HiveOS"),

    // ASIC Hosting Partners
    COMPASS_MINING(R.drawable.ic_compass_mining_logo, Color(0xFF00C2A8), false, "Compass Mining"),
    SIMPLE_MINING(R.drawable.ic_simple_mining_logo, Color(0xFF38BDF8), false, "Simple Mining"),
    DCENTRAL(R.drawable.ic_dcentral_logo, Color(0xFFEF4444), false, "D-Central");

    companion object {
        fun resolve(nameOrId: String?): PartnerBrand? {
            val norm = nameOrId.orEmpty().trim().lowercase(Locale.US)
            if (norm.isBlank()) return null
            return when {
                norm.contains("kraken") -> KRAKEN
                norm.contains("coinbase") -> COINBASE
                norm.contains("ndax") -> NDAX
                norm.contains("newton") -> NEWTON
                norm.contains("bull_bitcoin") || norm.contains("bull bitcoin") -> BULL_BITCOIN
                norm.contains("coingecko") -> COINGECKO
                norm.contains("nicehash") -> NICEHASH
                norm.contains("viabtc") -> VIABTC
                norm.contains("foundry") -> FOUNDRY_USA
                norm.contains("antpool") -> ANTPOOL
                norm.contains("f2pool") -> F2POOL
                norm.contains("2miners") || norm.contains("twominers") -> TWO_MINERS
                norm.contains("braiins") -> BRAIINS
                norm.contains("luxor") -> LUXOR
                norm.contains("spiderpool") || norm.contains("spider") -> SPIDERPOOL
                norm.contains("hiveos") || norm.contains("hiveon") -> HIVEOS
                norm.contains("compass") -> COMPASS_MINING
                norm.contains("simple_mining") || norm.contains("simple mining") -> SIMPLE_MINING
                norm.contains("dcentral") || norm.contains("d-central") -> DCENTRAL
                else -> null
            }
        }
    }
}

/**
 * Renders the bundled offline official-style logo mark for any supported exchange or mining pool.
 */
@Composable
fun PartnerBrandLogo(
    brand: PartnerBrand,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val shape = if (brand.isCircularMark) CircleShape else RoundedCornerShape((size.value * 0.24f).dp)
    Image(
        painter = painterResource(id = brand.drawableRes),
        contentDescription = "${brand.canonicalName} official logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(1.dp, brand.ringColor.copy(alpha = 0.6f), shape)
    )
}

/**
 * Convenience overload resolving any exchange or mining pool name/id to its official logo mark.
 */
@Composable
fun PartnerBrandLogo(
    name: String,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val brand = PartnerBrand.resolve(name)
    if (brand != null) {
        PartnerBrandLogo(brand = brand, size = size, modifier = modifier)
    } else {
        ExchangeLogo(exchangeName = name, size = size, modifier = modifier)
    }
}

/**
 * Builds the company's authentic styled lettering (exact brand casing, dual-tone accent split,
 * and matching geometric/display font family) for any exchange or mining pool.
 */
fun officialBrandLettering(
    nameOrId: String,
    fontSize: TextUnit = 13.5.sp,
    includeVariantSuffix: Boolean = true,
    customSuffix: String? = null
): AnnotatedString {
    val raw = nameOrId.trim()
    val norm = raw.lowercase(Locale.US)
    val brand = PartnerBrand.resolve(raw)
    val white = Color(0xFFF6FCFF)
    val muted = Color(0xFFB5DCE8)

    fun SpanStyle.withSize(sz: TextUnit = fontSize) = copy(fontSize = sz)

    return buildAnnotatedString {
        when (brand) {
            PartnerBrand.KRAKEN -> {
                withStyle(SpanStyle(color = Color(0xFFB392FF), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp).withSize()) {
                    append("kraken")
                }
                if (includeVariantSuffix && norm.contains("pro")) {
                    withStyle(SpanStyle(color = white, fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp).withSize((fontSize.value * 0.78f).sp)) {
                        append(" PRO")
                    }
                }
            }
            PartnerBrand.COINBASE -> {
                withStyle(SpanStyle(color = Color(0xFF4C8DFF), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp).withSize()) {
                    append("coinbase")
                }
                if (includeVariantSuffix && norm.contains("advanced")) {
                    withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp).withSize((fontSize.value * 0.84f).sp)) {
                        append(" Advanced")
                    }
                }
            }
            PartnerBrand.NDAX -> {
                withStyle(SpanStyle(color = Color(0xFF00E5BE), fontFamily = OrbitronFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp).withSize((fontSize.value * 0.92f).sp)) {
                    append("NDAX")
                }
                if (includeVariantSuffix && norm.contains("canada")) {
                    withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp).withSize((fontSize.value * 0.82f).sp)) {
                        append(" Canada")
                    }
                }
            }
            PartnerBrand.NEWTON -> {
                withStyle(SpanStyle(color = Color(0xFF00DFC0), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp).withSize()) {
                    append("newton")
                }
            }
            PartnerBrand.BULL_BITCOIN -> {
                withStyle(SpanStyle(color = Color(0xFFFF4D67), fontFamily = RussoOneFontFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp).withSize((fontSize.value * 0.92f).sp)) {
                    append("BULL ")
                }
                withStyle(SpanStyle(color = white, fontFamily = RussoOneFontFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp).withSize((fontSize.value * 0.92f).sp)) {
                    append("BITCOIN")
                }
            }
            PartnerBrand.COINGECKO -> {
                withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp).withSize()) {
                    append("Coin")
                }
                withStyle(SpanStyle(color = Color(0xFF8DC63F), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp).withSize()) {
                    append("Gecko")
                }
            }
            PartnerBrand.NICEHASH -> {
                withStyle(SpanStyle(color = NiceHashColors.InkWhite, fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp).withSize()) {
                    append("Nice")
                }
                withStyle(SpanStyle(color = NiceHashColors.Yellow, fontFamily = NiceHashFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp).withSize()) {
                    append("Hash")
                }
            }
            PartnerBrand.VIABTC -> {
                withStyle(SpanStyle(color = Color(0xFF1CE8D0), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp).withSize()) {
                    append("Via")
                }
                withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.3.sp).withSize()) {
                    append("BTC")
                }
            }
            PartnerBrand.FOUNDRY_USA -> {
                withStyle(SpanStyle(color = white, fontFamily = RussoOneFontFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp).withSize((fontSize.value * 0.92f).sp)) {
                    append("FOUNDRY")
                }
                if (includeVariantSuffix) {
                    withStyle(SpanStyle(color = Color(0xFFFF6B2B), fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp).withSize((fontSize.value * 0.86f).sp)) {
                        append(" USA")
                    }
                }
            }
            PartnerBrand.ANTPOOL -> {
                withStyle(SpanStyle(color = Color(0xFF1CE8A8), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp).withSize()) {
                    append("Ant")
                }
                withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp).withSize()) {
                    append("Pool")
                }
            }
            PartnerBrand.F2POOL -> {
                withStyle(SpanStyle(color = Color(0xFF5FA2FF), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp).withSize()) {
                    append("f2")
                }
                withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp).withSize()) {
                    append("pool")
                }
            }
            PartnerBrand.TWO_MINERS -> {
                withStyle(SpanStyle(color = Color(0xFF00D4B8), fontFamily = RussoOneFontFamily, fontWeight = FontWeight.ExtraBold).withSize()) {
                    append("2")
                }
                withStyle(SpanStyle(color = white, fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp).withSize((fontSize.value * 0.94f).sp)) {
                    append("MINERS")
                }
            }
            PartnerBrand.BRAIINS -> {
                withStyle(SpanStyle(color = white, fontFamily = OrbitronFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp).withSize((fontSize.value * 0.90f).sp)) {
                    append("BRAIINS")
                }
                if (includeVariantSuffix) {
                    withStyle(SpanStyle(color = Color(0xFFA799FF), fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp).withSize((fontSize.value * 0.84f).sp)) {
                        append(" POOL")
                    }
                }
            }
            PartnerBrand.LUXOR -> {
                withStyle(SpanStyle(color = Color(0xFFF5A623), fontFamily = OrbitronFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp).withSize((fontSize.value * 0.90f).sp)) {
                    append("LUXOR")
                }
                if (includeVariantSuffix && (norm.contains("mining") || norm.contains("luxos"))) {
                    withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp).withSize((fontSize.value * 0.82f).sp)) {
                        append(if (norm.contains("luxos")) " Mining & LuxOS" else " Mining")
                    }
                }
            }
            PartnerBrand.SPIDERPOOL -> {
                withStyle(SpanStyle(color = Color(0xFF60A5FA), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp).withSize()) {
                    append("Spider")
                }
                withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp).withSize()) {
                    append("Pool")
                }
            }
            PartnerBrand.HIVEOS -> {
                withStyle(SpanStyle(color = Color(0xFFFF9900), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp).withSize()) {
                    append("Hive")
                }
                withStyle(SpanStyle(color = white, fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp).withSize()) {
                    append("OS")
                }
            }
            PartnerBrand.COMPASS_MINING -> {
                withStyle(SpanStyle(color = Color(0xFF00D4B8), fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp).withSize()) {
                    append("COMPASS")
                }
                if (includeVariantSuffix) {
                    withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.SemiBold).withSize((fontSize.value * 0.88f).sp)) {
                        append(" Mining")
                    }
                }
            }
            PartnerBrand.SIMPLE_MINING -> {
                withStyle(SpanStyle(color = Color(0xFF38BDF8), fontFamily = DmSansFontFamily, fontWeight = FontWeight.ExtraBold).withSize()) {
                    append("Simple")
                }
                if (includeVariantSuffix) {
                    withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.SemiBold).withSize()) {
                        append(" Mining")
                    }
                }
            }
            PartnerBrand.DCENTRAL -> {
                withStyle(SpanStyle(color = Color(0xFFEF4444), fontFamily = RussoOneFontFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp).withSize((fontSize.value * 0.94f).sp)) {
                    append("D-CENTRAL")
                }
            }
            null -> {
                withStyle(SpanStyle(color = white, fontFamily = DmSansFontFamily, fontWeight = FontWeight.Bold).withSize()) {
                    append(raw)
                }
            }
        }
        if (!customSuffix.isNullOrBlank()) {
            withStyle(SpanStyle(color = muted, fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold).withSize((fontSize.value * 0.85f).sp)) {
                append(" ")
                append(customSuffix)
            }
        }
    }
}

/**
 * Displays the official company logo + authentic company lettering side-by-side for any
 * exchange, on-ramp, mining pool, or ASIC hosting provider.
 */
@Composable
fun PartnerBrandWordmark(
    name: String,
    logoSize: Dp = 20.dp,
    fontSize: TextUnit = 13.5.sp,
    showLogo: Boolean = true,
    includeVariantSuffix: Boolean = true,
    customSuffix: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showLogo) {
            PartnerBrandLogo(name = name, size = logoSize)
        }
        Text(
            text = officialBrandLettering(
                nameOrId = name,
                fontSize = fontSize,
                includeVariantSuffix = includeVariantSuffix,
                customSuffix = customSuffix
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
