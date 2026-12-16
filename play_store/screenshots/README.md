# LG Digital — Google Play Screenshots Folder (`play_store/screenshots/`)

Store your 8 final Google Play phone screenshots (`1080 × 1920` PNG) in this folder before submitting to Google Play Console.

> **Why these must be captured from the live app:** Google Play requires screenshots to show the **actual running app UI** (AI-generated mockups risk Store Listing rejection). Because the cloud build assistant does not have access to your emulator screen or phone, capture the 8 raw screens in Paper Mode first, then optionally run them through `screenshot_framer.html` in this folder to produce polished `1080 × 1920` Play Store PNGs in under 2 minutes.

## Fastest Ways to Capture the 8 Raw Screens
1. **Option A — On your Android phone (recommended, crispest):** Export the APK from AI Studio, install it on your phone, keep **Paper Mode ON**, and press `Power + Volume Down` on each of the 8 screens below.
2. **Option B — From the AI Studio Preview Emulator:** Open each screen in Paper Mode inside the streaming emulator on the right side of AI Studio and take a cropped screenshot of the phone display (`Win + Shift + S` on Windows, `Cmd + Shift + 4` on Mac).

## Exact 8 Filenames to Save Here
1. `01_dashboard_paper_mode.png` — Dashboard with Paper Mode badge & live BTC/ETH/SOL prices
2. `02_beginner_5_step_guide.png` — Beginner's 5-Step Start-Here Guide (Step 2 or Step 5 expanded)
3. `03_trade_risk_controls.png` — Trade screen with Stop-Loss / Trailing Stop & Exit-Only Drawdown Lock ON
4. `04_exchange_api_3_venues.png` — Exchange Configuration showing Kraken Pro, Coinbase Advanced, and NDAX Canada (Withdrawals OFF, no real keys)
5. `05_ai_advisor_briefing.png` — AI Market Briefing or Floating AI Chat response (clean dark theme)
6. `06_nicehash_portal_lab.png` — NiceHash Web Portal / Profit Optimizer or Links Hub
7. `07_universal_miner_hub.png` — Universal Miner & Pool Hub (kWh calculator + 47 ASICs)
8. `08_vault_wallets_csv.png` — Vault with Watch-Only Cold Wallets (demo) & 1-Tap CSV Export

## 1-Click Framing Tool (`screenshot_framer.html`)
Open `play_store/screenshots/screenshot_framer.html` in Chrome, Edge, or Safari:
- Drop each raw screenshot onto its matching numbered card.
- Tweak any headline/sub-caption if you want (all 8 are pre-filled with Google Play policy-compliant text).
- Click **Download PNG (1080×1920)** on each card (or **Download All Ready PNGs**) and save the exported files into this folder alongside `play_store/app_icon_512x512.png` and `play_store/feature_graphic_1024x500.png`.
