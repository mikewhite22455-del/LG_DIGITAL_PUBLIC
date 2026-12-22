package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LgColors
import com.example.ui.theme.LgBrandFontFamily

internal enum class PaperSetupTarget { FLEET, POOL_COMPARE, MINER, PAPER_DESK, PAPER_BACKTEST, VAULT }
internal data class PaperSetupStep(
    val title: String,
    val instruction: String,
    val action: String,
    val target: PaperSetupTarget,
)

internal enum class PaperSetupTrack(val title: String, val steps: List<PaperSetupStep>) {
    MINER("Set up Adaptive Miner", listOf(
        PaperSetupStep("Choose your equipment", "Open My Fleet and choose the kind of rig you want to compare. Add only equipment you want to track.", "Open My Fleet", PaperSetupTarget.FLEET),
        PaperSetupStep("Enter your power cost", "In My Fleet, check your rig's wattage and enter the electricity rate shown on your bill. Check the displayed currency before entering a rate.", "Edit My Fleet", PaperSetupTarget.FLEET),
        PaperSetupStep("Compare estimated payouts", "Open Pool Compare and compare like-for-like estimates after costs. Estimated earnings are not actual payouts.", "Open Pool Compare", PaperSetupTarget.POOL_COMPARE),
        PaperSetupStep("Explore monitoring (optional)", "The Adaptive Miner screen has public mining information. You do not need to connect a wallet, buy hashrate, or start mining.", "Open Adaptive Miner", PaperSetupTarget.MINER),
    )),
    TRADER("Set up Auto Trader", listOf(
        PaperSetupStep("Choose a market", "Open the Paper Order Desk and use the market selector to choose the pair you want to practise with. Keep Paper Mode selected.", "Open Paper Desk", PaperSetupTarget.PAPER_DESK),
        PaperSetupStep("Review paper size and risk", "In Paper Desk, check the simulated order amount and review the Risk Level controls. Leave Autopilot off for now.", "Review Paper Desk controls", PaperSetupTarget.PAPER_DESK),
        PaperSetupStep("Run a backtest (optional)", "Open Backtest Lab, review the settings, and run the backtest yourself if you want. The setup guide does not launch a simulation or submit orders for you.", "Open Backtest Lab", PaperSetupTarget.PAPER_BACKTEST),
        PaperSetupStep("Review paper activity (optional)", "Open Vault to review your paper portfolio. You do not need exchange keys or real money to finish the setup.", "Open Vault", PaperSetupTarget.VAULT),
    )),
}

@Composable
internal fun PaperSetupScreen(
    welcome: Boolean,
    track: PaperSetupTrack?,
    stepIndex: Int,
    onStart: () -> Unit,
    onOpenHelp: () -> Unit,
    onSkip: () -> Unit,
    onChoose: (PaperSetupTrack) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onOpenTarget: (PaperSetupTarget) -> Unit,
) {
    BackHandler {
        if (welcome || track == null) onSkip() else onBack()
    }
    Surface(color = LgColors.ObsidianBg, modifier = Modifier.fillMaxSize().testTag("native_paper_setup")) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                welcome -> {
                    Image(
                        painter = painterResource(R.drawable.img_play_store_feature_graphic), contentDescription = null,
                        contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().aspectRatio(1376f / 768f)
                    )
                    SetupHeading("Welcome to LG Digital")
                    Text("Try a guided setup or go straight to your paper portfolio. No sign-in, exchange keys, or real money needed.")
                    SetupButton("Start setup", "start_native_setup", onStart)
                    SetupSecondary("How LG Digital works", "open_native_setup_help", onOpenHelp)
                    SetupSecondary("Skip to portfolio", "skip_native_setup", onSkip)
                }
                track == null -> {
                    SetupHeading("What do you want to set up?")
                    Text("Choose a setup to work through. You can go to your portfolio whenever you want.")
                    PaperSetupTrack.entries.forEach { item ->
                        val artwork = if (item == PaperSetupTrack.MINER) R.drawable.img_miner_rig
                            else R.drawable.img_user_advisor_robot
                        val accent = if (item == PaperSetupTrack.MINER) LgColors.Turquoise else LgColors.GoldBright
                        OutlinedButton(
                            onClick = { onChoose(item) }, border = BorderStroke(1.dp, accent),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)
                                .testTag("setup_track_${item.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    painter = painterResource(artwork),
                                    contentDescription = null,
                                    contentScale = if (item == PaperSetupTrack.MINER) ContentScale.Fit else ContentScale.Crop,
                                    modifier = Modifier.size(52.dp, 46.dp).clip(RoundedCornerShape(8.dp)),
                                )
                                Text(
                                    text = item.title,
                                    color = accent,
                                    fontFamily = LgBrandFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    SetupSecondary("How LG Digital works", "open_native_setup_help", onOpenHelp)
                    SetupSecondary("Back to portfolio", "setup_track_exit", onSkip)
                }
                else -> {
                    val step = track.steps[stepIndex.coerceIn(0, track.steps.lastIndex)]
                    Text("${track.title} â€¢ Step ${stepIndex + 1} of ${track.steps.size}", color = LgColors.Turquoise)
                    SetupHeading(step.title)
                    Text(step.instruction)
                    SetupButton(step.action, "setup_open_real_screen") { onOpenTarget(step.target) }
                    SetupSecondary(if (stepIndex == track.steps.lastIndex) "Finish setup" else "Next step", "setup_move_next", onNext)
                    SetupSecondary("Back", "setup_move_back", onBack)
                    TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) { Text("Exit setup") }
                }
            }
        }
    }
}

@Composable
internal fun PaperSetupContinuation(
    track: PaperSetupTrack, stepIndex: Int, onBack: () -> Unit, onReturn: () -> Unit,
    onNext: () -> Unit, onExit: () -> Unit,
) {
    Surface(color = LgColors.PanelSlate, modifier = Modifier.fillMaxWidth().testTag("setup_continuation")) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text("${track.title} â€¢ Step ${stepIndex + 1} of ${track.steps.size}", color = LgColors.GoldBright,
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onBack, enabled = stepIndex > 0, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Back") }
                TextButton(onClick = onReturn, modifier = Modifier.weight(1.25f).heightIn(min = 48.dp)) { Text("Guide") }
                TextButton(onClick = onNext, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(if (stepIndex == track.steps.lastIndex) "Done" else "Next") }
                TextButton(onClick = onExit, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Exit") }
            }
        }
    }
}

@Composable
private fun SetupHeading(text: String) {
    Text(text, color = LgColors.GoldBright, style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.semantics { heading() })
}

@Composable
private fun SetupButton(label: String, tag: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)) { Text(label) }
}

@Composable
private fun SetupSecondary(label: String, tag: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, border = BorderStroke(1.dp, LgColors.Gold),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)) { Text(label) }
}
