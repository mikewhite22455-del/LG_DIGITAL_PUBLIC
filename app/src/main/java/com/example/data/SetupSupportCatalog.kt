package com.example.data

import android.content.Context

enum class SetupServiceIconKey {
    PORTAL_SETUP,
    GPU_QUICKMINER,
    ASIC_STRATUM,
    TROUBLESHOOT
}

data class SetupServiceOption(
    val id: String,
    val title: String,
    val badge: String,
    val description: String,
    val estimatedTime: String,
    val iconKey: SetupServiceIconKey,
    val defaultAiPrompt: String,
    val emailSubject: String,
    val portalUrl: String
)

data class SetupChecklistItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val relatedUrl: String
)

enum class BeginnerStepActionType {
    WATCH_VIDEO,
    OPEN_EXCHANGE_API,
    OPEN_SIGN_IN,
    ASK_AI_GUIDE
}

data class BeginnerGuideStep(
    val stepNumber: Int,
    val id: String,
    val title: String,
    val shortSummary: String,
    val detailedBullets: List<String>,
    val safetyTip: String,
    val relatedVideoId: String,
    val primaryActionType: BeginnerStepActionType,
    val primaryActionLabel: String,
    val aiPrompt: String
)

enum class VideoSnippetCategory(val label: String) {
    ALL("All"),
    GETTING_STARTED("Start Here"),
    SITE_BASICS("Site Basics"),
    APP_FEATURES("App Features"),
    MINING_SETUP("Mining Setup")
}

enum class SnippetVisualType {
    BANK_FUNDING,
    EXCHANGE_SIGNUP,
    EXCHANGE_HOW_IT_WORKS,
    LG_DIGITAL_OVERVIEW,
    API_KEY_CONNECT,
    SITE_TOUR,
    PAYOUT_DASHBOARD,
    RIG_MANAGER,
    PORTAL_DESKTOP_MODE,
    LINKS_PING_HUB,
    AI_SUPPORT_BOT,
    QUICKMINER_GPU,
    ASIC_STRATUM
}

data class VideoSnippetScene(
    val title: String,
    val caption: String,
    val actionHint: String,
    val highlightChip: String,
    val visualType: SnippetVisualType,
    val durationSec: Int = 6
)

data class HowToVideoSnippet(
    val id: String,
    val title: String,
    val subtitle: String,
    val durationLabel: String,
    val category: VideoSnippetCategory,
    val portalUrl: String,
    val officialGuideUrl: String,
    val officialGuideLabel: String,
    val opensExchangeApiOnTry: Boolean = false,
    val scenes: List<VideoSnippetScene>
)

object SetupSupportCatalog {

    const val API_CONNECT_VIDEO_ID = "vid_connect_exchange_api"

