# HASHCADE — Standalone Solo Mining Pool Monitor & Free-to-Play Arcade

Standalone repository for **HASHCADE** (`https://github.com/mikewhite22455-del/Hashcade`), designed to run independently on **GitHub Pages** and link cleanly from `lg-digital.ca` whenever you are ready.

## What's Included
- **`index.html`** — Complete single-file standalone HASHCADE web app (zero backend required, all fonts & artwork bundled):
  - **Live Pool & Rigs Tab:** Dual-port Canadian Solo Stratum setup (`:3333` standard home rigs + `:4444` NiceHash / MiningRigRentals high-diff port), live solo pool telemetry (your own Canadian pool HTTPS Stats API, Public Pool, 2Miners SOLO, and CKPool), local Bitaxe / AxeOS IP monitoring, Canadian provincial hydro CAD/USD cost presets, live Block-Shot meter + pulsing hashrate waveform, sound alerts, OBS/TikTok streamer overlay HUD, and 6-partner affiliate hub (D-Central Canada, Solo Satoshi, MiningRigRentals, NiceHash, Braiins OS+, Ledger & Trezor).
  - **6 Free-to-Play Arcade Modes:** ASIC Reels, Block Hunt Wheel, Plinko Hash Drop, Block Mines, Daily Pick'em, and Solo Block-Hunt Radar (`$0` cash value — virtual credits only, no real money deposits or withdrawals).
- **`pool-kit/`** — Turnkey **Canadian Dual-Port Solo Stratum Docker VPS Kit** (Bitcoin Core pruned node + `:3333` standard Stratum + `:4444` NiceHash/MRR Stratum at 1.0% fee + read-only HTTPS Stats API + Phase 2 Canadian PPLNS/FPPS + CAD off-ramp roadmap).
- **`HASHCADE-PARTNER-PLAYBOOK.md`** — Affiliate setup guide and ready-to-send outreach templates for D-Central Canada, Solo Satoshi, NiceHash, MiningRigRentals, Braiins OS+, Ledger/Trezor, and NDAX/Kraken CAD off-ramp.

## Publish Live on GitHub Pages (2 Minutes)
1. Upload or push the contents of this folder to `https://github.com/mikewhite22455-del/Hashcade` (`main` branch).
2. Open your repo on GitHub → **Settings** → **Pages**.
3. Under **Build and deployment → Source**, choose **Deploy from a branch**, select **`main`** and **`/ (root)`**, and click **Save**.
4. In ~30 seconds, HASHCADE will be live at:  
   **`https://mikewhite22455-del.github.io/Hashcade/`**

## Add to `lg-digital.ca` Later
Whenever you want to link HASHCADE from your main LG Digital site, simply add a button or nav link pointing to `https://mikewhite22455-del.github.io/Hashcade/` (or point a custom subdomain like `hashcade.lg-digital.ca` to GitHub Pages via a CNAME record).

## Local LAN Auto-Scan & Antminer/WhatsMiner (`:4028`) Support
Modern browsers restrict HTTPS sites from scanning local `http://192.168.x.x` subnets and raw TCP `:4028` ports. For full `/24` LAN auto-discovery (Bitaxe HTTP + Antminer/WhatsMiner/Braiins OS+ TCP `:4028`) and read-only NiceHash Order monitoring, use the companion **LG Digital Windows Desktop** app (`lg-digital-windows-desktop-private-live.zip`).
