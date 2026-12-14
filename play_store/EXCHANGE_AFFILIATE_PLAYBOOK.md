# LG Digital — 8-Exchange Affiliate Program Playbook

Everything is already wired inside both the **LG Digital Android App** (`ExchangeConfigurationScreen`) and **`lg-digital.ca`** (`/` and `/how-it-works`). Right now, every "Open Account" button safely links to each exchange's official signup page. As soon as an exchange approves your affiliate/referral link, paste it into the matching environment variable below and both the website and app will immediately route signups through your tracked link.

---

## 1. Where to Apply (All 8 Compatible Exchanges)

| # | Exchange | Official Partner / Affiliate Program | Typical Payout Structure | Env / Secret Variable Name |
|---|----------|--------------------------------------|--------------------------|----------------------------|
| 1 | **Kraken Pro** | https://www.kraken.com/features/affiliate-program | ~20% of trading fees (up to $1,000/referral) | `KRAKEN_AFFILIATE_URL` |
| 2 | **Coinbase** | https://www.coinbase.com/affiliates (Impact network) | % of first-3-months trading fees | `COINBASE_AFFILIATE_URL` |
| 3 | **KuCoin** | https://www.kucoin.com/affiliate | Up to 40–60% spot trading fee commission | `KUCOIN_AFFILIATE_URL` |
| 4 | **Bitstamp** | https://www.bitstamp.net/affiliate-program/ | Revenue share on referred trader volume | `BITSTAMP_AFFILIATE_URL` |
| 5 | **Binance** | https://www.binance.com/en/activity/affiliate | Up to 40–50% spot trading commission | `BINANCE_AFFILIATE_URL` |
| 6 | **Gemini** | https://www.gemini.com/affiliates (Impact network) | CPA bounty per funded/active trader | `GEMINI_AFFILIATE_URL` |
| 7 | **NDAX Canada** | https://ndax.io/affiliate-program | Canadian CAD Interac spot referral commission | `NDAX_AFFILIATE_URL` |
| 8 | **dYdX v4** | https://dydx.trade/ (dYdX Affiliate Program) | Perpetuals trading fee share (non-custodial) | `DYDX_AFFILIATE_URL` |

> **Regional Note (Canada / USA):** Some affiliate networks (like Binance) restrict certain provinces/states (e.g., Ontario/US). Always disclose your target geography honestly on the application — NDAX Canada, Kraken, Coinbase, and Gemini are the strongest North America-friendly programs, while KuCoin, Bitstamp, Binance, and dYdX v4 convert international Android users well.

---

## 2. Copy-Paste Pitch for Affiliate Applications

Use this short description when each portal asks *"How will you promote our exchange?"*:

> **Website:** `https://lg-digital.ca` (and `https://lg-digital.ca/how-it-works`)
> **App:** LG Digital — Non-Custodial Android Crypto Trading & Risk Analytics App (Google Play)
> **Integration:** Our Android app integrates directly with your official spot API (read + trade-only keys with withdrawals disabled, encrypted locally via AndroidKeyStore AES-256-GCM). Users who install LG Digital in Paper Mode and want to connect a live exchange account see an onboarding link to open an account on their preferred supported exchange alongside a step-by-step API setup video guide. We include clear FTC/Competition Bureau affiliate disclosures on every page and screen, make zero guaranteed-profit claims, and never run paid trademark-bidding ads.

---

## 3. How to Activate Approved Links (Zero Code Changes)

### A. On Your Website (`lg-digital.ca` on Render)
1. Open **Render Dashboard → `lg-digital-ca` → Environment**.
2. Add any approved links you receive:
   - `KRAKEN_AFFILIATE_URL` = `https://...`
   - `COINBASE_AFFILIATE_URL` = `https://...`
   - `KUCOIN_AFFILIATE_URL` = `https://...`
   - `BITSTAMP_AFFILIATE_URL` = `https://...`
   - `BINANCE_AFFILIATE_URL` = `https://...`
   - `GEMINI_AFFILIATE_URL` = `https://...`
   - `NDAX_AFFILIATE_URL` = `https://...`
   - `DYDX_AFFILIATE_URL` = `https://...`
