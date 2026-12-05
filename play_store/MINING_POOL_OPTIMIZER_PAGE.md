# Mining Pool Optimizer — LG Digital Development

Status page for the universal Mining Pool Optimizer (Slack Space declined; this file + Cursor Canvas are the working records).

**Production deployment requires separate approval. No automatic pool switching. Trading untouched.**

## Verified commits (2026-12-05)

| Repo | Branch | Commit | Notes |
|---|---|---|---|
| `LG_DIGITAL_PUBLIC` | `cursor/mining-virtual-package-scanner-421c` | `d193684` | Dual-mode Android + web virtual package scanner |
| `LG_DIGITAL_PUBLIC` | `main` | `019dcfe` | NiceHash × ViaBTC miner desk, Z15 Pro, alerts |
| `LG_DIGITAL_PUBLIC` | `codex/pool-profit-optimizer-20261204` (PR #14 draft) | `9fd3ede` | Account-scoped history, CAD FX, pairing telemetry |
| `LG` | `cursor/mining-virtual-package-scanner-421c` | `fd61211` | Owner virtual-packages API + UI toggle |
| `LG` | `codex/mining-optimizer-owner-20261205` (PR #220 draft) | `5e1df8a` | Owner optimizer + Android pairing |

## Implementation progress

Done:
- Live NiceHash public SMA / buy-info / EasyMining solo+team feeds
- Toggle: **Hashpower Rentals** ↔ **EasyMining Packages**
- Per-algorithm calculator ranks (cost, EV/edge, worth-it)
- Electricity, pool fees, USD/CAD net (fleet scenarios + miner desk)
- Payout threshold estimates (coin balance accrual)
- Configurable scenario / profitability alerts (local; not auto-switch)
- Historical scenario charts (owner/web PR #14 / #220)
- Hardware catalogue: ASIC (Z15 Pro, S21, L9, …), GPU, CPU
- Pools: NiceHash marketplace, ViaBTC public unit output, manual baselines for F2Pool/2Miners/Kryptex

Remaining:
- Merge draft PRs after review (keep draft until release approval)
- ViaBTC authenticated account earnings adapter (IP allowlist + key)
- Background push for mining floors
- Signed release APK with versionCode > 26 for optimizer-inclusive build
- Firebase Hosting / Play upload secrets (`FIREBASE_TOKEN`, `PLAY_SERVICE_ACCOUNT_JSON`)
- Cloud Run production URL + Google DNS mapping (still need authenticated GCP session)
- Device Google sign-in + persistence UI tests

## Test results

- Android unit tests (`VirtualPackageScannerMathTest`, `PoolProfitCompareEngineTest`, `VirtualMiningMathTest`): **BUILD SUCCESSFUL**
- Web `virtual-package-scanner.test.mjs` + pool compare: **7/7 pass** (includes live dual-mode scan)
- LG `tests.test_mining_optimizer`: **18/18 OK** (includes rental + EasyMining EV tests)

## API surfaces (read-only)

- Public web: `GET /api/mining/virtual-packages?mode=rentals|easymining`
- Owner: `GET /api/mining/optimizer/virtual-packages?mode=rentals|easymining`
- Android: Labs → Miner → Virtual Mining Package Scanner

## Related draft PRs (do not merge without approval)

- https://github.com/mikewhite22455-del/LG_DIGITAL_PUBLIC/pull/14
- https://github.com/mikewhite22455-del/LG/pull/220
