# LG Digital · HASHCADE — Standalone Web Preview Export

- **Source:** `LG_DIGITAL_PUBLIC` (`main` @ `c43a3299cfc72206a420044bb770e8f206edb706`)
- **Mode:** Free-to-play virtual Hash Credits ($0 cash value) + read-only NiceHash EasyMining / 2Miners telemetry.
- **Isolation:** Kept strictly separate from live `lg-digital.ca` (`firebase.json` ignores `**/hashcade*`) and your Google Play Android app (`com.aistudio.lgdigital.kxrmqp`).

## Open the Preview
Download `lg-digital-hashcade-preview.html` and double-click it in any modern browser to play all 5 arcade modes (**ASIC Reels**, **Block Hunt Wheel**, **Plinko Hash Drop**, **Block Mines**, **Daily Crypto & Mining Pick'em**) and inspect the **Solo Block-Hunt Command Deck** + **Terms/Privacy** offline.

## Backend API Dependencies (optional in preview)
- `GET /api/hashcade/partner` — Dynamic partner referral URLs (falls back to official `https://` URLs offline).
- `GET /api/mining/virtual-packages?mode=easymining` & `GET /api/mining/fx` — Live NiceHash EasyMining packages & BTC/CAD FX (falls back to public NiceHash/CoinGecko endpoints or offline reference FX).
- `GET /api/mining/2miners?coin=...&wallet=...` — Public 2Miners wallet worker lookup (falls back directly to public 2Miners API).
