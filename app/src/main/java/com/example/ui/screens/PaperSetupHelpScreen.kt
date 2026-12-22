package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.SetupSupportCatalog
import com.example.data.openExternalHttpsUrl
import com.example.ui.components.BeginnerGuideRoadmapCard
import com.example.ui.components.VideoSnippetPlayerDialog
import com.example.ui.theme.LgColors

private const val WEB_GUIDE = "https://lg-digital.ca/how-it-works"
private const val WEB_RECORDER = "$WEB_GUIDE#screen-recorder"

@Composable
internal fun PaperSetupHelpScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    var showClip by remember { mutableStateOf(false) }
    val paperClip = remember {
        SetupSupportCatalog.findVideoById("vid_what_lg_digital_does")?.let { clip ->
            val paperScenes = clip.scenes.filter { it.title.contains("Practice First in Paper Mode") }
            if (paperScenes.isEmpty()) null else clip.copy(
                title = "Practice First in Paper Mode",
                subtitle = "A built-in LG Digital animated lesson. Uses simulated funds only.",
                durationLabel = "0:06 · 1 scene",
                portalUrl = WEB_GUIDE,
                officialGuideUrl = WEB_GUIDE,
                officialGuideLabel = "LG Digital help website",
                opensExchangeApiOnTry = false,
                scenes = paperScenes,
            )
        }
    }
    Surface(
        color = LgColors.ObsidianBg,
        modifier = Modifier.fillMaxSize().testTag("paper_setup_native_help")
    ) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back") }
            Text("How LG Digital works", color = LgColors.GoldBright,
                style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            BeginnerGuideRoadmapCard(
                onPlayVideoSnippet = {}, onOpenExchangeApi = {}, onOpenSignIn = {},
                onAskAiGuide = {}, paperModeFirst = true
            )
            if (paperClip != null) {
                OutlinedButton(onClick = { showClip = true }, border = BorderStroke(1.dp, LgColors.Turquoise),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("paper_help_builtin_video")) {
                    Text("Watch the Paper Mode lesson")
                }
            }
            Text("Optional: the web recorder opens in your browser. It does not start capturing from this app. Keep passwords and keys out of recordings.",
                color = LgColors.InkSecondary, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = { openExternalHttpsUrl(context, WEB_RECORDER) },
                border = BorderStroke(1.dp, LgColors.Gold),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("paper_help_external_recorder")
            ) { Text("Record a walkthrough (opens browser)") }
        }
    }
    if (showClip && paperClip != null) {
        VideoSnippetPlayerDialog(
            snippet = paperClip,
            onDismiss = { showClip = false },
            onOpenInPortal = { openExternalHttpsUrl(context, WEB_GUIDE) }
        )
    }
}
