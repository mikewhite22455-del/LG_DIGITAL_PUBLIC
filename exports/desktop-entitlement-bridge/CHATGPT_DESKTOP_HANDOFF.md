# LG Digital Desktop App — Integration & Security Handoff Spec

Paste or attach this spec when updating the private LG Digital Desktop app (Electron / Tauri) so it plugs cleanly into your existing Firebase Auth, named Firestore database, and Stripe-to-Firestore membership bridge.

---

## 1. Firebase & Firestore Connection (Exact Constants)

- **Firebase Project ID:** `gen-lang-client-0651956804`
- **Firestore Named Database ID:** `ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df`
  - **CRITICAL:** Always pass the database ID when initializing Firestore (`getFirestore(app, "ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df")`). **Never** connect to `(default)`.
- **Authentication:** Require Google Sign-In (or verified Firebase Auth user with `emailVerified === true`). Anonymous authentication is disabled and must not be used.

---

## 2. Membership Entitlement Verification (Drop-In Helper)

Use `exports/desktop-entitlement-bridge/entitlement-client.mjs` directly (or mirror its exact logic):

1. **Read-only client check (`fetchVerifiedEntitlement`):**
   - Check `stripeMemberships/{uid}`: active only when `uid === user.uid`, `tier in ['pro', 'elite']`, `status in ['active', 'trialing']`, and `currentPeriodEnd > now`.
   - Check `complimentaryMemberships/{uid}`: active only when `uid === user.uid`, `tier in ['pro', 'elite']`, and `expiresAt > now`.
   - Return the highest active tier (`elite` > `pro` > `free`). Always **fail closed to `free`** on missing, expired, unverified, or permission-denied reads.
   - **Never** write to `stripeMemberships`, `complimentaryMemberships`, `stripeCustomers`, or `stripeEvents` from the desktop client (Firestore rules deny all client writes).
2. **Checkout & Billing Portal (`startStripeCheckout` / `openStripePortal`):**
   - `POST https://us-central1-gen-lang-client-0651956804.cloudfunctions.net/stripeCheckout` with `Authorization: Bearer <Firebase ID Token>` and `{ "tier": "pro" | "elite", "successUrl": "https://lg-digital.ca/...", "cancelUrl": "https://lg-digital.ca/..." }`.
   - `POST https://us-central1-gen-lang-client-0651956804.cloudfunctions.net/stripePortal` with `Authorization: Bearer <Firebase ID Token>` and `{ "returnUrl": "https://lg-digital.ca/..." }`.
   - Always open the returned `url` in the user's **external system browser** (e.g., Electron `shell.openExternal` / Tauri opener) — never embed Stripe login/card entry inside an untrusted webview or store raw Stripe secret keys in the desktop bundle.

---

## 3. Non-Custodial Live Spot Trading Guardrails (Required Before Launch)

1. **Supported Spot Exchanges:** **Kraken Pro**, **Coinbase Advanced**, and **NDAX Canada**.
2. **Local-Only Encrypted Key Vault:**
   - Encrypt exchange API keys & secrets exclusively on the user's machine using Electron `safeStorage` (Windows DPAPI / macOS Keychain / Linux libsecret) or Tauri OS keyring.
   - **Never** store API secrets in `localStorage`, plain JSON files, renderer memory dumps, or Firestore.
   - Perform all signed exchange HTTP requests inside the privileged main/Rust process (never expose raw API secrets to renderer JS; keep `contextIsolation: true` and `nodeIntegration: false` in Electron).
3. **Withdrawals OFF & User Risk Confirmation:**
   - Explicitly instruct users to create **trade-only API keys with Withdrawals & Transfers OFF**.
   - Gate every Live Spot session behind:
     1. Verified `pro` or `elite` entitlement,
     2. Live account preflight check (expires if stale),
     3. Explicit risk acknowledgment checkbox + typed `START LIVE` confirmation,
     4. Always-visible 1-click **`STOP ALL`** button and clean **Paper Simulation Mode** fallback.
4. **Adaptive Miner & NiceHash Referral:**
   - Surface the Adaptive Miner Strategy Lab alongside Adaptive Agent, with clearly disclosed NiceHash onboarding links reading from `https://lg-digital.ca/api/affiliates` (or configured `NICEHASH_AFFILIATE_URL`).

---

## 4. Review Checklist (Bring Back to AI Studio When Ready)

When ChatGPT finishes the build, share the desktop project files here and we will audit:
- [ ] Zero hardcoded Stripe secret keys, Firebase admin credentials, or exchange secrets in the desktop bundle.
- [ ] Electron/Tauri process isolation + OS-encrypted local key storage.
- [ ] Exact named Firestore database ID + fail-closed `fetchVerifiedEntitlement` gate.
- [ ] Kraken Pro / Coinbase Advanced / NDAX Canada request signing, rate limits, and `STOP ALL` behavior.
- [ ] Clean Stripe Checkout / Billing Portal flow via external browser.
