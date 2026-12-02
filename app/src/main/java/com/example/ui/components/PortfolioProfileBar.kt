package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.PortfolioProfile
import com.example.domain.models.RiskProfile
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle

@Composable
fun PortfolioProfileBar(
    profiles: List<PortfolioProfile>,
    activeProfileId: String,
    onSelectProfile: (String) -> Unit,
    onCreateProfile: (name: String, budgetUsd: Double, risk: RiskProfile, maxDdPct: Double) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    val active = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        var nameInput by remember { mutableStateOf("") }
        var budgetInput by remember { mutableStateOf("5000") }
        var ddInput by remember { mutableStateOf("6.0") }
        var riskChoice by remember { mutableStateOf(RiskProfile.MEDIUM) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = LgColors.PanelSlate,
            titleContentColor = LgColors.GoldBright,
            textContentColor = LgColors.InkPrimary,
            title = { Text("Create Sub-Portfolio Profile", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Saves your current Autopilot protection & Rebalancer weights under a dedicated profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.InkSecondary
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(28) },
                        label = { Text("Profile Name (e.g. Swing Vault)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LgColors.Turquoise,
                            unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.55f),
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("new_profile_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = budgetInput,
                            onValueChange = { budgetInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Budget ($)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ddInput,
                            onValueChange = { ddInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Max DD %") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RiskProfile.entries.forEach { rp ->
                            FilterChip(
                                selected = rp == riskChoice,
                                onClick = { riskChoice = rp },
                                label = { Text(rp.label, style = TabLabelTextStyle) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = nameInput.trim()
                        if (trimmed.isNotBlank()) {
                            onCreateProfile(
                                trimmed,
                                budgetInput.toDoubleOrNull() ?: 5000.0,
                                riskChoice,
                                ddInput.toDoubleOrNull() ?: 6.0
                            )
                            showCreateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier.testTag("confirm_create_profile_button")
                ) {
                    Text("Save Profile", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = LgColors.Gold)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.PanelSlate.copy(alpha = 0.88f))
            .border(1.dp, LgColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountTree,
                    contentDescription = "Sub-Portfolio Profiles",
                    tint = LgColors.GoldBright,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "SUB-PORTFOLIO PROFILES",
                        style = MaterialTheme.typography.labelMedium,
                        color = LgColors.GoldBright
                    )
                    active?.let { prof ->
                        Text(
                            text = "${prof.name} · ${prof.tagline}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkMuted
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (active != null && !active.isBuiltIn) {
                    IconButton(
                        onClick = { onDeleteProfile(active.id) },
                        modifier = Modifier.testTag("delete_active_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete custom profile",
                            tint = LgColors.Crimson
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LgColors.Turquoise.copy(alpha = 0.2f))
                        .border(1.dp, LgColors.Turquoise, RoundedCornerShape(10.dp))
                        .clickable { showCreateDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("create_portfolio_profile_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "New Profile", tint = LgColors.Turquoise, modifier = Modifier.size(16.dp))
                    Text("NEW", style = TabLabelTextStyle, color = LgColors.Turquoise, fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(profiles, key = { it.id }) { prof ->
                val selected = prof.id == activeProfileId
                FilterChip(
                    selected = selected,
                    onClick = { onSelectProfile(prof.id) },
                    label = {
                        Text(
                            text = prof.name,
                            style = TabLabelTextStyle,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.25f),
                        selectedLabelColor = LgColors.GoldBright,
                        containerColor = LgColors.ObsidianBg,
                        labelColor = LgColors.InkSecondary
                    ),
                    modifier = Modifier.testTag("portfolio_profile_${prof.id}")
                )
            }
        }
    }
}
