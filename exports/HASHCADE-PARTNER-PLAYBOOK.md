# HASHCADE Partnership & Affiliate Launch Playbook (Canada + Global)

A ready-to-execute outreach and onboarding kit for activating all **6 solo-mining partner programs** wired into HASHCADE (plus Phase 2 Canadian exchange off-ramp outreach). Every partner slot is already built into `/api/hashcade/partner` and HASHCADE's **Live Pool & Rigs** dashboard—simply drop each approved referral/affiliate URL into your server environment variables and all CTAs update automatically.

---

## 1. Quick-Start Environment Variables (Plug In Your Approved Links)

Set these in your server environment / hosting secrets as each partner approves your account:

```bash
# Own Canadian Dual-Port Solo Pool (Phase 1: Solo Stratum)
HASHCADE_POOL_HOST=ca-solo.lg-digital.ca
HASHCADE_POOL_STATS_URL=https://pool-api.lg-digital.ca
HASHCADE_POOL_FEE_PCT=1.0

# Day-1 & Fast-Approval Partners
DCENTRAL_AFFILIATE_URL=https://d-central.tech/?ref=YOUR_ID
SOLO_SATOSHI_AFFILIATE_URL=https://www.solosatoshi.com/?ref=YOUR_ID
MINING_RIG_RENTALS_AFFILIATE_URL=https://www.miningrigrentals.com/register?ref=YOUR_ID
LEDGER_AFFILIATE_URL=https://shop.ledger.com/?r=YOUR_ID
TREZOR_AFFILIATE_URL=https://affil.trezor.io/aff_c?offer_id=YOUR_ID
BRAIINS_AFFILIATE_URL=https://braiins.com/os-firmware?ref=YOUR_ID

# Hashpower & Exchange Partners
NICEHASH_REFERRAL_CODE=YOUR_CODE
NICEHASH_AFFILIATE_URL=https://www.nicehash.com/my/register?ref=YOUR_CODE
NDAX_AFFILIATE_URL=https://ndax.io/refer?ref=YOUR_ID
VIABTC_AFFILIATE_URL=https://www.viabtc.com/signup?refer=2383321
KRAKEN_AFFILIATE_URL=https://www.kraken.com/?ref=YOUR_ID
```

---

## 2. Priority Order (Fastest Cashflow First)

| Priority | Partner | Category | Typical Commission | Approval Speed |
| :--- | :--- | :--- | :--- | :--- |
| **1** | **MiningRigRentals (MRR)** | Hashpower Rental Substitute | ~1% BTC fee share | **Instant** (create account -> pull referral link) |
| **2** | **D-Central Technologies (Canada)** | Canadian Bitaxe & ASIC Gear | Hardware affiliate % | Fast (1–3 days) |
| **3** | **Solo Satoshi** | Open-Source Bitaxe Gamma | Hardware affiliate % | Fast (1–3 days) |
| **4** | **Trezor** | Cold Storage BTC Payouts | **12%–15%** per wallet | Fast (2–5 days) |
| **5** | **Ledger** | Cold Storage BTC Payouts | **~10%** in BTC | Fast (2–5 days) |
| **6** | **Braiins OS Partnership (BPP)** | Antminer Firmware + Stratum V2 | Ongoing daily BTC dev-fee split | Medium (1–2 weeks) |
| **7** | **NiceHash Partner Program** | Hashpower Marketplace & EasyMining | **~15%** fee share | Strict business/KYC review (apply once pool & traffic are live) |

---

## 3. Ready-to-Send Partnership Pitch Emails

### A. D-Central Technologies (Montreal, Canada — Bitaxe & Home Solo Hardware)
- **Where to Apply**: `https://d-central.tech/` (Affiliate / Partner section)
- **Subject**: `Canadian Solo-Mining Monitor Partnership — LG Digital / HASHCADE + D-Central`
- **Pitch**:
  > Hi D-Central team,
  >
  > I'm building **HASHCADE** (by LG Digital / Seal It Inc., based in Canada) — a live solo-mining rig monitor and Canadian dual-port solo Stratum pool built specifically for home **Bitaxe, NerdQAxe, and ASIC** miners with live CAD hydro-rate economics (Hydro-Québec, BC Hydro, Ontario, Alberta).
  >
  > Our Windows Desktop app automatically scans a miner's local network (`192.168.x.x`) to pick up Bitaxe/AxeOS rigs and displays live hashrate, best share difficulty, chip temps, and daily CAD power draw.
  >
  > We'd love to feature **D-Central Technologies** as our primary **Canadian Bitaxe & Solo Hardware Partner** inside HASHCADE's Live Rig Monitor and onboarding guides. Could we set up an official affiliate link (and optionally a Canadian community discount code like `HASHCADE`)?
  >
  > Happy to share a quick demo or screenshot deck anytime!

