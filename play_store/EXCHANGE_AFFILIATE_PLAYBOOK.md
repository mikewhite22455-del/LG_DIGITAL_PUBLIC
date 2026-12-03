# LG Digital — 6-Exchange Affiliate Program Playbook

Everything is already wired inside both the **LG Digital Android App** (`ExchangeConfigurationScreen`) and **`lg-digital.ca`** (`/` and `/how-it-works`). Right now, every "Open Account" button safely links to each exchange's official signup page. As soon as an exchange approves your affiliate/referral link, paste it into the matching environment variable below and both the website and app will immediately route signups through your tracked link.

---

## 1. Where to Apply (All 6 Compatible Exchanges)

| # | Exchange | Official Partner / Affiliate Program | Typical Payout Structure | Env / Secret Variable Name |
|---|----------|--------------------------------------|--------------------------|----------------------------|
| 1 | **Kraken Pro** | https://www.kraken.com/features/affiliate-program | ~20% of trading fees (up to $1,000/referral) | `KRAKEN_AFFILIATE_URL` |
| 2 | **Coinbase** | https://www.coinbase.com/affiliates (Impact network) | % of first-3-months trading fees | `COINBASE_AFFILIATE_URL` |
| 3 | **KuCoin** | https://www.kucoin.com/affiliate | Up to 40–60% spot trading fee commission | `KUCOIN_AFFILIATE_URL` |
| 4 | **Bitstamp** | https://www.bitstamp.net/affiliate-program/ | Revenue share on referred trader volume | `BITSTAMP_AFFILIATE_URL` |
| 5 | **Binance** | https://www.binance.com/en/activity/affiliate | Up to 40–50% spot trading commission | `BINANCE_AFFILIATE_URL` |
| 6 | **Gemini** | https://www.gemini.com/affiliates (Impact network) | CPA bounty per funded/active trader | `GEMINI_AFFILIATE_URL` |

> **Regional Note (Canada / USA):** Some affiliate networks (like Binance) restrict certain provinces/states (e.g., Ontario/US). Always disclose your target geography honestly on the application — Kraken, Coinbase, and Gemini are the strongest North America-friendly programs, while KuCoin, Bitstamp, and Binance convert international Android users well.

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
