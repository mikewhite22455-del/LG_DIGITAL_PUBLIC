# LG Digital Desktop — Private Owner Live Build (4 Crypto Exchanges · USD & CAD)

**Private owner testing build only.** Public `lg-digital.ca` website and Google Play Android app are untouched.

## Supported 4 Crypto Exchanges (USD & Canadian CAD)
1. **Kraken Pro** — Native `CAD` & `USD` spot pairs (`BTC`, `ETH`, `SOL`, `XRP`, `LTC`, `DOGE`), HMAC-SHA512 + monotonic nonce.
2. **Coinbase Advanced** — Native `USD` & `CAD` spot pairs, supports both **CDP ES256 EC Private Key PEM (JWT)** and legacy HMAC keys.
3. **NDAX Canada** — FINTRAC-registered Canadian exchange via live AlphaPoint WebSocket (`wss://api.ndax.io/WSGateway/`), dynamic `GetInstruments` lookup for `CAD` and `USD/USDC` spot books + numeric User ID auth.
4. **Gemini ActiveTrader** — Regulated US & Canadian exchange (`api.gemini.com`), native `USD` & `CAD` spot pairs, HMAC-SHA384 + IOC market collar & GTC limit orders.

---

## Quick Start on Windows 10 / 11
1. Install **Node.js 22 LTS** from https://nodejs.org/ (one-time).
2. Unzip `lg-digital-windows-desktop-private-live.zip` anywhere on your PC (e.g., `C:\LG-Digital-Private`).
3. Double-click **`START-PRIVATE-LIVE.bat`** (runs safety tests first, then opens the desktop app in Private Live mode).
   - Or to compile a standalone `.exe` installer / portable `.exe` on your PC, double-click **`BUILD-PRIVATE-WINDOWS-EXE.bat`** (outputs to `dist\`).

---

## Step-by-Step to Turn On Live Trading Safely
1. **Always starts in Paper Mode** ($10,000 CAD + $10,000 USD virtual cash) on every launch.
2. Go to **Vault & Live Gate**:
   - Click **Run 4-Exchange Checks** (verifies Kraken, Coinbase, NDAX, and Gemini USD+CAD order/fill/cancel/recovery & withdrawal-block without real funds).
   - Add trade-only API keys for any or all 4 exchanges with **Withdrawals & Transfers DISABLED**:
     - **Kraken Pro:** Create key with *Query Funds, Query Open/Closed Orders, Create & Modify Orders, Cancel Orders* — **Withdraw OFF**.
     - **Coinbase Advanced:** Create CDP API Key (`organizations/.../apiKeys/...`) + EC Private Key PEM with *View + Trade* — **Transfer OFF**.
     - **NDAX Canada:** Enter your numeric **User ID**, API Key, and API Secret — **Withdraw OFF**.
     - **Gemini ActiveTrader:** Create API key with *Trader* role — **Fund Management / Withdraw OFF**.
   - Click **Test Live** next to each saved exchange to confirm live **CAD & USD** balances load cleanly.
3. In **Explicit Live-Mode Opt-In**, check the preflight & risk checkboxes, type **`START LIVE`**, and click **Unlock Live-Mode Gate**.
4. Go to **Adaptive Agent**:
   - Select which of the **4 exchanges** you want active and select **CAD**, **USD**, or **Both**.
   - **No Caps:** Leave **Trade Size** at `0` to deploy full available balance (minus spot fee headroom), or enter any custom CAD/USD amount with no upper cap. There are no daily-loss caps and no open-position count caps. Stop-Loss %, Trailing Stop %, and Take-Profit % are optional (`0` = OFF).
   - Submit any manual live spot order (or click `100% MAX`) or click **Start LIVE Autopilot**.
   - Press the red **`STOP ALL`** button in the top-right bar at any time to immediately halt autopilot, cancel open live orders across configured exchanges, and return to Paper Mode.
