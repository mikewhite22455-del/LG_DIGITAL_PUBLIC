# LG Digital — Google Play Store Launch Kit (v2.5.18)

Draft copy, proposed Play Console answers, asset specs, and launch checklist for **LG Digital** (`com.aistudio.lgdigital.kxrmqp`, `versionCode 45`, `versionName 2.5.18`).

---

## 1. Store Listing Copy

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
Explore cryptocurrency markets, practise paper trading and compare mining estimates in LG Digital.

Adaptive Agent lets you simulate orders, backtest strategies and review fees and performance. If you connect a compatible exchange and enable live trading, Autopilot can place real orders. Android may interrupt background monitoring. Stops and automated exits cannot guarantee a price or prevent losses.

Adaptive Miner lets you compare estimated mining revenue with costs such as power and pool fees. Actual payouts depend on your equipment, pool and market conditions.

Use Paper Mode to explore the app without funding an exchange account.
```

### What's New (Release Notes — v2.5.18)
```text
Added Android background timeout handling and clearer monitoring status. Improved Autopilot order recovery and stop handling, corrected paper trading fees and backtest reporting, and clarified mining estimates when quotes are missing or stale.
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

Complete the Financial features declaration. Describe live API order submission, automated trading, paper simulation, portfolio analytics and mining estimates. Confirm Canadian classification with Google before distribution. If its exchange or software wallet policy applies, resolve Canadian registration or accepted exemption documentation first. [Google Play policy](https://support.google.com/googleplay/android-developer/answer/16329703)

## 5. Play Console — Foreground Service (`dataSync`) Declaration

`AndroidManifest.xml` declares `AutopilotForegroundService` with `android:foregroundServiceType="dataSync"`.

- **Foreground Service Type:** `dataSync`
- Verify service eligibility, user initiation and notification controls on the exact Play build. Android 15+ limits background data sync. Reproduce timeout and restart with simulated orders, including a rejected foreground start.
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

```

Provide Google with a working reviewer access path for all restricted screens before submission. Keep exchange credentials out of the review account.

## 7. Internal testing

- Confirm unused version code and Play signing certificate. Test Google sign-in and App Check on a Play-installed build.
- Configure subscriptions lg_digital_pro (pro-monthly, pro-annual) and lg_digital_elite (elite-monthly, elite-annual), plus one-time lg_digital_founder_lifetime. Confirm pricing and offers before activation.
- Use license testers for pending, approved, declined, restored, refunded, cancelled and expired purchases. Verify access changes across restarts and account switches.
- Test in-app deletion and confirm email delivery to support@lg-digital.ca from the web request form. Verify cloud data removal and retention disclosures.
- Verify AI reporting and moderation, privacy disclosures for prompts and portfolio context, Data safety, content rating and ads declarations.
- Compare screenshots against the release build, check for personal data and verify the support inbox. Review the pre-launch report before production.
