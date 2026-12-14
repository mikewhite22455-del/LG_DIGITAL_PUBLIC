# CAD and USD Autopilot readiness

This branch prepares exact CAD/USD market discovery. It does not change orders,
funding, current settings, or which exchanges can trade live.

- Kraken: the existing runner still passes USD-denominated amounts and the
  legacy single-pair lookup. The new catalog stores verified online CAD and
  USD pair IDs independently. It is not yet wired to the order runner.
- Ndax: keep the existing read-only live route and separate CAD Paper Mode
  fixtures. Test real order lifecycle only after an appropriate provider test
  path is available. Do not infer USD support from a listed CAD market.
- Coinbase: balance/authentication and order-transport verification remain
  separate. Neither a key import nor developer application verifies execution.
- Other venues: keep unavailable routes off the live menus. A locally listed
  pair is not proof of client/account eligibility.

Before routing an automated order, require a freshly observed exact product on
the intended exchange and a verified free balance in that product's native
quote. No automatic FX conversion, stablecoin substitution, or fallback to
another venue. Percentage limits and combined analytics must not turn a
converted display balance into buying power. Require fees and quantity/price
increments in native currency, protective exits tied to the same market,
fills/cancellations reconciled to the venue, and no duplicate submission
following disconnect/restart. Preserve existing USD runs and do not migrate
the currency of existing positions implicitly.

Test pure exact-pair selection with AutopilotQuoteCatalogSmoke.java (JDK 17+
or ECJ) and the Android AutopilotQuoteCatalogTest. The JVM smoke tests do not
verify exchanges, Gradle integration, or live execution.

## Offline sizing and exit checks

The offline preview accepts a worst acceptable buy price and a free balance
from the exact exchange. The quote, allocation, price and reported quote fees
must match the selected market. Fee currency is explicit (base or quote).
It rounds size down by lot, limits the buy price to the proposed cap, respects
minimums and the cash reserve, and uses only filled base quantity for exits.
The exit preview cannot target another pair, currency, or venue. These are
sizing previews, not claims of accepted orders, actual fees or fill behavior.
Live and paper configurations are unchanged.

### Verification paths still needed

- Kraken's [validation-only option](https://docs.kraken.com/api-reference/trading/add-order)
  can verify a correctly authenticated CAD request without matching an order.
  It does not test fills or restart recovery. Do not run against an active
  customer's session as part of these offline tests.
- [Coinbase's preview endpoint](https://docs.cdp.coinbase.com/api-reference/advanced-trade-api/rest-api/orders/preview-orders)
  can validate a specific available product and estimate costs without submitting
  a trade. A preview is not proof that this app can place or reconcile orders.
- [Ndax's API documentation](https://apidoc.ndax.io/index.html) distinguishes
  public instrument discovery from account-authorized asynchronous orders.
  Local fixtures are not a venue sandbox or approval.
- Validate Android compilation and the user-facing path before moving this
  branch forward. Full Gradle execution in this workspace is blocked on the
  distribution download; the two standalone JVM suites ran offline.

## CAD validation-only adapter

`validateKrakenCadPreview` is a separate internal entry point, not an
Autopilot, journal, or UI route. It takes explicit test credentials rather than
falling back to application credentials. The request factory hardcodes
`validate=true`, rejects cross-currency or non-Kraken products, and cannot
switch to real submission. The adapter accepts a Kraken validation response
only if it contains a description and no order ID. This path has not been
compiled on Android or run against an account. Before any account-side tests,
require an authorized isolated test account/session and a freshly confirmed
product and available cash; never reuse the running USD session.

Kraken's validation endpoint requires **Create & modify orders** permission
even with `validate=true`. A View-only key cannot validate the request. Do
not change the permissions on an existing key or use one tied to a running
Autopilot. Kraken's [Advanced API FAQ](https://support.kraken.com/articles/advanced-api-faq)
describes a qualified-client Spot test environment for REST/WebSocket, with
separate onboarding. Eligibility and access have not been confirmed. This
is the appropriate path to investigate for fills, fees, and recovery; a
validation-only response does not certify any of those.
