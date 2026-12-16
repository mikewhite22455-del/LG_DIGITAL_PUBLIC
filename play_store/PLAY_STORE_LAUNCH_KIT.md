# LG Digital — Google Play Store Launch Kit (v2.5.21)

Ready-to-paste copy, Play Console form answers, asset specs, and launch checklist for **LG Digital** (`com.aistudio.lgdigital.kxrmqp`, `versionCode 48`, `versionName 2.5.21`).

---

## 1. Store Listing Copy (Play Policy Compliant)

### App Name (10 / 30 characters)
```text
LG Digital
```

### Short Description (78 / 80 characters)
```text
Non-custodial crypto portfolio desk with adaptive risk controls & paper trading
```

### Full Description
```text
LG Digital is a non-custodial cryptocurrency portfolio desk and automated risk-management companion for Android. Practice strategies in Paper Simulation mode with live market prices, or connect your own trade-only exchange API keys (Kraken Pro, Coinbase Advanced, and NDAX Canada) directly from your device.

KEY CAPABILITIES

• Paper Simulation & Strategy Backtesting
Test moving-average crossovers, momentum, RSI, Bollinger, and adaptive strategy profiles against real-time spot feeds before risking capital. Track realized and unrealized P&L across custom sub-portfolios.

• Adaptive Autopilot & Protective Exit Controls
Configure per-asset stop-loss, trailing stop, take-profit, and portfolio drawdown limits. When a max-drawdown guard is reached, LG Digital enters Exit-Only mode—blocking new buy entries while keeping protective exit monitoring active for existing holdings.

• Exchange-Native Risk & Execution Safeguards
Arm optional exchange-native resting stop-loss orders on Kraken Pro so downside protection remains active even if your device loses power or connectivity. Pre-trade live spread checks help guard entries against wide order-book slippage.

• Hardware-Backed Local Security
Your exchange API credentials stay encrypted locally on your device using Android Keystore AES-256-GCM and are never uploaded to LG Digital servers. Optional biometric lock protects live order controls.

• AI Market Research & Portfolio Insights
Use built-in AI briefings to review technical structure, volatility regimes, and risk exposure across your watchlist and holdings.

• Zero-Permission CSV Export & Home Widgets
Export your trade ledger and P&L history directly to CSV using Android's system document picker without broad storage permissions. Monitor live quotes and portfolio balance from your home screen with customizable widgets.

• Adaptive Miner & Remote Rig Intelligence (No On-Device Mining)
Monitor external ASIC, GPU, and CPU workers remotely via read-only pool APIs (ViaBTC, F2Pool, AntPool, Foundry, Luxor, Braiins, 2Miners, and NiceHash), compare pool payouts, model time-of-use electricity costs, and rank 47 ASIC hardware profiles in CAD or USD. LG Digital never mines cryptocurrency on your phone.

• Optional Google Sign-In Cloud Sync
Sign in with Google to sync workspaces, watchlists, virtual mining logs, and alert rules privately to your own account. Exchange API secrets are never synced to the cloud.

IMPORTANT DISCLOSURE
LG Digital is a non-custodial software tool and does not hold, custody, or transmit user funds, perform on-device mining, or provide financial, tax, or investment advice. Cryptocurrency trading and mining involve substantial risk of loss. Always configure exchange API keys with withdrawals disabled.
```

### What's New (Release Notes — v2.5.21, 474 / 500 chars)
```text
• Unlocked Live Mode & Adaptive Autopilot across all 3 direct spot exchanges: Kraken Pro, Coinbase Advanced (CDP ECDSA JWT), and NDAX Canada.
• Updated custom LG Digital Coin adaptive launcher icon & Play Store emblem with full-bleed safe-zone framing.
• Includes Beginner's 5-Step Start-Here Guide (Withdrawals OFF), Built-in NiceHash Web Portal, live pool & ASIC calculators, and Gemini AI Market Desk chat.
• Hardened AES-256 vault backup exclusion rules for Android 12–16.
```

---

## 2. Store Listing Details & URLs

