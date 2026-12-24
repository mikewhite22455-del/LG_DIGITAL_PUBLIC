# LG Digital — Phase B (`2.5.25 / 52`) Google Play Submission Pack

> **Status:** Ready for founder review & Play Console prep (not submitted).  
> **App Package:** `com.aistudio.lgdigital.kxrmqp` · **Target Candidate:** `2.5.25` (`versionCode 52`)  
> **Prerequisites:** Keep `2.5.24 (51)` live on Production for 1–2 weeks of clean installs/ratings and confirm Canadian/regional regulatory requirements for non-custodial trade-only API clients with qualified counsel before promoting Phase B to Production.

---

## 1. Play Store Listing Copy (Copy-Paste Ready)

### Short Description (71 / 80 characters)
```text
Crypto paper & live spot API tools, AI strategy analysis and mining ROI
```

### Full Description (~2,680 / 4,000 characters)
```text
LG Digital brings cryptocurrency market research, paper trading, optional live spot exchange execution, AI strategy analysis and remote mining tools to Android.

PAPER TRADING AND STRATEGY RESEARCH
Start in Paper Mode with fictitious balances and orders—no exchange account or API key required. Explore indicators, backtests, paper portfolio records and simulated stop-loss, trailing-stop, take-profit and drawdown settings. Simulated results do not predict real returns.

OPTIONAL LIVE SPOT EXECUTION (USER-SUPPLIED API KEYS)
Connect your own account on Kraken Pro, Coinbase Advanced or Ndax Canada using user-supplied trade-only API keys with withdrawal and transfer permissions disabled. API credentials are encrypted locally on your device using Android Keystore AES-256-GCM and are never synced to the cloud. Live spot monitoring is off by default and requires account preflight checks, explicit risk acknowledgment, confirmation (typing START LIVE) and user-defined order caps.

NON-CUSTODIAL SOFTWARE ONLY
LG Digital is a software interface. It does not hold cryptocurrency, custody fiat funds, operate a cryptocurrency wallet or move assets between accounts. All real orders execute directly on your connected exchange under that exchange's terms and fees. Stopping monitoring or closing the app does not cancel already-open orders on your exchange.

AI MARKET ANALYSIS
Ask about public market conditions, trading strategies, position-sizing concepts and risk management. AI output can be inaccurate and does not replace qualified financial, legal or tax advice. Your message and recent conversation are sent to Google's Gemini service; the app does not automatically attach your private holdings or exchange credentials. You can report any response directly from chat.

REMOTE MINING AND CALCULATORS
View supported external mining-account statistics and compare electricity-cost and ASIC hardware scenarios in CAD or USD. Additional probability and odds calculators run locally for informational modeling; the app does not accept wagers, mine cryptocurrency on your phone or purchase hashpower on your behalf.

OPTIONAL CLOUD SYNC AND LOCAL EXPORT
Use Paper Mode without a cloud account, or sign in with Google to sync watchlists, alerts, paper portfolios and strategy preferences. Exchange API secrets stay local only. Export your ledger using Android's file controls, or request account and data deletion anytime in Secure Settings or at lg-digital.ca/delete-account.

FREE AND PAID FEATURES
Core paper trading and research tools are free. Optional Pro and Elite memberships are billed through Google Play. Partner links may open independent third-party services under their own terms.

FOR ADULTS 18+
Cryptocurrency trading and mining involve substantial risk of loss. No profit is guaranteed. Software-based monitoring and alerts can be interrupted by network outages, exchange downtime, device power limits or Android background restrictions.
```

---

## 2. Play Console → Financial Features Declaration Guide

When updating *App content → Financial features* for `2.5.25 (52)`:

