# LG Digital Command Center — Google AI Studio Export

## Provenance
- **Repository:** `https://github.com/mikewhite22455-del/LG_DIGITAL_PUBLIC`
- **Branch:** `main`
- **Verified HEAD Commit:** `c43a3299cfc72206a420044bb770e8f206edb706` (`2026-12-21T08:24:49Z` — *feat(app): expose Google Play release and update Firebase routing*)
- **Verified Commit Ancestry:** 3 commits ahead of `ebac9fb48a77ca3a1864a107e0bc1b629ea22959` (*feat(command): add mobile-first command center interface*):
  1. `f3fa1ce1fb` — Redirect legacy membership and app-info URLs to canonical pages
  2. `9447024ec6` — Redirect legacy HTML aliases to canonical public pages
  3. `c43a3299cf` — feat(app): expose Google Play release and update Firebase routing

## Deliverables
1. **`lg-digital-command-center-preview.html`** — Single-file, self-contained HTML preview. Double-click or open in any browser offline. Preserves the approved `main` Mobile-First Command Center design (`web/command.html`, `web/command.css`, `web/command.js`, bundled `DM Sans` / `DM Mono` fonts, and `lg_digital_emblem.png`), with inline base64 assets, accurate offline sample-data labels, and an interactive **Preview · Deps** disclosure modal.
2. **`lg-digital-command-center-source.zip`** — Complete source archive containing:
   - `web/command.html` (verbatim from `main`)
   - `web/command.css` (verbatim from `main`)
   - `web/command.js` (verbatim from `main`)
   - `web/analytics.js` (verbatim from `main`)
   - `web/command.test.mjs` (verbatim from `main`)
   - `web/assets/android/lg_digital_emblem.png` (verbatim from `main`)
   - `web/assets/android/dm_sans.ttf` (verbatim from `main`)
   - `web/assets/android/dm_mono.ttf` (verbatim from `main`)
   - `web/assets/og-share-card.png` (verbatim from `main`)
   - `preview/lg-digital-command-center-preview.html`
   - `EXPORT_MANIFEST.json`
   - `README.md`

## Accurate Labeling of Sample / Simulated Data
| UI Surface | Status | Details |
|---|---|---|
| Top Spot Ticker (`#liveTickerItems`) | **Sample Baseline Offline** | Static quotes (BTC `$97,695`, ETH `$3,420`, SOL `$214.50`, KAS `$0.148`, LTC `$108.40` USD; `cadRate = 1.38`) until `GET /api/markets` responds. Labeled `SAMPLE BASELINE` in standalone preview. |
| Adaptive Agent Sandbox (`#sandboxCard`) | **Client-Side Simulation** | Synthetic random-walk candlesticks, simulated RSI(14), `$18,115.94 USD` (`~$25,000 CAD`) starting paper equity, and simulated paper fills (`BUY` / `LOCK`). Zero real exchange API keys or orders. |
| Adaptive Miner & ASIC Store (`ASIC_CATALOG`) | **Sample Baseline Catalog** | 6 flagship rigs with static CAD prices, static `grossRevUsdPerDay` estimates, and static NiceHash Rental EV (`+$1.03 USD/day`). Full 47-ASIC dataset lives at `lg-digital.ca/hashrate-lab`. |
| 10-Pool Movers (`#poolMoversList`) | **Static Sample HTML** | 3 static rows (`ViaBTC +4.8%`, `Foundry USA +2.1%`, `2Miners -1.3%`) baked into `command.html` (not fetched dynamically by `command.js`). Labeled `Sample` in standalone preview. |
| Hardware Cart (`#cartModal`) | **Client-Side In-Memory** | Cart state is local to the browser session; invoice checkout lives on `/miner-store`. |
| 1-Tap CSV Export (`#downloadCsvBtn`) | **Sample Ledger** | Client-side 3-row CRA/Koinly sample CSV (`lg-digital-sample-cra-koinly-ledger.csv`). |

## Backend & Site Dependencies
| Dependency | Caller | Required Provider | Standalone Preview Behavior |
|---|---|---|---|
| `GET /api/markets` | `web/command.js` | `web/server.mjs` | Skipped on `file://`; displays `SAMPLE BASELINE` quotes. |
| `GET /api/affiliates` | `web/command.js` | `web/server.mjs` | Skipped on `file://`; retains official fallback `https://` partner URLs. |
| `POST /api/leads` | `web/command.js` (`#appNotifyForm`, `#bookingForm`) | `web/server.mjs` | Returns offline preview toast directing users to `lg-digital.ca` or `lyle.gough@lg-digital.ca`. |
| `POST /api/analytics/event` | `web/analytics.js` | `web/server.mjs` | Disabled in standalone preview; verbatim `analytics.js` included in source ZIP. |
| 16 Site Bridge Routes (`/`, `/trading-desk`, `/hashrate-lab`, `/miner-store`, `/tools`, `/videos`, `/concierge`, `/enterprise`, `/partners`, `/download`, `/how-it-works`, `/memberships`, `/faq`, `/privacy`, `/terms`) | `web/command.html` | Firebase Hosting / `web/server.mjs` | Rewritten to `https://lg-digital.ca/...` in standalone preview; preserved verbatim root-relative in source ZIP. |