    val beginnerSteps: List<BeginnerGuideStep> = listOf(
        BeginnerGuideStep(
            stepNumber = 1,
            id = "beg_step_1_bank",
            title = "Start With Money in Your Online Banking",
            shortSummary = "Prepare your regular checking account before touching any crypto app.",
            detailedBullets = listOf(
                "Decide on a small starter amount in CAD or USD that you are completely comfortable learning with.",
                "Confirm your online banking supports Interac e-Transfer (Canada), ACH (US), or standard bank wire transfers.",
                "Make sure your legal name on your bank account matches the ID you will use to sign up for an exchange so deposits clear smoothly."
            ),
            safetyTip = "Never borrow money or use rent/bill funds to start learning crypto. Turn on 2-Factor Authentication (2FA) on your email & bank first.",
            relatedVideoId = "vid_bank_to_exchange",
            primaryActionType = BeginnerStepActionType.WATCH_VIDEO,
            primaryActionLabel = "Watch Bank -> Exchange Clip",
            aiPrompt = "I am a complete beginner starting with money in my online banking. Walk me through step 1: how to safely prepare my checking account, e-Transfer/ACH limits, and what mistakes to avoid before signing up for a crypto exchange."
        ),
        BeginnerGuideStep(
            stepNumber = 2,
            id = "beg_step_2_exchange_signup",
            title = "Sign Up for a Crypto Exchange",
            shortSummary = "Open and verify an account on a regulated exchange like Kraken, Coinbase, KuCoin, or Bitstamp.",
            detailedBullets = listOf(
                "Download or visit an official regulated exchange (Kraken Pro is LG Digital's primary live partner; Coinbase, KuCoin, and Bitstamp are also supported).",
                "Complete standard ID verification (government photo ID + quick selfie) — required by banking regulations.",
                "Turn on an Authenticator App for 2FA (more secure than SMS text messages), then send a small test deposit from your online banking."
            ),
            safetyTip = "Always verify the official website address before typing your password and save your 2FA backup key on paper.",
            relatedVideoId = "vid_bank_to_exchange",
            primaryActionType = BeginnerStepActionType.WATCH_VIDEO,
            primaryActionLabel = "Watch Signup Walkthrough",
            aiPrompt = "Walk me step by step through signing up for Kraken or Coinbase as a beginner, completing ID verification, turning on Authenticator 2FA, and funding my account with a small test transfer from online banking."
        ),
        BeginnerGuideStep(
            stepNumber = 3,
            id = "beg_step_3_how_exchange_works",
            title = "What a Crypto Exchange Is & How It Works",
            shortSummary = "Understand how CAD/USD becomes Bitcoin or crypto, order books, fees, and wallets in plain English.",
            detailedBullets = listOf(
                "A crypto exchange is an online marketplace that matches buyers and sellers 24/7 — converting regular money (CAD/USD) into Bitcoin (BTC), Ethereum (ETH), and other digital coins.",
                "Order Book vs. Instant Buy: Using the standard Pro/Advanced order book (Market or Limit orders) usually costs 0.1%–0.4% in fees, compared to 1.5%–3%+ on simple 'Instant Buy' buttons.",
                "Custody: Coins held on the exchange are ready to trade immediately; long-term holdings can be withdrawn to your own personal wallet anytime."
            ),
            safetyTip = "Start by watching live prices and practicing with small amounts before placing larger orders.",
            relatedVideoId = "vid_what_is_exchange",
            primaryActionType = BeginnerStepActionType.WATCH_VIDEO,
            primaryActionLabel = "Watch How Exchanges Work",
            aiPrompt = "Explain in super simple, beginner-friendly plain English what a crypto exchange is, how CAD/USD turns into crypto, the difference between Market vs Limit orders, and how trading fees work."
        ),
        BeginnerGuideStep(
            stepNumber = 4,
            id = "beg_step_4_lg_digital",
            title = "Sign Up for LG Digital & What It Does",
            shortSummary = "Your non-custodial command center for trading practice, live risk guardrails, analytics, and mining tools.",
            detailedBullets = listOf(
                "Sign in to LG Digital (via Welcome & Sign In) to sync your preferences, saved strategies, and watchlist securely.",
                "Non-Custodial By Design: LG Digital NEVER holds your money. Your cash and crypto stay safely inside your own exchange account (like Kraken).",
                "What LG Digital Does: Practice risk-free in Paper Mode, run live market scanners & technical strategies, enforce automatic stop-loss / daily risk caps, compare mining profitability on NiceHash, and ask the AI Copilot anytime."
            ),
            safetyTip = "You can explore Paper Mode and all charts inside LG Digital completely free of real-money risk before ever connecting a live API key.",
            relatedVideoId = "vid_what_lg_digital_does",
            primaryActionType = BeginnerStepActionType.OPEN_SIGN_IN,
            primaryActionLabel = "Open LG Digital Sign In",
            aiPrompt = "Explain what LG Digital does for a beginner, how Paper Mode differs from Live Mode, and why keeping funds on my own exchange account makes LG Digital non-custodial and safer."
        ),
        BeginnerGuideStep(
            stepNumber = 5,
            id = "beg_step_5_connect_api",
            title = "Connect Your Exchange via API (Video Guide)",
            shortSummary = "Create a Trade-Only API key (with Withdrawals OFF) and pair it safely inside LG Digital.",
            detailedBullets = listOf(
                "Sign into your exchange (e.g. Kraken Pro) on desktop or browser -> open Settings -> API -> Create New API Key.",
                "Permissions: Turn ON 'Query Funds / Balances' and 'Create & Cancel Orders'. Keep 'Withdraw / Transfer Funds' STRICTLY OFF!",
                "Open LG Digital -> Menu -> Exchange API Keys, paste (or QR-scan) your API Key & Private Secret, tap Save & Verify, and confirm your live balance loads."
            ),
            safetyTip = "NEVER enable Withdrawals on an API key. With Withdrawals disabled, your funds can never be sent out of your exchange account through the API.",
            relatedVideoId = API_CONNECT_VIDEO_ID,
            primaryActionType = BeginnerStepActionType.OPEN_EXCHANGE_API,
            primaryActionLabel = "Open Exchange API Keys",
            aiPrompt = "Give me a careful, step-by-step beginner guide to creating a safe Trade-Only API key on Kraken Pro (with Withdrawals disabled) and connecting it into LG Digital's Exchange API Keys screen."
        )
    )

