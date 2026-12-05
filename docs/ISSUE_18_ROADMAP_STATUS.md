# Issue #18 — Master Roadmap Status

Commit trail records Adaptive Agent + Adaptive Miner delivery on `LG_DIGITAL_PUBLIC`.

## Delivered

- Flagship dual home strip: **Adaptive Agent** | **Adaptive Miner**
- Android nav `MINER` tab → Adaptive Miner shell (expanded NiceHash toolkit)
- Strategy Lab: physical ASIC vs NiceHash rental, TOU electricity, provenance tags
- Mining order quote plane: idempotency, caps, audit log, **`LIVE_PURCHASES_ENABLED=true`**
  - Execute → `CHECKOUT_READY` opens **official NiceHash** marketplace / EasyMining
  - LG still does **not** call NiceHash private order, pool-switch, or withdrawal APIs
- Web `/hashrate-lab` Adaptive Miner branding + Strategy Lab UI
- Web APIs: `GET /api/mining/strategy-lab`, `POST|GET /api/mining/quote`
- Membership + Labs copy updated; trading Exit-Only / risk controls preserved
- Owner suite menu paired labels (Adaptive Agent / Adaptive Miner)

## Still gated

- Server-side NiceHash private marketplace order placement
- Recurring / automated hashpower purchases
- Automatic pool switching or withdrawal access
- Separate Render production cutover authorization (Firebase marketing host may auto-update on `main`)