---

### B. Solo Satoshi (Open-Source Bitaxe Gamma & NerdQAxe)
- **Where to Apply**: `https://www.solosatoshi.com/` (Affiliate signup)
- **Subject**: `Bitaxe Auto-Discovery Monitor + Affiliate Partnership (HASHCADE)`
- **Pitch**:
  > Hi Solo Satoshi team,
  >
  > We just launched **HASHCADE Live Rig Monitor**, a fun arcade-style solo mining dashboard for **Bitaxe / AxeOS** home miners (auto-discovers Bitaxes on LAN, tracks live Best Share Difficulty vs. Bitcoin network target, and includes a built-in OBS/TikTok Live streamer overlay for 24-hour solo block hunts).
  >
  > We'd love to join your affiliate program and highlight Solo Satoshi Bitaxe Gamma & NerdQAxe units directly inside our "Recommended Solo Gear" shelf and streamer setup guides. Let us know what you need to activate our partner tag!

---

### C. NiceHash Partner Program (Hashpower Marketplace & Pool Verifier)
- **Where to Apply**: `https://www.nicehash.com/mining-affiliate/apply` (and NiceHash Pool Verifier for Port `:4444`)
- **Subject**: `HASHCADE Solo Pool (Dedicated NiceHash Port :4444) + Partner Program Application`
- **Pitch**:
  > Hi NiceHash Partnerships team,
  >
  > We operate **LG Digital / HASHCADE** (`https://lg-digital.ca/hashcade`), a non-custodial solo-mining analytics dashboard and Canadian dual-port Bitcoin Solo Stratum pool.
  >
  > We've built a dedicated **NiceHash-compatible high-difficulty Stratum port (`:4444`, SHA256ASICBOOST, `extranonce2 >= 4`, 524,288 start diff)** alongside a 1-click **"Buy Hashpower on NiceHash"** launchpad and optional read-only NiceHash Hashpower Order monitor in our Windows Desktop app.
  >
  > We'd love to enroll in the **NiceHash Partner Program** so we can direct Canadian and global solo block-hunters straight to NiceHash Hashpower Marketplace & EasyMining with full partner tracking. Happy to complete business KYC and walk through our integration.

---

### D. Braiins OS Partnership Program (BPP — Firmware & Phase 2 Stratum V2 Bridge)
- **Where to Apply**: `https://braiins.com/` (Braiins OS Partnership Program)
- **Subject**: `Braiins OS+ Integration in HASHCADE Rig Monitor (CGMiner :4028 + Stratum V2 Roadmap)`
- **Pitch**:
  > Hi Braiins Partnerships team,
  >
  > Our desktop rig monitor **HASHCADE** (by LG Digital, Canada) natively discovers and monitors Antminer ASICs over local TCP `:4028` and recommends **Braiins OS+** for autotuning and efficiency.
  >
  > As we grow our Canadian Solo Stratum pool into Phase 2 Stratum V2 pooled infrastructure, we'd love to join the **Braiins OS Partnership Program (BPP)** to distribute partner-tagged firmware builds and drive recurring active hashrate. Please share onboarding steps!

---

### E. Ledger & Trezor (Cold-Storage Payout Security Partners)
- **Where to Apply**:
  - Ledger: `https://affiliate.ledger.com/`
  - Trezor: `https://trezor.io/affiliates`
- **Placement Angle (High Conversion)**:
  - Placed right next to HASHCADE's **Self-Custody BTC Payout Address** field (*"Never point a 3.125 BTC solo block reward at a hot wallet"*). Mention this exact high-intent placement in your application—it converts significantly higher than generic blog banners.

---

### F. Phase 2 Expansion Outreach — Canadian Exchange CAD Off-Ramp (NDAX / Kraken Canada)
- **When to Send**: Once your Phase 1 Canadian Solo Pool reaches steady weekly active rigs and you prepare **Phase 2 (Canadian PPLNS / FPPS Pooled Mining)**.
- **Angle**: Request institutional API / partner referral onboarding so Canadian pooled miners can optionally settle BTC payouts through a **CIRO / FINTRAC-registered Canadian exchange** into CAD via Interac e-Transfer without LG Digital ever taking custody of fiat funds.
