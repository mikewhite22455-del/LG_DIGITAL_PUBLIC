# HASHCADE Canadian Dual-Port Solo Mining Pool (VPS Deployment Kit)

Run your own **non-custodial Canadian Bitcoin Solo Mining Pool** modeled directly on 2Miners SOLO's dual-port architecture:

- **Port `3333` — Standard Solo Rigs**: Auto-vardiff (`mindiff: 512`, `startdiff: 2048`) tuned for home **Bitaxe, NerdQAxe, Apollo, Antminer, WhatsMiner, and Braiins OS+** miners.
- **Port `4444` — NiceHash & MiningRigRentals High-Diff Port**: Dedicated high-difficulty endpoint (`mindiff: 524288`, `startdiff: 524288`, `extranonce2 >= 4 bytes`, `SHA256ASICBOOST` version-rolling) engineered to pass the **NiceHash Pool Verifier** so hashpower buyers can point rented hash directly at your pool.
- **1.0% Solo Block Fee**: Half of CKPool's 2.0% fee. Every miner mines to their own self-custody BTC address; when a block is found, the Bitcoin coinbase transaction pays 99% straight to the winning miner and 1% to your `POOL_BTC_FEE_ADDRESS` — **zero custody, zero operator variance risk**.

---

## 1. Recommended Canadian VPS Specs
- **Region**: Montreal (OVHcloud BHS) or Toronto (DigitalOcean / Vultr / Hetzner US-East) for <15 ms latency across Canada.
- **Specs**: 4 vCPU, 8 GB RAM, 80 GB NVMe SSD (Bitcoin Core pruned to 25 GB fits easily).
- **Firewall Ports to Open**:
  - `3333/tcp` (Standard Solo Rig Stratum)
  - `4444/tcp` (NiceHash / MRR High-Diff Stratum)
  - `443/tcp` (HTTPS reverse proxy via Caddy/Nginx to `127.0.0.1:8088` for live HASHCADE stats)

---

## 2. Quick Setup (5 Minutes)

1. Copy `.env.example` to `.env` and fill in your cold-storage `POOL_BTC_FEE_ADDRESS`, strong `BTC_RPC_PASSWORD`, and DNS hostname (e.g., `ca-solo.lg-digital.ca`).
2. Create `config/ckpool-standard.conf` (Port `3333`, `mindiff: 512`, `startdiff: 2048`, `donation: 1.0`) and `config/ckpool-nicehash.conf` (Port `4444`, `mindiff: 524288`, `startdiff: 524288`, `donation: 1.0`), substituting your `BTC_RPC_USER`, `BTC_RPC_PASSWORD`, and `POOL_BTC_FEE_ADDRESS` (templates are included in `config/`).
3. Launch the stack:
   ```bash
   docker compose up -d
   ```
4. Wait for `bitcoind` initial block download (pruned sync takes ~6–12 hours on NVMe).
5. Point Caddy/Nginx HTTPS (`https://pool-api.lg-digital.ca`) at `127.0.0.1:8088` and set these two variables on your LG Digital web server:
   - `HASHCADE_POOL_HOST=ca-solo.lg-digital.ca`
   - `HASHCADE_POOL_STATS_URL=https://pool-api.lg-digital.ca`
   - `HASHCADE_POOL_FEE_PCT=1.0`

---

## 3. Verifying Your NiceHash Port (`:4444`)

Before directing paid NiceHash hashpower orders to Port `4444`:
1. Open the official **NiceHash Pool Verifier** in your NiceHash account (`Hashpower Marketplace -> My Pools -> Add New Pool`).
2. Select algorithm **SHA256ASICBOOST**.
3. Enter:
   - **Stratum hostname**: `ca-solo.lg-digital.ca`
   - **Port**: `4444`
   - **Username**: `<your_btc_address>.nicehash1`
   - **Password**: `x`
4. Click **Verify Pool** and confirm all checks pass (`extranonce2 >= 4`, high initial diff accepted, valid job notifications).

---

## 4. Phase 2 Roadmap — Graduating to a Full Canadian Pooled Mining Pool (Braiins-Style)

This stack and its `/api/miners/:address` JSON contract (`poolMode: "solo" | "pplns" | "fpps"`, `pendingPayoutBtc`, `payoutCurrency`) are designed so you can expand into a full **Canadian Pooled Mining Pool** later without breaking HASHCADE:

1. **Stage 2A — Canadian PPLNS Pool (Zero Bankroll Risk)**:
   - Swap the Stratum layer to **Miningcore** (PostgreSQL share accounting) running in `PPLNS` mode on `ca-pool.lg-digital.ca`.
   - Miners split every block found by the Canadian pool proportionally to recent valid shares—you still carry **zero variance float**.
2. **Stage 2B — Stratum V2 + Braiins OS+ Fleet Integration**:
   - Add a **Stratum V2 (SRI) Job Declarator / Translator** endpoint so Antminers running **Braiins OS+** connect natively with encrypted, low-bandwidth Stratum V2 jobs (stacking your Braiins OS Partner dev-fee split on top of pool fees).
3. **Stage 2C — FPPS + Automated CAD Payout Off-Ramp**:
   - Once sustained pool hashrate justifies working-capital reserves, enable FPPS daily payouts and partner with a **FINTRAC / CIRO-registered Canadian exchange (NDAX Canada or Kraken Canada)** via institutional API for optional BTC-to-CAD settlement (never self-custodying user fiat without Canadian MSB registration).
