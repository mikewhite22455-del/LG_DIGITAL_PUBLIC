# Adaptive Agent and Adaptive Miner

[Master roadmap (#18)](https://github.com/mikewhite22455-del/LG_DIGITAL_PUBLIC/issues/18)

## Release candidate

The Android home cards use the existing trade and NiceHash routes. The Adaptive Agent card reports Exit-Only from the existing autopilot telemetry. The desktop Adaptive Agent entry opens a BTC paper autopilot with its own simulated balance, order cap, cooldown, trailing exits and drawdown lock. Reloading starts a new paused session. It uses public BTC market quotes and runs only in the open page. The existing desktop trade ticket and Android autopilot still control their respective execution flows.

Adaptive Miner extends the existing hashrate lab and Android toolkit. The strategy calculators compare the same effective hashrate on the same algorithm over the same duration, using a daily average electricity schedule. Their inputs are examples until replaced. The web pool comparison records recent observations in the open page and evaluates the user-entered lead threshold when both compatible quotes are recent. Time observed is when LG Digital received the provider responses. It is not the provider's own timestamp. Android continues to use the existing pool comparison and worker screens through the physical monitor and mining-lab entries.

Android virtual sessions persist by signed-in Firebase UID and remain available to that UID across restarts. Guest tracking lasts for the open workspace. Legacy sessions written without an account identifier stay on disk and are not attributed to any signed-in account. A manually logged zero payout is distinguishable from a projection. The web 2Miners lookup does not reload or persist an address across visits.

## Authentication and credential boundaries

- Android Google sign-in uses Credential Manager to obtain a Google ID token and exchanges it with Firebase Auth. Firebase handles the sign-in session. Cloud data uses Firestore paths under the signed-in UID and rules check the UID against the path. App Check uses Play Integrity for release and its debug provider for debug. See `GoogleAuthHelper.kt`, `CloudSyncRepository.kt`, `AppCheckConfig.kt` and `firestore.rules`.
- Some web sync tools accept a Firebase UID and Firebase ID token from the operator and send the token as a Firestore bearer header. Browser owner lead and analytics administration goes through a different passcode session. The owner passcode can come from deployment configuration or persist as a salted scrypt hash. Login issues an eight-hour random bearer token, kept in process memory and in the owner page's JavaScript memory. Logout revokes the session token. See `web/app.js`, `web/owner.js`, `web/server.mjs` and `web/growth-store.mjs`.
- Android NiceHash read-only credentials live in a distinct AndroidKeyStore-backed encrypted store. They sign worker-stat requests. Android exchange credentials use their own store. Node live exchange routes use deployment credentials to sign exchange requests and have a different request path from the owner analytics session. This deserves a separate auth review before a hosted live trading release. The new paper engine calls neither live route. See `EncryptedNiceHashCredentialStore.kt`, `NiceHashWorkerMonitorClient.kt` and `web/live-exchange.mjs`.

## Future purchase architecture (disabled)

- Resolve the account from the authenticated server session and keep dedicated mining credentials in an account-scoped vault. Authorize quoting separately from trading, funding, and order submission. Never request withdrawal access.
- Make a quote immutable and bind it to the account, provider, market, algorithm, pool, duration, normalized hashrate units, maximum total spend, fee breakdown, currency, and expiration. Quote IDs cannot be transferred across accounts. Reject stale or unsupported quotes.
- If purchase access is separately approved, require explicit confirmation of the quote. In one database transaction, register the unique account and idempotency key, reserve the full spend against per-order and rolling caps, and enqueue the intent. Return the stored intent on a matching replay. Reject reuse of the key with different quote content.
- If a provider response is lost, hold the reservation and transition the intent to pending reconciliation. Restart recovers unresolved intents from durable storage. Check provider order status or require manual review before any retry. Release or settle the reservation only after a confirmed state transition.
- Record account-scoped append-only events for quote issuance, confirmation, spend reservation, provider acknowledgement, reconciliation, and settlement. Store references and amounts. Exclude credentials. Verify isolation and simulate concurrent duplicates and ambiguous timeouts before enabling any purchasing route.
- The current app has no LG Digital hashpower checkout, recurring purchase, or purchase API. NiceHash links lead to the provider. Eligibility, provider idempotency guarantees, account verification, payment terms, and regulatory review are release gates.

## Publication checks

Google Play permits remote mining management and prohibits on-device cryptocurrency mining. Digital in-app memberships generally require Play Billing. Physical hardware purchases are excluded from Play Billing. The pricing and hardware links in this change point to the existing website sections. Review the app's complete policy and disclosures separately before a store submission. See [Google Play blockchain policy](https://support.google.com/googleplay/android-developer/answer/13607354) and [Google Play payments policy](https://support.google.com/googleplay/android-developer/answer/9858738).

NiceHash documents business-order capabilities and market limits in its [business order guide](https://www.nicehash.com/support/hash-power-marketplace/orders/how-to-create-a-business-order-ui-%26-api-guide). Provider name and existing assets identify the data source. Written branding permission and business approval have not been verified. No production deployment or account configuration is part of this change.
