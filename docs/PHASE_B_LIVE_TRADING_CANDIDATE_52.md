# LG Digital — Phase B Live Trading Candidate (`2.5.25 / 52`) Readiness & Compliance Guide

> **HOLD GATE — DO NOT SUBMIT UNTIL PHASE A (`2.5.24 / 51`) CLEARS GOOGLE PLAY REVIEW AND ALL PHASE B LEGAL/POLICY GATES BELOW ARE COMPLETED.**  
> **NO AUTOMATIC REGULATORY EXEMPTION:** Unlocking real exchange order submission on Android changes LG Digital's shipped financial capability boundary. Do **not** assume or claim automatic regulatory exemption from Google Play's Cryptocurrency Exchanges & Software Wallets policy or local securities/MSB/crypto rules. Verify Google Play Console's Financial Features questionnaire and regional country-by-country requirements with qualified legal counsel before submitting Phase B to any public track.

---

## 1. Release Artifact Identity

| Field | Phase B Candidate Value |
|---|---|
| Package (`applicationId`) | `com.aistudio.lgdigital.kxrmqp` |
| `versionName` / `versionCode` | **`2.5.25` / `52`** |
| Live Execution Gate (`BuildConfig.PARALLEL_DEVICE_SESSION`) | **`true`** in `release` (`DEBUG = false`); remains **`false`** in `debug` |
| Supported Spot Exchanges | **Kraken Pro**, **Coinbase Advanced**, **NDAX Canada** (user-supplied trade-only API keys, Withdrawals OFF, encrypted locally via Android Keystore AES-256-GCM) |
| Non-Trading Reviewer Mode | **Enforced in code** (`ReviewTrading.isReviewerNonTradingSession`): verified Google Play reviewer sessions can sign in and inspect the live trading UI + offline sample demo, while **all signed order submissions and `SpotMonitorService` are hard-blocked** at runtime and adapter layers |
| Public Website (`lg-digital.ca`) | **Intentionally kept on Phase A (`2.5.24`)** while Phase A (`2.5.24 / 51`) is under Google Play review — update `web/` public copy only after Phase A clears and Phase B submission is authorized |

---

## 2. What Changed in Phase B (`2.5.25 / 52`) vs. Phase A (`2.5.24 / 51`)

1. **Unlocked Release Live Trading Gate (`app/build.gradle.kts` & `ReviewTrading.kt`):**
   - `versionCode` bumped to **`52`**, `versionName` bumped to **`2.5.25`**.
   - `release` build sets `BuildConfig.PARALLEL_DEVICE_SESSION = true` while preserving `isMinifyEnabled = true`, `isShrinkResources = true`, `applicationId = "com.aistudio.lgdigital.kxrmqp"`, and existing `signingConfigs`.
   - `debug` builds keep `PARALLEL_DEVICE_SESSION = false`.
2. **Hard-Enforced Google Play Non-Trading Reviewer Mode (`PlayReviewerPolicy.java`, `PlayReviewerAuth.kt`, `ReviewTrading.kt`, `MainActivity.kt`, `WelcomeSignInScreen.kt`, `SpotSessionPanel.kt`, `SpotMonitorService.kt`):**
   - Dedicated verified Google Play reviewer accounts (`verifiedEmail && provider == "password" && lgPlayReviewer == true`) can sign in on Phase B to inspect every authenticated, paid, and live-trading UI screen without real funds or exchange credentials.
   - Entering a reviewer session immediately sets `ReviewTrading.setReviewerNonTradingSession(true)`, stops `SpotMonitorService`, forces `ExecutionMode.PAPER`, and blocks `ReviewTrading.requireEnabled()`, `SpotConnections` (Kraken/Coinbase/NDAX), `LiveTradingClient`, and `SpotMonitorService.begin(...)` from ever sending or starting live exchange orders.
   - Inside `SpotSessionPanel`, reviewer sessions display a clear **Google Play Reviewer Non-Trading Mode** banner with a direct button to launch the deterministic `ReviewTradingActivity` offline sample trading demo.
3. **Resolved Both Pre-Existing Android Lint Errors (0 Lint Errors):**
   - `AlertNotificationManager.kt` — added explicit inline `POST_NOTIFICATIONS` permission check on API 33+ and `SecurityException` handling before `NotificationManagerCompat.notify(...)`.
   - `PortfolioValueChart.kt` — replaced unused `BoxWithConstraints` with `Box`.