3. Click **Save Changes** — Render restarts in ~30 seconds and `/api/affiliates` updates all signup buttons on `/` and `/how-it-works` automatically.

### B. Inside the Android App
1. Open the **Secrets panel in AI Studio**.
2. Add the same variable names (`KRAKEN_AFFILIATE_URL`, etc.) with your approved `https://...` URLs.
3. Rebuild your release `.aab` for Google Play — `ExchangeAffiliateCatalog` automatically picks up every configured link via `BuildConfig`.

---

## 4. Compliance Rules (Keep Your Accounts Approved)
- **Always keep the Partner Disclosure visible** (already built into both the Android app and `lg-digital.ca`).
- **Never promise guaranteed returns** in YouTube Shorts, TikToks, or Play Store copy — frame LG Digital around *risk controls, paper testing, and automation discipline*.
- **Do not bid on exchange brand keywords** (e.g., "Kraken login") in Google Ads — almost all crypto affiliate programs ban brand-bidding.

---

## 5. High-Converting Crypto Tax & Hardware Wallet Affiliates (Fast Approvals)

These 5 programs are already wired right beside your **Export CSV** and **Watch-Only Cold Wallets** sections in the Android Vault and on `lg-digital.ca` (`/` and `/how-it-works`). They typically approve smaller apps and websites much faster than major exchanges:

| # | Partner | Category | Official Affiliate Portal | Typical Payout | Env / Secret Variable Name |
|---|---------|----------|---------------------------|----------------|----------------------------|
| 1 | **Koinly** | Crypto Tax (CRA & IRS) | https://koinly.io/affiliate/ | 20%–40% recurring commission | `KOINLY_AFFILIATE_URL` |
| 2 | **CoinTracker** | Crypto Tax & Portfolio | https://www.cointracker.io/affiliates | Revenue share / per-plan payout | `COINTRACKER_AFFILIATE_URL` |
| 3 | **Awaken Tax** | Crypto & DeFi Tax | https://awaken.tax/affiliates | 20%–30% recurring commission | `AWAKEN_AFFILIATE_URL` |
| 4 | **Ledger** | Hardware Cold Wallet | https://affiliate.ledger.com/ | ~10% on hardware sales (paid in BTC) | `LEDGER_AFFILIATE_URL` |
| 5 | **Trezor** | Open-Source Cold Wallet | https://trezor.io/affiliate-program | 12%–15% on hardware sales | `TREZOR_AFFILIATE_URL` |

Paste any approved `https://...` link into **Render Environment Variables** (for `lg-digital.ca`) and **AI Studio Secrets** (for the Android app) to activate tracking automatically with zero code edits.

---

## 6. Mining Pool, NiceHash & ASIC Colocation Hosting Referrals (Recurring Hashrate & Hardware Revenue)

These 9 partners are wired inside the Android **Labs → Miner / NiceHash Hub** tabs and directly inside **`lg-digital.ca`** (`/#miner-store`, `/how-it-works`, `/links`, `/partners`):

