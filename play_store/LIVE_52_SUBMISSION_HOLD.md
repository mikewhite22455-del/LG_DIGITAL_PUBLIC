# LG Digital 2.5.25 (52) — HOLD FOR PAPER APPROVAL

Status as of 2026-12-19: **SOURCE AND SIGNED CANDIDATE VERIFIED; PUBLIC RELEASE NOT AUTHORIZED OR CERTIFIED.**

## Release control

- Keep Android Paper Mode 2.5.24 (51) submission independent. Do not overwrite, withdraw, or modify its Play track while under review.
- Keep 2.5.25 (52) on the isolated `review/live-trading-52-20261218` branch and its GitHub Actions artifacts. Do not merge to `main`, publish a GitHub Release, deploy the website, submit an AAB/APK to Play, distribute to customers, or enable/place live orders.
- Approval of Paper Mode is a **necessary sequencing milestone, not sufficient approval for live trading**. Any subsequent live submission requires explicit owner authorization after all gates below.

## Verified engineering evidence

- GitHub Actions run: https://github.com/mikewhite22455-del/LG_DIGITAL_PUBLIC/actions/runs/50413041226 ; commit `698e9063ebc3f42239bfc4ba4152acb6dca7b1c9`.
- Successful production-signed build 52 APK artifact `17278192416`; AAB artifact `17278886954`; verification artifact `17278187427`.
- Locally tested offline on Windows: 215 debug tests (0 failures, 3 skipped), 215 release tests (0 failures, 2 skipped), and website test suite 97 passing. These are **synthetic/unit tests**, not provider certifications or actual money execution.
- App supports intended user-armed, on-device three-exchange Spot Autopilot. Each new buy is capped at 50% of the available quote balance inclusive of estimated fees; this is **not** an aggregate exposure or loss cap. App-level monitoring can be interrupted; exits are not guaranteed.

## Still required before saying “fully release-ready”

- [ ] Confirm Paper Mode 51 approval from the actual Play Console track (not just an email indicating receipt).
- [ ] Rebase/reconcile live candidate with latest `main` without losing either source's fixes (GitHub comparison on 2026-12-19: candidate ahead 17, behind 2 commits). Rebuild and reverify artifacts after any code change.
- [ ] Install signed 52 candidate in a *private authorized* test environment with exact version, package and signer fingerprint read back. Current ADB check on 2026-12-19 found **no connected device**; no physical S26 screen-off, notification, stop, sign-out/revocation or crash-recovery test has been proven for this candidate.
- [ ] Verify safe non-funded/sandbox provider scenarios, order permission rejection, partial fills, duplicate and reconnect recovery, stale quotes, slippage and fee treatment, CAD/USD segregation, explicit start/stop, and account isolation. Do not place real orders merely to satisfy testing.
- [ ] Obtain provider permission/terms confirmation for distributed automated spot client use (especially NDAX API policy and sandbox/DEA certification); do not represent offline tests as exchange signoff.
- [ ] Confirm live reviewer access independently of Paper reviewer sign-in, including reusable English instructions and video for dataSync foreground service if applicable.
- [ ] Update live version screenshots, short/full listing, risk disclosures, privacy policy, website terms, and Data Safety to match **real order submission**, including 50% per-buy limit and no guaranteed exits. Paper Mode's read-only language must not be reused for live.
- [ ] Resolve Google Play Canada financial-feature classification and document required registration or valid applicable alternative. Do **not** assume non-custodial automation automatically qualifies for an exemption.
- [ ] Revalidate country availability, regulatory obligations, and any Google Play Trust & Safety conditions; check reviewer console flags, signing/upload key and mapping.
- [ ] Obtain explicit owner approval for final live Play submission and any public website release.

## Google Play policy evidence

Kelvin's Google Play Developer Support email, 2026-12-18, ticket `0-2892000042440`, explicitly states that Play **does not pre-approve or assign declaration categories before formal review**. It says a Canadian app declared as cryptocurrency exchange or software wallet generally requires developer FINTRAC MSB registration; any claimed alternative needs supporting regulatory correspondence or counsel's legal assessment, disclosure of provider/regulatory status, and relevant Trust & Safety conditions. Without a lawful applicable route, Canada should be excluded. This email is guidance, **not a grant of exemption**.

Official source: https://support.google.com/googleplay/android-developer/answer/16329703
Declaration: https://support.google.com/googleplay/android-developer/answer/13849271
Reviewer access: https://support.google.com/googleplay/android-developer/answer/15748846

## Draft public-facing release description — NOT YET PUBLISHED

LG Digital is an Android crypto-analysis and spot-order client offering simulated Paper Mode and, subject to account and regional eligibility, an explicitly user-started Spot Autopilot for Kraken Pro, Coinbase Advanced and NDAX. Trades are executed by users' own exchanges, which hold the assets. Users configure trade-only API permissions with withdrawals and transfers disabled. The live session monitors eligible CAD/USD spot pairs on device for a maximum of five hours, subject to Android, network and account limitations. Each new buy is limited to 50% of available quote-currency cash including estimated fees; this is not a total spending or loss limit. LG Digital does not guarantee profits, prevent losses, or guarantee timely exits, and stopping the session does not automatically liquidate holdings or cancel previously submitted orders.

**Do not use “approved in Canada,” “regulated exchange,” “guaranteed stops,” “risk-free live trading,” or “certified by Kraken/Coinbase/NDAX” unless separately substantiated.**

## After Paper Mode approval

1. Confirm the approved Paper build/version and baseline configuration.
2. Complete the unchecked technical and policy gates above; rebuild/verify any changed source.
3. Present final staged listing, declaration choices, reviewer access and country selection to the owner.
4. Only after separate explicit approval, submit 52 to the correct track. Never automatically publish on Paper Mode approval.
