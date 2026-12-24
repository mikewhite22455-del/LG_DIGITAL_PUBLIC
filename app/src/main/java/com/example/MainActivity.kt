package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.SystemBarStyle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.BiometricAuthManager
import com.example.core.BiometricCapability
import com.example.core.Formatters
import com.example.core.PlayBillingConnectionState
import com.example.core.PlayBillingManager
import com.example.core.PlayInAppReviewManager
import com.example.core.attemptAutoSignIn
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.data.remote.CloudStrategyRule
import com.example.data.remote.CloudSyncRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import com.example.domain.models.ExecutionMode
import com.example.domain.models.IndicatorBacktestConfig
import com.example.domain.models.UiState
import com.example.ui.components.FloatingAiChatBoxSheet
import com.example.ui.components.FloatingAiChatFab
import com.example.ui.components.GroupedTopTabsDropdownMenu
import com.example.ui.components.LgCircuitBackground
import com.example.ui.components.PriceSummaryDashboardScreen
import com.example.ui.components.StatusPill
import com.example.ui.screens.AdvisorScreen
import com.example.ui.screens.AllPagesPreviewOverlay
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExchangeConfigurationScreen
import com.example.ui.screens.HelpWalkthroughSheet
import com.example.ui.screens.LabsScreen
import com.example.ui.screens.LabsTool
import com.example.ui.screens.PreviewDestination
import com.example.ui.screens.SecureSettingsScreen
import com.example.ui.screens.TradeScreen
import com.example.ui.screens.TradeSubWorkspace
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.MemberSession
import com.example.ui.screens.MemberSessionPrefs
import com.example.ui.screens.MembershipBillingPrefs
import com.example.ui.screens.MembershipBillingScreen
import com.example.ui.screens.MembershipTier
import com.example.core.isPasswordSession
import com.example.core.isVerifiedPlayReviewer
import com.example.data.remote.ComplimentaryAccess
import com.example.data.remote.ComplimentaryAccessPolicy
import com.example.data.remote.ComplimentaryAccessRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import com.example.ui.screens.WelcomeSignInScreen
import com.example.ui.theme.AppThemePrefs
import com.example.ui.theme.DropdownTabTextStyle
import com.example.ui.theme.LgBrandFontFamily
import com.example.ui.theme.LgColors
import com.example.ui.theme.LgDigitalTheme
import com.example.ui.theme.LgThemeState
import com.example.ui.theme.TabLabelTextStyle
import com.example.viewmodel.MainViewModel
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.first

@Serializable
data object MarketsRoute

@Serializable
data object TradeRoute

@Serializable
data object NiceHashRoute

@Serializable
data object AdvisorRoute

@Serializable
data object LabsRoute

@Serializable
data object VaultRoute

private data class TopNavItem<T : Any>(
    val route: T,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val customDrawableRes: Int? = null
)

class MainActivity : FragmentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        // Load user-selected color scheme before rendering UI
        LgThemeState.activeTheme = AppThemePrefs.load(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
            LgDigitalTheme(theme = LgThemeState.activeTheme) {
                LgDigitalAppShell(
                    widthSizeClass = widthSizeClass,
                    activity = this@MainActivity
                )
            }
        }
    }
}

@Composable
private fun OpeningDeskPlaceholder() {
    LgCircuitBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Opening desk…", color = LgColors.Turquoise)
        }
    }
}

