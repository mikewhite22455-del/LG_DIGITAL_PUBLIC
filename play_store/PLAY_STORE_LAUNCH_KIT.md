# LG Digital — Google Play Store Launch Kit (proposed v2.5.24 / 51)

**Approval draft, December 16, 2026. Candidate 51 is not yet built, uploaded or deployed. No form submission, settings change, public deployment or rollout is authorized by this document.**

Package: `com.aistudio.lgdigital.kxrmqp`. Source baseline: reviewer branch `858ba8474fe08d3e8ca4c3e6547ce6d76b15b7cc` plus the reviewed deletion, disclosure and release-copy patches. Root is preparing versionName **2.5.24**, versionCode **51**. Candidate 49 / 2.5.22 remains the previously matched Play artifact. Candidate 50 is a reviewer-access prototype, not the proposed launch release.

Pin this kit to the final commit, signed AAB SHA-256 and Play track after build verification. Never describe a source-only change as already shipped.

## 1. Proposed store listing

### App name

```text
LG Digital
```

### Short description

```text
Crypto research, paper trading, AI strategy tools and remote mining analysis
```

### Full description

```text
LG Digital brings cryptocurrency market research, paper trading, AI strategy analysis and remote mining tools to Android.

PAPER TRADING AND STRATEGY RESEARCH
Practice with fictitious balances and orders. Explore indicators, backtests, paper portfolio records and simulated stop-loss, trailing-stop, take-profit and drawdown settings. Simulated results do not predict real returns.

OPTIONAL READ-ONLY EXCHANGE VIEWS
Connect supported Kraken, Coinbase or Ndax accounts using read-only permissions for account views. The public app cannot submit or cancel real exchange orders. Keep trading, transfer and withdrawal permissions disabled.

AI MARKET ANALYSIS
Ask about public market conditions, trading strategies, position-sizing concepts and risk management. AI can be inaccurate and does not replace qualified professional advice. Your message and recent conversation are sent to Google's paid Gemini service; the app does not automatically attach your private holdings or exchange credentials. Report a response from the chat if needed.

REMOTE MINING AND CALCULATORS
View supported external mining-account statistics and compare mining or electricity-cost scenarios. Additional probability and odds calculators provide local calculations; the app does not accept bets or operate a wagering service. LG Digital does not mine on your phone or buy hashpower for you.

OPTIONAL CLOUD SYNC AND LOCAL EXPORT
Use Paper Mode without a cloud account, or sign in with Google to synchronize your paper portfolio, watchlists, alerts and strategy settings. Exchange API secrets are not synced to the cloud workspace. Export your local ledger with Android's file controls. Request account or data deletion from Secure Settings or lg-digital.ca/delete-account.

FREE AND PAID FEATURES
Some advanced analytics require an eligible membership. Android purchases use Google Play. Partner promotions and referral links can open independent services under their own terms.

FOR ADULTS 18+
Cryptocurrency trading and mining involve substantial risk of loss. LG Digital does not hold cryptocurrency, transfer funds or operate a cryptocurrency wallet. Its public trading desk uses paper simulations; background monitoring does not place real-money exits or protect real funds.
```

### Proposed release notes

```text
• Clearer paper-mode and read-only account descriptions.
• Improved account-deletion failure and reauthentication handling.
• Dedicated reviewer access for verified app review accounts.
• Updated privacy disclosures and AI-response reporting guidance.
```

Publish these notes only after the named changes are in the verified artifact. Do not announce availability before an approved release is actually available.

## 2. Listing URLs and public identity

| Field | Proposed/current value |
|---|---|
| Category | Finance |
| Website | https://lg-digital.ca |
| Privacy policy | https://lg-digital.ca/privacy |
| Account/data deletion | https://lg-digital.ca/delete-account |
| Terms | https://lg-digital.ca/terms |
| Public contact | Lyle Gough / lyle.gough@lg-digital.ca |
| Operator shown on legal pages | Seal It Inc., Canada |

Verify the public support/deletion mailbox and any `support@lg-digital.ca` alias used by app diagnostics. The latest mailbox evidence includes a delivery failure; a draft email or configured address is not a successful receipt test. Do not expose the private administrative Google mailbox in public branding.

