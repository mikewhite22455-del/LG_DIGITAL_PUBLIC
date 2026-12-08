# Public mining feeds (Firebase Hosting)

Firebase Hosting is static; its browser cannot reliably read the pool providers directly. The `/api/mining-public/v1/*` Hosting rewrite runs a dedicated, read-only HTTPS function with eight fixed sources. It does not serve wallets, user credentials, trading or purchase routes. Other providers keep their existing routes. In-memory and CDN caches are bounded to 30 seconds; source failures return an unavailable response, not old values relabeled as live.

## Validation and rollout

- Run `node --test mining-functions/relay.test.mjs web/mining-feed-client.test.mjs web/pool-profit-compare.test.mjs`.
- Require both sources to pass `node mining-functions/check-upstreams.mjs` on a permitted server network. A healthy relay does not make an unavailable upstream healthy. If ViaBTC changes its public endpoint or no longer serves unauthenticated quote data, leave it unavailable until a supported feed is confirmed. Do not put any account credentials in this public function.
- Cloud Functions requires the Firebase Blaze plan and an authorized deploy identity. Confirm the billing impact and obtain production approval first. Do not enable billing solely to deploy this change.
- Deploy only the `public-mining` function codebase from the verified commit with `firebase deploy --only functions:public-mining --project gen-lang-client-0651956804`. Verify the public GET and expected quote schema. Then merge the Hosting rewrite, which triggers the existing automatic Hosting deployment. Verify actual NiceHash and ViaBTC quotes with the Antminer Z15 Pro selected, that stale or missing values cannot produce a winner, and that purchases remain off.
- If rollback is needed, revert the Hosting rewrite before retiring the function. The previous benchmark behavior is safe while a provider is unavailable.