@Composable
fun LgDigitalAppShell(
    widthSizeClass: WindowWidthSizeClass,
    activity: FragmentActivity? = null,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var biometricLockEnabled by remember {
        mutableStateOf(BiometricAuthManager.isBiometricLockEnabled(context))
    }
    var autoLockOnBackground by remember {
        mutableStateOf(BiometricAuthManager.isAutoLockOnBackgroundEnabled(context))
    }
    var isDashboardUnlocked by remember { mutableStateOf(!biometricLockEnabled) }
    var isBiometricPromptActive by remember { mutableStateOf(false) }
    var showExchangeConfig by remember { mutableStateOf(false) }
    var exchangeConfigUnlocked by remember { mutableStateOf(false) }
    var exchangeAuthGeneration by remember { mutableLongStateOf(0L) }

    fun closeExchangeConfig() {
        exchangeAuthGeneration++
        exchangeConfigUnlocked = false
        showExchangeConfig = false
    }

    BackHandler(enabled = showExchangeConfig) { closeExchangeConfig() }

    // Hide saved API credentials from screenshots and recent-task previews.
    DisposableEffect(showExchangeConfig, activity) {
        val window = activity?.window
        val hadSecureFlag = ((window?.attributes?.flags ?: 0) and WindowManager.LayoutParams.FLAG_SECURE) != 0
        if (showExchangeConfig) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (showExchangeConfig && !hadSecureFlag) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    var lastBackgroundedAtMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(lifecycleOwner, biometricLockEnabled, autoLockOnBackground) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (!isBiometricPromptActive && showExchangeConfig) {
                        exchangeAuthGeneration++
                        exchangeConfigUnlocked = false
                    }
                    if (!isBiometricPromptActive && biometricLockEnabled && autoLockOnBackground) {
                        lastBackgroundedAtMs = System.currentTimeMillis()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (biometricLockEnabled &&
                        autoLockOnBackground &&
                        lastBackgroundedAtMs > 0L &&
                        (System.currentTimeMillis() - lastBackgroundedAtMs) > 15_000L
                    ) {
                        isDashboardUnlocked = false
                    }
                    lastBackgroundedAtMs = 0L
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var memberSession by remember { mutableStateOf(MemberSessionPrefs.load(context)) }
    val firebaseReady = remember(context) {
        runCatching { com.google.firebase.FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
    }
    val authFlow = remember(firebaseReady) {
        if (firebaseReady) Firebase.auth.authStateFlow() else kotlinx.coroutines.flow.flowOf(null)
    }
    val firebaseUser by authFlow.collectAsStateWithLifecycle(
        initialValue = if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
    )
    val cloudSyncRepo = remember(context, firebaseReady) {
        if (firebaseReady) runCatching { CloudSyncRepository(context) }.getOrNull() else null
    }
    val appScope = rememberCoroutineScope()
    var openNiceHashSetupNonce by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            onSignedIn = { user ->
                if (isPasswordSession(user)) return@attemptAutoSignIn
                val synced = MemberSession(
                    displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "LG Trader",
                    provider = "Google Cloud Sync",
                    handleOrEmail = user.email ?: user.uid,
                    verifiedCloudAccount = true
                )
                memberSession = synced
                MemberSessionPrefs.save(context, synced)
            }
        )
    }

    var membershipProfile by remember { mutableStateOf(MembershipBillingPrefs.load(context)) }
    val reviewSession = isPasswordSession(firebaseUser)
    LaunchedEffect(firebaseUser?.uid) {
        closeExchangeConfig()
        val user = firebaseUser
        if (user != null && isPasswordSession(user)) {
            val allowed = try {
                kotlinx.coroutines.withTimeoutOrNull(10_000L) { isVerifiedPlayReviewer(user) } == true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) { false }
            if (!allowed && Firebase.auth.currentUser?.uid == user.uid) {
                Firebase.auth.signOut()
                MemberSessionPrefs.clear(context)
                memberSession = null
            }
        }
    }
    val grantUid = firebaseUser?.takeIf { it.isEmailVerified }?.uid
    var grant by remember(grantUid) { mutableStateOf<ComplimentaryAccess?>(null) }
    val compRepo = remember(context, firebaseReady) {
        if (firebaseReady) runCatching { ComplimentaryAccessRepository(context) }.getOrNull() else null
    }
    LaunchedEffect(lifecycleOwner, grantUid, compRepo) {
        if (grantUid != null && compRepo != null) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    while (true) {
                        grant = try {
                            kotlinx.coroutines.withTimeoutOrNull(5_000L) { compRepo.load(grantUid) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                        val remaining = grant?.expiresAtMs?.minus(System.currentTimeMillis())
                        delay(remaining?.coerceIn(1L, 120_000L) ?: 120_000L)
                        grant = null
                    }
                } finally {
                    grant = null
                }
            }
        }
    }
    val compTierId = grant?.let {
        ComplimentaryAccessPolicy.eligibleTier(it.uid, grantUid, it.tier, it.expiresAtMs, System.currentTimeMillis())
    }
    val compTier = compTierId?.let { MembershipTier.fromId(it) }
    val effectiveTier = MembershipTier.fromId(ComplimentaryAccessPolicy.effectiveTier(membershipProfile.tier.id, compTierId))
    val playBillingManager = remember(context) { PlayBillingManager(context) }
    val playBillingState by playBillingManager.state.collectAsStateWithLifecycle()

    DisposableEffect(playBillingManager, lifecycleOwner) {
        playBillingManager.startConnectionAndSync()
        val billingObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                playBillingManager.refreshPurchases(userInitiated = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(billingObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(billingObserver)
            playBillingManager.destroy()
        }
    }

    LaunchedEffect(
        playBillingState.connectionState,
        playBillingState.activeTier,
        playBillingState.activeBillingCycle,
        playBillingState.activeOrderId,
        playBillingState.isAutoRenewing
    ) {
        if (playBillingState.connectionState == PlayBillingConnectionState.READY) {
            membershipProfile = MembershipBillingPrefs.syncFromPlayBilling(
                context = context,
                existing = membershipProfile,
                billingState = playBillingState
            )
        }
    }

    // Classic large-coin Welcome is the only access gate for every cold start.
    var deskAccessGranted by remember { mutableStateOf(false) }
    var showWelcomeOverlay by remember { mutableStateOf(false) }
    var showMembershipScreen by remember { mutableStateOf(false) }
    var showPriceSummaryDashboard by remember { mutableStateOf(false) }
    var showSecureSettings by remember { mutableStateOf(false) }

    val marketsState by viewModel.marketsState.collectAsStateWithLifecycle()
    val tradeState by viewModel.tradeState.collectAsStateWithLifecycle()
    val exchangeConfigState by viewModel.exchangeConfigState.collectAsStateWithLifecycle()
    val accountDeletionState by viewModel.accountDeletionState.collectAsStateWithLifecycle()
    var isDeletionReauthenticating by remember { mutableStateOf(false) }

    LaunchedEffect(accountDeletionState.completed) {
        if (accountDeletionState.completed) {
            // A failed or partial cloud deletion must not discard the user's recovery session.
            memberSession = null
            MemberSessionPrefs.clear(context)
            membershipProfile = MembershipBillingPrefs.load(context)
        }
    }

    LaunchedEffect(Unit) {
        if (accountDeletionState.retryLocalCleanup) {
            // Resume an interrupted local wipe without recreating the deleted cloud account.
            deskAccessGranted = true
            showSecureSettings = true
        }
    }

    fun toggleBiometricLock(enable: Boolean) {
        if (enable) {
            biometricLockEnabled = true
            BiometricAuthManager.setBiometricLockEnabled(context, true)
            viewModel.logSecurityEvent("BIOMETRIC_LOCK_ENABLED", "Biometric dashboard lock enabled.")
        } else {
            val host = activity
            if (host != null && BiometricAuthManager.checkCapability(host) == BiometricCapability.READY) {
                isBiometricPromptActive = true
                BiometricAuthManager.authenticate(
                    activity = host,
                    title = "Disable Biometric Lock",
                    subtitle = "Verify identity before turning off dashboard lock",
                    onSuccess = {
                        isBiometricPromptActive = false
                        biometricLockEnabled = false
                        BiometricAuthManager.setBiometricLockEnabled(context, false)
                        viewModel.logSecurityEvent("BIOMETRIC_LOCK_DISABLED", "Biometric dashboard lock disabled after verification.")
                    },
                    onError = { _, _ -> isBiometricPromptActive = false }
                )
            } else {
                biometricLockEnabled = false
                BiometricAuthManager.setBiometricLockEnabled(context, false)
                viewModel.logSecurityEvent("BIOMETRIC_LOCK_DISABLED", "Biometric dashboard lock disabled.")
            }
        }
    }

    fun grantDeskAccess(session: MemberSession) {
        viewModel.clearCompletedAccountDeletionStatus()
        memberSession = session
        MemberSessionPrefs.save(context, session)
        MemberSessionPrefs.markWelcomeVersionSeen(context, com.example.BuildConfig.VERSION_NAME)
        deskAccessGranted = true
        showWelcomeOverlay = false
    }

    // 1) Classic Welcome gate — only path into the desk / sign-in.
    if (!deskAccessGranted) {
        WelcomeSignInScreen(
            existingSession = memberSession,
            isPopUpOverlay = false,
            allowDismissWithoutEntry = false,
            onOpenMembershipSignUp = { showMembershipScreen = true },
            onCompleted = ::grantDeskAccess
        )
        if (showMembershipScreen) {
            MembershipBillingScreen(
                currentProfile = membershipProfile,
                complimentaryTier = compTier,
                reviewSession = reviewSession,
                billingState = playBillingState,
                onSubscribe = { tier, cycle ->
                    if (!firebaseReady || !isPasswordSession(Firebase.auth.currentUser)) activity?.let { host ->
                        playBillingManager.launchSubscriptionPurchase(host, tier, cycle)
                    }
                },
                onRestorePurchases = { playBillingManager.refreshPurchases(userInitiated = true) },
                onRetryConnection = { playBillingManager.startConnectionAndSync() },
                onClose = { showMembershipScreen = false }
            )
        }
        return
    }

    // 2) Optional biometric lock after Welcome access is granted.
    // Skip the vault gate when biometrics are not enrolled/ready so it cannot appear
    // as a second "wrong" welcome screen after Classic Welcome.
    if (biometricLockEnabled && !isDashboardUnlocked) {
        // A PIN-only device still needs authentication; sensor errors must not unlock it.
        if (BiometricAuthManager.canContinueWithoutDeviceLock(context)) {
            LaunchedEffect(Unit) {
                isDashboardUnlocked = true
                viewModel.logSecurityEvent(
                    eventType = "SECURITY_BYPASS_NO_LOCK",
                    summary = "Skipped vault gate after Classic Welcome — no enrolled biometric/device lock."
                )
            }
            OpeningDeskPlaceholder()
            return
        }
        BiometricLockScreen(
            activity = activity,
            onUnlocked = { usedFallbackWithoutLock ->
                isDashboardUnlocked = true
                viewModel.logSecurityEvent(
                    eventType = if (usedFallbackWithoutLock) "SECURITY_BYPASS_NO_LOCK" else "BIOMETRIC_UNLOCK",
                    summary = if (usedFallbackWithoutLock) {
                        "Dashboard unlocked (no device biometric or screen lock configured)."
                    } else {
                        "Dashboard authenticated via AndroidX BiometricPrompt."
                    }
                )
            },
            onPromptActiveChange = { isBiometricPromptActive = it }
        )
        return
    }

    if (showMembershipScreen) {
        MembershipBillingScreen(
            currentProfile = membershipProfile,
            complimentaryTier = compTier,
            reviewSession = reviewSession,
            billingState = playBillingState,
            onSubscribe = { tier, cycle ->
                if (!firebaseReady || !isPasswordSession(Firebase.auth.currentUser)) activity?.let { host ->
                    playBillingManager.launchSubscriptionPurchase(host, tier, cycle)
                }
            },
            onRestorePurchases = { playBillingManager.refreshPurchases(userInitiated = true) },
            onRetryConnection = { playBillingManager.startConnectionAndSync() },
            onClose = { showMembershipScreen = false }
        )
        return
    }

    if (showPriceSummaryDashboard && !showExchangeConfig) {
        PriceSummaryDashboardScreen(
            rows = marketsState.priceSummaryRows,
            configuredExchangeIds = marketsState.configuredSummaryExchanges,
            selectedExchangeFilter = marketsState.priceSummaryExchangeFilter,
            isRefreshing = marketsState.isRefreshingPriceSummary,
            lastUpdatedMs = marketsState.priceSummaryUpdatedMs,
            errorMessage = marketsState.priceSummaryError,
            onSelectExchangeFilter = viewModel::selectPriceSummaryExchangeFilter,
            onRefresh = { viewModel.refreshPriceSummaryDashboard(silent = false) },
            onOpenExchangeConfig = { showExchangeConfig = true },
            onSelectPair = { sym ->
                viewModel.selectTradeSymbol(sym)
                showPriceSummaryDashboard = false
            },
            onClose = { showPriceSummaryDashboard = false }
        )
        return
    }

    if (showExchangeConfig) {
        if (!exchangeConfigUnlocked) {
            val requestGeneration = exchangeAuthGeneration
            BiometricLockScreen(
                activity = activity,
                requireDeviceAuth = true,
                onUnlocked = { usedFallbackWithoutLock ->
                    if (!usedFallbackWithoutLock && showExchangeConfig &&
                        requestGeneration == exchangeAuthGeneration) {
                        exchangeConfigUnlocked = true
                    }
                },
                onPromptActiveChange = { isBiometricPromptActive = it },
                onClose = { closeExchangeConfig() }
            )
            return
        }
        ExchangeConfigurationScreen(
            credentials = exchangeConfigState.credentials,
            testingExchangeId = exchangeConfigState.testingExchangeId,
            isVerifyingAll = exchangeConfigState.isVerifyingAll,
            isPingingKrakenCoinbase = exchangeConfigState.isPingingKrakenCoinbase,
            autoVerifyEnabled = exchangeConfigState.autoVerifyEnabled,
            connectionStatuses = exchangeConfigState.connectionStatuses,
            pingHistory = exchangeConfigState.pingHistory,
            statusMessage = exchangeConfigState.statusMessage,
            onSaveKraken = viewModel::saveKrakenCredentials,
            onSaveCoinbase = viewModel::saveCoinbaseCredentials,
            onSaveKuCoin = viewModel::saveKuCoinCredentials,
            onSaveBitstamp = viewModel::saveBitstampCredentials,
            onSaveBinance = viewModel::saveBinanceCredentials,
            onSaveGemini = viewModel::saveGeminiCredentials,
            onSaveNdax = viewModel::saveNdaxCredentials,
            onSaveDydx = viewModel::saveDydxCredentials,
            onSaveLgServerToken = viewModel::saveLgServerToken,
            onTestConnection = viewModel::testExchangeConnection,
            onPingKrakenAndCoinbase = viewModel::pingKrakenAndCoinbase,
            onVerifyAllConnections = viewModel::verifyAllExchangeConnections,
            onToggleAutoVerify = viewModel::setAutoVerifyExchanges,
            onClearExchange = viewModel::clearExchangeCredentials,
            onClearAll = viewModel::clearAllExchangeCredentials,
            onClose = { closeExchangeConfig() }
        )
        return
    }

    if (showSecureSettings) {
        val creds = exchangeConfigState.credentials
        val linkedExchanges = listOf(
            creds.hasKraken,
            creds.hasCoinbase,
            creds.hasKuCoin,
            creds.hasBitstamp,
            creds.hasBinance,
            creds.hasGemini,
            creds.hasNdax,
            creds.hasDydx
        ).count { it }
        SecureSettingsScreen(
            configuredExchangeCount = linkedExchanges,
            statusMessage = exchangeConfigState.statusMessage,
            biometricLockEnabled = biometricLockEnabled,
            autoLockOnBackground = autoLockOnBackground,
            autoVerifyExchangesEnabled = exchangeConfigState.autoVerifyEnabled,
            onToggleBiometricLock = ::toggleBiometricLock,
            onToggleAutoLockBackground = { enabled ->
                autoLockOnBackground = enabled
                BiometricAuthManager.setAutoLockOnBackgroundEnabled(context, enabled)
            },
            onToggleAutoVerifyExchanges = viewModel::setAutoVerifyExchanges,
            onOpenExchangeConfig = { showExchangeConfig = true },
            onClose = {
                if (accountDeletionState.completed || accountDeletionState.retryLocalCleanup) {
                    // Cleanup joined the old writers and terminated Firestore. Drop retained ViewModels
                    // and repositories; FirebaseFirestore.getInstance() creates the supported new client.
                    context.startActivity(android.content.Intent(context, MainActivity::class.java).apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    })
                    activity?.finish()
                } else {
                    showSecureSettings = false
                }
            },
            isSignedIn = firebaseUser != null,
            onDeleteAllAccountAndData = {
                val uid = firebaseUser?.uid
                viewModel.deleteAllAccountAndLocalData(uid)
            },
            accountDeletionState = accountDeletionState,
            reauthenticationUsesPassword = isPasswordSession(firebaseUser),
            isReauthenticating = isDeletionReauthenticating,
            needsSignOutForLocalCleanup = accountDeletionState.retryLocalCleanup && firebaseUser != null &&
                firebaseUser?.uid != accountDeletionState.userId,
            onSignOutForLocalCleanup = {
                val currentUid = firebaseUser?.uid
                if (!isDeletionReauthenticating && currentUid != null) {
                    isDeletionReauthenticating = true
                    appScope.launch {
                        try {
                            val result = try {
                                // This action signs out only the account the user explicitly selected here.
                                com.example.core.signOutAfterAccountDeletion(context, currentUid)
                                memberSession = null
                                MemberSessionPrefs.clear(context)
                                Result.success(Unit)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Result.failure<Unit>(e)
                            }
                            viewModel.onLocalCleanupAccountSignedOut(result)
                        } finally {
                            isDeletionReauthenticating = false
                        }
                    }
                }
            },
            onReauthenticateForDeletion = { password ->
                val uid = accountDeletionState.userId ?: firebaseUser?.uid
                if (!isDeletionReauthenticating && uid != null) {
                    isDeletionReauthenticating = true
                    appScope.launch {
                        try {
                            viewModel.onAccountDeletionReauthenticated(
                                com.example.core.reauthenticateForAccountDeletion(context, uid, password)
                            )
                        } finally {
                            isDeletionReauthenticating = false
                        }
                    }
                }
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val arbitrageState by viewModel.arbitrageState.collectAsStateWithLifecycle()
    val labsState by viewModel.labsState.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val advisorState by viewModel.advisorState.collectAsStateWithLifecycle()

    // Trigger Google Play In-App Review gently after users complete real in-session trades.
    var previousTradeLogCount by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(vaultState.tradeLog.size) {
        val currentCount = vaultState.tradeLog.size
        val prior = previousTradeLogCount
        previousTradeLogCount = currentCount
        if (prior != null && currentCount > prior) {
            PlayInAppReviewManager.recordPositiveMilestoneAndMaybePrompt(activity)
        }
    }

    var selectedLabsTool by remember { mutableStateOf(LabsTool.ANALYSIS) }
    var selectedTradeWorkspace by remember { mutableStateOf(TradeSubWorkspace.ORDER) }
    var showHelpSheet by remember { mutableStateOf(false) }
    var showDigitalWalkthrough by remember { mutableStateOf(false) }
    fun openPaperGuide() {
        showDigitalWalkthrough = true
    }
    var showAllPagesPreview by remember { mutableStateOf(false) }
    var showFloatingAiChat by remember { mutableStateOf(false) }
    var topTabsExpanded by remember { mutableStateOf(false) }

    val navItems = listOf(
        TopNavItem(MarketsRoute, "HOME", Icons.Filled.Home, Icons.Outlined.Home, "nav_markets"),
        TopNavItem(TradeRoute, "TRADE", Icons.Filled.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_trade"),
        TopNavItem(
            route = NiceHashRoute,
            label = "MINER",
            selectedIcon = Icons.Filled.Bolt,
            unselectedIcon = Icons.Filled.Bolt,
            testTag = "nav_adaptive_miner",
            customDrawableRes = R.drawable.ic_nicehash_mark_pure
        ),
        TopNavItem(AdvisorRoute, "AI", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_advisor"),
        TopNavItem(LabsRoute, "LABS", Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_labs"),
        TopNavItem(VaultRoute, "VAULT", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_vault")
    )

    val activeTabLabel = when {
        currentDest?.hasRoute(MarketsRoute::class) == true -> "HOME"
        currentDest?.hasRoute(TradeRoute::class) == true -> when (selectedTradeWorkspace) {
            TradeSubWorkspace.ORDER -> "TRADE"
            TradeSubWorkspace.BACKTEST -> "BACKTEST"
            TradeSubWorkspace.STRATEGIES -> "STRATEGIES"
            TradeSubWorkspace.ANALYTICS -> "ANALYTICS"
        }
        currentDest?.hasRoute(NiceHashRoute::class) == true -> "ADAPTIVE MINER"
        currentDest?.hasRoute(AdvisorRoute::class) == true -> "ADVISOR"
        currentDest?.hasRoute(LabsRoute::class) == true -> selectedLabsTool.label.uppercase()
        currentDest?.hasRoute(VaultRoute::class) == true -> "VAULT"
        else -> "TABS"
    }

    val setupPrefs = remember(context) {
        context.getSharedPreferences("lg_setup_welcome", android.content.Context.MODE_PRIVATE)
    }
    var showSetupWelcome by rememberSaveable {
        mutableStateOf(!setupPrefs.getBoolean("seen_v1", false))
    }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var showPaperSetupHelp by rememberSaveable { mutableStateOf(false) }
    var setupTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var setupStep by rememberSaveable { mutableStateOf(0) }
    var setupPendingTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var setupMiningTab by rememberSaveable { mutableStateOf<String?>(null) }
    val setupTrack = setupTrackId?.let { id ->
        com.example.ui.screens.PaperSetupTrack.entries.firstOrNull { it.name == id }
    }
    fun dismissSetupWelcome() {
        setupPrefs.edit().putBoolean("seen_v1", true).apply()
        showSetupWelcome = false
    }
    fun leaveSetup() {
        showSetup = false
        setupTrackId = null
        setupStep = 0
        setupPendingTarget = null
        setupMiningTab = null
    }
    fun startSetup() {
        dismissSetupWelcome()
        showSetup = true
    }
    fun moveSetup(direction: Int) {
        val track = setupTrack ?: return
        if (direction > 0 && setupStep == track.steps.lastIndex) {
            leaveSetup()
        } else {
            setupStep = (setupStep + direction).coerceIn(0, track.steps.lastIndex)
            showSetup = true
        }
    }

    val useRail = widthSizeClass != WindowWidthSizeClass.Compact
    val isWide = widthSizeClass == WindowWidthSizeClass.Expanded

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(setupPendingTarget, showSetup) {
        val target = setupPendingTarget ?: return@LaunchedEffect
        if (showSetup) return@LaunchedEffect
        navController.currentBackStackEntryFlow.first()
        setupPendingTarget = null
        when (target) {
            "FLEET", "POOL_COMPARE" -> {
                setupMiningTab = if (target == "FLEET") "MY_FLEET" else "COMPARE"
                selectedLabsTool = LabsTool.MINING
                navigateToTab(LabsRoute)
            }
            "MINER" -> navigateToTab(NiceHashRoute)
            "PAPER_DESK", "PAPER_BACKTEST" -> {
                selectedTradeWorkspace = if (target == "PAPER_DESK") TradeSubWorkspace.ORDER else TradeSubWorkspace.BACKTEST
                navigateToTab(TradeRoute)
            }
            "VAULT" -> navigateToTab(VaultRoute)
        }
    }

    if (showPaperSetupHelp) {
        com.example.ui.screens.PaperSetupHelpScreen(onClose = { showPaperSetupHelp = false })
        return
    }

    if (showSetupWelcome || showSetup) {
        com.example.ui.screens.PaperSetupScreen(
            welcome = showSetupWelcome,
            track = setupTrack,
            stepIndex = setupStep,
            onStart = ::startSetup,
            onOpenHelp = { showPaperSetupHelp = true },
            onSkip = if (showSetupWelcome) ::dismissSetupWelcome else ::leaveSetup,
            onChoose = { track -> setupTrackId = track.name; setupStep = 0 },
            onBack = if (setupStep == 0) {
                { setupTrackId = null }
            } else {
                { moveSetup(-1) }
            },
            onNext = { moveSetup(1) },
            onOpenTarget = { target ->
                setupPendingTarget = target.name
                showSetup = false
            }
        )
        return
    }

    if (showDigitalWalkthrough) {
        com.example.ui.screens.DigitalWalkthroughScreen(
            onOpenExchangeConfig = {
                showDigitalWalkthrough = false
                showExchangeConfig = true
            },
            onOpenSecureSettings = {
                showDigitalWalkthrough = false
                showSecureSettings = true
            },
            onOpenTradeDesk = {
                showDigitalWalkthrough = false
                selectedTradeWorkspace = TradeSubWorkspace.ORDER
                navigateToTab(TradeRoute)
            },
            onOpenAdvisor = {
                showDigitalWalkthrough = false
                navigateToTab(AdvisorRoute)
            },
            onOpenMining = {
                showDigitalWalkthrough = false
                selectedLabsTool = LabsTool.MINING
                navigateToTab(LabsRoute)
            },
            onOpenPortfolio = {
                showDigitalWalkthrough = false
                navigateToTab(VaultRoute)
            },
            onClose = { showDigitalWalkthrough = false }
        )
        return
    }

    if (showHelpSheet) {
        HelpWalkthroughSheet(
            onDismiss = { showHelpSheet = false },
            onAskAiHelp = { prompt ->
                viewModel.sendAdvisorMessage(prompt)
                navigateToTab(AdvisorRoute)
            },
            onOpenFullWalkthrough = {
                showHelpSheet = false
                showDigitalWalkthrough = true
            }
        )
    }

    if (showFloatingAiChat) {
        FloatingAiChatBoxSheet(
            advisorState = advisorState,
            activeSymbol = tradeState.symbol,
            marketsState = marketsState,
            tradeState = tradeState,
            onSendPrompt = viewModel::sendAdvisorMessage,
            onRetryLastPrompt = viewModel::retryLastAdvisorMessage,
            onRefreshContext = viewModel::refreshAdvisorMarketContext,
            onClearChat = viewModel::clearAdvisorConversation,
            onOpenFullAdvisor = { navigateToTab(AdvisorRoute) },
            onDismiss = { showFloatingAiChat = false }
        )
    }

    if (showAllPagesPreview) {
        AllPagesPreviewOverlay(
            marketsState = marketsState,
            tradeState = tradeState,
            advisorState = advisorState,
            labsState = labsState,
            arbitrageState = arbitrageState,
            vaultState = vaultState,
            isWide = isWide,
            onDismiss = { showAllPagesPreview = false },
            onJumpToDestination = { dest ->
                showAllPagesPreview = false
                when (dest) {
                    PreviewDestination.HOME -> navigateToTab(MarketsRoute)
                    PreviewDestination.TRADE -> navigateToTab(TradeRoute)
                    PreviewDestination.ADVISOR -> navigateToTab(AdvisorRoute)
                    PreviewDestination.LABS_ARBITRAGE -> {
                        selectedLabsTool = LabsTool.ARBITRAGE
                        navigateToTab(LabsRoute)
                    }
                    PreviewDestination.LABS_SPORTS -> {
                        selectedLabsTool = LabsTool.SPORTS
                        navigateToTab(LabsRoute)
                    }
                    PreviewDestination.LABS_EARN_RISK -> {
                        selectedLabsTool = LabsTool.EARN_RISK
                        navigateToTab(LabsRoute)
                    }
                    PreviewDestination.LABS_MINING -> {
                        selectedLabsTool = LabsTool.MINING
                        navigateToTab(LabsRoute)
                    }
                    PreviewDestination.VAULT -> navigateToTab(VaultRoute)
                    PreviewDestination.HELP -> showHelpSheet = true
                }
            },
            onRefreshMarkets = viewModel::refreshMarkets,
            onRefreshNews = viewModel::refreshNews,
            onSearchChange = viewModel::updateMarketSearch,
            onSelectCoinForTrade = viewModel::selectTradeSymbol,
            onSelectCoinForArbitrage = { sym -> viewModel.updateArbitrageParams(symbol = sym) },
            onAskCopilotForCoin = { coin ->
                viewModel.selectTradeSymbol(coin.symbol)
                viewModel.sendAdvisorMessage(
                    "Give me a concise technical and risk briefing for ${coin.name} (${coin.symbol}) currently at ${Formatters.formatUsd(coin.priceUsd)} (${Formatters.formatPct(coin.change24hPct)} 24h)."
                )
            },
            onSelectTimeframe = viewModel::selectTimeframe,
            onSelectOverlay = viewModel::selectOverlay,
            onSelectStrategy = viewModel::selectStrategy,
            onSubmitPaperOrder = viewModel::submitPaperOrder,
            onToggleAutopilot = viewModel::toggleAutopilot,
            onUpdateRiskConfig = viewModel::updateRiskConfig,
            onSendAdvisorPrompt = viewModel::sendAdvisorMessage,
            onUpdateArbParams = viewModel::updateArbitrageParams,
            onScanArbitrage = viewModel::scanArbitrage,
            onExecuteOpportunity = viewModel::executeArbitrageOpportunity,
            onResetInventory = viewModel::resetArbitrageInventory,
            onScanBreakouts = viewModel::scanBreakouts,
            onSearchDex = viewModel::searchDexPairs,
            onAnalyzeResearch = viewModel::analyzeResearchCoin,
            onSaveWatchlist = viewModel::saveToWatchlist,
            onRefreshMining = viewModel::loadMiningQuotes,
            onSavePriceTrigger = viewModel::savePriceTrigger,
            onDeletePriceTrigger = viewModel::deletePriceTrigger,
            onSavePayoutRule = viewModel::savePayoutRule,
            onResetPortfolio = viewModel::resetPaperPortfolio,
            onRemoveWatchlist = viewModel::removeFromWatchlist,
            onAddWatchWallet = viewModel::addWatchWallet,
            onRemoveWatchWallet = viewModel::removeWatchWallet,
            onSelectHistoryAsset = viewModel::selectHistoryAsset,
            onSelectHistoryWindow = viewModel::selectHistoryWindow,
            onRefreshHistory = viewModel::refreshAssetHistory,
            onUpdateIndicatorBacktestConfig = viewModel::updateIndicatorBacktestConfig
        )
    }

    LgCircuitBackground(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (currentDest?.hasRoute(AdvisorRoute::class) != true) {
                FloatingAiChatFab(
                    isGenerating = advisorState.isGenerating,
                    onClick = { showFloatingAiChat = true }
                )
            }
        },
        topBar = {
            Surface(
                color = LgColors.PanelSlate.copy(alpha = 0.95f),
                tonalElevation = 2.dp
            ) {
                val topIsLive = tradeState.executionMode == ExecutionMode.LIVE
                val topEquityLabel = when {
                    topIsLive && tradeState.isSyncingLiveBalance -> "Live Equity · Syncing..."
                    topIsLive && tradeState.liveAccountSnapshot?.isConfigured == false -> "Live · Connect Keys"
                    topIsLive -> "Kraken equity ${Formatters.formatUsd(tradeState.liveEquityUsd)}"
                    else -> "Paper equity ${Formatters.formatUsd(vaultState.totalPortfolioEquityUsd)}"
                }
                val executionModePillText = when {
                    topIsLive -> "LIVE"
                    vaultState.account.autopilotRunning -> "BOT ON"
                    else -> "PAPER"
                }
                val executionModePillColor =
                    if (topIsLive || vaultState.account.autopilotRunning) LgColors.Turquoise else LgColors.Gold

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 12.dp,
                                vertical = if (useRail) 10.dp else 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.lg_digital_emblem),
                                contentDescription = "LG Digital emblem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(if (useRail) 36.dp else 32.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, LgColors.Gold.copy(alpha = 0.85f), CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LG DIGITAL",
                                    fontFamily = LgBrandFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (useRail) 15.sp else 14.sp,
                                    letterSpacing = if (useRail) 1.9.sp else 1.4.sp,
                                    color = LgColors.GoldBright,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (useRail) {
                                    Text(
                                        text = topEquityLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (topIsLive) LgColors.CyanGlow else LgColors.Turquoise,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("top_bar_equity_text")
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (useRail) {
                                StatusPill(
                                    text = "MEMBERSHIP",
                                    color = LgColors.GoldBright,
                                    modifier = Modifier
                                        .clickable { showMembershipScreen = true }
                                        .testTag("top_membership_pill")
                                )
                                StatusPill(
                                    text = executionModePillText,
                                    color = executionModePillColor,
                                    modifier = Modifier
                                        .clickable {
                                            selectedTradeWorkspace = TradeSubWorkspace.ORDER
                                            navigateToTab(TradeRoute)
                                        }
                                        .testTag("top_execution_mode_pill")
                                )
                            }
                            if (isDashboardUnlocked) {
                                IconButton(
                                    onClick = { isDashboardUnlocked = false },
                                    modifier = Modifier.testTag("top_lock_dashboard_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Lock trading dashboard",
                                        tint = LgColors.Turquoise
                                    )
                                }
                            }

                            // Top-Right Dropdown List with ALL Tabs in Bold Stylish Font
                            Box {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(LgColors.ElevatedSlate)
                                        .border(1.3.dp, LgColors.Gold.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                                        .clickable { topTabsExpanded = true }
                                        .padding(horizontal = 10.dp, vertical = 9.dp)
                                        .testTag("top_tabs_dropdown_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Menu,
                                        contentDescription = "All tabs menu",
                                        tint = LgColors.Turquoise,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = activeTabLabel,
                                        style = TabLabelTextStyle,
                                        color = LgColors.Gold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 112.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "Expand all tabs dropdown",
                                        tint = LgColors.Gold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                GroupedTopTabsDropdownMenu(
                                    expanded = topTabsExpanded,
                                    onDismissRequest = { topTabsExpanded = false },
                                    isHomeActive = currentDest?.hasRoute(MarketsRoute::class) == true,
                                    isTradeActive = currentDest?.hasRoute(TradeRoute::class) == true,
                                    isNiceHashActive = currentDest?.hasRoute(NiceHashRoute::class) == true,
                                    isAdvisorActive = currentDest?.hasRoute(AdvisorRoute::class) == true,
                                    isLabsActive = currentDest?.hasRoute(LabsRoute::class) == true,
                                    isVaultActive = currentDest?.hasRoute(VaultRoute::class) == true,
                                    executionMode = tradeState.executionMode,
                                    selectedTradeWorkspace = selectedTradeWorkspace,
                                    selectedLabsTool = selectedLabsTool,
                                    onSelectHome = { navigateToTab(MarketsRoute) },
                                    onOpenPaperGuide = ::openPaperGuide,
                                    onSelectNiceHash = { navigateToTab(NiceHashRoute) },
                                    onSelectAdvisor = { navigateToTab(AdvisorRoute) },
                                    onSelectTradeWorkspace = { workspace ->
                                        selectedTradeWorkspace = workspace
                                        navigateToTab(TradeRoute)
                                    },
                                    onSelectLabsTool = { tool ->
                                        selectedLabsTool = tool
                                        navigateToTab(LabsRoute)
                                    },
                                    onSelectVault = { navigateToTab(VaultRoute) },
                                    onOpenExchangeConfig = { showExchangeConfig = true },
                                    onOpenMembership = { showMembershipScreen = true },
                                    onOpenWelcome = { showWelcomeOverlay = true },
                                    onOpenHelp = { showHelpSheet = true }
                                )
                            }
                        }
                    }

                    if (!useRail) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = topEquityLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (topIsLive) LgColors.CyanGlow else LgColors.Turquoise,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                                    .testTag("top_bar_equity_text")
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = "MEMBERSHIP",
                                    color = LgColors.GoldBright,
                                    modifier = Modifier
                                        .clickable { showMembershipScreen = true }
                                        .testTag("top_membership_pill")
                                )
                                StatusPill(
                                    text = executionModePillText,
                                    color = executionModePillColor,
                                    modifier = Modifier
                                        .clickable {
                                            selectedTradeWorkspace = TradeSubWorkspace.ORDER
                                            navigateToTab(TradeRoute)
                                        }
                                        .testTag("top_execution_mode_pill")
                                )
                            }
                        }
                    }

                    if (setupTrack != null) {
                        com.example.ui.screens.PaperSetupContinuation(
                            track = setupTrack,
                            stepIndex = setupStep,
                            onBack = { moveSetup(-1) },
                            onReturn = { moveSetup(0) },
                            onNext = { moveSetup(1) },
                            onExit = ::leaveSetup
                        )
                    }
                    HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.45f), thickness = 1.dp)
                }
            }
        },
        bottomBar = {
            if (!useRail) {
                Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.45f), thickness = 1.dp)
                NavigationBar(
                    containerColor = LgColors.PanelSlate.copy(alpha = 0.96f),
                    contentColor = LgColors.InkPrimary,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    navItems.forEach { item ->
                        val selected = currentDest?.hasRoute(item.route::class) == true
                        val isNhItem = item.route == NiceHashRoute
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(item.route) },
                            icon = {
                                if (item.customDrawableRes != null) {
                                    Icon(
                                        painter = painterResource(id = item.customDrawableRes),
                                        contentDescription = item.label,
                                        tint = if (selected) com.example.ui.theme.NiceHashColors.Yellow
                                        else com.example.ui.theme.NiceHashColors.Yellow.copy(alpha = 0.72f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    style = if (isNhItem) TabLabelTextStyle.copy(
                                        fontFamily = com.example.ui.theme.NiceHashFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.sp
                                    ) else TabLabelTextStyle.copy(fontSize = 9.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = if (isNhItem) com.example.ui.theme.NiceHashColors.Yellow else LgColors.Gold,
                                selectedTextColor = if (isNhItem) com.example.ui.theme.NiceHashColors.Yellow else LgColors.Gold,
                                indicatorColor = if (isNhItem) com.example.ui.theme.NiceHashColors.Yellow.copy(alpha = 0.22f)
                                else LgColors.Turquoise.copy(alpha = 0.22f),
                                unselectedIconColor = LgColors.InkSecondary,
                                unselectedTextColor = if (isNhItem) com.example.ui.theme.NiceHashColors.Yellow.copy(alpha = 0.78f) else LgColors.InkSecondary
                            ),
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .padding(innerPadding)
        ) {
            if (useRail) {
                NavigationRail(
                    containerColor = LgColors.PanelSlate.copy(alpha = 0.96f),
                    contentColor = LgColors.InkPrimary,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    navItems.forEach { item ->
                        val selected = currentDest?.hasRoute(item.route::class) == true
                        val isNhItem = item.route == NiceHashRoute
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(item.route) },
                            icon = {
                                if (item.customDrawableRes != null) {
                                    Icon(
                                        painter = painterResource(id = item.customDrawableRes),
                                        contentDescription = item.label,
                                        tint = if (selected) com.example.ui.theme.NiceHashColors.Yellow
                                        else com.example.ui.theme.NiceHashColors.Yellow.copy(alpha = 0.75f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    style = if (isNhItem) TabLabelTextStyle.copy(
                                        fontFamily = com.example.ui.theme.NiceHashFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ) else TabLabelTextStyle,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = if (isNhItem) com.example.ui.theme.NiceHashColors.Yellow else LgColors.Gold,
                                selectedTextColor = if (isNhItem) com.example.ui.theme.NiceHashColors.Yellow else LgColors.Gold,
                                indicatorColor = if (isNhItem) com.example.ui.theme.NiceHashColors.Yellow.copy(alpha = 0.22f)
                                else LgColors.Turquoise.copy(alpha = 0.22f),
                                unselectedIconColor = LgColors.InkSecondary,
                                unselectedTextColor = if (isNhItem) com.example.ui.theme.NiceHashColors.Yellow.copy(alpha = 0.78f) else LgColors.InkSecondary
                            ),
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                NavHost(
                    navController = navController,
                    startDestination = MarketsRoute,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1080.dp)
                ) {
                    composable<MarketsRoute> {
                        DashboardScreen(
                            marketsState = marketsState,
                            arbitrageState = arbitrageState,
                            vaultState = vaultState,
                            tradeState = tradeState,
                            isWide = isWide,
                            onRefreshAll = {
                                viewModel.refreshMarkets()
                                viewModel.refreshFearAndGreed()
                                viewModel.scanArbitrage()
                                viewModel.refreshAssetHistory()
                                if (tradeState.isLiveMode) {
                                    viewModel.refreshLiveAccountBalance(silent = false)
                                }
                            },
                            onRefreshFearGreed = viewModel::refreshFearAndGreed,
                            onRefreshNews = viewModel::refreshNews,
                            onSearchChange = viewModel::updateMarketSearch,
                            onToggleArbMode = { mode ->
                                viewModel.updateArbitrageParams(mode = mode)
                            },
                            onScanArbitrage = viewModel::scanArbitrage,
                            onExecuteOpportunity = viewModel::executeArbitrageOpportunity,
                            onOpenArbitrageDesk = {
                                selectedLabsTool = LabsTool.ARBITRAGE
                                navigateToTab(LabsRoute)
                            },
                            onSelectCoinForTrade = { sym ->
                                viewModel.selectTradeSymbol(sym)
                                navigateToTab(TradeRoute)
                            },
                            onSelectCoinForArbitrage = { sym ->
                                viewModel.updateArbitrageParams(symbol = sym)
                                selectedLabsTool = LabsTool.ARBITRAGE
                                navigateToTab(LabsRoute)
                            },
                            onAskCopilotForCoin = { coin ->
                                viewModel.selectTradeSymbol(coin.symbol)
                                viewModel.sendAdvisorMessage(
                                    "Give me a concise technical and risk briefing for ${coin.name} (${coin.symbol}) currently at ${Formatters.formatUsd(coin.priceUsd)} (${Formatters.formatPct(coin.change24hPct)} 24h)."
                                )
                                navigateToTab(AdvisorRoute)
                            },
                            onNavigateToAdvisor = { navigateToTab(AdvisorRoute) },
                            onNavigateToMining = {
                                selectedLabsTool = LabsTool.MINING
                                navigateToTab(LabsRoute)
                            },
                            onNavigateToTrade = { navigateToTab(TradeRoute) },
                            onOpenAllPagesPreview = { showAllPagesPreview = true },
                            onOpenWalkthrough = ::openPaperGuide,
                            onStartHomeSetup = ::startSetup,
                            onSelectHistoryAsset = viewModel::selectHistoryAsset,
                            onSelectHistoryWindow = viewModel::selectHistoryWindow,
                            onRefreshHistory = viewModel::refreshAssetHistory,
                            onOpenBacktest = { sym ->
                                viewModel.selectTradeSymbol(sym)
                                selectedTradeWorkspace = TradeSubWorkspace.BACKTEST
                                navigateToTab(TradeRoute)
                            },
                            onRefreshPriceSummary = { viewModel.refreshPriceSummaryDashboard(silent = false) },
                            onSelectPriceSummaryFilter = viewModel::selectPriceSummaryExchangeFilter,
                            onOpenExchangeConfig = { showExchangeConfig = true },
                            onOpenResearchHub = {
                                selectedLabsTool = LabsTool.ANALYSIS
                                navigateToTab(LabsRoute)
                            },
                            homeMineState = labsState.homeMine,
                            niceHashState = labsState.niceHash,
                            onNavigateToNiceHashToolkit = { navigateToTab(NiceHashRoute) },
                            onOpenBeginnerGuide = {
                                openNiceHashSetupNonce += 1
                                navigateToTab(NiceHashRoute)
                            },
                            firebaseUser = firebaseUser,
                            onSignedInUser = { user ->
                                val synced = MemberSession(
                                    displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "LG Trader",
                                    provider = "Google Cloud Sync",
                                    handleOrEmail = user.email ?: user.uid,
                                    verifiedCloudAccount = true
                                )
                                memberSession = synced
                                MemberSessionPrefs.save(context, synced)
                            },
                            onSignedOut = {
                                memberSession = null
                                MemberSessionPrefs.clear(context)
                            },
                            onSaveCloudStrategy = if (firebaseUser != null && cloudSyncRepo != null) {
                                val activeUser = firebaseUser!!
                                { symbol, dcaUsd, cadenceDays, trailPct, tpPct ->
                                    appScope.launch {
                                        val ruleId = "${symbol.uppercase()}_${cadenceDays}d_${trailPct.toInt()}ts"
                                        cloudSyncRepo.saveStrategyRule(
                                            userId = activeUser.uid,
                                            ruleId = ruleId,
                                            rule = CloudStrategyRule(
                                                userId = activeUser.uid,
                                                symbol = symbol.uppercase(),
                                                dcaAmountUsd = dcaUsd,
                                                cadenceDays = cadenceDays.toLong(),
                                                trailingStopPct = trailPct,
                                                takeProfitPct = tpPct,
                                                active = true
                                            )
                                        )
                                    }
                                }
                            } else null
                        )
                    }
                    composable<TradeRoute> {
                        val loadedTradeTickers = (marketsState.tickersState as? UiState.Success)?.data.orEmpty()
                        TradeScreen(
                            state = tradeState,
                            vaultState = vaultState,
                            isWide = isWide,
                            activeWorkspace = selectedTradeWorkspace,
                            onSelectWorkspace = { selectedTradeWorkspace = it },
                            onSelectSymbol = viewModel::selectTradeSymbol,
                            onSelectTimeframe = viewModel::selectTimeframe,
                            onSelectOverlay = viewModel::selectOverlay,
                            onSelectStrategy = viewModel::selectStrategy,
                            onSubmitPaperOrder = viewModel::submitPaperOrder,
                            onToggleAutopilot = viewModel::toggleAutopilot,
                            onUpdateRiskConfig = viewModel::updateRiskConfig,
                            onUpdateIndicatorBacktestConfig = viewModel::updateIndicatorBacktestConfig,
                            onPullHistoricalData = viewModel::pullHistoricalBacktestData,
                            onSelectBaseCurrency = viewModel::selectBaseCurrency,
                            onSelectConnectedExchange = viewModel::selectConnectedExchange,
                            onScanExchangeMarket = { viewModel.scanEntireExchangeForProfit(autoApplyBest = false) },
                            onApplyAdaptiveOpportunity = viewModel::applyAdaptiveOpportunity,
                            onSetExecutionMode = viewModel::setExecutionMode,
                            onSelectLiveRoute = viewModel::selectLiveExecutionRoute,
                            onRefreshLiveBalance = { viewModel.refreshLiveAccountBalance(silent = false) },
                            onOpenExchangeConfig = { showExchangeConfig = true },
                            onUpdateAutopilotConfig = viewModel::updateAutopilotConfig,
                            onReconcileKraken = viewModel::reconcileKraken,
                            onAcknowledgeKraken = viewModel::acknowledgeKrakenIntent,
                            onTriggerAutopilotCycleNow = viewModel::triggerAutopilotCycleNow,
                            onExecuteAdaptiveOpportunityNow = viewModel::executeAdaptiveOpportunityNow,
                            onCloseAutopilotPositionNow = viewModel::closeAutopilotPositionNow,
                            tickers = loadedTradeTickers,
                            onToggleBackgroundAutopilot = viewModel::setBackgroundAutopilotEnabled,
                            onTogglePauseNewBuys = viewModel::setManualEntriesHalted,
                            onResetDrawdownPeak = viewModel::resetDrawdownPeak,
                            onSubmitAdvancedOrder = viewModel::submitAdvancedOrder,
                            onRefreshOpenOrders = viewModel::refreshOpenOrders,
                            onCancelOpenOrder = viewModel::cancelOpenOrder,
                            onSelectPortfolioProfile = viewModel::selectPortfolioProfile,
                            onCreatePortfolioProfile = viewModel::createCustomPortfolioProfile,
                            onDeletePortfolioProfile = viewModel::deleteCustomPortfolioProfile
                        )
                    }
                    composable<AdvisorRoute> {
                        AdvisorScreen(
                            advisorState = advisorState,
                            marketsState = marketsState,
                            tradeState = tradeState,
                            vaultState = vaultState,
                            isWide = isWide,
                            onSendAdvisorPrompt = viewModel::sendAdvisorMessage,
                            onRetryLastPrompt = viewModel::retryLastAdvisorMessage,
                            onClearChat = viewModel::clearAdvisorConversation,
                            onRefreshContext = viewModel::refreshAdvisorMarketContext,
                            onSelectStrategy = viewModel::selectStrategy,
                            onSelectCoin = viewModel::selectTradeSymbol
                        )
                    }
                    composable<LabsRoute> {
                        val loadedTickers = (marketsState.tickersState as? UiState.Success)?.data.orEmpty()
                        LabsScreen(
                            activeTool = selectedLabsTool,
                            setupMiningTab = setupMiningTab,
                            onSetupMiningTabApplied = { setupMiningTab = null },
                            onSelectTool = { selectedLabsTool = it },
                            state = labsState,
                            arbitrageState = arbitrageState,
                            vaultState = vaultState,
                            onUpdateArbParams = viewModel::updateArbitrageParams,
                            onScanArbitrage = viewModel::scanArbitrage,
                            onExecuteOpportunity = viewModel::executeArbitrageOpportunity,
                            onResetInventory = viewModel::resetArbitrageInventory,
                            onScanBreakouts = viewModel::scanBreakouts,
                            onSearchDex = viewModel::searchDexPairs,
                            onAnalyzeResearch = viewModel::analyzeResearchCoin,
                            onSaveWatchlist = viewModel::saveToWatchlist,
                            onRefreshMining = viewModel::loadMiningQuotes,
                            membershipTier = effectiveTier,
                            onOpenMembershipBilling = { showMembershipScreen = true },
                            onScanMarketplaceOptimizer = viewModel::scanMarketplaceOptimizer,
                            onSelectMiningProfile = viewModel::selectMiningProfile,
                            onRefreshMiningDeskCompare = viewModel::refreshMiningDeskCompare,
                            onRefreshMiningWorkers = viewModel::refreshMiningWorkers,
                            onAddMiningProfitAlert = viewModel::addMiningProfitAlert,
                            onDeleteMiningProfitAlert = viewModel::deleteMiningProfitAlert,
                            onSelectVirtualPackageMode = viewModel::selectVirtualPackageMode,
                            onScanVirtualPackages = viewModel::scanVirtualPackages,
                            onOpenCoinInTrade = { sym ->
                                viewModel.selectTradeSymbol(sym)
                                navigateToTab(TradeRoute)
                            },
                            tickers = loadedTickers,
                            onSelectDcaSymbol = viewModel::selectDcaSymbol,
                            firebaseUser = firebaseUser,
                            onSignedInUser = { user ->
                                val synced = MemberSession(
                                    displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "LG Trader",
                                    provider = "Google Cloud Sync",
                                    handleOrEmail = user.email ?: user.uid,
                                    verifiedCloudAccount = true
                                )
                                memberSession = synced
                                MemberSessionPrefs.save(context, synced)
                            },
                            onSignedOut = {
                                memberSession = null
                                MemberSessionPrefs.clear(context)
                            },
                            onSaveCloudStrategy = if (firebaseUser != null && cloudSyncRepo != null) {
                                val activeUser = firebaseUser!!
                                { symbol, dcaUsd, cadenceDays, trailPct, tpPct ->
                                    appScope.launch {
                                        val ruleId = "${symbol.uppercase()}_${cadenceDays}d_${trailPct.toInt()}ts"
                                        cloudSyncRepo.saveStrategyRule(
                                            userId = activeUser.uid,
                                            ruleId = ruleId,
                                            rule = CloudStrategyRule(
                                                userId = activeUser.uid,
                                                symbol = symbol.uppercase(),
                                                dcaAmountUsd = dcaUsd,
                                                cadenceDays = cadenceDays.toLong(),
                                                trailingStopPct = trailPct,
                                                takeProfitPct = tpPct,
                                                active = true
                                            )
                                        )
                                    }
                                }
                            } else null,
                            onRefreshScreener = viewModel::refreshKrakenScreener,
                            onCreateWatchlist = { name, syms ->
                                viewModel.createCustomWatchlist(name, syms, firebaseUser?.uid)
                            },
                            onDeleteWatchlist = { wlId ->
                                viewModel.deleteCustomWatchlist(wlId, firebaseUser?.uid)
                            },
                            onToggleCoinInWatchlist = { wlId, sym ->
                                viewModel.toggleCoinInWatchlist(wlId, sym, firebaseUser?.uid)
                            },
                            onPinWatchlistToWidget = { wlId ->
                                viewModel.pinWatchlistToWidget(wlId, firebaseUser?.uid)
                            },
                            onSyncCloudNow = {
                                firebaseUser?.uid?.let { uid ->
                                    viewModel.syncCloudWatchlistsAndAlerts(uid)
                                }
                            },
                            onAddAlert = { sym, dir, threshold ->
                                viewModel.addPriceRsiAlert(sym, dir, threshold, firebaseUser?.uid)
                            },
                            onToggleAlert = { alertId, enabled ->
                                viewModel.togglePriceRsiAlert(alertId, enabled, firebaseUser?.uid)
                            },
                            onDeleteAlert = { alertId ->
                                viewModel.deletePriceRsiAlert(alertId, firebaseUser?.uid)
                            },
                            onEvaluateAlertsNow = viewModel::evaluateAlertsNow,
                            onSendTestNotification = viewModel::sendTestAlertNotification,
                            onUpdateWidgetPinnedSymbols = viewModel::updateWidgetPinnedSymbols,
                            onUpdateRebalanceTargets = viewModel::updateRebalanceTargets,
                            onUpdateRebalanceDriftThreshold = viewModel::updateRebalanceDriftThreshold,
                            onExecutePaperRebalance = viewModel::executePaperRebalance,
                            tradeState = tradeState,
                            onExecuteLiveRebalance = viewModel::executeLiveKrakenRebalance,
                            onRefreshLiveBalance = { viewModel.refreshLiveAccountBalance(silent = false) },
                            onSelectNiceHashAlgorithm = viewModel::selectNiceHashAlgorithm,
                            onRefreshNiceHash = viewModel::refreshNiceHashMarketplace,
                            onToggleNiceHashAutoPoll = viewModel::toggleNiceHashAutoPoll,
                            onAddHomeAsicRig = viewModel::addHomeAsicRig,
                            onRemoveHomeAsicRig = viewModel::removeHomeAsicRig,
                            onAddRemoteMiningPool = viewModel::addRemoteMiningPool,
                            onRemoveRemoteMiningPool = viewModel::removeRemoteMiningPool,
                            onUpdateHomeMineElectricityRate = viewModel::updateHomeMineElectricityRate,
                            onScanHomeLanForAsics = viewModel::scanHomeLanForAsics,
                            onRefreshHomeMineFleet = viewModel::refreshHomeMineFleet,
                            onToggleHomeMineAutoPoll = viewModel::toggleHomeMineAutoPoll,
                            onSaveNiceHashApiKeys = viewModel::saveNiceHashReadOnlyKeys,
                            onClearNiceHashApiKeys = viewModel::clearNiceHashReadOnlyKeys,
                            onOpenNiceHashToolkit = { navigateToTab(NiceHashRoute) },
                            onRefreshDailyPayoutMovers = { viewModel.refreshDailyPayoutMovers(silent = false) },
                            onToggleDailyPayoutAutoRefresh = viewModel::setDailyPayoutAutoRefresh
                        )
                    }
                    composable<NiceHashRoute> {
                        val loadedTickers = (marketsState.tickersState as? com.example.domain.models.UiState.Success)?.data.orEmpty()
                        com.example.ui.screens.NiceHashToolkitScreen(
                            state = labsState.niceHash,
                            tickers = loadedTickers,
                            defaultFiat = tradeState.baseCurrency,
                            usdToCadRate = tradeState.usdToCadRate,
                            onSelectAlgorithm = viewModel::selectNiceHashAlgorithm,
                            onRefreshMarketplace = viewModel::refreshNiceHashMarketplace,
                            onScanOptimizer = viewModel::scanNiceHashProfitOptimizer,
                            onToggleAutoPoll = viewModel::toggleNiceHashAutoPoll,
                            accountId = firebaseUser?.uid,
                            onOpenFleet = {
                                selectedLabsTool = LabsTool.MINING
                                navigateToTab(LabsRoute)
                            },
                            onOpenPoolCompare = {
                                selectedLabsTool = LabsTool.MINING
                                navigateToTab(LabsRoute)
                            },
                            dailyPayoutMoversState = labsState.dailyPayoutMovers,
                            onRefreshDailyPayoutMovers = { viewModel.refreshDailyPayoutMovers(silent = false) },
                            onToggleDailyPayoutAutoRefresh = viewModel::setDailyPayoutAutoRefresh,
                            onOpenExchangeConfig = { showExchangeConfig = true },
                            onOpenWelcome = { showWelcomeOverlay = true },
                            openSetupVideosNonce = openNiceHashSetupNonce
                        )
                    }
                    composable<VaultRoute> {
                        VaultScreen(
                            vaultState = vaultState,
                            onSavePriceTrigger = viewModel::savePriceTrigger,
                            onDeletePriceTrigger = viewModel::deletePriceTrigger,
                            onSavePayoutRule = viewModel::savePayoutRule,
                            onResetPortfolio = viewModel::resetPaperPortfolio,
                            onRemoveWatchlist = viewModel::removeFromWatchlist,
                            onAddWatchWallet = viewModel::addWatchWallet,
                            onRemoveWatchWallet = viewModel::removeWatchWallet,
                            onOpenHelpSheet = { showHelpSheet = true },
                            biometricLockEnabled = biometricLockEnabled,
                            autoLockOnBackground = autoLockOnBackground,
                            onToggleBiometricLock = ::toggleBiometricLock,
                            onToggleAutoLockBackground = { enabled ->
                                autoLockOnBackground = enabled
                                BiometricAuthManager.setAutoLockOnBackgroundEnabled(context, enabled)
                            },
                            onLockDashboardNow = { isDashboardUnlocked = false },
                            memberSession = memberSession,
                            onOpenWelcomeSignIn = {
                                showWelcomeOverlay = true
                            },
                            membershipProfile = membershipProfile,
                            onOpenMembershipBilling = { showMembershipScreen = true },
                            onOpenExchangeConfig = { showExchangeConfig = true },
                            tradeState = tradeState,
                            onRefreshLiveBalance = { viewModel.refreshLiveAccountBalance(silent = false) }
                        )
                    }
                }
            }
        }
    }

    // Optional re-open of Classic Welcome from menu / Vault (always large-coin welcome first).
    if (showWelcomeOverlay) {
        WelcomeSignInScreen(
            existingSession = memberSession,
            isPopUpOverlay = true,
            allowDismissWithoutEntry = true,
            onOpenMembershipSignUp = { showMembershipScreen = true },
            onCompleted = ::grantDeskAccess
        )
    }
    }
}
