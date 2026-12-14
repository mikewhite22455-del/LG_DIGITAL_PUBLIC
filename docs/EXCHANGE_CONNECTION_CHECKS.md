# Exchange connection checks (Android)

A saved key does not mean the exchange accepted it. Test each supported connection on Android in Paper Mode, with a read-only key and withdrawals disabled. Do not use a live order to test a connection. A successful balance response proves account-read access only, not order permissions, order execution, desktop support, or geographic eligibility.

| Route | Read-only check implemented in Android |
| --- | --- |
| Kraken Pro | Signed private balance response |
| Coinbase Advanced | Brokerage account list. Android signs account reads using the CDP ECDSA key and does not enable live orders with that key. Real-account verification remains pending. |
| Bitstamp, Binance Spot, Gemini, KuCoin | Exchange account/balance response. Verify provider eligibility for the user’s jurisdiction before offering any route. |
| Ndax Canada | Numeric User ID, read-only API key and secret; authenticated WebSocket position list. Stay in Paper Mode. Live routes are disabled. |
| dYdX v4 | Wallet read is not verified in Paper on this build. Provider-operated frontends restrict Canada; do not advertise Canadian access or enable trading. |

For a Canada launch, prioritize read-only checks for Kraken, Coinbase and Ndax. Consult the [current Canadian Securities Administrators list](https://www.securities-administrators.ca/crypto-platforms-regulation-and-enforcement-actions/crypto-platforms-authorized-to-do-business-with-canadians/) and provider terms before advertising any venue as available. Do not assume that a public market-data feed permits connecting or trading.

On a test phone, verify a correct read-only key reaches the expected account and a bad/revoked key cannot display Connected. Check that Ndax can sync balances in Paper without arming Live and that unavailable keys, region errors, and timeouts are reported without exposing credentials. Confirm Coinbase CDP and other supported key formats separately. Desktop and authenticated exchange access must be checked separately.

## Coinbase follow-up

Before release, verify locally generated request-bound JWTs with a View-only key on an approved phone build. Perform an account read, wait for the first token to expire, then perform a second read with a fresh token. Confirm expired or invalid credentials cannot report Connected, and do not request trade or withdrawal permission. See [Coinbase key authentication](https://docs.cdp.coinbase.com/coinbase-app/authentication-authorization/api-key-authentication).
