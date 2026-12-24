package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.core.PlayBillingConnectionState
import com.example.core.PlayBillingState
import com.example.core.SubscriptionPlanKey
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.components.CyberFrameCard
import com.example.ui.components.GlassPanelCard
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.LegalAndDisclosureDialog
import com.example.ui.components.LegalDisclosureTab
import com.example.ui.components.LgCircuitBackground
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle
import com.example.ui.theme.TradingViewFontFamily

enum class MembershipTier(
    val id: String,
    val title: String,
    val badge: String,
    val monthlyUsd: Double,
    val annualUsd: Double,
    val isOneTimeLifetime: Boolean = false,
    val features: List<String>
) {
    STARTER(
        id = "starter",
        title = "Starter Desk",
        badge = "FREE",
        monthlyUsd = 0.0,
        annualUsd = 0.0,
        features = listOf(
            "Live spot market quotes & Fear & Greed gauge",
            "Full Paper Trading simulation & indicator backtester",
            "Interactive candlestick charts & home screen widgets",
            "Zero-permission CSV trade & P&L export"
        )
    ),
    PRO(
        id = "pro",
        title = "Pro Trader",
        badge = "MOST POPULAR",
        monthlyUsd = 29.99,
        annualUsd = 287.90,
        features = listOf(
            "Starter tools plus strategy research",
            "Adaptive Agent Paper Mode and simulated risk controls",
            "Simulated stop-loss and spread analysis",
            "Adaptive Miner Strategy Lab + NiceHash marketplace intel",
            "AI Quant Advisor briefings & private Google Cloud Sync"
        )
    ),
    ELITE(
        id = "elite",
        title = "Elite Desk",
        badge = "FULL ACCESS",
        monthlyUsd = 79.99,
        annualUsd = 767.90,
        features = listOf(
            "Everything in Pro Trader + multi-exchange rotation tools",
            "Adaptive Agent simulation and research",
            "Expanded volatility regime & AI portfolio risk diagnostics",
            "Full Adaptive Miner + multi-rig miner calculators",
            "Priority member support"
        )
    ),
    FOUNDER(
        id = "founder",
        title = "Founder Pass",
        badge = "LIFETIME · ONE-TIME",
        monthlyUsd = 299.00,
        annualUsd = 299.00,
        isOneTimeLifetime = true,
        features = listOf(
            "All Elite Desk features unlocked forever — zero recurring fees",
            "Pay once via Google Play non-consumable purchase & restore anytime",
            "Existing verified Founder entitlement can be restored",
            "Verified Founder Pass crest & priority operator support"
        )
    );

    companion object {
        fun fromId(id: String?): MembershipTier = entries.firstOrNull { it.id == id } ?: STARTER
    }
}

enum class BillingCycle(val id: String, val label: String) {
    ANNUAL("annual", "Annual"),
    MONTHLY("monthly", "Monthly"),
    LIFETIME("lifetime", "One-Time Lifetime");

    companion object {
        fun fromId(id: String?): BillingCycle = entries.firstOrNull { it.id == id } ?: ANNUAL
    }
}

enum class BillingPaymentMethod(val id: String, val label: String, val subtitle: String) {
    GOOGLE_PLAY("google_play", "Google Play Billing", "Subscriptions billed and managed securely via Google Play");

    companion object {
        fun fromId(id: String?): BillingPaymentMethod = GOOGLE_PLAY
    }
}

data class MembershipBillingProfile(
    val memberId: String = "",
    val tier: MembershipTier = MembershipTier.STARTER,
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val billingCurrency: BaseFiatCurrency = BaseFiatCurrency.USD,
    val paymentMethod: BillingPaymentMethod = BillingPaymentMethod.GOOGLE_PLAY,
    val fullName: String = "",
    val email: String = "",
    val isEnrolled: Boolean = false,
    val isAutoRenewing: Boolean = false,
    val updatedAtMs: Long = 0L
)

