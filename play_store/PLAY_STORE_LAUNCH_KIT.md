# LG Digital — Google Play Store Launch Kit (v2.5.5)

Ready-to-paste copy, Play Console form answers, asset specs, and launch checklist for **LG Digital** (`com.aistudio.lgdigital.kxrmqp`, `versionCode 32`, `versionName 2.5.5`).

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
LG Digital is a non-custodial cryptocurrency portfolio desk and automated risk-management companion for Android. Practice strategies in Paper Simulation mode with live market prices, or connect your own read-and-trade-only exchange API keys (Kraken Pro, Coinbase Advanced, KuCoin, Bitstamp, Binance Spot, and Gemini) directly from your device.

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

### What's New (Release Notes — v2.5.5, 459 / 500 chars)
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

| Play Console Question | Recommended Answer |
| :--- | :--- |
| Does your app collect or share any of the required user data types? | **Yes** (only when user opts into Google Sign-In / Cloud Sync) |
| Is all of the user data collected by your app encrypted in transit? | **Yes** (HTTPS/TLS enforced; `usesCleartextTraffic="false"`) |
| Do you provide a way for users to request that their data is deleted? | **Yes** — Both in-app (`Secure Settings → Account & Data Deletion`) and web (`https://lg-digital.ca/delete-account`) |
| **Personal Info → Name** | **Collected** (Optional; Google Sign-In display name) · Purpose: App functionality, Account management · Not shared · Not sold |
| **Personal Info → Email address** | **Collected** (Optional; Google Sign-In email) · Purpose: App functionality, Account management · Not shared · Not sold |
| **Personal Info → User IDs** | **Collected** (Optional; Firebase UID for owner-only Firestore sync) · Purpose: App functionality, Account management · Not shared · Not sold |
| **Financial Info** | **Not collected off-device by developer** (Exchange API keys stay encrypted locally in Android Keystore AES-256-GCM; never uploaded to LG Digital servers or Firestore) |
| **Photos / Videos / Camera** | **Not collected** (Optional camera QR scan is processed 100% on-device via ML Kit and discarded immediately) |
| **Third-party Ads / Tracking** | **No** (Zero ad SDKs, zero cross-app tracking, zero data brokering) |

---

## 4. Play Console — Financial Features Declaration

