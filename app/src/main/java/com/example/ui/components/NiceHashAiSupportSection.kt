package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.extractActionableUrls
import com.example.data.friendlyLabelForNiceHashUrl
import com.example.data.openExternalHttpsUrl
import com.example.data.remote.AdvisorMessage
import com.example.data.remote.AiAdvisorRepository
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

private val QUICK_SUPPORT_PROMPTS = listOf(
    "How do I set up QuickMiner on my Windows GPU PC?",
    "How do I configure an ASIC with NiceHash Stratum Generator?",
    "Why is a NiceHash page blank or cramped, and how do I fix it?",
    "How do NiceHash 4-hour BTC payouts and minimums work?",
    "Give me a quick tour of NiceHash Mining vs Marketplace vs EasyMining."
)

private fun initialSupportWelcome(): AdvisorMessage = AdvisorMessage(
    id = "welcome_support_bot",
    isUser = false,
    text = "Hi! I'm your live LG Digital & NiceHash AI Support assistant. Ask me anything about initial setup, GPU QuickMiner, ASIC Stratum URLs, 4-hour BTC payouts, or fixing website/portal issues — every NiceHash link I share becomes a 1-tap Portal button below.\n\nQuick start: https://www.nicehash.com/mining · https://www.nicehash.com/download-center · https://status.nicehash.com/"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NiceHashAiSupportSection(
    onOpenInPortal: (String) -> Unit,
    pendingPrompt: String? = null,
    onConsumePendingPrompt: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { AiAdvisorRepository() }

    var messages by remember { mutableStateOf(listOf(initialSupportWelcome())) }
    var inputText by remember { mutableStateOf("") }
    var isStreaming by remember { mutableStateOf(false) }
    var lastFailedPrompt by remember { mutableStateOf<String?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    fun sendPrompt(rawPrompt: String) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isBlank() || isStreaming) return

        val historySnapshot = messages
        val userMsg = AdvisorMessage(
            id = "u_${UUID.randomUUID()}",
            isUser = true,
            text = trimmed
        )
        val assistantId = "a_${UUID.randomUUID()}"
        val placeholderMsg = AdvisorMessage(
            id = assistantId,
            isUser = false,
            text = ""
        )

        messages = historySnapshot + userMsg + placeholderMsg
        inputText = ""
        isStreaming = true
        lastFailedPrompt = null

        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                repository.streamNiceHashSupportReply(
                    history = historySnapshot,
                    userPrompt = trimmed
                ).collect { partial ->
                    messages = messages.map { m ->
                        if (m.id == assistantId) m.copy(text = partial, isError = false) else m
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not reach AI Support right now. Check internet connectivity and retry."
                lastFailedPrompt = trimmed
                messages = messages.map { m ->
                    if (m.id == assistantId) {
                        m.copy(text = errMsg, isError = true)
                    } else {
                        m
                    }
                }
            } finally {
                isStreaming = false
            }
        }
    }

    LaunchedEffect(pendingPrompt) {
        if (!pendingPrompt.isNullOrBlank()) {
            val promptToRun = pendingPrompt
            onConsumePendingPrompt()
            if (!isStreaming) {
                sendPrompt(promptToRun)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nicehash_ai_support_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header card
        NiceHashBrandedCard(highlightBorder = true) {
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
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(NiceHashColors.Yellow.copy(alpha = 0.16f))
                            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Support",
                            tint = NiceHashColors.Yellow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "LG DIGITAL AI SUPPORT",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = NiceHashColors.InkWhite
                        )
                        Text(
                            text = if (isStreaming) "Streaming live reply…" else "Gemini live setup & NiceHash troubleshooting",
                            fontFamily = DmMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = if (isStreaming) NiceHashColors.ProfitTeal else NiceHashColors.YellowBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        activeJob?.cancel()
                        isStreaming = false
                        lastFailedPrompt = null
                        messages = listOf(initialSupportWelcome())
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_support_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Reset Support Chat",
                        tint = NiceHashColors.InkSecondary
                    )
                }
            }

            // Quick troubleshooting starter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QUICK_SUPPORT_PROMPTS.forEachIndexed { idx, prompt ->
                    val chipLabel = when (idx) {
                        0 -> "GPU QuickMiner Setup"
                        1 -> "ASIC Stratum Setup"
                        2 -> "Fix Blank / 404 Page"
                        3 -> "4-Hour BTC Payouts"
                        else -> "Tour NiceHash Site"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(NiceHashColors.CardElevated)
                            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .clickable(enabled = !isStreaming) { sendPrompt(prompt) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("ai_support_quick_prompt_$idx")
                    ) {
                        Text(
                            text = chipLabel,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            color = NiceHashColors.YellowBright
                        )
                    }
                }
            }
        }

        // Message stream
        messages.forEach { msg ->
            val extractedUrls = remember(msg.text, msg.isUser, msg.isError) {
                if (!msg.isUser && !msg.isError) extractActionableUrls(msg.text) else emptyList()
            }
            val bubbleBg = when {
                msg.isUser -> NiceHashColors.Yellow.copy(alpha = 0.16f)
                msg.isError -> NiceHashColors.LossRed.copy(alpha = 0.14f)
                else -> NiceHashColors.CardDark
            }
            val bubbleBorder = when {
                msg.isUser -> NiceHashColors.Yellow.copy(alpha = 0.7f)
                msg.isError -> NiceHashColors.LossRed.copy(alpha = 0.7f)
                else -> NiceHashColors.BorderHairline
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(bubbleBg)
                    .border(1.dp, bubbleBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            msg.isUser -> "YOU"
                            msg.isError -> "SUPPORT ERROR"
                            else -> "LG DIGITAL AI SUPPORT"
                        },
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = when {
                            msg.isUser -> NiceHashColors.Yellow
                            msg.isError -> NiceHashColors.LossRed
                            else -> NiceHashColors.ProfitTeal
                        }
                    )
                    if (msg.isError) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Error",
                            tint = NiceHashColors.LossRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (msg.text.isBlank() && isStreaming && !msg.isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = NiceHashColors.Yellow
                        )
                        Text(
                            text = "Thinking & drafting your walkthrough…",
                            fontFamily = NiceHashFontFamily,
                            fontSize = 12.5.sp,
                            color = NiceHashColors.InkSecondary
                        )
                    }
                } else {
                    Text(
                        text = msg.text,
                        fontFamily = NiceHashFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = NiceHashColors.InkWhite
                    )
                }

                if (!isStreaming && !msg.isUser && !msg.isError && !msg.id.startsWith("welcome") && msg.text.isNotBlank()) {
                    AiResponseReportButton("nicehash_support", msg.id, msg.text)
                }
                if (msg.isError && lastFailedPrompt != null) {
                    OutlinedButton(
                        onClick = { lastFailedPrompt?.let { sendPrompt(it) } },
                        border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.8f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.Yellow),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ai_support_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Retry Request",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                // Clickable NiceHash links parsed from AI response
                if (extractedUrls.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        extractedUrls.forEach { url ->
                            val label = friendlyLabelForNiceHashUrl(url)
                            val isYouTube = url.contains("youtube.com", ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NiceHashColors.CardElevated)
                                    .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clickable {
                                            if (isYouTube) {
                                                openExternalHttpsUrl(context, url)
                                            } else {
                                                onOpenInPortal(url)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = "Open $label",
                                        tint = NiceHashColors.Yellow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isYouTube) label else "Portal: $label",
                                        fontFamily = NiceHashFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = NiceHashColors.YellowBright
                                    )
                                }
                                if (!isYouTube) {
                                    Box(
                                        modifier = Modifier
                                            .clickable { openExternalHttpsUrl(context, url) }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Open $label in external browser",
                                            tint = NiceHashColors.InkSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer card
        NiceHashBrandedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "Ask about setup, rigs, stratum, or links…",
                            fontFamily = NiceHashFontFamily,
                            fontSize = 12.5.sp,
                            color = NiceHashColors.InkMuted
                        )
                    },
                    singleLine = false,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendPrompt(inputText) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NiceHashColors.Yellow,
                        unfocusedBorderColor = NiceHashColors.BorderHairline,
                        focusedTextColor = NiceHashColors.InkWhite,
                        unfocusedTextColor = NiceHashColors.InkWhite,
                        cursorColor = NiceHashColors.Yellow,
                        focusedContainerColor = NiceHashColors.CardElevated,
                        unfocusedContainerColor = NiceHashColors.CardElevated
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_support_input_field")
                )
                Button(
                    onClick = { sendPrompt(inputText) },
                    enabled = inputText.isNotBlank() && !isStreaming,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NiceHashColors.Yellow,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("ai_support_send_button")
                ) {
                    if (isStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = NiceHashColors.Charcoal
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Support Message",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Powered by Firebase AI Logic (Gemini) · Never share passwords, seed phrases, or 2FA codes.",
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = NiceHashColors.InkMuted
            )
        }
    }
}
