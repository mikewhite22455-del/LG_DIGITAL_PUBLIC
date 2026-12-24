# LG Digital — 30-Day Launch & Monetization Playbook

**Baseline Status (Verified):**
- **Google Play Android (Phase A — Paper Mode):** Live on Google Play.
- **Core Flagship Pillars:** **Adaptive Agent** (paper & non-custodial spot trading) + **Adaptive Miner** (NiceHash toolkit, Strategy Lab & 15% training referral funnel).
- **Immediate Revenue Engines:** NiceHash 15% referral fee share + Desktop Live Trading memberships via Stripe.
- **Parked / Out-of-Scope for 30 Days:** Hashcade remains strictly web-only, free-to-play ($0 cash value), and excluded from Google Play; live automated NiceHash hashpower purchases (`LIVE_PURCHASES_ENABLED=false`) and automatic pool switching remain off.

---

## Phase 1 (Starting Tomorrow · Days 1–5) — Desktop Live Trading + Stripe Membership Launch

Offer real non-custodial Live Spot Trading (**Kraken Pro**, **Coinbase Advanced**, **NDAX Canada**) immediately on your private Desktop app backed by your existing Stripe account — without touching or risking your Google Play app.

### Action Checklist
- [ ] **Review ChatGPT's Updated Desktop Build** against `exports/desktop-entitlement-bridge/CHATGPT_DESKTOP_HANDOFF.md`:
  - Exchange API keys stored strictly locally using OS keychain / Electron `safeStorage` (never `localStorage`, never synced to Firestore or backend).
  - Trade-only key instructions with **Withdrawals OFF** enforced in onboarding and preflight.
  - Explicit risk acknowledgment, preflight balance check, `START LIVE` gate, and instant `STOP ALL` button.
  - Uses `exports/desktop-entitlement-bridge/entitlement-client.mjs` against named Firestore DB `ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df` (never `(default)`).
- [ ] **Configure Server-Only Stripe Secrets** in Firebase Functions Secret Manager / Cloud Run (see `mining-functions/.env.example` — **NEVER put Stripe keys in root `.env`**, which Android embeds into `BuildConfig`):
  - `STRIPE_SECRET_KEY`
  - `STRIPE_WEBHOOK_SECRET`
  - `STRIPE_PRICE_PRO`
  - `STRIPE_PRICE_ELITE`
  - `STRIPE_ALLOWED_ORIGINS` (e.g., `https://lg-digital.ca,https://www.lg-digital.ca`)
- [ ] **Deploy Entitlement Bridge & Rules** (when authorized):
  - `firebase deploy --only firestore:rules`
  - `firebase deploy --only functions:public-mining:stripeWebhook,functions:public-mining:stripeCheckout,functions:public-mining:stripePortal`
- [ ] **Register Stripe Webhook Endpoint** in Stripe Dashboard:
  - URL: `https://us-central1-gen-lang-client-0651956804.cloudfunctions.net/stripeWebhook`
  - Events: `checkout.session.completed`, `customer.subscription.created`, `customer.subscription.updated`, `customer.subscription.deleted`, `invoice.payment_failed`
- [ ] **Run End-to-End Purchase Test:**
  - Complete a test checkout → confirm `stripeMemberships/{uid}` updates in Firestore → confirm Desktop app automatically unlocks Pro/Elite live trading → test Billing Portal cancellation and verify access revokes cleanly at period end.

---

## Phase 2 (In Parallel · Days 1–7) — Activate NiceHash 15% Referral Funnel

Everything in the web server and Android affiliate catalog is already wired to read your NiceHash referral link cleanly with fallback and partner disclosure.

### Action Checklist
- [ ] **Collect official NiceHash partner credentials** from your NiceHash affiliate/referral dashboard:
  - Full referral URL (e.g., `https://www.nicehash.com/my/register?ref=YOUR_CODE`)
  - Referral code string (e.g., `YOUR_CODE`)
- [ ] **Set Web Hosting Environment Variables** (Render / Firebase Hosting backend):
  - `NICEHASH_AFFILIATE_URL=<your full https:// NiceHash referral URL>`
  - `NICEHASH_REFERRAL_CODE=<your NiceHash referral code>`
- [ ] **Set Android Secret** (in AI Studio Secrets panel / CI secrets so it ships inside your Phase B Android build — never hardcode in source):
  - `NICEHASH_AFFILIATE_URL=<your full https:// NiceHash referral URL>`
- [ ] **Verify Live Attribution:**
  - Open `lg-digital.ca` → Adaptive Miner / Hashrate Lab and confirm the NiceHash signup button resolves to your exact referral URL and displays the partner disclosure.
  - Test a referral click in an incognito browser to confirm NiceHash captures your referral parameter cleanly.
- [ ] **Share in Training Sessions:**
  - Use your `lg-digital.ca` Adaptive Miner / Strategy Lab page as the landing page whenever you train someone on NiceHash so every signup flows through your tracked link.

---

## Phase 3 (In 1–2 Weeks · Days 7–14) — Start Android Phase B (`2.5.25 / 52`) Live Trading Rollout

The local workspace already holds the staged Phase B candidate (`versionCode 52 / 2.5.25` with `PARALLEL_DEVICE_SESSION = true` in release and hard-enforced Non-Trading Reviewer Mode). Complete every hold gate in `docs/PHASE_B_LIVE_TRADING_CANDIDATE_52.md` and `docs/PLAY_STORE_SUBMISSION_PACK_52_PHASE_B.md` before submitting to Production:

- [ ] **Financial Features Declaration & Jurisdiction Check:** Complete Play Console Financial Features questionnaire and confirm eligible countries (e.g., starting with verified jurisdictions such as Canada).
- [ ] **Updated Store Listing & Screenshots:** Capture fresh screenshots from the signed `2.5.25 (52)` build showing both Paper Mode and optional non-custodial Live Spot Setup (Kraken Pro, Coinbase Advanced, NDAX Canada, Withdrawals OFF).
- [ ] **Foreground Service (`FOREGROUND_SERVICE_DATA_SYNC`) Video:** Record fresh demo video covering both `AutopilotForegroundService` and `SpotMonitorService` (preflight, `START LIVE`, persistent notification, `STOP ALL`, 5-hour cap).
- [ ] **Real-Device Internal Testing QA:**
  - Verify **Google Play Non-Trading Reviewer Mode** blocks live execution cleanly and opens the offline sample trading demo.
  - Run a small controlled live trade test on trade-only keys (Withdrawals OFF) and verify `STOP ALL` + Paper fallback.
- [ ] **Submit to Play Internal Testing → Production** and update `lg-digital.ca` Android copy from `2.5.24` to `2.5.25` once submitting Phase B.

---

## Phase 4 (Days 15–30) — Policy Hygiene, Retention & First Paying Cohort

- [ ] **Keep Google Play & Stripe Strictly Separated:**
  - Never add Stripe checkout buttons, external purchase links, or "buy on desktop" prompts inside the Play-distributed Android app.
  - Keep `lg-digital.ca` clear about Android vs. Desktop capabilities.
- [ ] **Verify Firebase App Check & Web AI Chat:**
  - Confirm remaining checklist items in `docs/APP_CHECK_RELEASE_BLOCKER.md` (Play Integrity + Web reCAPTCHA Enterprise key allowlisting `lg-digital.ca` / `www.lg-digital.ca`).
- [ ] **Spotlight the Dual Flagship Strip:**
  - Keep first-run focus on **Adaptive Agent** (paper + live spot discipline) and **Adaptive Miner** (NiceHash Strategy Lab + 15% referral path).
