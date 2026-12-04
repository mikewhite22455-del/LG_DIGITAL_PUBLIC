package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.TraderInviteManager
import com.example.ui.theme.LgColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteTraderSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf(TraderInviteManager.getProfile(context)) }
    var handleInput by remember(profile.displayHandle) { mutableStateOf(profile.displayHandle) }
    var isSharingImage by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "INVITE A TRADER · COMMUNITY SHARE LOOP",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.Turquoise,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Share Your Personal Invite Pass",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Invite friends from Discord, Telegram, or X to try LG Digital risk-free in Paper Mode. Every link includes your personal code and displays a tailored welcome pass on lg-digital.ca.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live Branded Invite Pass Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                LgColors.ObsidianBg,
                                LgColors.PanelSlate,
                                LgColors.ObsidianBg
                            )
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(LgColors.GoldBright, LgColors.Turquoise)),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(16.dp)
                    .testTag("invite_trader_card_preview")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LG DIGITAL",
                                style = MaterialTheme.typography.titleMedium,
                                color = LgColors.InkPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "NON-CUSTODIAL CRYPTO DESK",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.Turquoise
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = LgColors.Gold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, LgColors.Gold)
                        ) {
                            Text(
                                text = profile.ambassadorTier.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.GoldBright,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LgColors.ElevatedSlate.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, LgColors.Turquoise.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (handleInput.isNotBlank()) {
                                    "INVITE PASS FROM ${handleInput.trim().uppercase(Locale.US)}"
                                } else {
                                    "PERSONAL TRADER INVITE CODE"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkSecondary
                            )
                            Text(
                                text = profile.inviteCode,
                                style = MaterialTheme.typography.headlineMedium,
                                color = LgColors.GoldBright,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.testTag("invite_trader_code_text")
                            )
                            Text(
                                text = "lg-digital.ca/links?ref=${profile.inviteCode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = LgColors.Turquoise,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Community Ambassador Progress
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        val progress = (profile.invitesSharedCount.toFloat() / profile.nextTierTarget.toFloat()).coerceIn(0.05f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Invites shared: ${profile.invitesSharedCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Next milestone: ${profile.nextTierTarget} shares",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkMuted
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = LgColors.GoldBright,
                            trackColor = LgColors.ElevatedSlate
                        )
                    }
                }
            }

            // Optional Trader Callsign (shown on the shared card only, never sent to servers)
            OutlinedTextField(
                value = handleInput,
                onValueChange = { raw ->
                    val cleaned = TraderInviteManager.sanitizeHandle(raw)
                    handleInput = cleaned
                    profile = TraderInviteManager.saveDisplayHandle(context, cleaned)
                },
                label = { Text("Optional Callsign on Card (e.g. MikeCA)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LgColors.Turquoise,
                    unfocusedBorderColor = LgColors.BorderHairline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invite_trader_handle_input")
            )

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.Turquoise
                )
            }

            // Quick Copy & Text Share Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        profile = TraderInviteManager.copyInviteLink(context)
                        statusMessage = "Copied personal invite link (${profile.inviteCode}) to clipboard."
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("invite_copy_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy invite link",
                        tint = LgColors.Turquoise,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("Copy Link", color = LgColors.Turquoise, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        TraderInviteManager.shareInviteText(context)
                            .onSuccess { updated ->
                                profile = updated
                                statusMessage = "Invite link ready to send!"
                            }
                            .onFailure { err ->
                                statusMessage = err.message ?: "Unable to open share sheet."
                            }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("invite_share_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = "Share invite text",
                        tint = LgColors.GoldBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("Quick Share", color = LgColors.GoldBright, fontWeight = FontWeight.SemiBold)
                }
            }

            // Primary Branded 1080x1350 PNG Card Share CTA
            Button(
                onClick = {
                    if (isSharingImage) return@Button
                    isSharingImage = true
                    statusMessage = null
                    scope.launch {
                        val res = withContext(Dispatchers.Default) {
                            TraderInviteManager.shareInviteCardImage(context)
                        }
                        isSharingImage = false
                        res.onSuccess { updated ->
                            profile = updated
                            statusMessage = "Branded Invite Pass card ready to share!"
                        }.onFailure { err ->
                            statusMessage = err.message ?: "Could not render invite card."
                        }
                    }
                },
                enabled = !isSharingImage,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LgColors.GoldBright,
                    contentColor = LgColors.ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("invite_share_card_png_button")
            ) {
                if (isSharingImage) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LgColors.ObsidianBg
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = "Share Branded Invite Card (PNG)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