    val services: List<SetupServiceOption> = listOf(
        SetupServiceOption(
            id = "svc_beginner_onboarding",
            title = "1-on-1 Beginner Setup (Bank → Exchange → API)",
            badge = "START FROM SCRATCH",
            description = "Brand new to crypto? Get guided step-by-step help going from online banking to opening your exchange, understanding how it works, and connecting your API safely to LG Digital.",
            estimatedTime = "10–15 min",
            iconKey = SetupServiceIconKey.PORTAL_SETUP,
            defaultAiPrompt = "I am brand new to crypto and want a complete step-by-step beginner walkthrough from start to finish: (1) starting with money in online banking, (2) signing up & verifying on a crypto exchange like Kraken, (3) understanding how the exchange works, (4) setting up LG Digital, and (5) connecting my Trade-Only API key with Withdrawals disabled.",
            emailSubject = "LG Digital Beginner Setup Request — Bank to Exchange & API",
            portalUrl = "https://www.nicehash.com/"
        ),
        SetupServiceOption(
            id = "svc_initial_app",
            title = "Initial App & NiceHash Portal Setup",
            badge = "PORTAL & BOOKMARKS",
            description = "Step-by-step walkthrough to sign into NiceHash inside LG Digital, toggle Desktop Mode, bookmark your key pages, and connect live market tracking.",
            estimatedTime = "5–10 min",
            iconKey = SetupServiceIconKey.PORTAL_SETUP,
            defaultAiPrompt = "Walk me through initial setup of LG Digital and the NiceHash Web Portal step by step: signing in cleanly with cookies enabled, using Desktop Mode if a page looks cramped, checking endpoint status, and navigating Mining, Marketplace, and EasyMining safely.",
            emailSubject = "LG Digital Online Setup Request — Initial App & Portal Setup",
            portalUrl = "https://www.nicehash.com/"
        ),
        SetupServiceOption(
            id = "svc_gpu_quickminer",
            title = "GPU Rig & QuickMiner Setup",
            badge = "WINDOWS / NVIDIA / AMD",
            description = "Get NiceHash QuickMiner or NiceHash Miner installed on your PC, add Windows Defender exclusions, apply safe Optimize profiles, and verify 4-hour BTC payouts.",
            estimatedTime = "10–15 min",
            iconKey = SetupServiceIconKey.GPU_QUICKMINER,
            defaultAiPrompt = "Give me a clear, plain-English step-by-step guide to setting up a Windows GPU PC on NiceHash using QuickMiner or NiceHash Miner from https://www.nicehash.com/download-center — including mining address copy, Windows Defender folder exclusion, safe GPU temp/VRAM limits, and verifying my rig appears online.",
            emailSubject = "LG Digital Tech Support — GPU Rig & QuickMiner Setup",
            portalUrl = "https://www.nicehash.com/download-center"
        ),
        SetupServiceOption(
            id = "svc_asic_stratum",
            title = "Any ASIC & Stratum Pool Setup",
            badge = "ANY ASIC / POOL",
            description = "Generate the right Stratum URL, worker naming syntax, and backup pool entries for any ASIC machine across SHA-256, Scrypt, Kaspa, Equihash, or GPU pools.",
            estimatedTime = "10–15 min",
            iconKey = SetupServiceIconKey.ASIC_STRATUM,
            defaultAiPrompt = "Help me configure an ASIC miner for NiceHash or a mining pool using https://www.nicehash.com/stratum-generator . Show me how to pick the exact algorithm, format my MiningAddress.WorkerName username, set password x, and verify accepted shares without stale rejects.",
            emailSubject = "LG Digital Tech Support — ASIC & Stratum Configuration",
            portalUrl = "https://www.nicehash.com/stratum-generator"
        ),
        SetupServiceOption(
            id = "svc_live_troubleshoot",
            title = "Live Troubleshooting & Diagnostics",
            badge = "FAST FIX",
            description = "Fix exchange API key errors, 404 or blank NiceHash pages, Cloudflare loops, offline rigs, rejected shares, or payout threshold questions.",
            estimatedTime = "5 min",
            iconKey = SetupServiceIconKey.TROUBLESHOOT,
            defaultAiPrompt = "Help me troubleshoot an issue with LG Digital, my exchange API connection, or NiceHash. First give me a 5-point quick diagnostic checklist, then ask what symptom I am seeing.",
            emailSubject = "LG Digital Tech Support — Live Troubleshooting Request",
            portalUrl = "https://status.nicehash.com/"
        )
    )

    val checklistItems: List<SetupChecklistItem> = listOf(
        SetupChecklistItem(
            id = "chk_beginner_bank_exchange",
            title = "1. Fund a Verified Crypto Exchange From Online Banking",
            subtitle = "Open Kraken/Coinbase, enable Authenticator 2FA, and send a small test deposit from your bank.",
            relatedUrl = "https://www.nicehash.com/"
        ),
        SetupChecklistItem(
            id = "chk_beginner_api_pair",
            title = "2. Create a Trade-Only API Key (Withdrawals OFF) & Pair LG Digital",
            subtitle = "Generate Read + Trade API credentials on your exchange and verify live balance in LG Digital.",
            relatedUrl = "https://www.nicehash.com/"
        ),
        SetupChecklistItem(
            id = "chk_verify_links",
            title = "3. Run Live Reachability Check on NiceHash Links",
            subtitle = "Open the Links & Ping tab and tap Check Live to confirm 200 OK & low latency.",
            relatedUrl = "https://status.nicehash.com/"
        ),
        SetupChecklistItem(
            id = "chk_portal_signin",
            title = "4. Sign Into NiceHash Inside Web Portal",
            subtitle = "Open Web Portal, tap Home or Mining, and enable Desktop Mode for full dashboard views.",
            relatedUrl = "https://www.nicehash.com/"
        ),
        SetupChecklistItem(
            id = "chk_download_or_stratum",
            title = "5. Install QuickMiner (GPU) or Generate Stratum (Any ASIC)",
            subtitle = "Use Download Center for PCs or Stratum Generator for dedicated ASIC hardware.",
            relatedUrl = "https://www.nicehash.com/download-center"
        ),
        SetupChecklistItem(
            id = "chk_calc_power",
            title = "6. Check Profitability & Electricity Break-Even",
            subtitle = "Compare your hardware revenue vs CAD/USD power cost in Profitability Calculator & CAD/USD Lab.",
            relatedUrl = "https://www.nicehash.com/profitability-calculator"
        ),
        SetupChecklistItem(
            id = "chk_ai_test",
            title = "7. Ask the Gemini AI Support Bot a Question",
            subtitle = "Open AI Support and try a quick prompt to verify live troubleshooting guidance works.",
            relatedUrl = "https://www.nicehash.com/marketplace"
        )
    )

