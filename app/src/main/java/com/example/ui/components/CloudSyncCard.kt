package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.Formatters
import com.example.core.signInWithGoogleInteractive
import com.example.core.signOutGoogleAndFirebase
import com.example.data.remote.CloudSyncRepository
import com.example.ui.theme.LgColors
import com.example.viewmodel.CloudSyncViewModel
import com.example.viewmodel.VaultUiState
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CloudSyncPanel(
    currentUser: FirebaseUser?,
    vaultState: VaultUiState,
    onSignedInUser: (FirebaseUser) -> Unit = {},
    onSignedOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    if (currentUser == null) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LgColors.ElevatedSlate.copy(alpha = 0.6f))
                .border(1.dp, LgColors.Gold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(12.dp)
                .testTag("cloud_sync_signed_out_card"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = "Cloud sync signed out",
                        tint = LgColors.GoldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "CLOUD SYNC · MOBILE & WEB",
                        style = MaterialTheme.typography.labelMedium,
                        color = LgColors.GoldBright,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusPill(text = "LOCAL ONLY", color = LgColors.InkMuted)
            }
            Text(
                text = "Sign in with Google to sync your paper portfolio, trade history, price alerts, and DCA strategy rules across Android and lg-digital.ca.",
                style = MaterialTheme.typography.bodySmall,
                color = LgColors.InkSecondary
            )
            authError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.Crimson
                )
            }
            Button(
                onClick = {
                    authError = null
                    scope.launch {
                        signInWithGoogleInteractive(
                            context = context,
                            onLoadingChange = { authLoading = it },
                            onSuccess = { user -> onSignedInUser(user) },
                            onError = { err -> authError = err }
                        )
                    }
                },
                enabled = !authLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF1F1F1F)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("cloud_sync_google_signin_button")
            ) {
                if (authLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF1F1F1F)
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SocialBrandBadge(platform = SocialPlatform.GOOGLE, size = 20.dp)
                        Text("Sign in with Google to Enable Cloud Sync", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    } else {
        key(currentUser.uid) {
            AuthenticatedCloudSyncContent(
                user = currentUser,
                vaultState = vaultState,
                onSignedOut = onSignedOut,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun AuthenticatedCloudSyncContent(
    user: FirebaseUser,
    vaultState: VaultUiState,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syncViewModel: CloudSyncViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CloudSyncViewModel(CloudSyncRepository(db), user.uid)
            }
        }
    )

    val syncState by syncViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(user.uid) {
        syncViewModel.upsertUserProfile(
            displayName = user.displayName ?: user.email?.substringBefore("@") ?: "LG Trader",
            email = user.email,
            photoUrl = user.photoUrl?.toString()
        )
    }

    val lastUpdatedLabel = remember(syncState.syncedSnapshot?.updatedAt, syncState.syncedSnapshot?.createdAt) {
        val ts = syncState.syncedSnapshot?.updatedAt
            ?: syncState.syncedSnapshot?.createdAt
            ?: Timestamp.now()
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(ts.toDate())
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.62f))
            .border(1.dp, LgColors.Turquoise.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("cloud_sync_authenticated_card"),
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
                    imageVector = Icons.Filled.CloudDone,
                    contentDescription = "Cloud sync connected",
                    tint = LgColors.Turquoise,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "CLOUD SYNC ACTIVE",
                        style = MaterialTheme.typography.labelMedium,
                        color = LgColors.Turquoise,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = user.email ?: user.displayName ?: "Google Account Connected",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            StatusPill(
                text = syncState.syncedSnapshot?.sourceDevice?.uppercase(Locale.US) ?: "READY",
                color = LgColors.Turquoise
            )
        }

        syncState.syncedSnapshot?.let { snap ->
            Text(
                text = "Cloud Equity ${Formatters.formatUsd(snap.totalEquityUsd)} · Cash ${Formatters.formatUsd(snap.cashUsd)} · Alerts ${syncState.syncedAlerts.size} · Rules ${syncState.syncedStrategies.size} · Updated $lastUpdatedLabel",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkSecondary
            )
        } ?: Text(
            text = "No cloud portfolio snapshot yet — tap Sync Now to upload your mobile portfolio for web access.",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted
        )

        syncState.statusMessage?.let { msg ->
            Text(text = msg, style = MaterialTheme.typography.labelSmall, color = LgColors.Turquoise)
        }
        syncState.errorMessage?.let { err ->
            Text(text = err, style = MaterialTheme.typography.labelSmall, color = LgColors.Crimson)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { syncViewModel.pushVaultToCloud(vaultState) },
                enabled = !syncState.isSyncing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LgColors.Turquoise,
                    contentColor = LgColors.ObsidianBg
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("cloud_sync_push_button")
            ) {
                if (syncState.isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = LgColors.ObsidianBg
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.CloudSync,
                        contentDescription = "Sync portfolio to cloud",
                        modifier = Modifier.size(16.dp).padding(end = 6.dp)
                    )
                    Text("Sync Now", fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        signOutGoogleAndFirebase(context)
                        onSignedOut()
                    }
                },
                border = BorderStroke(1.dp, LgColors.Crimson.copy(alpha = 0.65f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cloud_sync_signout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Sign out of Google Cloud Sync",
                    tint = LgColors.Crimson,
                    modifier = Modifier.size(16.dp).padding(end = 4.dp)
                )
                Text("Sign Out", color = LgColors.Crimson)
            }
        }
    }
}
