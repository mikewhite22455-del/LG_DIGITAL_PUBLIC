# LG Digital Windows Desktop (RC1) — Morning Review Report

**Status:** Ready for your morning visual & technical review.  
**Live Website (`web/`) & Google Play Android (`app/`):** **Untouched — nothing published or deployed.**

---

## 1. Quick Review Files (Open These First)
1. **Interactive Visual Preview (Open in any Browser):**  
   `exports/lg-digital-windows-desktop/preview/lg-digital-desktop-preview.html`  
   Double-click on your PC to click through the native-Android-matched **Oceanic Gold** UI, **Start Here Walkthrough**, **Adaptive Agent Paper Spot Desk** (live Canvas chart + $10,000 simulated equity), **Any-Rig Mining Lab** (10 presets + Custom Rig + NiceHash comparison), **3-Exchange Verification Matrix**, **On-Device Vault**, **Stripe Pro/Elite**, and **`STOP ALL`** kill switch.
2. **Complete Windows Desktop Source ZIP:**  
   `exports/lg-digital-windows-desktop/lg-digital-windows-desktop-source.zip`
3. **GitHub Actions Clean-Windows Installer Workflow:**  
   `exports/lg-digital-windows-desktop/ci/build-windows-installer.yml`

---

## 2. What Passed (Verified Automated Checks)
- **Existing Stripe Bridge Reused (Not Rebuilt):** Connects cleanly to your existing server-side Stripe → Firestore Cloud Functions (`stripeWebhook`, `stripeCheckout`, `stripePortal`) and named Firestore database (`ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df`), failing closed to `free` on unverified, canceled, or expired accounts (`8/8` backend bridge tests + `5/5` desktop tests passing).
- **Encrypted On-Device Exchange Vault:** Secrets are encrypted strictly in the Electron main process using Windows DPAPI (`safeStorage`, with AES-256-GCM fallback in headless test environments), verified never to touch disk in plaintext, never returned raw to the UI, and strictly requiring **Withdrawals OFF** confirmation (plus numeric User ID for NDAX).
- **Kraken Pro, Coinbase Advanced & NDAX Canada Zero-Real-Funds Certification (15/15 Checks Passed):**
  - **Order Placement:** Signed spot limit order payloads accepted across all 3 exchanges without real funds.
  - **Fill Reconciliation:** Partial → Full fill transitions, average fill price, and fee calculations verified across all 3 exchanges.
  - **Cancellation:** Open order cancellation + idempotent retry verified across all 3 exchanges.
  - **Disconnect / Crash Recovery:** Simulated mid-flight network timeouts recovered via open-order lookup and idempotent `clientOrderId` with **zero duplicate orders** across all 3 exchanges.
  - **Withdrawal Blocking:** Forbidden withdrawal endpoints (`Withdraw`, `/withdrawals`, `CreateWithdrawTicket`) hard-blocked before any network transport.
- **Safety & UX Defaults Verified:**
  - Boots into **Paper Mode** by default on every launch.
  - Explicit **Live-Mode Opt-In** (fresh preflight + risk disclosure + typing `START LIVE`) enforced.
  - Persistent top-bar **`STOP ALL`** emergency kill switch immediately forces Paper Mode, clears live opt-in, and cancels open paper orders.
  - **Any-Rig Mining Lab** verified across 10 hardware presets (ASIC, Home Solo Bitaxe, GPU, CPU) plus arbitrary Custom Rig inputs (`H/s`–`PH/s`), Ontario/Hydro Time-of-Use rates, and Direct Pool vs. NiceHash comparison.
  - Multi-resolution Windows app icon (`build/icon.ico`) generated from your native Android `lg_digital_emblem.png`.

---

## 3. What Is Still Locked (Intentionally Held Pending Your Sign-Off)
1. **Live Network Order Dispatch (`LIVE_NETWORK_DISPATCH_LOCKED = true`):** Real-money order dispatch stays hard-locked in RC1 even after zero-funds checks pass, until you finish clean-PC installer testing and authorize flipping the release lock.
2. **Windows `.exe` Installer Compilation & Clean-PC Execution:** Because AI Studio runs on Linux, the Windows NSIS Installer (`LG-Digital-Desktop-Setup-1.0.0-rc1-x64.exe`) and Portable `.exe` have been configured and test-verified in source, and still need to be compiled on a Windows PC (`npm install && npm run build:win`) or via the included GitHub Actions `windows-latest` workflow (which also runs an automated clean-Windows silent install & uninstall check).
3. **Production Stripe Secrets & Cloud Functions Deploy:** Your server-side Stripe bridge is tested and staged locally, still waiting for your live Stripe secrets (`STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `STRIPE_PRICE_PRO`, `STRIPE_PRICE_ELITE`, `STRIPE_ALLOWED_ORIGINS`) and your deploy approval.
4. **NiceHash 15% Referral Code Activation:** Currently falls back cleanly to `https://www.nicehash.com/` until you set `NICEHASH_AFFILIATE_URL` / `NICEHASH_REFERRAL_CODE`.
5. **Website Download Section (`lg-digital.ca`):** Live site untouched until you review the Desktop build and authorize adding the Windows download card.

---

## 4. How to Build the Windows `.exe` Installer on a Separate Branch (When Ready)
1. Create a separate branch in GitHub (e.g., `desktop/windows-rc1`).
2. Copy `exports/lg-digital-windows-desktop/` and place `ci/build-windows-installer.yml` into `.github/workflows/build-windows-installer.yml` (or run `npm install && npm test && npm run build:win` directly on a Windows 10/11 PC with Node 22).
3. Download the generated `LG-Digital-Desktop-Setup-1.0.0-rc1-x64.exe` artifact, verify its SHA-256 hash, and test it on a clean Windows PC before attaching the download link to `lg-digital.ca`.
