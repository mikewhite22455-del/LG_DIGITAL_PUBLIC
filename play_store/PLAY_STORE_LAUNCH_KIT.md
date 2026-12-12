# LG Digital — Google Play Store Launch Kit (v2.5.7)

Ready-to-paste copy, Play Console form answers, asset specs, and launch checklist for **LG Digital** (`com.aistudio.lgdigital.kxrmqp`, `versionCode 34`, `versionName 2.5.7`).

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
LG Digital is a non-custodial cryptocurrency portfolio desk and automated risk-management companion for Android. Practice strategies in Paper Simulation mode with live market prices, or connect your own read-and-trade-only exchange API keys (Kraken Pro, Coinbase Advanced, KuCoin, Bitstamp, Binance Spot, Gemini, NDAX Canada, or non-custodial dYdX v4) directly from your device.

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

### What's New (Release Notes — v2.5.7, 459 / 500 chars)
```text
• Added a 5-Step Beginner's Start-Here Guide (from online banking to signing up on an exchange, how exchanges work, what LG Digital does, and connecting a Trade-Only API key with Withdrawals disabled) with interactive animated video walkthroughs.
• Added Built-in NiceHash Web Portal (Desktop/Mobile toggle & bookmarks), Live Links & Ping diagnostics, Online Setup & How-To Video Snippets, and live AI Support chat.
• Streamlined Miner & Pool hub for any hardware.
```

---

## 2. Store Listing Details & URLs

- **App Category:** Finance (or Tools — Finance is recommended; requires Financial Features declaration below)
- **Website:** `https://lg-digital.ca`
- **Privacy Policy URL:** `https://lg-digital.ca/privacy`
- **Account Deletion URL:** `https://lg-digital.ca/delete-account`
- **Terms & Risk Disclosure URL:** `https://lg-digital.ca/terms`
- **Support Email:** `support@lg-digital.ca`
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
  > LG Digital is a **non-custodial** cryptocurrency portfolio and risk-management desk. It does not hold, custody, pool, transmit, or exchange user funds, and does not provide custodial wallets, lending, credit, or investment advice. Users may practice in Paper Simulation mode or connect their own pre-existing Kraken Pro, Coinbase Advanced, KuCoin, Bitstamp, Binance Spot, Gemini, NDAX Canada, or non-custodial dYdX v4 accounts via trade-only API keys (withdrawals disabled) or read-only wallet addresses stored only in local Android Keystore encryption on the device. Optional Google Play subscriptions unlock membership tiers. Adaptive Miner provides remote read-only pool/hardware monitoring and educational calculators only — LG Digital never mines cryptocurrency on the phone. Authorized NiceHash checkout (when enabled) opens official NiceHash URLs after quote/spend-cap checks; LG never calls NiceHash private order, pool-switch, or withdrawal APIs.

---

## 5. Play Console — Foreground Service (`dataSync`) Declaration

`AndroidManifest.xml` declares `AutopilotForegroundService` with `android:foregroundServiceType="dataSync"`.

- **Foreground Service Type:** `dataSync`
- **User-Initiated & Visible:** Yes — starts **only** when the user explicitly toggles Background Autopilot ON, displays a persistent notification showing live status, and includes a 1-tap **Pause** action directly on the notification.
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


## 7. Final Pre-Launch Engineering Checklist (Outside This Workspace)

1. **Deploy `web/` to `lg-digital.ca`**
   - Verify `https://lg-digital.ca/privacy`, `https://lg-digital.ca/terms`, `https://lg-digital.ca/delete-account`, `https://lg-digital.ca/tools`, `https://lg-digital.ca/hashrate-lab`, and `https://lg-digital.ca/healthz` all return HTTP `200` (with `"version": "2.5.7"` on `/healthz`).
   - Confirm `support@lg-digital.ca` receives mail cleanly.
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
   - Confirm Play Integrity App Check registration includes the production SHA-256 above; keep Android reCAPTCHA key `6LeVgCwuAAAAAAcfkBl6iwC8STAZtZl7fP-ieyeM` as fallback (`app_check_android_provider=recaptcha`).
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
   - D-U-N-S, business address, `https://lg-digital.ca`, `support@lg-digital.ca`, Payments profile.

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

## 9. Play Store Graphics & 8-Screenshot Capture Plan

### Pre-Built Store Graphics (Already Ready in `play_store/`)
- **App Icon:** `play_store/app_icon_512x512.png` (`512 × 512` PNG — upload under *Main store listing → App icon*)
- **Feature Graphic:** `play_store/feature_graphic_1024x500.png` (`1024 × 500` PNG — upload under *Main store listing → Feature graphic*)

### Exact 8 Phone Screenshots to Capture (Portrait `1080 × 1920`, Paper Mode Active)
Capture these 8 screens cleanly in **Paper Mode** (so no private balances or real API keys ever appear). Optionally add a clean top headline banner in Canva/Figma using the Play-compliant captions below:

| # | Screen in LG Digital | Recommended Caption Overlay | Why It Converts & Passes Review |
|---|---|---|---|
| **1** | **Home Dashboard** (Paper Mode badge + live BTC/ETH/SOL/KAS cards + Beginner's 5-Step Guide card) | *"Practice Crypto Risk-Free in Paper Mode"* | Immediately proves non-custodial Paper Simulation mode + clean M3 UI. |
| **2** | **Beginner's 5-Step Start-Here Guide** (Expanded Step 2 showing exchange cards + Step 5 API Video button) | *"New to Crypto? Start Here in 5 Steps"* | Shows beginner accessibility & highlights exchange partner value to BD teams. |
| **3** | **Trade Desk + Candlestick Chart** (RSI(14), Stop-Loss / Trailing Stop, Live Spread Guard) | *"Trade-Only Controls & Adaptive Risk Guards"* | Demonstrates serious market analytics without making profit guarantees. |
| **4** | **Exchange Configuration Screen** (8 Supported Venues + **Withdrawals OFF** badge + AES-256 Vault) | *"Connect 8 Exchanges · Withdrawals Always OFF"* | Directly reassures both Play reviewers and users about zero-custody security. |
| **5** | **NiceHash Web Portal & Verified Links Hub** (Desktop/Mobile toggle + live ping checkmarks) | *"Built-In NiceHash Portal & Live Diagnostics"* | Showcases the integrated mining portal & live link health tools. |
| **6** | **Online Setup & How-To Video Snippets** (Interactive walkthrough player open on a scene) | *"Interactive How-To Walkthroughs & Setup Help"* | Highlights guided onboarding & plain-English usability. |
| **7** | **Universal Miner & Pool Hub** (47 ASIC profiles + live CAD/USD kWh calculator, zero on-device mining) | *"Remote Pool Monitor & Live kWh ASIC Calculator"* | Clearly shows remote calculators/telemetry only (compliant with Play's no on-device mining rule). |
| **8** | **Vault & 1-Tap Tax CSV Export + Live AI Support** | *"1-Tap CSV Tax Ledger & Live AI Desk"* | Closes with high-value tax readiness and AI troubleshooting. |

### Play Store Screenshot Compliance Rules
- Never show guaranteed returns, "+500% profit" graphics, or fake dollar profit claims.
- Keep **Paper Mode** clearly visible on trading screenshots.
- Keep **No on-device mining** and **Non-custodial · Withdrawals OFF** framing accurate across every caption.