object MembershipBillingPrefs {
    private const val PREFS_NAME = "lg_digital_membership_billing"

    fun load(context: Context): MembershipBillingProfile {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currencyCode = p.getString("billing_currency", "USD") ?: "USD"
        return MembershipBillingProfile(
            memberId = p.getString("member_id", "") ?: "",
            tier = MembershipTier.fromId(p.getString("tier_id", MembershipTier.STARTER.id)),
            billingCycle = BillingCycle.fromId(p.getString("billing_cycle", BillingCycle.MONTHLY.id)),
            billingCurrency = if (currencyCode == "CAD") BaseFiatCurrency.CAD else BaseFiatCurrency.USD,
            paymentMethod = BillingPaymentMethod.GOOGLE_PLAY,
            fullName = p.getString("full_name", "") ?: "",
            email = p.getString("email", "") ?: "",
            isEnrolled = p.getBoolean("is_enrolled", false),
            isAutoRenewing = p.getBoolean("is_auto_renewing", false),
            updatedAtMs = p.getLong("updated_at_ms", 0L)
        )
    }

    fun syncFromPlayBilling(
        context: Context,
        existing: MembershipBillingProfile,
        billingState: PlayBillingState
    ): MembershipBillingProfile {
        val hasPaidTier = billingState.activeTier != MembershipTier.STARTER
        val updated = existing.copy(
            memberId = if (hasPaidTier) {
                billingState.activeOrderId?.takeIf { it.isNotBlank() }
                    ?: existing.memberId.ifBlank { "PLAY-${billingState.activeTier.id.uppercase()}" }
            } else {
                ""
            },
            tier = billingState.activeTier,
            billingCycle = billingState.activeBillingCycle ?: existing.billingCycle,
            paymentMethod = BillingPaymentMethod.GOOGLE_PLAY,
            isEnrolled = hasPaidTier,
            isAutoRenewing = if (hasPaidTier) billingState.isAutoRenewing else false,
            updatedAtMs = System.currentTimeMillis()
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("member_id", updated.memberId)
            .putString("tier_id", updated.tier.id)
            .putString("billing_cycle", updated.billingCycle.id)
            .putString("billing_currency", updated.billingCurrency.code)
            .putString("payment_method", updated.paymentMethod.id)
            .putBoolean("is_enrolled", updated.isEnrolled)
            .putBoolean("is_auto_renewing", updated.isAutoRenewing)
            .putLong("updated_at_ms", updated.updatedAtMs)
            .apply()
        return updated
    }
}

@Composable
fun MembershipBillingScreen(
    currentProfile: MembershipBillingProfile,
    billingState: PlayBillingState,
    onSubscribe: (MembershipTier, BillingCycle) -> Unit,
    onRestorePurchases: () -> Unit,
    onRetryConnection: () -> Unit,
    onClose: () -> Unit,
    complimentaryTier: MembershipTier? = null,
    reviewSession: Boolean = false
) {
    BackHandler { onClose() }

    val uriHandler = LocalUriHandler.current
    var selectedTier by remember(billingState.activeTier) {
        mutableStateOf(
            if (billingState.activeTier == MembershipTier.STARTER) MembershipTier.PRO
            else billingState.activeTier
        )
    }
    var selectedCycle by remember(billingState.activeBillingCycle) {
        mutableStateOf(
            when (val active = billingState.activeBillingCycle) {
                BillingCycle.MONTHLY, BillingCycle.ANNUAL -> active
                else -> if (currentProfile.billingCycle == BillingCycle.MONTHLY) BillingCycle.MONTHLY else BillingCycle.ANNUAL
            }
        )
    }
    var activeLegalDialogTab by remember { mutableStateOf<LegalDisclosureTab?>(null) }

    val coveredByComplimentaryAccess = complimentaryTier != null &&
        selectedTier in listOf(MembershipTier.PRO, MembershipTier.ELITE) &&
        selectedTier.ordinal <= complimentaryTier.ordinal
    val selectedOffer = billingState.availableOffers[SubscriptionPlanKey(selectedTier, selectedCycle)]
    val isCurrentActiveSelection = when {
        selectedTier == MembershipTier.FOUNDER -> billingState.isLifetimeOwned
        selectedTier == MembershipTier.STARTER -> false
        else -> selectedTier == billingState.activeTier &&
            (billingState.activeBillingCycle == null || billingState.activeBillingCycle == selectedCycle)
    }

    val manageSubscriptionsUrl = remember(billingState.activeProductId) {
        val pkg = BuildConfig.APPLICATION_ID
        val sku = billingState.activeProductId
        if (!sku.isNullOrBlank()) {
            "https://play.google.com/store/account/subscriptions?sku=$sku&package=$pkg"
        } else {
            "https://play.google.com/store/account/subscriptions?package=$pkg"
        }
    }

    Surface(
        color = LgColors.ObsidianBg,
        modifier = Modifier
            .fillMaxSize()
            .testTag("membership_billing_screen")
    ) {
        LgCircuitBackground(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (complimentaryTier != null) {
                        item {
                            Text(
                                text = "Complimentary ${complimentaryTier.title} access. This grant does not start, change, or cancel a Google Play subscription.",
                                color = LgColors.Turquoise
                            )
                        }
                    }
                    // Header Bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.testTag("membership_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = LgColors.GoldBright
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.lg_digital_emblem),
                                    contentDescription = "LG Digital membership crest",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(1.3.dp, LgColors.GoldBright, CircleShape)
                                )
                                Column {
                                    Text(
                                        text = "GOOGLE PLAY MEMBERSHIP",
                                        fontFamily = TradingViewFontFamily,
                                        fontSize = 15.sp,
                                        color = LgColors.GoldBright
                                    )
                                    Text(
                                        text = "Subscriptions & Entitlements",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LgColors.Turquoise
                                    )
                                }
                            }
                            StatusPill(
                                text = billingState.activeTier.title.uppercase(),
                                color = if (billingState.activeTier == MembershipTier.STARTER) LgColors.Turquoise else LgColors.GoldBright
                            )
                        }
                    }

                    // Active Play Billing Status Card
                    item {
                        CyberFrameCard(title = "VERIFIED GOOGLE PLAY STATUS") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WorkspacePremium,
                                        contentDescription = null,
                                        tint = if (billingState.activeTier == MembershipTier.STARTER) LgColors.Turquoise else LgColors.GoldBright,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Column {
                                        Text(
                                            text = billingState.activeTier.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = LgColors.GoldBright
                                        )
                                        Text(
                                            text = when {
                                                billingState.hasPendingPurchase ->
                                                    "Payment pending in Google Play — unlocks once confirmed."
                                                billingState.isLifetimeOwned ->
                                                    "Lifetime Founder Pass verified · All Elite features unlocked forever"
                                                billingState.activeTier != MembershipTier.STARTER && billingState.isAutoRenewing ->
                                                    "Active Google Play subscription · Auto-renews"
                                                billingState.activeTier != MembershipTier.STARTER ->
                                                    "Active Google Play subscription · Renewal paused"
                                                else ->
                                                    "Free Starter tier active · Upgrade anytime via Google Play"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LgColors.InkSecondary
                                        )
                                    }
                                }
                                StatusPill(
                                    text = when {
                                        billingState.hasPendingPurchase -> "PENDING"
                                        billingState.isLifetimeOwned -> "LIFETIME"
                                        billingState.activeTier != MembershipTier.STARTER -> "VERIFIED"
                                        else -> "FREE"
                                    },
                                    color = if (billingState.activeTier != MembershipTier.STARTER) LgColors.GoldBright else LgColors.Turquoise
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricTile(
                                    label = "Play Billing",
                                    value = when (billingState.connectionState) {
                                        PlayBillingConnectionState.READY -> "Connected"
                                        PlayBillingConnectionState.CONNECTING -> "Connecting"
                                        PlayBillingConnectionState.DISCONNECTED -> "Reconnecting"
                                        PlayBillingConnectionState.UNAVAILABLE -> "Unavailable"
                                    },
                                    valueColor = if (billingState.connectionState == PlayBillingConnectionState.READY) LgColors.Turquoise else LgColors.GoldBright,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = "Order Ref",
                                    value = billingState.activeOrderId?.takeLast(10) ?: "None",
                                    valueColor = LgColors.InkPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRestorePurchases,
                                    enabled = !billingState.isRefreshingPurchases && !billingState.isPurchaseInProgress,
                                    border = BorderStroke(1.dp, LgColors.Turquoise.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("membership_restore_button")
                                ) {
                                    if (billingState.isRefreshingPurchases) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = LgColors.Turquoise
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = LgColors.Turquoise,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = " Restore",
                                        color = LgColors.Turquoise,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { runCatching { uriHandler.openUri(manageSubscriptionsUrl) } },
                                    border = BorderStroke(1.dp, LgColors.Gold.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("membership_manage_play_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = LgColors.GoldBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = " Manage in Play",
                                        color = LgColors.GoldBright,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Status or Error Banner
                    billingState.statusMessage?.let { status ->
                        item {
                            GlassPanelCard(highlightBorder = LgColors.Turquoise.copy(alpha = 0.7f)) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Verified, contentDescription = null, tint = LgColors.Turquoise)
                                    Text(status, style = MaterialTheme.typography.bodySmall, color = LgColors.Turquoise)
                                }
                            }
                        }
                    }

                    billingState.errorMessage?.let { error ->
                        item {
                            GlassPanelCard(highlightBorder = LgColors.Crimson.copy(alpha = 0.75f)) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = LgColors.Crimson)
                                        Text(error, style = MaterialTheme.typography.bodySmall, color = LgColors.InkPrimary)
                                    }
                                    OutlinedButton(
                                        onClick = onRetryConnection,
                                        border = BorderStroke(1.dp, LgColors.Gold.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("membership_retry_billing_button")
                                    ) {
                                        Text("Retry Google Play Connection", color = LgColors.GoldBright)
                                    }
                                }
                            }
                        }
                    }

                    // Plan Selection
                    item {
                        CyberFrameCard(title = "CHOOSE YOUR MEMBERSHIP") {
                            Text("Website plan comparison · CAD reference prices. Android is Paper Mode; actual Google Play pricing and availability are verified separately.", style = MaterialTheme.typography.labelSmall, color = LgColors.InkSecondary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(BillingCycle.ANNUAL, BillingCycle.MONTHLY).forEach { cycle ->
                                    FilterChip(
                                        selected = selectedCycle == cycle,
                                        onClick = { selectedCycle = cycle },
                                        label = {
                                            Text(
                                                text = cycle.label,
                                                style = TabLabelTextStyle,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.24f),
                                            selectedLabelColor = LgColors.GoldBright
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("billing_cycle_${cycle.id}")
                                    )
                                }
                            }

                            if (billingState.isLoadingProducts) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = LgColors.Turquoise
                                    )
                                    Text(
                                        text = "Fetching localized pricing from Google Play...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LgColors.InkSecondary
                                    )
                                }
                            }

                            MembershipTier.entries.filter { tier ->
                                tier != MembershipTier.FOUNDER || billingState.isLifetimeOwned || billingState.activeTier == MembershipTier.FOUNDER
                            }.forEach { tier ->
                                val isSelected = tier == selectedTier
                                val isActiveTier = tier == billingState.activeTier && tier != MembershipTier.STARTER
                                val liveOffer = if (tier.isOneTimeLifetime) null else billingState.availableOffers[SubscriptionPlanKey(tier, selectedCycle)]
                                val liveOneTime = if (tier.isOneTimeLifetime) billingState.availableOneTimeOffers[tier] else null
                                val priceDisplay = when {
                                    tier == MembershipTier.STARTER -> "FREE"
                                    tier.isOneTimeLifetime -> "Legacy entitlement"
                                    liveOffer != null -> "${liveOffer.formattedPrice} ${liveOffer.billingPeriodLabel}"
                                    else -> "Not available in Play"
                                }
                                val savingsSubtitle = when {
                                    tier.isOneTimeLifetime -> "Existing verified lifetime entitlement · no recurring billing"
                                    tier == MembershipTier.PRO -> "Monthly or annual Google Play subscription"
                                    tier == MembershipTier.ELITE -> "Monthly or annual Google Play subscription"
                                    else -> null
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                isSelected -> LgColors.Turquoise.copy(alpha = 0.16f)
                                                tier.isOneTimeLifetime -> LgColors.Gold.copy(alpha = 0.08f)
                                                else -> LgColors.ObsidianBg.copy(alpha = 0.72f)
                                            }
                                        )
                                        .border(
                                            width = if (isSelected || tier.isOneTimeLifetime) 1.6.dp else 1.dp,
                                            color = when {
                                                isSelected -> LgColors.GoldBright
                                                tier.isOneTimeLifetime -> LgColors.Gold.copy(alpha = 0.65f)
                                                else -> LgColors.BorderHairline
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { selectedTier = tier }
                                        .padding(12.dp)
                                        .testTag("membership_tier_${tier.id}"),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = when (tier) {
                                                    MembershipTier.STARTER -> "Starter"
                                                    MembershipTier.PRO -> "Pro"
                                                    MembershipTier.ELITE -> "Elite"
                                                    MembershipTier.FOUNDER -> "Founder Pass"
                                                },
                                                fontFamily = TradingViewFontFamily,
                                                fontSize = 16.sp,
                                                color = if (isSelected || tier.isOneTimeLifetime) LgColors.GoldBright else LgColors.InkPrimary
                                            )
                                            StatusPill(
                                                text = if (isActiveTier) "ACTIVE" else when (tier) {
                                                    MembershipTier.STARTER -> "ALWAYS FREE"
                                                    MembershipTier.PRO -> "MOST POPULAR"
                                                    MembershipTier.ELITE -> "RESEARCH + AI"
                                                    MembershipTier.FOUNDER -> "LEGACY"
                                                },
                                                color = if (isActiveTier || tier == MembershipTier.PRO || tier.isOneTimeLifetime) LgColors.GoldBright else LgColors.Turquoise
                                            )
                                        }
                                        Text(
                                            text = priceDisplay,
                                            fontFamily = TradingViewFontFamily,
                                            fontSize = 14.sp,
                                            color = if (tier == MembershipTier.STARTER) LgColors.Turquoise else LgColors.GoldBright
                                        )
                                    }

                                    savingsSubtitle?.let { note ->
                                        Text(
                                            text = note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LgColors.Turquoise
                                        )
                                    }

                                    liveOffer?.introOfferLabel?.let { intro ->
                                        StatusPill(text = intro.uppercase(), color = LgColors.Turquoise)
                                    }

                                    if (tier != MembershipTier.STARTER && liveOffer == null && liveOneTime == null && !billingState.isLoadingProducts) {
                                        Text(
                                            text = "Google Play purchase unavailable. Localized pricing appears once an offer is published.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LgColors.InkMuted
                                        )
                                    }

                                    val comparisonFeatures = when (tier) {
                                        MembershipTier.STARTER -> listOf("Market research and Paper Mode", "Virtual funds; no real orders", "No payment method required")
                                        MembershipTier.PRO -> listOf("Plan comparison: strategy presets and saved setups", "Android paid features require separate verified availability")
                                        MembershipTier.ELITE -> listOf("Plan comparison: analysis, strategy presets and backtests", "Android paid features require separate verified availability")
                                        MembershipTier.FOUNDER -> listOf("Existing verified lifetime ownership and purchase restoration are preserved")
                                    }
                                    comparisonFeatures.forEach { feat ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = if (isSelected || tier.isOneTimeLifetime) LgColors.GoldBright else LgColors.Turquoise,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = feat,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = LgColors.InkSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            val ctaText = when {
                                reviewSession -> "PURCHASES DISABLED IN REVIEW MODE"
                                billingState.isPurchaseInProgress -> "OPENING GOOGLE PLAY..."
                                selectedTier == MembershipTier.STARTER -> "CONTINUE WITH STARTER (FREE)"
                                selectedTier == MembershipTier.FOUNDER && billingState.isLifetimeOwned ->
                                    "LIFETIME FOUNDER PASS ACTIVE"
                                selectedTier == MembershipTier.FOUNDER ->
                                    "LEGACY FOUNDER PASS"
                                billingState.isLifetimeOwned ->
                                    "LIFETIME FOUNDER PASS ALREADY UNLOCKED"
                                isCurrentActiveSelection -> "ACTIVE GOOGLE PLAY SUBSCRIPTION"
                                coveredByComplimentaryAccess -> "INCLUDED IN COMPLIMENTARY ACCESS"
                                billingState.activeTier != MembershipTier.STARTER && selectedOffer != null ->
                                    "SWITCH TO ${selectedTier.title.uppercase()} VIA PLAY"
                                selectedOffer != null ->
                                    "SUBSCRIBE VIA GOOGLE PLAY · ${selectedOffer.formattedPrice}"
                                else ->
                                    "GOOGLE PLAY OFFER UNAVAILABLE"
                            }

                            GoldMetallicButton(
                                text = ctaText,
                                enabled = !billingState.isPurchaseInProgress &&
                                    !reviewSession && !isCurrentActiveSelection && !coveredByComplimentaryAccess &&
                                    !(billingState.isLifetimeOwned && selectedTier != MembershipTier.STARTER) &&
                                    (selectedTier == MembershipTier.STARTER || (selectedTier != MembershipTier.FOUNDER && selectedOffer != null)),
                                onClick = {
                                    if (selectedTier == MembershipTier.STARTER) {
                                        onClose()
                                    } else if (selectedTier != MembershipTier.FOUNDER && selectedOffer != null &&
                                        !reviewSession && !isCurrentActiveSelection && !coveredByComplimentaryAccess &&
                                        !billingState.isLifetimeOwned && !billingState.isPurchaseInProgress) {
                                        onSubscribe(selectedTier, selectedCycle)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("membership_subscribe_button")
                            )
                        }
                    }

                    // Google Play Billing Policy Disclosure & Legal Links
                    item {
                        GlassPanelCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "GOOGLE PLAY BILLING TERMS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LgColors.GoldBright
                                )
                                Text(
                                    text = "Monthly and Annual subscriptions are charged to your Google Play account upon confirmation and automatically renew unless canceled at least 24 hours before the end of the current period in Google Play → Payments & subscriptions. Previously purchased Founder Pass entitlements can be restored on the original Google account. New Founder Pass purchases are unavailable. LG Digital is non-custodial software and never holds user funds.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LgColors.InkSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { activeLegalDialogTab = LegalDisclosureTab.TERMS_RISK },
                                        border = BorderStroke(1.dp, LgColors.BorderHairline),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("membership_terms_link")
                                    ) {
                                        Text("Terms & Risk", color = LgColors.InkPrimary, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { activeLegalDialogTab = LegalDisclosureTab.PRIVACY },
                                        border = BorderStroke(1.dp, LgColors.BorderHairline),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("membership_privacy_link")
                                    ) {
                                        Text("Privacy Policy", color = LgColors.InkPrimary, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeLegalDialogTab?.let { tab ->
        LegalAndDisclosureDialog(
            initialTab = tab,
            onDismiss = { activeLegalDialogTab = null }
        )
    }
}