| # | Partner | Category | Official Referral / Partner Portal | Typical Payout | Env / Secret Variable Name |
|---|---------|----------|------------------------------------|----------------|----------------------------|
| 1 | **NiceHash Marketplace** | Hashpower Marketplace & QuickMiner | https://www.nicehash.com/mining-affiliate/apply & `info@nicehash.com` (BD) | ~15% mining fee share / custom BD terms | `NICEHASH_AFFILIATE_URL` |
| 2 | **F2Pool** | Multi-Coin Pool (BTC/KAS/LTC+DOGE) | https://www.f2pool.com/ (Account → Referral / Partner Program) | Share of referred pool fees | `F2POOL_AFFILIATE_URL` |
| 3 | **ViaBTC** | Mining Pool (Hourly + Auto-Convert) | https://www.viabtc.com/ambassador | 10%–20% recurring pool fee rebate | `VIABTC_AFFILIATE_URL` |
| 4 | **Braiins Pool** | Bitcoin Pool & Braiins OS+ | https://braiins.com/ (Partner / Ambassador Program) | Pool fee revenue share & firmware referrals | `BRAIINS_AFFILIATE_URL` |
| 5 | **Luxor Mining & LuxOS** | North America FPPS Pool & Firmware | https://luxor.tech/ (Partner Desk) | Pool fee & LuxOS firmware rev-share | `LUXOR_AFFILIATE_URL` |
| 6 | **HiveOS Fleet Manager** | ASIC & GPU Farm OS | https://hiveon.com/ (Referral Program) | 10% recurring farm deposit bonus | `HIVEOS_AFFILIATE_URL` |
| 7 | **Compass Mining** | Turnkey North American ASIC Hosting | https://compassmining.io/ (Partner / Affiliate Desk) | Per-ASIC hardware & hosting referral commission | `COMPASS_MINING_AFFILIATE_URL` |
| 8 | **Simple Mining** | Managed US ASIC Colocation | https://simplemining.io/ (Referral / Partner Program) | Per-hosted-rig referral bonus / revenue share | `SIMPLE_MINING_AFFILIATE_URL` |
| 9 | **D-Central Technologies** | Canadian Bitaxe, Home Mining & Repairs | https://d-central.tech/ (Affiliate / Wholesale Desk) | Hardware & repair referral commission | `DCENTRAL_AFFILIATE_URL` |

> **Tip for Faster Approval:** Mention your live **LG Digital ASIC Miner Store (`https://lg-digital.ca/#miner-store`)**, **Hashrate Lab (`https://lg-digital.ca/hashrate-lab`)**, and in-app **Universal Miner & NiceHash Hub** when applying — mining & hosting teams often approve operator apps within 24–48 hours.

---

## 6B. Canadian CAD On-Ramps, Trader OpSec, Charting & Exchange API Broker IDs

All of these slots are also pre-wired in both **AI Studio Secrets** (Android) and **Render Environment Variables** (`lg-digital.ca`):

| Category | Partner | Env / Secret Variable Name |
|---|---|---|
| **Canadian CAD On-Ramp** | **NDAX (Canada)** — Interac e-Transfer CAD (0.2% spot) | `NDAX_AFFILIATE_URL` |
| **Canadian CAD On-Ramp** | **Bull Bitcoin** — Non-Custodial Canadian BTC | `BULL_BITCOIN_AFFILIATE_URL` |
| **Canadian CAD On-Ramp** | **Newton Crypto** — CIRO-Regulated CAD On-Ramp | `NEWTON_AFFILIATE_URL` |
| **Hardware OpSec** | **Coinkite Coldcard** — Canadian Air-Gapped Signer | `COLDCARD_AFFILIATE_URL` |
| **Hardware OpSec** | **Tangem Wallet** — NFC Cold-Storage Cards | `TANGEM_AFFILIATE_URL` |
| **Hardware 2FA** | **Yubico YubiKey** — FIDO2 Exchange Security Keys | `YUBIKEY_AFFILIATE_URL` |
| **Privacy OpSec** | **Proton VPN** — Swiss No-Logs Trading VPN | `PROTON_VPN_AFFILIATE_URL` |
| **Pro Charting** | **TradingView Pro** — Multi-Timeframe Charting | `TRADINGVIEW_AFFILIATE_URL` |
| **API Broker Rebates** | **Kraken / Coinbase / KuCoin / Binance / Gemini Broker IDs** | `KRAKEN_BROKER_ID`, `COINBASE_BROKER_ID`, `KUCOIN_BROKER_PARTNER`, `KUCOIN_BROKER_KEY`, `BINANCE_BROKER_ID`, `GEMINI_BROKER_ID` |


---

## 7. 1-on-1 Paid Setup & Onboarding Calls (`lg-digital.ca/#concierge`)

Your website now includes a live **1-on-1 Paid Setup & Onboarding Calls** desk with 3 high-margin service tiers (also linked from `/how-it-works` and the Android Help & Support sheet):