---

## 3. Mandatory Google Play Console Updates Required Before Submitting Phase B (`2.5.25 / 52`)

Do **not** reuse Phase A's "read-only / cannot submit real orders" store text or declarations for Phase B. Before submitting `2.5.25 (52)` to Production:

1. **Financial Features Declaration & Regional Compliance (CRITICAL):**
   - Re-complete Google Play Console → *App content → Financial features* for the live-order capability.
   - Accurately describe that LG Digital is a **non-custodial software interface** that connects to user-owned accounts on **Kraken Pro, Coinbase Advanced, and NDAX Canada** using user-supplied trade-only API keys (withdrawals/transfers disabled; LG Digital never holds custody of user funds or private wallet keys).
   - **Check Google Play's current Cryptocurrency Exchanges & Software Wallets policy** (`answer/16329703`) and country availability requirements: confirm whether Google Play requires specific financial declarations, country exclusions (e.g., limiting distribution initially to compliant jurisdictions such as Canada where verified), or licensing documentation before rolling out live order submission. Never assert automatic exemption without confirming against Google Play's active policy and legal advice.
2. **Store Listing Copy & Screenshots:**
   - Update Play Store short/full description so it accurately reflects **both Paper Simulation Mode and optional Live Spot Execution (Kraken Pro, Coinbase Advanced, NDAX Canada with trade-only API keys, Withdrawals OFF, AES-256 local encryption, and explicit per-session risk confirmation)**.
   - Include clear risk disclosures (no guaranteed profits; software-only exits can be interrupted by device/network/Android timeout; stopping monitoring does not cancel open exchange orders).
   - Recapture fresh screenshots from the signed Play-installed `2.5.25 (52)` build showing Paper Mode, Live Exchange Setup (3 exchanges, Withdrawals OFF), Spot Autopilot preflight/confirmation, AI briefings, and remote mining boundaries.
3. **Foreground Service (`FOREGROUND_SERVICE_DATA_SYNC`) Declaration & Video:**
   - Update the FGS justification to cover **both** `AutopilotForegroundService` (user-started paper/adaptive monitoring) **and** `SpotMonitorService` (user-started live spot monitoring after account preflight, risk acknowledgment checkbox, and typing `START LIVE`, capped at 5 hours with persistent notification and 1-tap `STOP ALL` control).
   - Record a fresh demonstration video from the Play-installed `2.5.25 (52)` build showing start, persistent notification, live/paper status updates, `STOP ALL`, and timeout behavior.
4. **Reviewer Access Instructions (Play Console → App content → Sign in details):**
   - Keep the dedicated verified Google Play reviewer credentials active and update the instructions to note:
     > *"Sign in using Google Play reviewer sign-in with the dedicated credentials provided. On this release, the reviewer account automatically runs in Non-Trading Reviewer Mode with complimentary Elite access — you can inspect all live trading screens, exchange selection, coin presets, risk disclosures, Labs, AI Market Analysis, and Cloud Sync without real exchange credentials or funds. Use 'Open Offline Sample Trading Demo' (inside Spot Autopilot or on the sign-in screen) to test deterministic market/limit/cancel orders."*
5. **Real-Device QA on Signed `2.5.25 (52)` Build (S26 / Internal Testing Track First):**
   - Test **Non-Trading Reviewer Mode** end-to-end on a Play-installed build: confirm reviewer can open `SpotSessionPanel`, sees the Non-Trading Reviewer Mode banner, cannot start `SpotMonitorService`, cannot toggle `ExecutionMode.LIVE`, and can launch the offline sample demo.
   - Test **Customer Live Mode** with a small controlled test on Kraken/Coinbase/NDAX trade-only keys (Withdrawals OFF): verify preflight, 2-minute preflight expiry guard, checkbox + `START LIVE` confirmation, persistent notification, `STOP ALL`, and clean Paper Mode fallback.
6. **Website Parity Update (`lg-digital.ca`):**
   - Only **after** Phase A clears and you are ready to submit Phase B, update `web/` version strings (`2.5.25`) and public Android feature copy to match Phase B (while keeping the browser Paper Desk simulation-only).