    val videoSnippets: List<HowToVideoSnippet> = listOf(
        HowToVideoSnippet(
            id = API_CONNECT_VIDEO_ID,
            title = "Connect Your Exchange via API (Step-by-Step)",
            subtitle = "Animated walkthrough: create a Trade-Only API key with Withdrawals OFF and pair it inside LG Digital.",
            durationLabel = "0:30 · 5 scenes",
            category = VideoSnippetCategory.GETTING_STARTED,
            portalUrl = "https://www.nicehash.com/software-developers",
            officialGuideUrl = "https://support.kraken.com/hc/en-us/articles/360000919966-How-to-create-an-API-key",
            officialGuideLabel = "Kraken API Guide",
            opensExchangeApiOnTry = true,
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Open API Settings on Your Exchange",
                    caption = "Log into your exchange (like Kraken Pro or Coinbase) on a computer or browser. Open your Profile/Security menu and select 'API' -> 'Create API Key'.",
                    actionHint = "EXCHANGE: Profile Menu -> Security -> API -> Tap 'Create API Key'.",
                    highlightChip = "Exchange API Menu",
                    visualType = SnippetVisualType.API_KEY_CONNECT
                ),
                VideoSnippetScene(
                    title = "2. Set SAFE Permissions (Withdrawals OFF!)",
                    caption = "Check ONLY 'Query Funds / Balances' and 'Create & Cancel Orders'. Leave 'Withdraw Funds' and 'Transfer' strictly UNCHECKED so nobody can move money out.",
                    actionHint = "CHECK Read + Trade ONLY -> Confirm 'Withdraw Funds' stays RED / OFF!",
                    highlightChip = "Withdrawals = OFF",
                    visualType = SnippetVisualType.API_KEY_CONNECT
                ),
                VideoSnippetScene(
                    title = "3. Copy Your API Key & Private Secret",
                    caption = "Your exchange shows two strings (plus an optional QR code): the public API Key and the Private Secret. Copy both — the Private Secret is only shown once!",
                    actionHint = "COPY both API Key + Private Secret (or keep the QR code on screen to scan).",
                    highlightChip = "Key + Private Secret",
                    visualType = SnippetVisualType.API_KEY_CONNECT
                ),
                VideoSnippetScene(
                    title = "4. Paste or Scan Into LG Digital",
                    caption = "Inside LG Digital, open Menu -> Vault & Account -> 'Exchange API Keys'. Pick your exchange (Kraken, Coinbase, KuCoin, or Bitstamp), paste or scan the keys, and tap Save & Test.",
                    actionHint = "TAP 'Open API Setup' below -> Paste Key & Secret -> Tap 'Verify Connection'.",
                    highlightChip = "Encrypted Android Keystore",
                    visualType = SnippetVisualType.API_KEY_CONNECT
                ),
                VideoSnippetScene(
                    title = "5. Confirm Live Balance & Start Safe",
                    caption = "Once paired, LG Digital reads your real balance and enforces your stop-loss and daily spend limits. Practice in Paper Mode first, then switch to Live Mode when ready!",
                    actionHint = "VERIFY green 'Connected' badge -> Set a small Max Order cap before Live trading.",
                    highlightChip = "Paired & Protected",
                    visualType = SnippetVisualType.LG_DIGITAL_OVERVIEW
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_bank_to_exchange",
            title = "From Online Banking to a Crypto Exchange",
            subtitle = "Start with CAD/USD in your bank, sign up safely on an exchange, verify ID + 2FA, and fund.",
            durationLabel = "0:24 · 4 scenes",
            category = VideoSnippetCategory.GETTING_STARTED,
            portalUrl = "https://www.nicehash.com/",
            officialGuideUrl = "https://support.kraken.com/hc/en-us/articles/360000381846-Cash-deposit-options-fees-minimums-and-processing-times-",
            officialGuideLabel = "Bank Funding Guide",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Start With Your Online Banking",
                    caption = "Begin with a modest learning amount in your regular checking account. Check that Interac e-Transfer (Canada) or ACH/Wire (US) is enabled and your bank name matches your ID.",
                    actionHint = "BANK APP: Confirm checking balance & e-Transfer / ACH daily limit before starting.",
                    highlightChip = "Step 1 · Online Banking",
                    visualType = SnippetVisualType.BANK_FUNDING
                ),
                VideoSnippetScene(
                    title = "2. Create Your Exchange Account",
                    caption = "Register on a regulated exchange supported by LG Digital (Kraken, Coinbase, KuCoin, or Bitstamp) using a strong unique password you don't use anywhere else.",
                    actionHint = "EXCHANGE: Sign up with your real legal name -> Confirm your email address.",
                    highlightChip = "Step 2 · Exchange Signup",
                    visualType = SnippetVisualType.EXCHANGE_SIGNUP
                ),
                VideoSnippetScene(
                    title = "3. Verify ID (KYC) & Turn On 2FA",
                    caption = "Upload a clear photo of your government ID and take a quick verification selfie. Immediately enable an Authenticator App (like Google Authenticator) for sign-in 2FA.",
                    actionHint = "SECURITY: Turn ON Authenticator App 2FA — write your backup code on paper.",
                    highlightChip = "Verified + 2FA Shield",
                    visualType = SnippetVisualType.EXCHANGE_SIGNUP
                ),
                VideoSnippetScene(
                    title = "4. Send a Small First Deposit",
                    caption = "In your exchange, tap Deposit -> select CAD or USD -> follow the exact Interac e-Transfer or bank transfer reference code. Start with a small test deposit first!",
                    actionHint = "EXCHANGE: Tap Deposit -> Copy reference code -> Send small test transfer from bank.",
                    highlightChip = "Bank -> Exchange Live",
                    visualType = SnippetVisualType.BANK_FUNDING
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_what_is_exchange",
            title = "What a Crypto Exchange Is & How It Works",
            subtitle = "Plain-English tour of converting cash into crypto, order books vs Instant Buy, and trading fees.",
            durationLabel = "0:18 · 3 scenes",
            category = VideoSnippetCategory.GETTING_STARTED,
            portalUrl = "https://www.nicehash.com/marketplace",
            officialGuideUrl = "https://www.kraken.com/learn/what-is-a-cryptocurrency-exchange",
            officialGuideLabel = "Crypto Basics Guide",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Cash-to-Crypto Marketplace",
                    caption = "Think of a crypto exchange like a 24/7 currency exchange booth + stock market combined. You deposit CAD or USD and trade it directly for Bitcoin (BTC), Ethereum (ETH), and more.",
                    actionHint = "YOUR CAD/USD sits as a cash balance on the exchange until you place a buy order.",
                    highlightChip = "CAD / USD <-> Crypto",
                    visualType = SnippetVisualType.EXCHANGE_HOW_IT_WORKS
                ),
                VideoSnippetScene(
                    title = "2. Order Book vs. Instant Buy Fees",
                    caption = "Buyers post green Bids and sellers post red Asks on the live Order Book. Placing a Limit or Market order on Pro/Advanced view costs ~0.2% vs 2%+ on simple 'Instant Buy' buttons!",
                    actionHint = "TIP: Always use the Pro/Order Book screen (or LG Digital's Order Desk) to save on fees.",
                    highlightChip = "Lower Order Book Fees",
                    visualType = SnippetVisualType.EXCHANGE_HOW_IT_WORKS
                ),
                VideoSnippetScene(
                    title = "3. Exchange Account vs. Personal Wallet",
                    caption = "Keeping trading funds on the exchange makes instant buying, selling, and stop-losses possible. Long-term savings can be withdrawn anytime to your own self-custody wallet.",
                    actionHint = "RULE: Keep active trading funds on the exchange; withdraw long-term savings when ready.",
                    highlightChip = "Trade Ready vs Vault",
                    visualType = SnippetVisualType.EXCHANGE_HOW_IT_WORKS
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_what_lg_digital_does",
            title = "Sign Up for LG Digital & What It Does",
            subtitle = "See how LG Digital works on top of your exchange — Paper Mode, live charts, guardrails & mining.",
            durationLabel = "0:24 · 4 scenes",
            category = VideoSnippetCategory.GETTING_STARTED,
            portalUrl = "https://www.nicehash.com/",
            officialGuideUrl = "https://www.nicehash.com/support",
            officialGuideLabel = "LG & NiceHash Help",
            opensExchangeApiOnTry = true,
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Non-Custodial — Your Money Stays Yours",
                    caption = "LG Digital is NOT a bank and NEVER holds your cash or crypto. Your funds stay inside your own Kraken/Coinbase account while LG Digital gives you pro tools on top.",
                    actionHint = "PEACE OF MIND: Your money never leaves your exchange account.",
                    highlightChip = "100% Non-Custodial",
                    visualType = SnippetVisualType.LG_DIGITAL_OVERVIEW
                ),
                VideoSnippetScene(
                    title = "2. Practice First in Paper Mode",
                    caption = "Brand new? Use LG Digital's Paper Mode with a simulated $10,000 balance to test buying, selling, strategies, and stop-losses on real live market prices with zero risk!",
                    actionHint = "OPEN Trade Tab -> Practice in Paper Mode until every button feels familiar.",
                    highlightChip = "Risk-Free Paper Mode",
                    visualType = SnippetVisualType.LG_DIGITAL_OVERVIEW
                ),
                VideoSnippetScene(
                    title = "3. Live Scanners, Guardrails & Mining Tools",
                    caption = "Track live prices, run technical strategies & backtests, enforce max-order & stop-loss safety limits, and compare NiceHash & universal mining profitability in CAD or USD.",
                    actionHint = "EXPLORE Home, Trade, Research, and NiceHash Toolkit tabs anytime.",
                    highlightChip = "Trade + Mine Intelligence",
                    visualType = SnippetVisualType.LG_DIGITAL_OVERVIEW
                ),
                VideoSnippetScene(
                    title = "4. Ready? Pair Your Exchange API",
                    caption = "When you are comfortable, connect your Trade-Only exchange API key (with Withdrawals OFF) so LG Digital can display your live portfolio and send signed orders on your command.",
                    actionHint = "NEXT: Watch 'Connect Your Exchange via API' or tap 'Open API Setup' below.",
                    highlightChip = "Next: Connect API",
                    visualType = SnippetVisualType.API_KEY_CONNECT
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_site_tour",
            title = "Touring NiceHash.com in 60 Seconds",
            subtitle = "Where Mining, Marketplace, EasyMining, and Wallets live so the site feels effortless.",
            durationLabel = "0:20 · 4 scenes",
            category = VideoSnippetCategory.SITE_BASICS,
            portalUrl = "https://www.nicehash.com/",
            officialGuideUrl = "https://www.nicehash.com/support",
            officialGuideLabel = "Official NiceHash Guides",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Top Navigation Bar",
                    caption = "Everything on nicehash.com starts from four core areas: Mining (your hardware), Hashpower Marketplace (renting hash), EasyMining (solo/team packages), and Support.",
                    actionHint = "TAP 'Web Portal' -> Use the yellow quick bookmark chips to jump straight to any section.",
                    highlightChip = "Top Nav · 4 Core Hubs",
                    visualType = SnippetVisualType.SITE_TOUR
                ),
                VideoSnippetScene(
                    title = "2. Signing In Safely",
                    caption = "LG Digital's built-in Web Portal enables cookies and DOM storage so your NiceHash login stays active while you switch between calculators and charts.",
                    actionHint = "TAP 'Home' chip -> Log in once -> Toggle 'Desktop' if a verification box looks narrow.",
                    highlightChip = "Cookies + 2FA Ready",
                    visualType = SnippetVisualType.SITE_TOUR
                ),
                VideoSnippetScene(
                    title = "3. Finding Your Mining Address",
                    caption = "Your Mining Address is NOT a normal BTC deposit wallet — it links your GPUs and ASICs directly to your NiceHash Rig Manager account.",
                    actionHint = "OPEN Mining Hub -> Tap 'Mining Address' -> Copy once into QuickMiner or ASIC settings.",
                    highlightChip = "Mining Address Copy",
                    visualType = SnippetVisualType.RIG_MANAGER
                ),
                VideoSnippetScene(
                    title = "4. Checking System Status First",
                    caption = "Before rebooting rigs, check NiceHash System Status to see if stratum servers or maintenance windows are active.",
                    actionHint = "OPEN 'Links & Ping' -> Tap 'System Status' to check real-time green indicators.",
                    highlightChip = "status.nicehash.com",
                    visualType = SnippetVisualType.LINKS_PING_HUB
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_dashboard_payouts",
            title = "Reading Dashboard & 4-Hour BTC Payouts",
            subtitle = "Understand Unpaid Balance, 24h Profitability estimates, and when Bitcoin lands in your wallet.",
            durationLabel = "0:15 · 3 scenes",
            category = VideoSnippetCategory.SITE_BASICS,
            portalUrl = "https://www.nicehash.com/mining",
            officialGuideUrl = "https://www.nicehash.com/support",
            officialGuideLabel = "Payouts FAQ",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Unpaid Mining Balance",
                    caption = "Every accepted share adds sats to your Unpaid Balance in real time — regardless of which algorithm your rig mines, NiceHash pays you in BTC.",
                    actionHint = "LOOK AT 'Unpaid Balance' on Dashboard — payouts trigger automatically every 4 hours.",
                    highlightChip = "Auto Payout Every 4h",
                    visualType = SnippetVisualType.PAYOUT_DASHBOARD
                ),
                VideoSnippetScene(
                    title = "2. Minimum Payout Threshold",
                    caption = "Once your unpaid balance reaches at least 0.00001 BTC (1,000 satoshis), NiceHash transfers it automatically at the next 4-hour payout cycle.",
                    actionHint = "CHECK threshold >= 0.00001 BTC -> View settled transfers in Wallet History.",
                    highlightChip = "Min 0.00001 BTC",
                    visualType = SnippetVisualType.PAYOUT_DASHBOARD
                ),
                VideoSnippetScene(
                    title = "3. Comparing CAD/USD Profit",
                    caption = "Current Profitability fluctuates minute-by-minute with buyer bids. Use LG Digital's CAD/USD Lab to deduct your true electricity cost per kWh.",
                    actionHint = "TAP 'CAD/USD Lab' sub-tab -> Toggle CAD/USD in the top-right pill.",
                    highlightChip = "Net After Power Cost",
                    visualType = SnippetVisualType.PAYOUT_DASHBOARD
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_rig_manager",
            title = "Operating Rig Manager Without Confusion",
            subtitle = "Spot offline workers, accepted vs rejected shares, temperatures, and safe power profiles.",
            durationLabel = "0:15 · 3 scenes",
            category = VideoSnippetCategory.SITE_BASICS,
            portalUrl = "https://www.nicehash.com/mining",
            officialGuideUrl = "https://www.youtube.com/@NiceHash",
            officialGuideLabel = "Watch on NiceHash YouTube",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Green Active vs Red Offline",
                    caption = "Each GPU PC or ASIC appears as a worker row. Green means shares are reaching NiceHash; grey/red means check power, Ethernet, or stratum URL.",
                    actionHint = "LOOK AT worker status dot -> Tap any rig row to inspect individual GPU/ASIC boards.",
                    highlightChip = "Live Rig Status",
                    visualType = SnippetVisualType.RIG_MANAGER
                ),
                VideoSnippetScene(
                    title = "2. Accepted vs Rejected Speed",
                    caption = "Small stale rejects (<1–2%) are normal due to network ping. High rejected % usually means an unstable GPU overclock or high-latency stratum region.",
                    actionHint = "CHECK 'Rejected Speed' -> Keep under 2% by picking the closest stratum region.",
                    highlightChip = "Keep Rejects < 2%",
                    visualType = SnippetVisualType.RIG_MANAGER
                ),
                VideoSnippetScene(
                    title = "3. One-Tap Optimize Profiles",
                    caption = "With QuickMiner, use Lite or Medium Optimize directly inside Rig Manager to cut fan noise and heat while boosting hash-per-watt efficiency.",
                    actionHint = "TAP 'Optimize' on a QuickMiner rig -> Start with 'Lite' or 'Medium' first.",
                    highlightChip = "Lite / Medium Safe Mode",
                    visualType = SnippetVisualType.RIG_MANAGER
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_portal_desktop",
            title = "Using Web Portal & Desktop Mode",
            subtitle = "Navigate NiceHash inside LG Digital with quick bookmarks, Desktop view, and Chrome fallback.",
            durationLabel = "0:15 · 3 scenes",
            category = VideoSnippetCategory.APP_FEATURES,
            portalUrl = "https://www.nicehash.com/marketplace",
            officialGuideUrl = "https://www.nicehash.com/support",
            officialGuideLabel = "Web Portal Help",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Quick Bookmark Bar",
                    caption = "Skip typing URLs on mobile. The horizontal bookmark bar jumps straight to Home, Mining, Marketplace, EasyMining, Calculator, Downloads, and Stratum.",
                    actionHint = "TAP any yellow bookmark pill above the browser to switch pages instantly.",
                    highlightChip = "1-Tap Bookmarks",
                    visualType = SnippetVisualType.PORTAL_DESKTOP_MODE
                ),
                VideoSnippetScene(
                    title = "2. Desktop vs Mobile Toggle",
                    caption = "Wide Marketplace order books and Rig Manager tables fit better in Desktop Mode. Tap the Desktop toggle anytime without losing your login session.",
                    actionHint = "TAP the 'Desktop' icon in the Web Portal toolbar to view full order-book columns.",
                    highlightChip = "Desktop Mode Toggle",
                    visualType = SnippetVisualType.PORTAL_DESKTOP_MODE
                ),
                VideoSnippetScene(
                    title = "3. External Browser Fallback",
                    caption = "Need to download a Windows installer or complete a hardware passkey check? Tap Open in Browser to hand the exact current URL to Chrome.",
                    actionHint = "TAP the external arrow icon (top-right of portal bar) to open in Chrome.",
                    highlightChip = "Open in External Browser",
                    visualType = SnippetVisualType.PORTAL_DESKTOP_MODE
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_links_diagnostics",
            title = "Live Link Ping & Diagnostics Hub",
            subtitle = "Verify every NiceHash endpoint in real time, copy URLs, and spot slow routes fast.",
            durationLabel = "0:15 · 3 scenes",
            category = VideoSnippetCategory.APP_FEATURES,
            portalUrl = "https://status.nicehash.com/",
            officialGuideUrl = "https://status.nicehash.com/",
            officialGuideLabel = "NiceHash Status Page",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Check All 12 Endpoints Live",
                    caption = "Tap 'Check Live' on the Links & Ping tab to send real HTTP checks to all 12 official NiceHash pages and measure response latency in milliseconds.",
                    actionHint = "OPEN 'Links & Ping' -> Tap yellow 'Check Live' button at top right.",
                    highlightChip = "Live HTTP + Latency ms",
                    visualType = SnippetVisualType.LINKS_PING_HUB
                ),
                VideoSnippetScene(
                    title = "2. Filter & Search Instantly",
                    caption = "Filter by Core Portal, Mining Tools, Marketplace, or Support & Dev — or type 'stratum' or 'calc' in the search box to find tools immediately.",
                    actionHint = "TYPE a keyword or tap a category chip to filter all verified NiceHash links.",
                    highlightChip = "Search + Category Chips",
                    visualType = SnippetVisualType.LINKS_PING_HUB
                ),
                VideoSnippetScene(
                    title = "3. Portal, Browser, or Copy",
                    caption = "Every verified card gives you three one-tap actions: open inside LG Digital's Web Portal, launch in Chrome, or copy the exact HTTPS link.",
                    actionHint = "TAP 'Open Portal' for in-app browsing or 'Copy' to paste into another device.",
                    highlightChip = "3 Actions Per Link",
                    visualType = SnippetVisualType.LINKS_PING_HUB
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_ai_support_bot",
            title = "Getting Instant Help from AI Support",
            subtitle = "Ask Gemini live troubleshooting questions and tap clickable NiceHash links right inside replies.",
            durationLabel = "0:15 · 3 scenes",
            category = VideoSnippetCategory.APP_FEATURES,
            portalUrl = "https://www.nicehash.com/support",
            officialGuideUrl = "https://www.nicehash.com/support",
            officialGuideLabel = "Official Support Docs",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. One-Tap Troubleshooting Prompts",
                    caption = "Not sure what to ask? Tap any quick starter chip in the AI Support tab for instant setup checklists, payout explanations, or rig fixes.",
                    actionHint = "OPEN 'AI Support' tab -> Tap a starter prompt chip or type your exact error.",
                    highlightChip = "Live Gemini Streaming",
                    visualType = SnippetVisualType.AI_SUPPORT_BOT
                ),
                VideoSnippetScene(
                    title = "2. Clickable NiceHash Links in Replies",
                    caption = "Whenever the AI mentions an official NiceHash page, LG Digital automatically turns it into clickable Open in Portal & Browser buttons beneath the reply.",
                    actionHint = "TAP any yellow link button under an AI answer to jump straight to that page.",
                    highlightChip = "Clickable Reply Links",
                    visualType = SnippetVisualType.AI_SUPPORT_BOT
                ),
                VideoSnippetScene(
                    title = "3. Launch Guided Setup From Here",
                    caption = "Tap any service card on the Setup & Videos tab to open the Request Sheet — launch a pre-filled AI walkthrough or draft an email to LG Digital support.",
                    actionHint = "TAP 'Request Setup' on any card below -> Choose 'Guided AI Setup' or 'Draft Email'.",
                    highlightChip = "AI Walkthrough or Email",
                    visualType = SnippetVisualType.AI_SUPPORT_BOT
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_quickminer_gpu",
            title = "GPU Mining Setup With QuickMiner",
            subtitle = "Download, whitelist, paste your Mining Address, and verify safe GPU temps in minutes.",
            durationLabel = "0:20 · 4 scenes",
            category = VideoSnippetCategory.MINING_SETUP,
            portalUrl = "https://www.nicehash.com/download-center",
            officialGuideUrl = "https://www.youtube.com/@NiceHash",
            officialGuideLabel = "Watch QuickMiner Video",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Download From Official Center Only",
                    caption = "Always download QuickMiner or NiceHash Miner directly from nicehash.com/download-center — never from third-party mirrors or search ads.",
                    actionHint = "TAP 'Try in Portal' below -> Select QuickMiner (NVIDIA/AMD) or NiceHash Miner.",
                    highlightChip = "Official Download Center",
                    visualType = SnippetVisualType.QUICKMINER_GPU
                ),
                VideoSnippetScene(
                    title = "2. Whitelist Folder in Windows Defender",
                    caption = "Antivirus tools flag mining binaries as 'PUA' by default. Create one dedicated folder (e.g. C:\\NiceHash) and add it to Windows Security Exclusions first.",
                    actionHint = "WINDOWS: Settings -> Privacy & Security -> Virus & Threat -> Add Folder Exclusion.",
                    highlightChip = "Defender Folder Exclusion",
                    visualType = SnippetVisualType.QUICKMINER_GPU
                ),
                VideoSnippetScene(
                    title = "3. Paste Mining Address & Worker Name",
                    caption = "During first launch, paste your NiceHash Mining Address and give your PC a clear name like GamingPC-4070 so you recognize it in Rig Manager.",
                    actionHint = "PASTE Mining Address -> Name worker -> Confirm Rig appears green online.",
                    highlightChip = "Mining Address + Name",
                    visualType = SnippetVisualType.QUICKMINER_GPU
                ),
                VideoSnippetScene(
                    title = "4. Watch Temps & VRAM Junction",
                    caption = "Keep GPU core under 75°C and GDDR6X VRAM under 95°C. Apply QuickMiner's Lite or Medium Optimize profile for cooler, quieter 24/7 operation.",
                    actionHint = "MONITOR temps for 10 mins -> Check Strategy Lab to compare power vs profit.",
                    highlightChip = "Core < 75°C · VRAM < 95°C",
                    visualType = SnippetVisualType.QUICKMINER_GPU
                )
            )
        ),
        HowToVideoSnippet(
            id = "vid_asic_stratum",
            title = "Connecting Any ASIC With Stratum Generator",
            subtitle = "Pick your algorithm, copy the stratum URL, and format MiningAddress.WorkerName cleanly.",
            durationLabel = "0:20 · 4 scenes",
            category = VideoSnippetCategory.MINING_SETUP,
            portalUrl = "https://www.nicehash.com/stratum-generator",
            officialGuideUrl = "https://www.nicehash.com/support",
            officialGuideLabel = "Official ASIC Guide",
            scenes = listOf(
                VideoSnippetScene(
                    title = "1. Select Your Exact Algorithm",
                    caption = "Open NiceHash's Stratum Generator and match your ASIC: SHA256AsicBoost for Bitcoin miners, Scrypt for Litecoin/Doge miners, KHeavyHash for Kaspa miners, or Equihash.",
                    actionHint = "OPEN Stratum Generator -> Pick your exact ASIC algorithm from the dropdown.",
                    highlightChip = "Match Exact Algorithm",
                    visualType = SnippetVisualType.ASIC_STRATUM
                ),
                VideoSnippetScene(
                    title = "2. Copy Stratum URL (Auto-Geo)",
                    caption = "NiceHash auto-routes stratum+tcp://<algo>.auto.nicehash.com:9200 (or SSL :443) to the lowest-latency server near you.",
                    actionHint = "TAP Copy next to the generated stratum+tcp:// (or stratum+ssl://) URL.",
                    highlightChip = "auto.nicehash.com",
                    visualType = SnippetVisualType.ASIC_STRATUM
                ),
                VideoSnippetScene(
                    title = "3. Format Worker Username",
                    caption = "In your ASIC web dashboard, enter your NiceHash Mining Address followed by a dot and worker name: YourMiningAddress.Worker01 — and set password to x.",
                    actionHint = "POOL 1 USER: MiningAddress.WorkerName  |  PASSWORD: x",
                    highlightChip = "Address.WorkerName",
                    visualType = SnippetVisualType.ASIC_STRATUM
                ),
                VideoSnippetScene(
                    title = "4. Add Backup Pool & Verify Shares",
                    caption = "Put SSL or a backup pool in Pool 2, save & apply, and verify accepted shares appear in Rig Manager within 2–3 minutes.",
                    actionHint = "SAVE ASIC pools -> Check Rig Manager -> Compare pools in Universal Miner Hub.",
                    highlightChip = "Pool 1 + Pool 2 Backup",
                    visualType = SnippetVisualType.ASIC_STRATUM
                )
            )
        )
    )

    fun findVideoById(id: String): HowToVideoSnippet? = videoSnippets.firstOrNull { it.id == id }
}

object SetupChecklistStore {
    private const val PREFS_NAME = "lg_setup_checklist_v1"
    private const val KEY_COMPLETED_IDS = "completed_ids"

    fun loadCompletedIds(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_COMPLETED_IDS, emptySet())
            ?.toSet()
            ?: emptySet()
    }

    fun saveCompletedIds(context: Context, ids: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_COMPLETED_IDS, ids.toSet())
            .apply()
    }
}