- **App Category:** Finance (or Tools — Finance is recommended; requires Financial Features declaration below)
- **Website:** `https://lg-digital.ca`
- **Privacy Policy URL:** `https://lg-digital.ca/privacy`
- **Account Deletion URL:** `https://lg-digital.ca/delete-account`
- **Terms & Risk Disclosure URL:** `https://lg-digital.ca/terms`
- **Support Email:** `lyle.gough@lg-digital.ca` (Legal Entity: **Seal It Inc.**, Canada)
- **Feature Graphic Asset:** `play_store/feature_graphic_1024x500.png` (exact `1024 × 500` 24-bit PNG, no alpha)
- **App Icon Asset:** `play_store/app_icon_512x512.png` (exact `512 × 512` 32-bit PNG)

---

## 3. Play Console — Data Safety Form Answers

Answer from **actual app behavior**, not aspirational marketing copy.

| Play Console Question | Recommended Answer |
| :--- | :--- |
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data collected by your app encrypted in transit? | **Yes** (HTTPS/TLS; `usesCleartextTraffic="false"`) |
| Do you provide a way for users to request that their data is deleted? | **Yes** — In-app (`Secure Settings → Account & Data Deletion`) and web (`https://lg-digital.ca/delete-account`). Cloud wipe failures are reported honestly; re-authentication may be required. |
| **Personal Info → Name** | **Collected** (Optional; Google Sign-In display name) · App functionality, Account management · Not shared · Not sold |
| **Personal Info → Email address** | **Collected** (Optional; Google Sign-In email) · App functionality, Account management · Not shared · Not sold |
| **Personal Info → User IDs** | **Collected** (Optional; Firebase UID for owner-only Firestore sync) · App functionality, Account management · Not shared · Not sold |
| **Financial Info → User payment info** | **Collected by Google Play** for subscriptions (Play Billing). LG Digital does not collect card numbers. |
| **Financial Info → Other financial info** | **Processed on-device / optionally sent to Firebase AI when the user requests AI portfolio insights** — paper/live holdings, cash, and equity context may be included in AI prompts. Exchange API **secrets** stay in the on-device AES-256-GCM vault and are **never** uploaded to LG Digital servers or Firestore. Declare portfolio/holdings processing if Play Console asks about financial info used for app functionality / personalization. |
| **App activity / In-app search / Other actions** | AI Advisor prompts the user types are sent to **Firebase AI** (Google) to generate responses. |
| **Photos / Videos / Camera** | **Not collected** (Optional camera QR scan is processed on-device via ML Kit and discarded) |
| **Device or other IDs** | App Check / reCAPTCHA Enterprise attestation tokens · App functionality / fraud prevention · Handled by Google reCAPTCHA Enterprise / Firebase App Check |
| **Third-party Ads / Tracking** | **No** (Zero ad SDKs, zero cross-app tracking, zero data brokering) |

**Sign-in honesty for reviewers:** Only **Google Sign-In** (via Jetpack Credential Manager + Firebase Auth) creates a verified cloud account. **Paper Mode** is a local unverified profile (no cloud identity). Social links are community links only — not sign-in providers.

---

## 4. Play Console — Financial Features Declaration

- **Financial Features Selection:** Select **Cryptocurrency exchange / trading software** (non-custodial client). Do **not** claim “no financial features” — the app supports paper trading, live trade-only API execution, subscriptions, and portfolio analytics.
- **Pasteable Explanation (if prompted for details):**
  > LG Digital (operated by Seal It Inc.) is a **non-custodial** cryptocurrency portfolio and risk-management desk. It does not hold, custody, pool, transmit, or exchange user funds, and does not provide custodial wallets, lending, credit, or investment advice. Users may practice in Paper Simulation mode or connect their own pre-existing Kraken Pro, Coinbase Advanced, or NDAX Canada accounts via trade-only API keys (withdrawals disabled) stored only in local Android Keystore encryption on the device. Optional Google Play subscriptions unlock membership tiers. Adaptive Miner provides remote read-only pool/hardware monitoring and educational calculators only — LG Digital never mines cryptocurrency on the phone. Authorized NiceHash checkout (when enabled) opens official NiceHash URLs after quote/spend-cap checks; LG never calls NiceHash private order, pool-switch, or withdrawal APIs.