D-U-N-S, developer identity and account trader confirmations were retrieved separately. They establish those account facts, not approval of this app, individual declarations or financial licences. The app-level trader declaration is already complete.

## 3. Data Safety — complete proposed answer sheet

Use [PLAY_DATA_SAFETY_51.md](../docs/PLAY_DATA_SAFETY_51.md) as the field-by-field source of truth. Do not copy the old blanket “no diagnostics,” “no ads,” automatic private-holdings-to-AI, or “Play checkout means the app collects card details” statements.

Headline proposals: collect/share listed data **Yes**; encryption in transit **Yes** for the inspected collected-data flows; account creation **OAuth**; deletion URL above; no independent security badge; no blanket 90-day automatic deletion; ephemeral processing **No** for selected rows.

Customer account creation is Google OAuth. The administrator-provisioned reviewer password path is sign-in only, not a public signup method. Describe both authentication paths in reviewer/privacy instructions, and answer an account-creation question according to its actual wording.

Selected categories: Name; Email address; User IDs; Other personal info for authentication/profile metadata; User payment info for user-supplied financial account/wallet identifiers; Purchase history; Other in-app messages; In-app search history; Other user-generated content; App interactions; Installed apps for the reCAPTCHA installation path; Diagnostics; Device or other IDs.

Required SDK categories are App interactions, Diagnostics, Device or other IDs, and Installed apps on the enabled automatic reCAPTCHA path. Optional feature categories remain optional. SDK telemetry is not made optional merely because a purchase or QR scan is optional.

The proposed sharing selections distinguish paid-Gemini content and Firebase processing from independently governed Google SDK operational data, and use the specific user-initiated transfer exception for selected providers/search/export. The detailed answer sheet states the exact purpose and exception per row.

The unused Firestore photo URL is removed from new app writes and deleted on subsequent profile updates. This does not globally purge old profiles or alter Google identity-provider metadata. No camera/photo bytes are uploaded by the scanner. Declare identity metadata separately; do not treat the camera permission as proof of photo upload.

### Retention status

Production inspection found no Firestore TTL policies for reports. The source's 30-day `expiresAt` and 48-hour quota expiry do not enforce deletion by themselves. [AI_REPORT_RETENTION.md](../docs/AI_REPORT_RETENTION.md) and [the exact TTL plan](../ops/ai-report-ttl-plan.json) identify the two proposed policies, activation commands, legacy timestamp review and verification. Explicit approval is required before enabling TTL or backfilling records. Enabling TTL makes old expired records eligible for deletion.

Publish the updated retention wording only after the planned behavior is true. Expiry is followed by asynchronous deletion; do not guarantee removal exactly at day 30.

## 4. Financial features

The owner previously approved and saved **Other + Financial advice**, with **Advertising ID = No**, for the existing public capability set. Reconfirm that candidate 51 retains that same boundary before reusing these answers.

Select **Other** and **Financial advice**. Do not select Cryptocurrency exchange, Cryptocurrency wallet, token/NFT services, Stock trading and portfolio management, Prediction markets, Banking, Loans, Mobile payments/digital wallets, Money transfer, Rewards/incentives, BNPL, Crowdfunding, Credit monitoring/reporting or Insurance without an actual qualifying feature. Do not select “My app does not provide financial features.”

### Approved replacement description

> LG Digital provides cryptocurrency market research, paper trading and strategy simulations, optional read-only exchange account views, and remote mining statistics and calculators. It includes AI-generated analysis of trading strategies, position-sizing concepts and risk management. In this public release, exchange connections are read-only: the app cannot submit or cancel real orders, hold cryptocurrency, transfer funds or operate a cryptocurrency wallet. It does not mine cryptocurrency on the device. Sample balances and orders are fictitious. Links to independent third-party services open those services separately.

Financial advice is selected for the shipped AI strategy/risk guidance; a disclaimer does not erase the functionality. This is not a claim about professional licensing. Do not import a third-party exchange's credentials as proof of LG Digital's licence. Reassess country-specific exchange/wallet requirements before any future public release enables those services.

