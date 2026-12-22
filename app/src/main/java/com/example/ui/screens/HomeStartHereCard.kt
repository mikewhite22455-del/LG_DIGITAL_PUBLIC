package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LgColors

@Composable
internal fun HomeStartHereCard(onStart: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = LgColors.PanelSlate),
        border = BorderStroke(1.dp, LgColors.Gold.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().testTag("home_start_here_card")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(
                    painter = painterResource(R.drawable.img_welcome_lg_coin),
                    contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.size(54.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Getting Started", color = LgColors.GoldBright,
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text("Practice in Paper Mode. No sign-in, exchange keys, or real money needed.",
                        color = LgColors.InkSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = LgColors.GoldBright, contentColor = LgColors.ObsidianBg),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("home_start_here_button")
            ) {
                Text("Start Here")
            }
        }
    }
}