---

## 5. Play Console — Foreground Service (`dataSync`) Declaration

`AndroidManifest.xml` declares `AutopilotForegroundService` and `SpotMonitorService` with `android:foregroundServiceType="dataSync"`.

- **Foreground Service Type:** `dataSync`
- **User-Initiated & Visible:** Yes — starts **only** when the user explicitly toggles Background Autopilot or Spot Autopilot ON, displays a persistent notification showing live status, and includes a 1-tap **Pause / Stop all** action directly on the notification.
- **Pasteable Justification:**
  > Users can explicitly enable Background Adaptive Autopilot so the app continuously fetches live exchange market quotes and monitors existing cryptocurrency holdings against user-configured stop-loss, trailing-stop, take-profit, and drawdown thresholds while the screen is off or another app is open. Deferrable schedulers (such as WorkManager's 15-minute minimum interval) cannot execute timely protective exits during sudden crypto market volatility. A persistent notification stays visible at all times with live status and a one-tap Pause control so the user remains in full control.
- **Demo Video Checklist (15–30 seconds if Play Console requests a video link):**
  1. Open LG Digital → switch to **Trade** or **Dashboard** in Paper Mode.
  2. Tap the **Background Autopilot** toggle ON.
  3. Pull down the Android notification shade to clearly show the ongoing LG Digital Autopilot notification.
  4. Tap **Pause** on the notification to show it immediately stops the foreground service and dismisses the notification.

---

## 6. Play Console — App Access (Play Reviewer Instructions)

Under **Policy → App content → App access**, select **All or some functionality is restricted** and paste:

```text
LG Digital reviewer access (no personal funds or exchange keys required)

PRIMARY PATH — Paper Mode (covers most features):
1. Launch the app → tap “Continue in Paper Mode (local profile)”.
2. Confirm the desk shows Paper / simulation mode.
3. Review: Dashboard quotes, Trade charts + paper orders, Autopilot risk controls (Exit-Only), Adaptive Miner calculators, Vault CSV export, membership plan UI.

VERIFIED ACCOUNT PATH — Google Sign-In (Cloud Sync + account deletion):
1. Tap “Continue with Google” using any test Google account.
2. Open Secure Settings → confirm Cloud Sync surfaces and Account & Data Deletion.
3. Optional: exercise AI Advisor in Paper Mode (prompts may include portfolio context).

PREMIUM / BILLING:
1. Add the reviewer Google account as a Play License tester.
2. Open Membership & Billing → purchase a test subscription (or use license-tester free checkout) → Restore Purchases.
3. No real exchange API keys are required for premium UI review.

LIVE EXCHANGE TRADING:
Locked until the reviewer enters their own trade-only API keys in Exchange Configuration (withdrawals off). Do not require funded accounts for approval — Paper Mode is sufficient for functional review.
```

**Also attach:** a short Internal Testing video covering Paper Mode entry, one paper order, Autopilot notification Pause, membership screen, and Delete Account confirmation dialog.

---

## 6B. Play Console — Remaining App Content Declarations (Quick-Click Reference)

Every other required screen under **Policy → App content** in Google Play Console:

| Play Console Screen | Exact Selection / Answer |
| :--- | :--- |
| **Ads** | **No, my app does not contain ads** (zero ad SDKs or ad networks). |
| **Advertising ID (`AD_ID`)** | **No** — verified from the merged release manifest (`com.google.android.gms.permission.AD_ID` is NOT present). |
| **Target Audience & Content** | **18 and over ONLY** *(Critical: never select under-18 for a cryptocurrency app—selecting children triggers Families Policy review).* |
| **Content Rating (IARC)** | Category: **Utility, Productivity, Communication, or Other** (or Finance). Answer **No** to Violence, Sexuality, Language, Controlled Substances, Gambling/Simulated Gambling, and Public User-Generated Social Feeds. Answer **Yes** to **Digital Purchases** (optional Google Play subscriptions) and **Shares location** = **No**. |
| **News Apps** | **No** (market prices and AI briefings are portfolio tools, not a news publisher). |
| **COVID-19 Contact Tracing / Status** | **No** — my app is not a publicly available COVID-19 contact tracing or status app. |
| **Health Apps** | **No** — my app does not have any health features. |
| **Government Apps** | **No** — not affiliated with or developed on behalf of any government entity. |
| **Merged Release Permissions (Verified)** | Only `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA` (optional QR scan), `USE_BIOMETRIC`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC`, and `com.android.vending.BILLING`. Zero broad storage, location, overlay, or `AD_ID` permissions. |
| **Android 12–16 Backup Security (Verified)** | `allowBackup="false"` + `@xml/data_extraction_rules` + `@xml/backup_rules` strictly exclude Keystore/SharedPreferences/Room DB from cloud backup and device-to-device transfer. |

---

## 7. Final Pre-Launch Engineering Checklist (Outside This Workspace)

1. **Deploy `web/` to `lg-digital.ca`**
   - Verify `https://lg-digital.ca/privacy`, `https://lg-digital.ca/terms`, `https://lg-digital.ca/delete-account`, `https://lg-digital.ca/tools`, `https://lg-digital.ca/hashrate-lab`, `https://lg-digital.ca/share`, and `https://lg-digital.ca/healthz` all return HTTP `200` (with `"version": "2.5.21"` on `/healthz`).
   - Confirm `lyle.gough@lg-digital.ca` receives mail cleanly.
   - Keep `/api/live/order` and `/api/live/account` gated by `LG_LIVE_API_TOKEN` or owner auth — do not expose funded server keys publicly.
2. **Export & Sign Release AAB**
   - Build `bundleRelease` with your **Play upload keystore** (never commit keystores).
   - Confirm the CI/Play build does **not** inject real exchange API secrets into `.env` / BuildConfig (placeholders only; vault-only at runtime).
3. **CRITICAL — Add Play App Signing SHA-1 & SHA-256 to Firebase Console**
   - Play Console → **Setup → App signing** → copy **SHA-1** and **SHA-256**.
   - Firebase project `gen-lang-client-0651956804` → Android app `com.aistudio.lgdigital.kxrmqp` → Add both fingerprints (SHA-1 for Google Sign-In; SHA-256 required for Play Integrity App Check).
   - Current upload / sideload release signing certificate (CI production keystore, `CN=LYLE GOUGH`):
     - SHA-1: `6E:06:89:BE:E7:18:09:8B:BD:C7:1B:2B:1F:85:06:5B:5E:F6:9B:6C`
     - SHA-256: `72:CC:D0:F0:0B:95:62:B6:96:C5:47:19:C3:05:CE:09:EE:F0:53:CC:05:45:1E:A9:6C:FC:3B:E7:70:96:00:38`
   - **AI Chat App Check defaults to Play Integrity.** Sideloaded APKs work when App Check advanced settings set PLAY_RECOGNIZED / LICENSED to **Not required** and device integrity to **Device integrity**. See `docs/APP_CHECK_RELEASE_BLOCKER.md`.
4. **Firebase Auth + App Check**
   - Confirm **Google Sign-In** is enabled in Firebase Authentication (already provisioned).
   - Verify Play Integrity for Google Play installs and package-restricted Android reCAPTCHA Enterprise for direct installs. Test each distribution separately.
   - Confirm Web App Check key allowlists `lg-digital.ca` and `www.lg-digital.ca`.
   - Add `lg-digital.ca` and `www.lg-digital.ca` to Firebase Auth **Authorized domains** if web Google Sign-In is required.
5. **Internal Testing smoke (Play-installed build)**
   - Google Sign-In
   - Cloud Sync read/write
   - Sign-out
   - Account deletion (including reauth path if prompted)
   - Play Billing test purchase + Restore
   - Paper trade + CSV export
   - Background Autopilot notification + Pause
   - Adaptive Miner calculators (confirm no on-device mining claims in UI)
6. **Organization profile**
   - Seal It Inc. D-U-N-S, business address, `https://lg-digital.ca`, `lyle.gough@lg-digital.ca`, Payments profile.

---


## 8. Google Play Billing Subscription Setup (Play Console)

LG Digital is wired to **Google Play Billing Library 8.0.0** (`PlayBillingManager.kt`). After uploading your first signed AAB to Internal Testing in Play Console, create these two subscriptions under **Monetize with Play → Products → Subscriptions**:

| Tier | Subscription Product ID | Base Plan ID | Billing Period | Suggested Price (USD) |
| :--- | :--- | :--- | :--- | :--- |
| **Pro Trader** | `lg_digital_pro` | `pro-monthly` | Monthly (`P1M`) | `$29.99 / month` |
| **Pro Trader** | `lg_digital_pro` | `pro-annual` | Yearly (`P1Y`) | `$287.90 / year` (20% off) |
| **Elite Desk** | `lg_digital_elite` | `elite-monthly` | Monthly (`P1M`) | `$79.99 / month` |
| **Elite Desk** | `lg_digital_elite` | `elite-annual` | Yearly (`P1Y`) | `$767.90 / year` (20% off) |

### Recommended Play Console Setup Steps
1. **Activate every Base Plan** in Play Console (draft base plans will not appear in the app).
2. *(Optional — High Conversion)* Add a **7-Day Free Trial** offer under each base plan (`New customers only`). LG Digital automatically detects eligible trial offers from Google Play and displays a trial badge on the plan card.
3. **Add yourself as a License Tester** (*Play Console → Setup → License testing*) so you can run free test checkouts, upgrade/downgrade switches, pending payments, and Restore Purchases on your phone without being charged real money.
4. **Enroll in the 15% Service Fee Tier** (*Play Console → Associated developer accounts / 15% service fee*) so Google Play takes 15% instead of 30% on your first $1M/year in revenue.

---

## 9. Play Store Graphics & 8 Ready-to-Upload Screenshots

### Pre-Built Store Graphics (Verified Exact Specs in `play_store/`)
- **App Icon:** `play_store/app_icon_512x512.png` (`512 × 512` 8-bit RGBA PNG — upload under *Main store listing → App icon*)
- **Feature Graphic:** `play_store/feature_graphic_1024x500.png` (`1024 × 500` 8-bit RGB PNG — upload under *Main store listing → Feature graphic*)

### 8 Ready-to-Upload Framed Phone Screenshots (`play_store/screenshots/framed/`, exact `1080 × 1920` 8-bit sRGB PNG)
Upload in this exact order under *Main store listing → Phone screenshots*:

| # | Ready File in `play_store/screenshots/framed/` | Screen Highlight |
|---|---|---|
| **1** | `01_live_telemetry_scanner_1080x1920.png` | Home dashboard, Paper Mode telemetry, live spot quotes & scanner |
| **2** | `02_live_spot_markets_1080x1920.png` | Live spot market feeds & price action across supported venues |
| **3** | `03_automated_risk_controls_1080x1920.png` | Adaptive Autopilot risk guards, Exit-Only & trailing stop controls |
| **4** | *(Retake needed — do NOT upload old `04_eight_exchanges...`)* | 3 supported exchanges (Kraken Pro, Coinbase Advanced, NDAX Canada) with Trade-Only API & QR setup (Withdrawals OFF) |
| **5** | `05_aes256_hardware_vault_1080x1920.png` | On-device AES-256-GCM hardware vault & biometric security |
| **6** | `06_beginner_5_step_guide_1080x1920.png` | Beginner's 5-Step Start-Here Guide & interactive walkthroughs |
| **7** | `07_paper_portfolio_analytics_1080x1920.png` | Paper Mode portfolio analytics, P&L ledger & CSV export |
| **8** | `08_adaptive_miner_nicehash_1080x1920.png` | Adaptive Miner remote pool monitor & NiceHash portal (no on-device mining) |

### Play Store Screenshot Compliance Rules (Verified)
- Zero guaranteed returns, "+500% profit" graphics, or real-money profit claims.
- Paper Mode clearly shown on trading screens; zero personal balances or API secrets exposed.
- Non-custodial (`Withdrawals OFF`) and remote-only mining framing kept accurate across all 8 images.



