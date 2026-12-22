package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ExchangeAffiliateCatalog
import com.example.data.BeginnerGuideStep
import com.example.data.BeginnerStepActionType
import com.example.data.HowToVideoSnippet
import com.example.data.SetupSupportCatalog
import com.example.data.openExternalHttpsUrl
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.LgColors
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily

private fun iconForBeginnerStep(stepNumber: Int): ImageVector = when (stepNumber) {
    1 -> Icons.Default.AccountBalance
    2 -> Icons.Default.PersonAdd
    3 -> Icons.Default.CurrencyExchange
    4 -> Icons.Default.VerifiedUser
    else -> Icons.Default.Key
}

/**
 * Interactive 5-Step Beginner's Roadmap:
 * 1. Online Banking -> 2. Sign Up for Exchange -> 3. How an Exchange Works ->
 * 4. Sign Up for LG Digital & What It Does -> 5. Connect via API (Video Walkthrough).
 */
@Composable
fun BeginnerGuideRoadmapCard(
    onPlayVideoSnippet: (HowToVideoSnippet) -> Unit,
    onOpenExchangeApi: () -> Unit,
    onOpenSignIn: () -> Unit,
    onAskAiGuide: (String) -> Unit,
    modifier: Modifier = Modifier,
    paperModeFirst: Boolean = false,
) {
    if (paperModeFirst) {
        PaperModeRoadmap(modifier)
        return
    }
    var expandedStep by remember { mutableIntStateOf(1) }

    NiceHashBrandedCard(
        modifier = modifier.testTag("beginner_guide_roadmap_card"),
        highlightBorder = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(NiceHashColors.ProfitTeal.copy(alpha = 0.16f))
                    .border(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = "Beginner's Guide",
                    tint = NiceHashColors.ProfitTeal,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEW TO CRYPTO? START HERE (5 STEPS)",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp,
                    color = NiceHashColors.ProfitTeal
                )
                Text(
                    text = "Plain-English guide from your online banking to connecting your exchange API safely.",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = NiceHashColors.InkSecondary
                )
            }
        }

        // Featured 1-Tap API Video Walkthrough Launcher
        val apiVideo = remember { SetupSupportCatalog.findVideoById(SetupSupportCatalog.API_CONNECT_VIDEO_ID) }
        if (apiVideo != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NiceHashColors.Yellow.copy(alpha = 0.14f))
                    .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .clickable { onPlayVideoSnippet(apiVideo) }
                    .padding(11.dp)
                    .testTag("beginner_featured_api_video_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NiceHashColors.Yellow),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play API Connection Video",
                        tint = NiceHashColors.Charcoal,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "WATCH: CONNECT EXCHANGE VIA API",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = "Interactive 5-scene video showing safe Read + Trade keys (Withdrawals OFF)",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = NiceHashColors.InkWhite
                    )
                }
            }
        }

        // 5 Expandable Step Cards
        SetupSupportCatalog.beginnerSteps.forEach { step ->
            val isExpanded = expandedStep == step.stepNumber
            BeginnerStepRow(
                step = step,
                isExpanded = isExpanded,
                onToggle = {
                    expandedStep = if (isExpanded) -1 else step.stepNumber
                },
                onWatchVideo = {
                    SetupSupportCatalog.findVideoById(step.relatedVideoId)?.let(onPlayVideoSnippet)
                },
                onPrimaryAction = {
                    when (step.primaryActionType) {
                        BeginnerStepActionType.WATCH_VIDEO -> {
                            SetupSupportCatalog.findVideoById(step.relatedVideoId)?.let(onPlayVideoSnippet)
                        }
                        BeginnerStepActionType.OPEN_EXCHANGE_API -> onOpenExchangeApi()
                        BeginnerStepActionType.OPEN_SIGN_IN -> onOpenSignIn()
                        BeginnerStepActionType.ASK_AI_GUIDE -> onAskAiGuide(step.aiPrompt)
                    }
                },
                onAskAi = { onAskAiGuide(step.aiPrompt) }
            )
        }
    }
}

private data class PaperModeLesson(val title: String, val detail: String)

