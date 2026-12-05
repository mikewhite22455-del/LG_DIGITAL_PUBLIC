# LG Digital — NiceHash × ViaBTC Miner Desk (implementation notes)

Educational analytics plus **authorized external checkout** to official NiceHash marketplace / EasyMining URLs (quote + spend-cap + audit). **Does not** call NiceHash private order, pool-switch, or withdrawal APIs.

## Official API sources

| Surface | Auth | Endpoints used |
|---|---|---|
| NiceHash public | None | `GET https://api2.nicehash.com/main/public/simplemultialgo/info`, `/buy/info`, `/mining/algorithms`, `/stats/global/current` — [Software Developers](https://www.nicehash.com/software-developers), [REST docs](https://www.nicehash.com/docs/) |
| NiceHash private (optional) | HMAC-SHA256 (`X-Time`, `X-Nonce`, `X-Organization-Id`, `X-Request-Id`, `X-Auth`) + **VMDS** only | `GET /main/api/v2/mining/algo/stats` — worker/algo stats. Order / pool-switch APIs are intentionally not called. |
| ViaBTC public | None | `GET https://www.viabtc.com/res/pool/state/new` — unit output / coin price |
| ViaBTC private | `X-API-KEY` (+ IP allowlist) | **Not wired** (account hashrate/workers require keys) |

Seller gross BTC/day (calibrated vs ViaBTC SHA-256): `paying × hashrate_native / 1e8`.

## Credential security

- Optional NiceHash org credentials live in `EncryptedNiceHashCredentialStore` (AndroidKeyStore AES-256-GCM DataStore).
- Never log plaintext keys. Prefer VMDS-only API keys (no order permissions).
- Demo workers render when credentials are absent.

## Partnership / affiliate

- BD: `info@nicehash.com` · Marketing: `marketing@nicehash.com`
- Partner program: https://www.nicehash.com/mining-affiliate (company KYC/KYB; mining-seller fee share)
- Template: `play_store/PARTNER_OUTREACH_PLAYBOOK.md` §3

## Code map

| Area | Path |
|---|---|
| Hardware catalog (Z15 Pro + ASIC/GPU/CPU) | `app/.../MinerHardwareCatalog.kt` |
| P&L engine (fees, kWh, USD/CAD, alerts) | `app/.../PoolProfitCompareEngine.kt` |
| ViaBTC public client | `app/.../ViaBtcPublicClient.kt` |
| NiceHash paying + optimizer | `app/.../NiceHashOptimizerClient.kt` |
| Worker monitor (VMDS / demo) | `app/.../NiceHashWorkerMonitorClient.kt` |
| Alert persistence | `app/.../MiningProfitAlertStore.kt` |
| Miner desk UI | `app/.../MiningDeskCompareSection.kt` |
| Web compare + API | `web/pool-profit-compare.mjs`, `GET /api/mining/pool-compare` |

## Tests

- `PoolProfitCompareEngineTest` (JVM)
- `web/pool-profit-compare.test.mjs`
- Existing `VirtualMiningMathTest`, `nicehash-public.test.mjs`
