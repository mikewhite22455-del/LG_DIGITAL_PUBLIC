package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.HowToVideoSnippet
import com.example.data.SnippetVisualType
import com.example.data.VideoSnippetScene
import com.example.data.openExternalHttpsUrl
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import kotlinx.coroutines.delay

@Composable
fun VideoSnippetPlayerDialog(
    snippet: HowToVideoSnippet,
    onDismiss: () -> Unit,
    onOpenInPortal: (String) -> Unit,
    onOpenExchangeApi: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scenes = snippet.scenes
    var currentIndex by remember(snippet.id) { mutableIntStateOf(0) }
    var isPlaying by remember(snippet.id) { mutableStateOf(true) }
    var sceneProgress by remember(snippet.id, currentIndex) { mutableFloatStateOf(0f) }

    val activeScene = scenes.getOrElse(currentIndex) { scenes.first() }

    LaunchedEffect(snippet.id, currentIndex, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val durationMs = (activeScene.durationSec.coerceAtLeast(3) * 1000L)
        val stepMs = 50L
        var elapsed = (sceneProgress * durationMs).toLong()
        while (elapsed < durationMs && isPlaying) {
            delay(stepMs)
            elapsed += stepMs
            sceneProgress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }
        if (isPlaying && elapsed >= durationMs) {
            if (currentIndex < scenes.lastIndex) {
                currentIndex += 1
                sceneProgress = 0f
            } else {
                isPlaying = false
                sceneProgress = 1f
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .clip(RoundedCornerShape(20.dp))
                .background(NiceHashColors.CardDark)
                .border(1.4.dp, NiceHashColors.Yellow.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                .padding(16.dp)
                .testTag("video_snippet_player_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snippet.category.label.uppercase() + " · WALKTHROUGH",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = snippet.title,
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp,
                        color = NiceHashColors.InkWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_player_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Walkthrough",
                        tint = NiceHashColors.InkSecondary
                    )
                }
            }

            // Story-style scene progress bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                scenes.forEachIndexed { idx, _ ->
                    val fill = when {
                        idx < currentIndex -> 1f
                        idx == currentIndex -> sceneProgress
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { fill },
                        color = NiceHashColors.Yellow,
                        trackColor = NiceHashColors.BorderHairline,
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                currentIndex = idx
                                sceneProgress = 0f
                            }
                    )
                }
            }

            // Animated visual stage with pulsing spotlight ring
            AnimatedWalkthroughStage(
                scene = activeScene,
                sceneIndex = currentIndex,
                totalScenes = scenes.size
            )

            // Scene Title + Plain-English Explanation
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = activeScene.title,
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.5.sp,
                    color = NiceHashColors.YellowBright
                )
                Text(
                    text = activeScene.caption,
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 18.5.sp,
                    color = NiceHashColors.InkWhite
                )
            }

            // Highlighted On-Screen Action Hint showing where to tap or look
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NiceHashColors.Yellow.copy(alpha = 0.14f))
                    .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = "Action Hint",
                    tint = NiceHashColors.Yellow,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = activeScene.actionHint,
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = NiceHashColors.YellowBright
                )
            }

            // Playback controls: Prev / Play-Pause / Next
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        if (currentIndex > 0) {
                            currentIndex -= 1
                            sceneProgress = 0f
                        }
                    },
                    enabled = currentIndex > 0,
                    border = BorderStroke(1.dp, NiceHashColors.BorderHairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.InkWhite),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("video_player_prev_button")
                ) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous Scene", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Prev", fontFamily = NiceHashFontFamily, fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        if (!isPlaying && currentIndex == scenes.lastIndex && sceneProgress >= 0.99f) {
                            currentIndex = 0
                            sceneProgress = 0f
                            isPlaying = true
                        } else {
                            isPlaying = !isPlaying
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NiceHashColors.Yellow,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("video_player_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isPlaying) "Pause" else "Play",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (currentIndex < scenes.lastIndex) {
                            currentIndex += 1
                            sceneProgress = 0f
                        }
                    },
                    enabled = currentIndex < scenes.lastIndex,
                    border = BorderStroke(1.dp, NiceHashColors.BorderHairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.InkWhite),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("video_player_next_button")
                ) {
                    Text("Next", fontFamily = NiceHashFontFamily, fontSize = 12.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.SkipNext, contentDescription = "Next Scene", modifier = Modifier.size(18.dp))
                }
            }

            // Footer: Direct Action (Open API Setup or Try in Portal) + Official Guide
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val useApiAction = snippet.opensExchangeApiOnTry && onOpenExchangeApi != null
                Button(
                    onClick = {
                        onDismiss()
                        if (useApiAction) {
                            onOpenExchangeApi?.invoke()
                        } else {
                            onOpenInPortal(snippet.portalUrl)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NiceHashColors.ProfitTeal,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("video_player_open_portal_button")
                ) {
                    Icon(
                        imageVector = if (useApiAction) Icons.Default.Key else Icons.Default.Language,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (useApiAction) "Open API Setup" else "Try in Portal",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { openExternalHttpsUrl(context, snippet.officialGuideUrl) },
                    border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.YellowBright),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("video_player_official_guide_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = snippet.officialGuideLabel,
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedWalkthroughStage(
    scene: VideoSnippetScene,
    sceneIndex: Int,
    totalScenes: Int
) {
    val transition = rememberInfiniteTransition(label = "walkthrough_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        NiceHashColors.Charcoal,
                        Color(0xFF1A2230L),
                        Color(0xFF261F10L)
                    )
                )
            )
            .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(14.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Mock app/browser top chrome bar
            drawRoundRect(
                color = Color(0xFF2A2D36L),
                topLeft = Offset(18f, 14f),
                size = Size(w - 36f, 30f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawCircle(color = NiceHashColors.Yellow, radius = 5.5f, center = Offset(36f, 29f))
            drawCircle(color = NiceHashColors.ProfitTeal, radius = 5.5f, center = Offset(54f, 29f))
            drawCircle(color = NiceHashColors.InkMuted, radius = 5.5f, center = Offset(72f, 29f))

            val spotlightCenter = when (scene.visualType) {
                SnippetVisualType.BANK_FUNDING -> {
                    // Online Bank box (left) -> animated transfer dot -> Crypto Exchange box (right)
                    val boxW = w * 0.34f
                    drawRoundRect(
                        color = Color(0xFF1F3550L),
                        topLeft = Offset(20f, 58f),
                        size = Size(boxW, 82f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    drawRoundRect(
                        color = NiceHashColors.Yellow.copy(alpha = 0.24f),
                        topLeft = Offset(w - 20f - boxW, 58f),
                        size = Size(boxW, 82f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    // Transfer bridge line
                    val lineStart = 20f + boxW + 8f
                    val lineEnd = w - 20f - boxW - 8f
                    drawLine(
                        color = NiceHashColors.ProfitTeal.copy(alpha = 0.5f),
                        start = Offset(lineStart, 99f),
                        end = Offset(lineEnd, 99f),
                        strokeWidth = 5f
                    )
                    // Moving transfer packet dot
                    val packetX = lineStart + (lineEnd - lineStart) * pulse
                    drawCircle(
                        color = NiceHashColors.ProfitTeal,
                        radius = 9f,
                        center = Offset(packetX, 99f)
                    )
                    if (sceneIndex == 0) Offset(20f + boxW / 2f, 99f) else Offset(w - 20f - boxW / 2f, 99f)
                }

                SnippetVisualType.EXCHANGE_SIGNUP -> {
                    // ID Card + 2FA Shield tiles
                    drawRoundRect(
                        color = Color(0xFF23252BL),
                        topLeft = Offset(20f, 56f),
                        size = Size(w - 40f, 88f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    // 3 verification milestones
                    val stepW = (w - 84f) / 3f
                    repeat(3) { i ->
                        val x = 32f + i * (stepW + 10f)
                        val done = i <= (sceneIndex.coerceAtMost(2))
                        drawRoundRect(
                            color = if (done) NiceHashColors.ProfitTeal.copy(alpha = 0.24f) else Color(0xFF191B20L),
                            topLeft = Offset(x, 70f),
                            size = Size(stepW, 60f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        drawCircle(
                            color = if (done) NiceHashColors.ProfitTeal else NiceHashColors.InkMuted,
                            radius = 10f,
                            center = Offset(x + stepW / 2f, 100f)
                        )
                    }
                    val idx = sceneIndex.coerceIn(0, 2)
                    Offset(32f + idx * (stepW + 10f) + stepW / 2f, 100f)
                }

                SnippetVisualType.EXCHANGE_HOW_IT_WORKS -> {
                    // Order book bids (left teal) vs asks (right crimson)
                    val halfW = (w - 52f) / 2f
                    listOf(0.88f, 0.65f, 0.45f).forEachIndexed { row, frac ->
                        val topY = 58f + row * 28f
                        drawRoundRect(
                            color = NiceHashColors.ProfitTeal.copy(alpha = 0.35f),
                            topLeft = Offset(20f, topY),
                            size = Size(halfW * frac, 20f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = NiceHashColors.LossRed.copy(alpha = 0.35f),
                            topLeft = Offset(w - 20f - halfW * frac, topY),
                            size = Size(halfW * frac, 20f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                    Offset(w / 2f, 96f)
                }

                SnippetVisualType.LG_DIGITAL_OVERVIEW -> {
                    // Non-custodial vault + encrypted API link + LG Digital desk
                    val cardW = w * 0.37f
                    drawRoundRect(
                        color = NiceHashColors.ProfitTeal.copy(alpha = 0.18f),
                        topLeft = Offset(20f, 58f),
                        size = Size(cardW, 84f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    drawRoundRect(
                        color = NiceHashColors.Yellow.copy(alpha = 0.22f),
                        topLeft = Offset(w - 20f - cardW, 58f),
                        size = Size(cardW, 84f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    drawLine(
                        color = NiceHashColors.Yellow,
                        start = Offset(20f + cardW + 8f, 100f),
                        end = Offset(w - 20f - cardW - 8f, 100f),
                        strokeWidth = 4f
                    )
                    Offset(w - 20f - cardW / 2f, 100f)
                }

                SnippetVisualType.API_KEY_CONNECT -> {
                    // 3 Permission toggle rows: Read (GREEN ON), Trade (GREEN ON), Withdraw (RED LOCKED OFF!)
                    repeat(3) { row ->
                        val topY = 54f + row * 31f
                        val isWithdrawRow = row == 2
                        drawRoundRect(
                            color = if (isWithdrawRow) NiceHashColors.LossRed.copy(alpha = 0.18f) else Color(0xFF23252BL),
                            topLeft = Offset(20f, topY),
                            size = Size(w - 40f, 25f),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        // Label bar
                        drawRoundRect(
                            color = if (isWithdrawRow) NiceHashColors.LossRed.copy(alpha = 0.55f) else NiceHashColors.InkSecondary.copy(alpha = 0.45f),
                            topLeft = Offset(32f, topY + 8f),
                            size = Size(w * 0.45f, 9f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        // Toggle track
                        val trackX = w - 76f
                        drawRoundRect(
                            color = if (isWithdrawRow) NiceHashColors.LossRed else NiceHashColors.ProfitTeal,
                            topLeft = Offset(trackX, topY + 4f),
                            size = Size(44f, 17f),
                            cornerRadius = CornerRadius(999f, 999f)
                        )
                        // Toggle knob (left = OFF for Withdraw, right = ON for Read/Trade)
                        drawCircle(
                            color = NiceHashColors.InkWhite,
                            radius = 6.5f,
                            center = Offset(if (isWithdrawRow) trackX + 10f else trackX + 34f, topY + 12.5f)
                        )
                    }
                    // Spotlight focuses on Withdrawals OFF in scene 1, or active permission row
                    val targetRow = if (sceneIndex == 1) 2 else (sceneIndex % 3)
                    Offset(w - 54f, 66.5f + targetRow * 31f)
                }

                SnippetVisualType.SITE_TOUR -> {
                    val pillW = (w - 60f) / 4f
                    repeat(4) { i ->
                        val active = i == (sceneIndex % 4)
                        drawRoundRect(
                            color = if (active) NiceHashColors.Yellow.copy(alpha = 0.28f) else Color(0xFF23252BL),
                            topLeft = Offset(18f + i * (pillW + 8f), 60f),
                            size = Size(pillW, 44f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                    drawRoundRect(
                        color = Color(0xFF23252BL),
                        topLeft = Offset(18f, 114f),
                        size = Size(w - 36f, h - 130f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    Offset(18f + (sceneIndex % 4) * (pillW + 8f) + pillW / 2f, 82f)
                }

                SnippetVisualType.PAYOUT_DASHBOARD -> {
                    drawRoundRect(
                        color = Color(0xFF23252BL),
                        topLeft = Offset(18f, 60f),
                        size = Size(w * 0.48f, h - 78f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    val barsStart = w * 0.54f
                    val barHeights = listOf(0.35f, 0.55f, 0.72f, 0.92f)
                    barHeights.forEachIndexed { i, frac ->
                        val bh = (h - 86f) * frac
                        drawRoundRect(
                            color = if (i == 3) NiceHashColors.ProfitTeal else NiceHashColors.Yellow.copy(alpha = 0.65f),
                            topLeft = Offset(barsStart + i * 32f, h - 20f - bh),
                            size = Size(22f, bh),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                    Offset(w * 0.27f, 104f)
                }

                SnippetVisualType.RIG_MANAGER,
                SnippetVisualType.QUICKMINER_GPU,
                SnippetVisualType.ASIC_STRATUM -> {
                    repeat(3) { row ->
                        val topY = 58f + row * 34f
                        drawRoundRect(
                            color = Color(0xFF23252BL),
                            topLeft = Offset(18f, topY),
                            size = Size(w - 36f, 26f),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        drawCircle(
                            color = if (row == 0 || row == 1) NiceHashColors.ProfitTeal else NiceHashColors.Yellow,
                            radius = 7f,
                            center = Offset(36f, topY + 13f)
                        )
                        drawRoundRect(
                            color = NiceHashColors.Yellow.copy(alpha = if (row == sceneIndex % 3) 0.45f else 0.14f),
                            topLeft = Offset(w - 110f, topY + 5f),
                            size = Size(84f, 16f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                    Offset(w - 68f, 71f + (sceneIndex % 3) * 34f)
                }

                SnippetVisualType.PORTAL_DESKTOP_MODE,
                SnippetVisualType.LINKS_PING_HUB,
                SnippetVisualType.AI_SUPPORT_BOT -> {
                    drawRoundRect(
                        color = Color(0xFF23252BL),
                        topLeft = Offset(18f, 60f),
                        size = Size(w - 36f, 52f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    drawRoundRect(
                        color = NiceHashColors.Yellow.copy(alpha = 0.22f),
                        topLeft = Offset(18f, 122f),
                        size = Size((w - 46f) * 0.55f, 30f),
                        cornerRadius = CornerRadius(999f, 999f)
                    )
                    drawRoundRect(
                        color = NiceHashColors.ProfitTeal.copy(alpha = 0.22f),
                        topLeft = Offset(28f + (w - 46f) * 0.55f, 122f),
                        size = Size((w - 46f) * 0.45f, 30f),
                        cornerRadius = CornerRadius(999f, 999f)
                    )
                    Offset(w * 0.34f, 137f)
                }
            }

            // Animated pulsing spotlight beacon
            drawCircle(
                color = NiceHashColors.Yellow.copy(alpha = (1f - pulse) * 0.78f),
                radius = 14f + pulse * 26f,
                center = spotlightCenter,
                style = Stroke(width = 3.5f)
            )
            drawCircle(
                color = NiceHashColors.Yellow,
                radius = 7f,
                center = spotlightCenter
            )
        }

        // Top-right scene counter pill
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(NiceHashColors.Charcoal.copy(alpha = 0.88f))
                .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = "SCENE ${sceneIndex + 1} / $totalScenes",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = NiceHashColors.Yellow
            )
        }

        // Floating highlight chip at bottom-left
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(NiceHashColors.Yellow)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = scene.highlightChip,
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.5.sp,
                color = NiceHashColors.Charcoal
            )
        }
    }
}
