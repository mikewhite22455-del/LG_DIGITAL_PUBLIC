package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.core.signInDedicatedPlayReviewer
import com.example.data.remote.ReviewTrading
import kotlinx.coroutines.CancellationException
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.core.signInWithGoogleInteractive
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.CyberFrameCard
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.LgCircuitBackground
import com.example.ui.components.SocialBrandBadge
import com.example.ui.components.SocialMediaLinksBar
import com.example.ui.components.SocialPlatform
import com.example.ui.components.StatusPill
import com.example.ui.components.circuitTextFieldBackdrop
import com.example.ui.theme.LgBrandFontFamily
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle

data class MemberSession(
    val displayName: String,
    val provider: String,
    val handleOrEmail: String,
    /** True only for Firebase-verified Google Sign-In identities. */
    val verifiedCloudAccount: Boolean = false
)

object MemberSessionPrefs {
    private const val PREFS_NAME = "lg_digital_member_session"
    private const val KEY_SIGNED_IN = "signed_in"
    private const val KEY_NAME = "display_name"
    private const val KEY_PROVIDER = "provider"
    private const val KEY_HANDLE = "handle"
    private const val KEY_VERIFIED = "verified_cloud"
    private const val KEY_SEEN_WELCOME_VERSION = "seen_welcome_version"

    fun hasSeenWelcomeVersion(context: Context, versionName: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SEEN_WELCOME_VERSION, null) == versionName
    }

    fun markWelcomeVersionSeen(context: Context, versionName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_SEEN_WELCOME_VERSION, versionName)
            .apply()
    }

    fun load(context: Context): MemberSession? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_SIGNED_IN, false)) return null
        return MemberSession(
            displayName = prefs.getString(KEY_NAME, "LG Member") ?: "LG Member",
            provider = prefs.getString(KEY_PROVIDER, "Guest") ?: "Guest",
            handleOrEmail = prefs.getString(KEY_HANDLE, "") ?: "",
            verifiedCloudAccount = prefs.getBoolean(KEY_VERIFIED, false)
        )
    }

    fun save(context: Context, session: MemberSession) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SIGNED_IN, true)
            .putString(KEY_NAME, session.displayName)
            .putString(KEY_PROVIDER, session.provider)
            .putString(KEY_HANDLE, session.handleOrEmail)
            .putBoolean(KEY_VERIFIED, session.verifiedCloudAccount)
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_SIGNED_IN)
            .remove(KEY_NAME)
            .remove(KEY_PROVIDER)
            .remove(KEY_HANDLE)
            .remove(KEY_VERIFIED)
            .apply()
    }
}

private enum class OnboardingStep {
    WELCOME,
    SIGN_IN
}