- **App classification:** Select the applicable **Cryptocurrency / Trading interface** disclosures honestly (do **not** keep Phase A's "cannot submit real orders" selection).
- **Custody & Wallets statement (exact facts to provide if prompted):**
  > *"LG Digital is a strictly non-custodial software tool operated by Seal It Inc. (Canada). It does not hold user funds, custody private wallet keys, accept deposits, or initiate transfers/withdrawals. Users who opt into Live Spot Mode connect their own accounts on regulated third-party exchanges (Kraken Pro, Coinbase Advanced, or Ndax Canada) using trade-only API keys with withdrawal permissions disabled, encrypted locally via Android Keystore."*
- **Regional / Country Availability Check:**
  - Verify Google Play's active *Cryptocurrency Exchanges & Software Wallets* country matrix before selecting worldwide distribution.
  - **Recommended initial rollout:** Target **Canada** first (where Ndax Canada, Kraken Pro, and Coinbase Advanced are supported and Seal It Inc. is registered), then expand country-by-country as you confirm local rules.

---

## 3. Foreground Service (`FOREGROUND_SERVICE_DATA_SYNC`) Declaration & 60-Second Video Script

### Play Console Justification Text
```text
LG Digital uses FOREGROUND_SERVICE_DATA_SYNC strictly for two user-initiated monitoring workflows:
1. AutopilotForegroundService: Runs user-started paper-mode strategy monitoring and market alerts with a persistent notification and instant Stop button.
2. SpotMonitorService: Runs user-started live spot session monitoring after exchange preflight checks, risk disclosure acknowledgment, and explicit "START LIVE" confirmation. Sessions are strictly capped (max 5 hours), display live status in a persistent notification, and include a one-tap "STOP ALL" control.

No background trading or data sync starts automatically without explicit user action.
```

### 60-Second Demo Video Shot List (Record on Play-Installed `2.5.25 / 52` Build)
1. **0:00–0:10** — Open LG Digital, show Paper Mode default and navigate to **Spot Autopilot**.
2. **0:10–0:22** — Show exchange connection screen highlighting **Kraken Pro / Coinbase Advanced / Ndax Canada** and the **Withdrawals OFF** safety notice.
3. **0:22–0:35** — Show the live preflight check, risk acknowledgment checkbox, and typing **`START LIVE`** to explicitly start monitoring.
4. **0:35–0:48** — Pull down the Android notification shade showing the persistent **`FOREGROUND_SERVICE_DATA_SYNC`** notification with live session status.
5. **0:48–1:00** — Tap **`STOP ALL`**, confirm the foreground notification clears immediately, and show the app returning cleanly to idle/Paper state.

---

## 4. Play Console → App Access (Reviewer Sign-In Instructions)

Paste into *App content → App access → Instructions* (paired with your dedicated verified Google Play reviewer email & password—never share developer/personal credentials):

```text
Open LG Digital, tap Sign In on the welcome screen, then tap "Google Play reviewer sign-in" and enter the dedicated credentials provided here.

This reviewer account automatically receives complimentary Elite access (no purchase required; billing checkout is disabled in review mode) and runs in enforced Non-Trading Reviewer Mode:
- You can inspect all authenticated screens, Live Spot setup UI (Kraken Pro, Coinbase Advanced, Ndax Canada), risk disclosures, Labs / Adaptive Miner, AI Market Analysis, and Cloud Sync without needing real exchange credentials or funds.
- Live exchange order submission and SpotMonitorService are hard-blocked for the reviewer session so no real money can ever be traded.
- To test order entry, limit/market fills, and cancellation behavior safely, tap "Open Offline Sample Trading Demo" inside Spot Autopilot or on the sign-in screen.
```

---

## 5. What's New (Release Notes for `2.5.25 / 52`)

```text
• Added optional Live Spot Mode for user-owned Kraken Pro, Coinbase Advanced, and Ndax Canada accounts using local AES-256 encrypted trade-only API keys (Withdrawals OFF).
• Added pre-session exchange preflight checks, explicit risk confirmation (START LIVE), session duration caps, and 1-tap STOP ALL controls.
• Paper Mode remains the default risk-free starting workspace with zero API keys required.
• General stability and notification permission improvements.
```

---

## 6. Phased Rollout Execution Checklist

1. **Wait 1–2 Weeks on `2.5.24 (51)`:** Build organic Play Store installs, ratings, and crash-free stability first.
2. **Verify Compliance:** Confirm Google Play Financial Features + Canadian non-custodial trade-only API rules with legal counsel.
3. **Internal → Closed Testing (`2.5.25 / 52`):** Upload the signed `2.5.25 (52)` AAB to Google Play **Internal Testing**, complete a real-device smoke test of both **Non-Trading Reviewer Mode** and **Customer Live Mode** (small order caps on Ndax/Kraken/Coinbase), then invite 10–25 trusted beta/Founder testers on **Closed Testing**.
4. **Update Play Console Forms & Assets:** Apply Sections 1–5 above, recapture screenshots from the signed `2.5.25 (52)` build, and upload the new 60-second FGS demo video.
5. **Promote to Production & Update Website:** Only after Google Play approves `2.5.25 (52)`, promote to Production (Canada first if desired) and update `lg-digital.ca` copy from `2.5.24` to `2.5.25`.