@Composable
private fun PaperModeRoadmap(modifier: Modifier) {
    val lessons = listOf(
        PaperModeLesson("Enter Paper Desk", "Choose Enter Paper Desk on the welcome screen. You can practise locally without a login, an exchange account, or keys."),
        PaperModeLesson("Pick a market", "Open Trade, choose your market pair and confirm the screen says Paper."),
        PaperModeLesson("Review a simulated order", "Enter an amount you want to practise with and review the order preview and risk controls. The guide does not submit anything."),
        PaperModeLesson("Try a backtest", "Open Backtest Lab to see how a strategy would have behaved historically. If you want to run it, start the simulation yourself."),
        PaperModeLesson("Review your Paper results", "Open Vault to see simulated positions and trade activity. You can also explore the Mining Lab without connecting a wallet."),
    )
    var expandedStep by remember { mutableIntStateOf(0) }
    Surface(
        color = LgColors.PanelSlate,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, LgColors.Gold.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth().testTag("paper_beginner_roadmap")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Five steps in Paper Mode", color = LgColors.GoldBright,
                style = MaterialTheme.typography.titleMedium)
            Text("No real orders. No exchange keys.", color = LgColors.InkSecondary,
                style = MaterialTheme.typography.bodySmall)
            lessons.forEachIndexed { index, lesson ->
                val open = expandedStep == index
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable { expandedStep = if (open) -1 else index }
                        .testTag("paper_roadmap_step_${index + 1}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${index + 1}. ${lesson.title}", modifier = Modifier.weight(1f),
                        color = LgColors.InkPrimary, style = MaterialTheme.typography.titleSmall)
                    Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (open) "Collapse step" else "Expand step",
                        tint = LgColors.Turquoise)
                }
                AnimatedVisibility(visible = open) {
                    Text(lesson.detail, color = LgColors.InkSecondary,
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BeginnerStepRow(
    step: BeginnerGuideStep,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onWatchVideo: () -> Unit,
    onPrimaryAction: () -> Unit,
    onAskAi: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (isExpanded) NiceHashColors.CardElevated else NiceHashColors.Charcoal.copy(alpha = 0.78f))
            .border(
                1.dp,
                if (isExpanded) NiceHashColors.ProfitTeal.copy(alpha = 0.7f) else NiceHashColors.BorderHairline,
                RoundedCornerShape(13.dp)
            )
            .testTag("beginner_step_card_${step.stepNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onToggle)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isExpanded) NiceHashColors.ProfitTeal else NiceHashColors.Yellow.copy(alpha = 0.18f))
                    .border(
                        1.dp,
                        if (isExpanded) NiceHashColors.ProfitTeal else NiceHashColors.Yellow.copy(alpha = 0.65f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${step.stepNumber}",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = if (isExpanded) NiceHashColors.Charcoal else NiceHashColors.Yellow
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = iconForBeginnerStep(step.stepNumber),
                        contentDescription = null,
                        tint = if (isExpanded) NiceHashColors.ProfitTeal else NiceHashColors.YellowBright,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = step.title,
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = NiceHashColors.InkWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = step.shortSummary,
                    fontFamily = NiceHashFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = NiceHashColors.InkSecondary,
                    maxLines = if (isExpanded) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (isExpanded) "Collapse step" else "Expand step",
                tint = NiceHashColors.InkSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                step.detailedBullets.forEach { bullet ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = NiceHashColors.Yellow
                        )
                        Text(
                            text = bullet,
                            fontFamily = NiceHashFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 17.5.sp,
                            color = NiceHashColors.InkWhite
                        )
                    }
                }

                // Safety Callout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(NiceHashColors.ProfitTeal.copy(alpha = 0.11f))
                        .border(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "Safety Tip",
                        tint = NiceHashColors.ProfitTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = step.safetyTip,
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = NiceHashColors.InkWhite
                    )
                }

                // Direct Partner Signup Links on Step 2 (uses approved affiliate URLs automatically when configured)
                if (step.stepNumber == 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NiceHashColors.Charcoal.copy(alpha = 0.82f))
                            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "OPEN A SUPPORTED EXCHANGE ACCOUNT",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = NiceHashColors.Yellow
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            ExchangeAffiliateCatalog.partners.forEach { partner ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(NiceHashColors.CardElevated)
                                        .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                                        .clickable { openExternalHttpsUrl(context, partner.signupUrl) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("beginner_step2_partner_${partner.exchangeId}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = partner.displayName,
                                        fontFamily = NiceHashFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = NiceHashColors.YellowBright
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open ${partner.displayName}",
                                        tint = NiceHashColors.Yellow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            ExchangeAffiliateCatalog.canadianOnRampPartners.firstOrNull()?.let { ndax ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(NiceHashColors.CardElevated)
                                        .border(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                                        .clickable { openExternalHttpsUrl(context, ndax.targetUrl) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("beginner_step2_partner_${ndax.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = ndax.displayName,
                                        fontFamily = NiceHashFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = NiceHashColors.ProfitTeal
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open ${ndax.displayName}",
                                        tint = NiceHashColors.ProfitTeal,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = ExchangeAffiliateCatalog.DISCLOSURE_TEXT,
                            fontFamily = NiceHashFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = NiceHashColors.InkMuted
                        )
                    }
                }

                // Step Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPrimaryAction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NiceHashColors.Yellow,
                            contentColor = NiceHashColors.Charcoal
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("beginner_step_action_${step.stepNumber}")
                    ) {
                        Icon(
                            imageVector = when (step.primaryActionType) {
                                BeginnerStepActionType.WATCH_VIDEO -> Icons.Default.OndemandVideo
                                BeginnerStepActionType.OPEN_EXCHANGE_API -> Icons.Default.Key
                                BeginnerStepActionType.OPEN_SIGN_IN -> Icons.Default.VerifiedUser
                                BeginnerStepActionType.ASK_AI_GUIDE -> Icons.Default.AutoAwesome
                            },
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = step.primaryActionLabel,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (step.primaryActionType != BeginnerStepActionType.WATCH_VIDEO) {
                        OutlinedButton(
                            onClick = onWatchVideo,
                            border = BorderStroke(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.ProfitTeal),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("beginner_step_video_${step.stepNumber}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Watch Video", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Video", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = onAskAi,
                        border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.YellowBright),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("beginner_step_ai_${step.stepNumber}")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Ask AI", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ask AI", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

/**
 * Compact, inviting Home Dashboard card for complete beginners:
 * launches the full 5-Step Beginner's Guide or plays the API Connection Video immediately.
 */
@Composable
fun BeginnerGuideHomeCard(
    onOpenBeginnerGuide: () -> Unit,
    onWatchApiVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        LgColors.PanelSlate,
                        LgColors.ElevatedSlate,
                        LgColors.TealAmbient.copy(alpha = 0.65f)
                    )
                )
            )
            .border(1.3.dp, LgColors.Turquoise.copy(alpha = 0.65f), shape)
            .padding(14.dp)
            .testTag("home_beginner_guide_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LgColors.Turquoise.copy(alpha = 0.16f))
                    .border(1.dp, LgColors.Turquoise.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = "Beginner's Guide",
                    tint = LgColors.Turquoise,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEW TO CRYPTO? START HERE",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = LgColors.Turquoise
                )
                Text(
                    text = "Beginner's 5-Step Guide & API Video",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = LgColors.InkPrimary
                )
            }
        }

        Text(
            text = "Step-by-step from online banking -> opening a crypto exchange -> how exchanges work -> what LG Digital does -> connecting your Trade-Only API key safely.",
            fontFamily = NiceHashFontFamily,
            fontSize = 12.sp,
            lineHeight = 17.5.sp,
            color = LgColors.InkSecondary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenBeginnerGuide,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LgColors.Gold,
                    contentColor = NiceHashColors.Charcoal
                ),
                shape = RoundedCornerShape(11.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1.1f)
                    .heightIn(min = 48.dp)
                    .testTag("home_open_beginner_guide_button")
            ) {
                Text(
                    text = "Open 5-Step Guide",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    maxLines = 1
                )
                Spacer(Modifier.width(5.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
            }

            OutlinedButton(
                onClick = onWatchApiVideo,
                border = BorderStroke(1.2.dp, LgColors.Turquoise.copy(alpha = 0.8f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LgColors.Turquoise),
                shape = RoundedCornerShape(11.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("home_watch_api_video_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "API Video",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}
