# LG Digital — Desktop & Web Stripe + Firestore Entitlement Bridge

This bridge gives your Electron/Tauri desktop app (and `lg-digital.ca`) server-verified Pro/Elite memberships backed by **Stripe Subscriptions** and **Firebase Firestore** (`ai-studio-android-lg-094ea793-65d7-4a4f-b1f4-62d68fe697df`), completely separate from Google Play Billing.

## What's Included
1. **Cloud Functions (`mining-functions/stripe-entitlements.mjs` + `mining-functions/index.mjs`):**
   - `stripeCheckout` — Verifies Firebase ID token (`email_verified == true`), maps `pro` / `elite` to server-side Stripe Price IDs, binds `client_reference_id` & subscription metadata to `uid`, and returns a hosted Stripe Checkout URL.
   - `stripeWebhook` — Verifies Stripe's `Stripe-Signature` (HMAC-SHA256 + 300s timestamp window), deduplicates events in `stripeEvents/{eventId}`, ignores stale out-of-order events, and writes active/revoked status to `stripeMemberships/{uid}` (while keeping Stripe customer/subscription IDs in server-only `stripeCustomers/{uid}`).
   - `stripePortal` — Verifies Firebase ID token, looks up `stripeCustomerId` strictly from `stripeCustomers/{uid}`, and returns a Stripe Billing Portal URL.
2. **Firestore Security Rules (`firestore.rules` + `firestore.test.js`):**
   - `stripeMemberships/{userId}`: Admin SDK is the sole writer (`allow list, create, update: if false;`). Only the signed-in, email-verified owner can `get` their own document while `status in ['active', 'trialing']` and `currentPeriodEnd > request.time`.
   - `stripeCustomers/{userId}` & `stripeEvents/{eventId}`: `allow read, write: if false;` (strictly server-only).
3. **Desktop Drop-In Helper (`exports/desktop-entitlement-bridge/entitlement-client.mjs`):**
   - `fetchVerifiedEntitlement({ db, doc, getDoc, user })` — Resolves highest active tier (`free` / `pro` / `elite`) across `stripeMemberships` and `complimentaryMemberships`.
   - `startStripeCheckout({ user, tier })` & `openStripePortal({ user })` — Launches Stripe Checkout / Billing Portal in the user's system browser.

## Setup Steps (When You're Ready to Deploy)
1. **Create Products & Prices in Stripe** for `pro` and `elite` recurring memberships and note their `price_...` IDs.
2. **Set Server-Only Cloud Functions Secrets** (never place these in root `.env`, because Android Gradle embeds root `.env` into `BuildConfig` — see `mining-functions/.env.example`):
   - `STRIPE_SECRET_KEY`
   - `STRIPE_WEBHOOK_SECRET`
   - `STRIPE_PRICE_PRO`
   - `STRIPE_PRICE_ELITE`
   - `STRIPE_ALLOWED_ORIGINS` (e.g., `https://lg-digital.ca,https://www.lg-digital.ca`)
3. **Deploy Firestore Rules & Functions** (when authorized):
   - `firebase deploy --only firestore:rules`
   - `firebase deploy --only functions:public-mining:stripeWebhook,functions:public-mining:stripeCheckout,functions:public-mining:stripePortal`
4. **Register Webhook in Stripe Dashboard:**
   - Endpoint URL: `https://us-central1-gen-lang-client-0651956804.cloudfunctions.net/stripeWebhook`
   - Events: `checkout.session.completed`, `customer.subscription.created`, `customer.subscription.updated`, `customer.subscription.deleted`, `invoice.payment_failed`.