@Composable
fun WelcomeSignInScreen(
    existingSession: MemberSession? = null,
    isPopUpOverlay: Boolean = true,
    /** When false, this Classic Welcome is the access gate — no X / back dismiss into the desk. */
    allowDismissWithoutEntry: Boolean = false,
    onOpenMembershipSignUp: () -> Unit = {},
    onCompleted: (MemberSession) -> Unit
) {
    // Always open on the large-coin Classic Welcome. Sign-in is only reached from its CTA.
    var step by remember { mutableStateOf(OnboardingStep.WELCOME) }

    val dismissIntoDesk: () -> Unit = {
        onCompleted(
            existingSession ?: MemberSession(
                displayName = "LG Trader",
                provider = "Paper Desk",
                handleOrEmail = "Local Paper Session",
                verifiedCloudAccount = false
            )
        )
    }

    BackHandler {
        if (step == OnboardingStep.SIGN_IN) {
            step = OnboardingStep.WELCOME
        } else if (allowDismissWithoutEntry) {
            dismissIntoDesk()
        }
        // else: block back — Classic Welcome is the only access gate
    }

    val welcomeBody: @Composable () -> Unit = {
        when (step) {
            OnboardingStep.WELCOME -> {
                ClassicWelcomeContent(
                    existingSession = existingSession,
                    onGoToSignIn = { step = OnboardingStep.SIGN_IN },
                    onOpenMembershipSignUp = onOpenMembershipSignUp,
                    onEnterDeskDirect = dismissIntoDesk
                )
            }
            OnboardingStep.SIGN_IN -> {
                MemberSignInContent(
                    onBackToWelcome = { step = OnboardingStep.WELCOME },
                    onOpenMembershipSignUp = onOpenMembershipSignUp,
                    onSignedIn = onCompleted
                )
            }
        }
    }

    if (isPopUpOverlay) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LgColors.ObsidianBg.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .testTag("welcome_signin_root"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(2.dp, LgColors.GoldBright, RoundedCornerShape(22.dp))
                    .padding(2.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.4.dp, LgColors.Turquoise, RoundedCornerShape(20.dp))
            ) {
                LgCircuitBackground(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        welcomeBody()

                        if (allowDismissWithoutEntry) {
                            IconButton(
                                onClick = dismissIntoDesk,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .testTag("welcome_popup_close_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(LgColors.ObsidianBg.copy(alpha = 0.80f))
                                        .border(1.2.dp, LgColors.GoldBright, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close Welcome Pop-Up",
                                        tint = LgColors.GoldBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        Surface(
            color = LgColors.ObsidianBg,
            modifier = Modifier
                .fillMaxSize()
                .testTag("welcome_signin_root")
        ) {
            LgCircuitBackground(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    welcomeBody()
                }
            }
        }
    }
}

@Composable
private fun ClassicWelcomeContent(
    existingSession: MemberSession?,
    onGoToSignIn: () -> Unit,
    onOpenMembershipSignUp: () -> Unit,
    onEnterDeskDirect: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        StatusPill(
            text = "LG DIGITAL v${BuildConfig.VERSION_NAME} · MINER LAB & PAPER DESK",
            color = LgColors.Turquoise
        )

        // Large welcome hero — user-attached Classic Welcome coin (img_welcome_lg_coin).
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(220.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            LgColors.Turquoise.copy(alpha = 0.32f),
                            LgColors.Gold.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    )
                )
                .border(2.4.dp, LgColors.GoldBright, CircleShape)
                .padding(8.dp)
                .border(1.6.dp, LgColors.Turquoise.copy(alpha = 0.9f), CircleShape)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_welcome_lg_coin),
                contentDescription = "LG Digital welcome emblem",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(184.dp)
                    .testTag("welcome_lg_coin_image")
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "BUILDER UTILITY SUITE · VERSION ${BuildConfig.VERSION_NAME}",
                style = TabLabelTextStyle,
                color = LgColors.Turquoise,
                letterSpacing = 2.2.sp
            )
            Text(
                text = "LG DIGITAL",
                fontFamily = LgBrandFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 34.sp,
                letterSpacing = 2.6.sp,
                color = LgColors.GoldBright,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Compare real ASIC, Bitaxe & NiceHash math against your exact power rate — plus zero-risk Paper Mode spot trading, AI research, and cloud sync.",
                style = MaterialTheme.typography.bodyMedium,
                color = LgColors.InkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        // Restructured Utility-First Feature Matrix (Adaptive Miner wedge leads -> Paper Desk -> Research & Sync)
        CyberFrameCard(
            title = "START WITH REAL MATH · v${BuildConfig.VERSION_NAME}",
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WelcomeFeaturePill(
                    icon = Icons.Filled.Memory,
                    title = "Adaptive Miner",
                    subtitle = "Any Rig · Power Math",
                    accent = LgColors.GoldBright,
                    modifier = Modifier.weight(1f)
                )
                WelcomeFeaturePill(
                    icon = Icons.Filled.Bolt,
                    title = "NiceHash Lab",
                    subtitle = "Pool vs. Hashpower",
                    accent = LgColors.Gold,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WelcomeFeaturePill(
                    icon = Icons.Filled.CandlestickChart,
                    title = "Paper Spot Desk",
                    subtitle = "Zero-Risk Practice",
                    accent = LgColors.Turquoise,
                    modifier = Modifier.weight(1f)
                )
                WelcomeFeaturePill(
                    icon = Icons.Filled.QueryStats,
                    title = "Charts & Risk",
                    subtitle = "SMA · Drawdown",
                    accent = LgColors.CyanGlow,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WelcomeFeaturePill(
                    icon = Icons.Filled.AutoAwesome,
                    title = "AI Research",
                    subtitle = "Market Briefings",
                    accent = LgColors.Turquoise,
                    modifier = Modifier.weight(1f)
                )
                WelcomeFeaturePill(
                    icon = Icons.Filled.CloudDone,
                    title = "Cloud Sync",
                    subtitle = "App & Web Sync",
                    accent = LgColors.GoldBright,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Primary CTA: Zero-friction entry into Miner Lab & Paper Desk first
        GoldMetallicButton(
            text = if (existingSession != null) {
                "OPEN DESK AS ${existingSession.displayName.uppercase()}"
            } else {
                if (ReviewTrading.enabled) "OPEN MINER LAB & DESK" else "OPEN MINER LAB & PAPER DESK"
            },
            onClick = onEnterDeskDirect,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("welcome_enter_desk_button")
        )

        OutlinedButton(
            onClick = onGoToSignIn,
            border = BorderStroke(1.4.dp, LgColors.Turquoise.copy(alpha = 0.85f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("welcome_go_to_signin_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Login,
                contentDescription = null,
                tint = LgColors.Turquoise,
                modifier = Modifier.padding(end = 8.dp).size(20.dp)
            )
            Text(
                text = if (existingSession != null) "SIGN IN / SWITCH ACCOUNT" else "SIGN IN FOR CLOUD SYNC",
                style = TabLabelTextStyle,
                color = LgColors.Turquoise
            )
        }

        OutlinedButton(
            onClick = onOpenMembershipSignUp,
            border = BorderStroke(1.3.dp, LgColors.GoldBright.copy(alpha = 0.78f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("welcome_membership_signup_button")
        ) {
            Icon(
                imageVector = Icons.Filled.WorkspacePremium,
                contentDescription = null,
                tint = LgColors.GoldBright,
                modifier = Modifier.padding(end = 8.dp).size(20.dp)
            )
            Text(
                text = "MEMBERSHIP PLANS & ACCESS",
                style = TabLabelTextStyle,
                color = LgColors.GoldBright
            )
        }

        // Social Media Links right on Welcome Screen
        CyberFrameCard(
            title = "FOLLOW LG DIGITAL",
            modifier = Modifier.fillMaxWidth()
        ) {
            SocialMediaLinksBar(compact = true)
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun WelcomeFeaturePill(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .circuitTextFieldBackdrop(cornerRadius = 10.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = LgColors.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MemberSignInContent(
    onBackToWelcome: () -> Unit,
    onOpenMembershipSignUp: () -> Unit,
    onSignedIn: (MemberSession) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var authError by remember { mutableStateOf<String?>(null) }
    var googleLoading by remember { mutableStateOf(false) }
    var reviewerForm by remember { mutableStateOf(false) }
    var reviewerEmail by remember { mutableStateOf("") }
    var reviewerPassword by remember { mutableStateOf("") }
    var reviewerLoading by remember { mutableStateOf(false) }
    val authBusy = googleLoading || reviewerLoading

    fun sessionFromFirebaseUser(
        displayName: String?,
        email: String?,
        uid: String,
        providerLabel: String
    ): MemberSession = MemberSession(
        displayName = displayName?.takeIf { it.isNotBlank() }
            ?: email?.substringBefore("@")
            ?: "LG Trader",
        provider = providerLabel,
        handleOrEmail = email ?: uid,
        verifiedCloudAccount = true
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 500.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBackToWelcome,
                enabled = !authBusy,
                modifier = Modifier.testTag("signin_back_to_welcome_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Welcome Screen",
                    tint = LgColors.GoldBright
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.lg_digital_emblem),
                    contentDescription = "LG Digital logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .border(1.2.dp, LgColors.Gold, CircleShape)
                )
                Text(
                    text = "LG DIGITAL",
                    fontFamily = LgBrandFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 2.2.sp,
                    color = LgColors.GoldBright
                )
            }
            Spacer(modifier = Modifier.size(48.dp))
        }

        CyberFrameCard(
            title = "MEMBER SIGN IN",
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Verified cloud accounts use Google Sign-In for encrypted multi-device sync of watchlists, alerts, and strategies. Paper Mode is a local profile only — it does not create a cloud identity.",
                style = MaterialTheme.typography.bodyMedium,
                color = LgColors.InkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            // 1. GOOGLE Sign-In Button (Real Jetpack Credential Manager + Firebase Auth)
            Button(
                onClick = {
                    authError = null
                    scope.launch {
                        signInWithGoogleInteractive(
                            context = context,
                            onLoadingChange = { googleLoading = it },
                            onSuccess = { user ->
                                onSignedIn(
                                    sessionFromFirebaseUser(
                                        displayName = user.displayName,
                                        email = user.email,
                                        uid = user.uid,
                                        providerLabel = "Google Cloud Sync"
                                    )
                                )
                            },
                            onError = { err -> authError = err }
                        )
                    }
                },
                enabled = !authBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF1F1F1F)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("signin_google_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SocialBrandBadge(platform = SocialPlatform.GOOGLE, size = 24.dp)
                    Text(
                        text = if (googleLoading) "Signing in with Google..." else "Continue with Google",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1F1F1F)
                    )
                }
            }

            TextButton(
                enabled = !authBusy,
                onClick = {
                    authError = null
                    reviewerForm = !reviewerForm
                    if (!reviewerForm) reviewerPassword = ""
                },
                modifier = Modifier.testTag("reviewer_open_signin")
            ) { Text("Google Play reviewer sign-in", color = LgColors.Turquoise) }
            if (reviewerForm) {
                OutlinedTextField(
                    value = reviewerEmail,
                    onValueChange = { reviewerEmail = it.take(254) },
                    enabled = !authBusy,
                    singleLine = true,
                    label = { Text("Reviewer email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("reviewer_email")
                )
                OutlinedTextField(
                    value = reviewerPassword,
                    onValueChange = { reviewerPassword = it.take(128) },
                    enabled = !authBusy,
                    singleLine = true,
                    label = { Text("Reviewer password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("reviewer_password")
                )
                Button(
                    enabled = !authBusy && reviewerEmail.isNotBlank() && reviewerPassword.isNotBlank(),
                    onClick = {
                        reviewerLoading = true
                        authError = null
                        scope.launch {
                            try {
                                val user = signInDedicatedPlayReviewer(reviewerEmail, reviewerPassword)
                                reviewerPassword = ""
                                onSignedIn(MemberSession("Google Play Reviewer", "Review workspace",
                                    user.email ?: user.uid, verifiedCloudAccount = true))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                authError = "Reviewer sign-in failed. Use the dedicated review account on a signed-out app."
                            } finally {
                                reviewerPassword = ""
                                reviewerLoading = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("reviewer_signin")
                ) { Text(if (reviewerLoading) "Signing in…" else "Open review workspace") }
            }

            authError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelMedium,
                    color = LgColors.Crimson,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                color = LgColors.Gold.copy(alpha = 0.3f)
            )

            OutlinedButton(
                onClick = onOpenMembershipSignUp,
                border = BorderStroke(1.2.dp, LgColors.GoldBright.copy(alpha = 0.8f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("signin_membership_signup_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    tint = LgColors.GoldBright,
                    modifier = Modifier.size(18.dp).padding(end = 6.dp)
                )
                Text("Membership & Billing Plans", color = LgColors.GoldBright)
            }

            TextButton(
                onClick = {
                    onSignedIn(
                        MemberSession(
                            displayName = "LG Guest",
                            provider = "Paper Desk",
                            handleOrEmail = "Local Paper Session",
                            verifiedCloudAccount = false
                        )
                    )
                },
                enabled = !authBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signin_guest_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = LgColors.Turquoise,
                    modifier = Modifier.size(18.dp).padding(end = 6.dp)
                )
                Text("Continue in Paper Mode (local profile)", color = LgColors.Turquoise)
            }
            TextButton(
                onClick = {
                    val intent = android.content.Intent(context, com.example.demo.ReviewTradingActivity::class.java)
                    context.startActivity(intent)
                },
                enabled = !authBusy,
                modifier = Modifier.fillMaxWidth().testTag("signin_sample_trading_demo_button")
            ) { Text("Try sample trading demo", color = LgColors.Turquoise) }
            Text(
                text = "Paper Mode does not verify identity and cannot sync or delete a cloud account.",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        CyberFrameCard(
            title = "COMMUNITY & SOCIAL CHANNELS",
            modifier = Modifier.fillMaxWidth()
        ) {
            SocialMediaLinksBar(compact = true)
        }
    }
}