| # | Session | Price (USD) | Best For | Optional Direct Booking Env Var (Render) |
|---|---------|-------------|----------|------------------------------------------|
| 1 | **API & App Quick-Start Call (30 min)** | $49 | New users setting up Paper Mode + their first trade-only exchange API key | `CONCIERGE_QUICKSTART_URL` |
| 2 | **Pro Desk, Risk & Tax Calibration (60 min)** | $99 | Multi-exchange routing, Drawdown Lock, cold-wallet watchlists & Koinly CSV workflow | `CONCIERGE_PRO_SETUP_URL` |
| 3 | **ASIC Rig, Pool & Hosting Blueprint (60 min)** | $149 | Hardware buyers needing kWh ROI audit, 240V PDU checklist, pool & hosting setup | `CONCIERGE_ASIC_URL` |

### How You Get Paid Immediately (Zero Extra Accounts Required)
- **Built-in Cart & Checkout (Active Today):** Clicking **Book & Checkout** adds the session ($0 shipping) directly to your existing `lg-digital.ca` Cart & Checkout modal, supporting **BTC / USDC QR settlement** and **CAD/USD Invoice / E-Transfer** dispatch to `lyle.gough@lg-digital.ca`.
- **Optional Instant Calendar + Card Checkout:** Create free booking links on **Cal.com** or **Calendly** (with Stripe card payment enabled) and paste those `https://...` URLs into Render Environment Variables (`CONCIERGE_QUICKSTART_URL`, `CONCIERGE_PRO_SETUP_URL`, `CONCIERGE_ASIC_URL`). Each card will automatically show **Instant Schedule & Pay ↗** alongside an **Or Pay with BTC / USDC in Cart** option.

---

## 8. Annual Plans & Lifetime Founder Pass (Google Play Billing + `lg-digital.ca`)

Both your Android app and `lg-digital.ca` now default new visitors to **Annual (Save 20%)** for higher upfront cash flow and feature a **$299 Lifetime Founder Pass** (pay once, own Elite Desk forever).

### A. Exact Product IDs to Create in Google Play Console
1. Open **Google Play Console → Monetize with Play → Products → Subscriptions**:
   - Product ID `lg_digital_pro` → Base Plans: `pro-monthly` ($29.99/mo) & `pro-annual` ($287.90/yr)
   - Product ID `lg_digital_elite` → Base Plans: `elite-monthly` ($79.99/mo) & `elite-annual` ($767.90/yr)
2. Open **Google Play Console → Monetize with Play → Products → One-time products**:
   - Create Product ID **`lg_digital_founder_lifetime`**
   - Name: **LG Digital Lifetime Founder Pass**
   - Price: **$299.00 USD** (non-consumable — the app acknowledges and restores it permanently across devices without consuming it).

### B. Optional Stripe Payment Link on `lg-digital.ca`
- Out of the box, clicking **Unlock Lifetime Founder Pass ($299)** on `lg-digital.ca` routes directly to your built-in Cart & **BTC / USDC / Invoice Checkout**.
- To also enable instant 1-click Card/Apple Pay/Google Pay checkout, create a $299 one-time **Stripe Payment Link** and set `FOUNDER_STRIPE_URL=https://buy.stripe.com/...` in **Render → Environment Variables**.

---

## 9. White-Label & Team Licensing (`lg-digital.ca/enterprise`)

Your dedicated B2B commercial licensing desk is live at **`https://lg-digital.ca/enterprise`** with an interactive USD/CAD quote builder and structured inquiry brief generator:

| Tier | Pricing | Ideal Buyer |
|---|---|---|
| **Team & Community Desk** | $499/mo (25 seats included) | Discord/Telegram trading groups, crypto educators, family offices |
| **White-Label Branded App + Web** | $2,500 setup + $799/mo | Trading brands, mining operators & communities wanting their own logo, domain, Play listing & 100% of their own affiliate links |
| **Perpetual Enterprise License** | $7,500+ one-time | Mining farms & fintech operators wanting self-hosted source handoff |

### Optional Instant Discovery Call Booking
- Set `ENTERPRISE_CALL_URL=https://cal.com/...` (or Calendly) in **Render → Environment Variables** to turn the Discovery Call buttons on `/enterprise` into instant 1-click booking links (while keeping the pre-filled email quote brief active as a fallback).