[Financial-features guidance](https://support.google.com/googleplay/android-developer/answer/13849271?hl=en) · [Exchange/software-wallet requirements](https://support.google.com/googleplay/android-developer/answer/16329703?hl=en)

## 5. Ads, audience and content rating

| Declaration | Proposed treatment |
|---|---|
| Contains Ads | Preserve **Yes** for partner promotions. Absence of an ad SDK does not make all promotions non-advertising. |
| Advertising ID | **No**, subject to rechecking candidate 51's merged manifest and implementation. Other identifiers still appear in Data Safety. |
| Target audience | **18 and over**. This is the intended audience, not an inferred IARC rating. |
| Current IARC certificate | Preserve until the actual questionnaire has been reviewed against the new candidate. The existing summary includes age-restricted activities and digital purchases, with 18+ in most regions, ESRB Mature 17+ and Korea 19+. |
| News, health, government and COVID declarations | Preserve existing answers unless the verified feature set changes; do not introduce a new declaration from a keyword alone. |

Sports includes reachable odds, arbitrage-stake and Kelly calculators. Do not copy a blanket “no gambling references” answer without reading the actual IARC question. The current Play prohibition on gambling companion functionality is item 8 under the requirements for **apps showing gambling advertisements**; it does not by itself ban every standalone local probability calculator. The audited calculator does not place wagers, accept participation funds or award real-money prizes, and known partner promotions are crypto/mining rather than sportsbooks. Do not add gambling advertisements or links; reassess if that changes.

[Current gambling policy](https://support.google.com/googleplay/android-developer/answer/9877032?hl=en) · [Content-rating guidance](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)

## 6. Reviewer access

Select **All or some functionality is restricted** only after the complete access path is tested. Instructions must cover authenticated and paid features without asking reviewers to create a personal account, purchase a plan, join a licence-test list, provide a one-time code or use personal exchange credentials/funds.

### Guest/sample portion

1. Launch LG Digital and open the sign-in screen.
2. Choose **Continue in Paper Mode (local profile)** for the paper dashboard and public tools.
3. Choose **Try sample trading demo** for the separate deterministic sample. Its market buy, limit order, cancel and reset controls use fictitious balances.
4. The guest/sample path does not authenticate Cloud Sync or unlock every paid feature.

### Dedicated authenticated portion — provision and test before entering Console

Use the candidate's **Google Play reviewer sign-in** path with a dedicated Firebase account provisioned by an authorized operator. It must have a verified email, server-issued reviewer claim, and valid owner-approved complimentary entitlement for the exact UID. It must access only its own synthetic workspace. Credentials belong in the authorized Console access fields, never this repository or the listing.

Live Firebase currently enables Google authentication only; email/password is not enabled. Review and approve provider/rules changes before activation. Ensure the reviewer path works with no OTP, personal-device handoff, geographic restriction or paid purchase. The account and entitlement must stay usable throughout review. Purchases remain disabled in the reviewer session; this is not a change to customer subscriptions.

Test the path on the actual Play-distributed candidate, including AI responses/reporting, Cloud Sync, paid tools, wrong-password denial, sign-out/re-entry, account deletion using a separate disposable account, and isolation from another UID. A source-level gate or sample screen alone is insufficient proof.

[Reviewer access requirements](https://support.google.com/googleplay/android-developer/answer/15748846?hl=en) · [Reviewer setup design](../docs/GOOGLE_PLAY_REVIEW_ACCESS.md)

## 7. Foreground service declaration

Candidate 49 packages **AutopilotForegroundService** and **SpotMonitorService**, both `dataSync`; the latter belongs to a disabled live workflow. Recheck the merged candidate 51 manifest and exact behavior.

Proposed Console choice: **FOREGROUND_SERVICE_DATA_SYNC → Network processing → Other**.

> LG Digital supports a user-started paper-monitoring session that periodically refreshes market information and updates simulated strategy/portfolio state while the app is in the background. A persistent notification makes the session visible and provides Scan Now and Pause Autopilot controls. The session stops when the user pauses it or Android stops it at the applicable service timeout. This public release does not place real trades or provide real-money automatic exits. A second packaged spot-monitoring service belongs to a disabled live workflow and cannot be started through the public release controls.

The background preference defaults on while the armed state defaults off. Starting a session can therefore trigger background monitoring under the current preference; do not say it starts only when a particular toggle is switched on.

Provide a real demonstration from the Play-installed final candidate: user start, persistent notification, meaningful background update, Pause and timeout handling. Do not submit an invented video URL or claim continuous 24/7 monitoring. Source intent does not establish Google's acceptance of the use case.

[FGS declaration guidance](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en) · [Android service timeouts](https://developer.android.com/develop/background-work/services/fgs/timeout)

## 8. Public pages, support and deletion

Proposed privacy, terms and deletion-page patches describe candidate 51 after the implementation/deployment gates pass. They distinguish paid AI content from technical data, paper portfolios from real holdings, optional provider requests, memberships and referral promotions.

The deletion page prepares a `mailto:` draft. Its reference number is generated on the user's device and does not prove a server received anything. The copy now says the user must send the draft, and completion is confirmed separately. Preserve the direct privacy email fallback.

Full deletion must cover the user's cloud workspace/profile, complimentary membership and Firebase Auth account, plus the intended local state. The reviewed rules let a user delete only their own complimentary grant; they do not let clients create, elevate or enumerate grants. Retrying deletion of an expired or already-absent grant must work.

The cloud-only web request keeps the Firebase Auth account active. Adopt the operator procedure in [WEB_DELETION_FULFILLMENT.md](../docs/WEB_DELETION_FULFILLMENT.md). Do not promise 48-hour fulfillment without a verified operational commitment. Explain provider/security/legal retention and that account deletion does not cancel Play billing.

Verify actual support/deletion mailbox delivery after the required mailbox authorization. Do not send a test message without explicit authorization.

## 9. Graphics and screenshots

Existing assets are draft inputs, not proof of the new candidate:

- App icon: `play_store/app_icon_512x512.png` — verify 512 × 512 and the actual asset before upload.
- Feature graphic: `play_store/feature_graphic_1024x500.png` — verify 1024 × 500, required format and no alpha.
- Recapture phone screenshots from the final approved build. Show Paper Mode, real supported read-only setup, AI/report control, remote mining and membership boundaries honestly.
- Replace the old **eight exchanges / trade-only API** screenshot. The supported setup targets are Kraken, Coinbase and Ndax; public use is read-only.
- Do not label untested screenshots “ready to upload,” expose credentials, show personal balances, promise returns or portray simulated safeguards as real exchange orders.

Store asset uploads and publication still require the owner's approval of the concrete final assets.

## 10. Build, operations and approval gates

1. Apply the reviewed patches to the isolated release worktree, build/sign candidate 51 and record its commit, package, version, SHA-256 and merged manifest. Reconfirm live-order/cancel and real hashpower-purchase guards.
2. Run the existing focused checks, including account-deletion failure/reauthentication/success behavior, owner-only grant deletion, reviewer authorization/isolation, and public trading guards. Inspect the final artifact rather than treating tests alone as proof of deployment.
3. Approve/deploy the scoped Firestore rules and report TTL policies; verify actual policy state and legacy timestamp handling. Do not deploy unrelated indexes, hosting or functions implicitly.
4. Approve/provision and test the dedicated reviewer account and email/password provider. Check the actual Play App Signing SHA-1/SHA-256 registration and App Check behavior; the upload certificate is not the Play distribution certificate.
5. Test Google sign-in, sync, deletion, AI reporting, paid access and background behavior on a Play-installed candidate with disposable/synthetic data and no personal funds. Authorize any test purchase or externally submitted test report separately.
6. Resolve the public support mailbox/alias and verify the deletion-request fulfillment path. Publish the reviewed legal pages only after their claims are true and deployment is approved.
7. Review the exact IARC questionnaire, target audience, FGS evidence, store text/assets and Data Safety preview. Confirm all in-scope distributed versions are represented.
8. Present the precise form answers, settings/deployments and intended track/rollout to the owner for explicit approval. Save/submit only the actions approved. Public rollout is a separate final decision.

Existing Play products and pricing must be inspected before any change. Do not create base plans, trials, price changes or subscription activations merely because an old kit suggested them. This kit does not authorize billing changes, purchases, external messages, credential disclosure or public release.
