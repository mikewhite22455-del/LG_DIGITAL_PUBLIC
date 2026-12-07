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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HowToVideoSnippet
import com.example.data.NiceHashPortalCatalog
import com.example.data.SetupChecklistStore
import com.example.data.SetupServiceIconKey
import com.example.data.SetupServiceOption
import com.example.data.SetupSupportCatalog
import com.example.data.VideoSnippetCategory
import com.example.data.launchSupportEmailDraft
import com.example.data.openExternalHttpsUrl
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily

private fun iconForService(key: SetupServiceIconKey): ImageVector = when (key) {
    SetupServiceIconKey.PORTAL_SETUP -> Icons.Default.Language
    SetupServiceIconKey.GPU_QUICKMINER -> Icons.Default.Computer
    SetupServiceIconKey.ASIC_STRATUM -> Icons.Default.Hub
    SetupServiceIconKey.TROUBLESHOOT -> Icons.Default.Build
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupSupportSection(
    onOpenInPortal: (String) -> Unit,
    onLaunchGuidedAiSetup: (String) -> Unit,
    onOpenExchangeApi: () -> Unit = {},
    onOpenSignIn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var completedIds by remember {
        mutableStateOf(SetupChecklistStore.loadCompletedIds(context))
    }
    var selectedVideoCategory by remember { mutableStateOf(VideoSnippetCategory.ALL) }
    var activeSnippet by remember { mutableStateOf<HowToVideoSnippet?>(null) }
    var selectedServiceForSheet by remember { mutableStateOf<SetupServiceOption?>(null) }
    var customSetupNote by remember { mutableStateOf("") }

    fun toggleChecklist(id: String) {
        val next = if (id in completedIds) completedIds - id else completedIds + id
        completedIds = next
        SetupChecklistStore.saveCompletedIds(context, next)
    }

    val filteredSnippets = remember(selectedVideoCategory) {
        if (selectedVideoCategory == VideoSnippetCategory.ALL) {
            SetupSupportCatalog.videoSnippets
        } else {
            SetupSupportCatalog.videoSnippets.filter { it.category == selectedVideoCategory }
        }
    }

    val checklistTotal = SetupSupportCatalog.checklistItems.size
    val checklistDone = completedIds.count { id ->
        SetupSupportCatalog.checklistItems.any { it.id == id }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("setup_support_section"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. BEGINNER'S 5-STEP START-TO-FINISH GUIDE (BANK -> EXCHANGE -> LG DIGITAL -> API)
        BeginnerGuideRoadmapCard(
            onPlayVideoSnippet = { snippet -> activeSnippet = snippet },
            onOpenExchangeApi = onOpenExchangeApi,
            onOpenSignIn = onOpenSignIn,
            onAskAiGuide = onLaunchGuidedAiSetup
        )

        // 1. ONLINE SETUP & TECH SUPPORT SERVICES
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(NiceHashColors.Yellow.copy(alpha = 0.16f))
                        .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SupportAgent,
                        contentDescription = "Online Setup & Tech Support",
                        tint = NiceHashColors.Yellow,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ONLINE SETUP & TECH SUPPORT",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = "Hands-on help getting LG Digital, NiceHash, GPU rigs, or ASICs running smoothly.",
                        fontFamily = NiceHashFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = NiceHashColors.InkSecondary
                    )
                }
            }

            SetupSupportCatalog.services.forEach { service ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(NiceHashColors.CardElevated)
                        .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(13.dp))
                        .padding(12.dp)
                        .testTag("setup_service_card_${service.id}"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            Icon(
                                imageVector = iconForService(service.iconKey),
                                contentDescription = service.title,
                                tint = NiceHashColors.Yellow,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = service.title,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = NiceHashColors.InkWhite
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(NiceHashColors.Yellow.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = service.estimatedTime,
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = NiceHashColors.YellowBright
                            )
                        }
                    }

                    Text(
                        text = service.badge,
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = NiceHashColors.ProfitTeal
                    )

                    Text(
                        text = service.description,
                        fontFamily = NiceHashFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = NiceHashColors.InkSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                customSetupNote = ""
                                selectedServiceForSheet = service
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NiceHashColors.Yellow,
                                contentColor = NiceHashColors.Charcoal
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("setup_request_button_${service.id}")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Request Setup / Guided AI",
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { onOpenInPortal(service.portalUrl) },
                            border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.YellowBright),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Language, contentDescription = "Open Portal", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 2. HOW-TO VIDEO SNIPPETS (FILTERABLE INTERACTIVE WALKTHROUGHS)
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.OndemandVideo,
                        contentDescription = "How-To Video Snippets",
                        tint = NiceHashColors.Yellow,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "HOW-TO VIDEO SNIPPETS",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = NiceHashColors.Yellow
                        )
                        Text(
                            text = "Plain-English visual clips showing how to use the site & features",
                            fontFamily = NiceHashFontFamily,
                            fontSize = 11.5.sp,
                            color = NiceHashColors.InkSecondary
                        )
                    }
                }
            }

            // Category Filter Chips: All / Site Basics / App Features / Mining Setup
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoSnippetCategory.entries.forEach { cat ->
                    val isSelected = selectedVideoCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedVideoCategory = cat },
                        label = {
                            Text(
                                text = cat.label,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite
                        ),
                        modifier = Modifier.testTag("video_cat_${cat.name.lowercase()}")
                    )
                }
            }

            // Snippet Cards
            filteredSnippets.forEach { snippet ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(NiceHashColors.CardElevated)
                        .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                        .clickable { activeSnippet = snippet }
                        .padding(12.dp)
                        .testTag("video_snippet_card_${snippet.id}"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(NiceHashColors.Yellow)
                            .border(1.dp, NiceHashColors.YellowBright, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play ${snippet.title}",
                            tint = NiceHashColors.Charcoal,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = snippet.category.label.uppercase(),
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = NiceHashColors.ProfitTeal
                            )
                            Text(
                                text = "· ${snippet.durationLabel}",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 9.5.sp,
                                color = NiceHashColors.InkMuted
                            )
                        }
                        Text(
                            text = snippet.title,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = NiceHashColors.InkWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = snippet.subtitle,
                            fontFamily = NiceHashFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = NiceHashColors.InkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Direct official NiceHash Guides & YouTube Channel buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenInPortal(NiceHashPortalCatalog.NICEHASH_SUPPORT_URL) },
                    border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.YellowBright),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("setup_official_guides_button")
                ) {
                    Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Official Guides", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }

                OutlinedButton(
                    onClick = { openExternalHttpsUrl(context, NiceHashPortalCatalog.NICEHASH_YOUTUBE_URL) },
                    border = BorderStroke(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.ProfitTeal),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("setup_youtube_channel_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("NiceHash YouTube", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
            }
        }

        // 3. INTERACTIVE SETUP CHECKLIST (PERSISTED)
        NiceHashBrandedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "INTERACTIVE SETUP CHECKLIST",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = "$checklistDone of $checklistTotal steps completed",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.sp,
                        color = if (checklistDone == checklistTotal) NiceHashColors.ProfitTeal else NiceHashColors.InkSecondary
                    )
                }
                if (checklistDone > 0) {
                    OutlinedButton(
                        onClick = {
                            completedIds = emptySet()
                            SetupChecklistStore.saveCompletedIds(context, emptySet())
                        },
                        border = BorderStroke(1.dp, NiceHashColors.BorderHairline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.InkSecondary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("setup_checklist_reset_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Checklist", modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", fontFamily = NiceHashFontFamily, fontSize = 11.sp)
                    }
                }
            }

            LinearProgressIndicator(
                progress = { if (checklistTotal > 0) checklistDone.toFloat() / checklistTotal.toFloat() else 0f },
                color = NiceHashColors.ProfitTeal,
                trackColor = NiceHashColors.CardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            SetupSupportCatalog.checklistItems.forEach { item ->
                val checked = item.id in completedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (checked) NiceHashColors.ProfitTeal.copy(alpha = 0.08f) else NiceHashColors.CardElevated)
                        .border(
                            1.dp,
                            if (checked) NiceHashColors.ProfitTeal.copy(alpha = 0.45f) else NiceHashColors.BorderHairline,
                            RoundedCornerShape(11.dp)
                        )
                        .clickable { toggleChecklist(item.id) }
                        .padding(11.dp)
                        .testTag("setup_checklist_item_${item.id}"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (checked) "Completed" else "Incomplete",
                        tint = if (checked) NiceHashColors.ProfitTeal else NiceHashColors.InkMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = if (checked) NiceHashColors.InkSecondary else NiceHashColors.InkWhite,
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Text(
                            text = item.subtitle,
                            fontFamily = NiceHashFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            color = NiceHashColors.InkMuted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NiceHashColors.Charcoal)
                            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .clickable { onOpenInPortal(item.relatedUrl) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Open related NiceHash page",
                            tint = NiceHashColors.Yellow,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }

    // Interactive Video Snippet Player Dialog
    activeSnippet?.let { snippet ->
        VideoSnippetPlayerDialog(
            snippet = snippet,
            onDismiss = { activeSnippet = null },
            onOpenInPortal = onOpenInPortal,
            onOpenExchangeApi = onOpenExchangeApi
        )
    }

    // Online Setup & Tech Support Request Modal Bottom Sheet
    selectedServiceForSheet?.let { service ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedServiceForSheet = null },
            sheetState = sheetState,
            containerColor = NiceHashColors.CardDark,
            contentColor = NiceHashColors.InkWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("setup_request_bottom_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "ONLINE SETUP REQUEST",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = NiceHashColors.Yellow
                )
                Text(
                    text = service.title,
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = NiceHashColors.InkWhite
                )
                Text(
                    text = service.description,
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = NiceHashColors.InkSecondary
                )

                OutlinedTextField(
                    value = customSetupNote,
                    onValueChange = { customSetupNote = it },
                    label = {
                        Text(
                            text = "Optional hardware / issue note",
                            fontFamily = NiceHashFontFamily,
                            fontSize = 12.sp
                        )
                    },
                    placeholder = {
                        Text(
                            text = "e.g., Windows 11 RTX 4070, Antminer S21, or login issue…",
                            fontFamily = NiceHashFontFamily,
                            fontSize = 12.sp,
                            color = NiceHashColors.InkMuted
                        )
                    },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NiceHashColors.Yellow,
                        unfocusedBorderColor = NiceHashColors.BorderHairline,
                        focusedTextColor = NiceHashColors.InkWhite,
                        unfocusedTextColor = NiceHashColors.InkWhite,
                        focusedLabelColor = NiceHashColors.Yellow,
                        unfocusedLabelColor = NiceHashColors.InkSecondary,
                        cursorColor = NiceHashColors.Yellow
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_sheet_note_input")
                )

                // Primary: Launch pre-filled Guided AI Setup walkthrough
                Button(
                    onClick = {
                        val finalPrompt = if (customSetupNote.isNotBlank()) {
                            "${service.defaultAiPrompt}\n\nMy hardware/details: ${customSetupNote.trim()}"
                        } else {
                            service.defaultAiPrompt
                        }
                        selectedServiceForSheet = null
                        onLaunchGuidedAiSetup(finalPrompt)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NiceHashColors.Yellow,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("setup_sheet_launch_ai_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Launch Guided AI Setup Walkthrough",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }

                // Secondary: Draft Support Email to LG Digital
                OutlinedButton(
                    onClick = {
                        val emailBody = buildString {
                            appendLine("Hi LG Digital Support Team,")
                            appendLine()
                            appendLine("I would like online setup / technical support for:")
                            appendLine("Topic: ${service.title} (${service.badge})")
                            if (customSetupNote.isNotBlank()) {
                                appendLine("My hardware / details: ${customSetupNote.trim()}")
                            }
                            appendLine()
                            appendLine("Sent from LG Digital Android App.")
                        }
                        selectedServiceForSheet = null
                        launchSupportEmailDraft(
                            context = context,
                            subject = service.emailSubject,
                            body = emailBody
                        )
                    },
                    border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.YellowBright),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("setup_sheet_draft_email_button")
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Draft Support Email (${NiceHashPortalCatalog.SUPPORT_EMAIL})",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }

                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