- **Financial Features Selection:** Select **Cryptocurrency exchange / trading software** (or **My app doesn't provide any financial features** only if Play Console scopes cryptocurrency specifically to custodial exchanges — if prompted for crypto/trading tools, select the non-custodial software / API client option or explain clearly in the notes):
- **Pasteable Explanation (if prompted for details):**
  > LG Digital is strictly a **non-custodial** software utility and market-analytics desk. LG Digital does not hold, custody, pool, transmit, or exchange user funds, fiat currency, or cryptocurrency, does not perform on-device cryptocurrency mining (Adaptive Miner provides remote read-only hardware/pool monitoring and educational profitability calculators only, with live hashpower purchasing disabled), and does not provide custodial wallets, lending, credit, or investment advice. Users may connect their own pre-existing Kraken Pro, Coinbase Advanced, KuCoin, Bitstamp, Binance Spot, or Gemini accounts via trade-only API keys (with withdrawals disabled) stored solely in local hardware-backed Android Keystore encryption on the user's device, or switch to Paper Simulation mode at any time.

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

Under **Policy → App content → App access**, select **All or some functionality is restricted** (or explain optional login) and paste:

```text
LG Digital works in full Paper Simulation mode without requiring any real exchange API keys or funds.

To review all features including optional Cloud Sync and AI Advisor:
1. Launch the app and either tap "Continue with Google" (standard Google Sign-In) or continue without signing in.
2. Live Kraken Pro mode is selected by default and stays safely locked until the user enters their own read/trade-only API keys. No exchange API keys are required to test charting, backtesting, AI research briefings, Adaptive Miner calculators, Autopilot strategy controls, Exit-Only drawdown settings, or CSV export.
3. To test full simulated order placement and rebalancing without real funds, tap the execution mode toggle to switch to **Paper Mode**, then open Trade → Order / Autopilot Risk Controls, or Vault → Export CSV.
```

---

## 7. Final Pre-Launch Engineering Checklist (Outside This Workspace)

1. **Deploy `web/` to `lg-digital.ca`**
   - Verify `https://lg-digital.ca/privacy`, `https://lg-digital.ca/terms`, `https://lg-digital.ca/delete-account`, `https://lg-digital.ca/tools`, `https://lg-digital.ca/hashrate-lab`, and `https://lg-digital.ca/healthz` all return HTTP `200` (with `"version": "2.5.5"` on `/healthz`).
   - Confirm `support@lg-digital.ca` receives mail cleanly.
2. **Export & Sign Release AAB**
   - Export the project or AAB from AI Studio (or open in Android Studio).
   - Generate your private **Play Store Upload Keystore** (`upload-keystore.jks`) locally and back it up securely offline.
   - Build and sign the release `.aab` (`bundleRelease`) with your upload key and upload it to Google Play Console with **Google Play App Signing** enabled.
3. **CRITICAL — Add Play App Signing SHA-1 & SHA-256 to Firebase Console**
   - In Play Console: **Setup → App signing → App signing key certificate** → copy both **SHA-1** and **SHA-256**.
   - In Firebase Console (project `gen-lang-client-0651956804`): **Project Settings → Your apps → Android (`com.aistudio.lgdigital.kxrmqp`) → Add fingerprint** → paste both SHA-1 and SHA-256.
   - *(Without this step, Google Sign-In works in debug builds but fails on Play Store downloads!)*
4. **Organization Account Verification & Internal Test Smoke Check**
   - Verify your **Google Play Organization** profile with your **D-U-N-S number**, registered business address, verified website (`https://lg-digital.ca`), domain support email (`support@lg-digital.ca`), and business Payments/Merchant profile.
   - Because Organization accounts skip the 12-tester / 14-day personal closed-testing gate, upload your signed AAB to **Internal Testing**, verify on your device (Google Sign-In, Cloud Sync, AI Advisor, Play Billing test checkout + Restore Purchases, Paper trade + CSV export, Background Autopilot notification + 1-tap Pause, and a small live Kraken dry run), and then submit directly to **Production**.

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
| **4** | **Exchange Configuration Screen** (6 Supported Venues + **Withdrawals OFF** badge + AES-256 Vault) | *"Connect 6 Exchanges · Withdrawals Always OFF"* | Directly reassures both Play reviewers and users about zero-custody security. |
| **5** | **NiceHash Web Portal & Verified Links Hub** (Desktop/Mobile toggle + live ping checkmarks) | *"Built-In NiceHash Portal & Live Diagnostics"* | Showcases the integrated mining portal & live link health tools. |
| **6** | **Online Setup & How-To Video Snippets** (Interactive walkthrough player open on a scene) | *"Interactive How-To Walkthroughs & Setup Help"* | Highlights guided onboarding & plain-English usability. |
| **7** | **Universal Miner & Pool Hub** (47 ASIC profiles + live CAD/USD kWh calculator, zero on-device mining) | *"Remote Pool Monitor & Live kWh ASIC Calculator"* | Clearly shows remote calculators/telemetry only (compliant with Play's no on-device mining rule). |
| **8** | **Vault & 1-Tap Tax CSV Export + Live AI Support** | *"1-Tap CSV Tax Ledger & Live AI Desk"* | Closes with high-value tax readiness and AI troubleshooting. |

### Play Store Screenshot Compliance Rules
- Never show guaranteed returns, "+500% profit" graphics, or fake dollar profit claims.
- Keep **Paper Mode** clearly visible on trading screenshots.
- Keep **No on-device mining** and **Non-custodial · Withdrawals OFF** framing accurate across every caption.


