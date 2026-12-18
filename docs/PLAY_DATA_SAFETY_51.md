# Proposed Data Safety declaration — LG Digital 2.5.24 (51)

Prepared December 16, 2026. **Approval draft, not submitted. Candidate 51 is not yet built, uploaded or deployed.**

This proposal uses reviewer branch `858ba8474fe08d3e8ca4c3e6547ce6d76b15b7cc` plus the coordinated deletion fix, unused profile-photo URL removal, recipient disclosure and release-copy patches. Candidate 49 (`6783b49170c8402c074ac722c603ca051c1088e6`) remains the previously verified binary. The 49 APK provides direct evidence for the unchanged Billing 8.0.0 and App Check SDK paths. Recheck dependency versions and the merged manifest in the final 51 artifact.

These selections are the developer's proposed interpretation of verified data flows. They are not a representation that Google preapproved the form. The global declaration must cover every in-scope version still distributed on Play; inspect track state before removing a disclosure that older distributed versions still require. Google specifically exempts internal-only testing artifacts from inclusion.[1]

## Headline answers

| Question | Proposed answer |
|---|---|
| Collect or share any listed user-data types? | **Yes** |
| All collected user data encrypted in transit? | **Yes**. Inspected user-data uploads use HTTPS/WSS and the applicable SDK transports; raw LAN miner commands contain fixed operational requests, not outgoing user credentials or personal data. This does not describe every network byte as encrypted. |
| Methods of account creation supported by the app? | **OAuth**. Customer Google sign-in creates a Firebase account. The reviewer password path only signs into an account provisioned by an administrator; it has no signup flow. If a Console question instead asks authentication/sign-in methods, disclose OAuth and username/password. |
| Account-deletion URL | **https://lg-digital.ca/delete-account** |
| Can users request deletion? | **Yes**, after the coordinated deletion fix and the truthful, functional web request page are deployed and verified. The web path prepares an email that the user must send. |
| Delete data without deleting the account? | **Yes** for the supported cloud-sync-only request option, once its operator fulfillment procedure is adopted and verified. This is not an automated website deletion claim. |
| Automatically delete all collected data within 90 days? | **No**. Accounts and sync records remain until deleted; provider records have separate retention. |
| Independent security review / payments verification badge | **No / not claimed** |
| Ephemeral processing | **No** for every selected type. A local-only feature is excluded from collection; it is not an ephemeral upload. |

Google's account-creation definition concerns creation completed in the app or a creation flow to which the app directs users. An administrator-created reviewer login does not add a customer password signup flow.[2] The reviewer email/password provider is currently **not enabled** in the live project; its activation and dedicated test account remain approval and verification gates.

## Exact proposed data-type selections

“Required” below reflects automatic SDK paths in the supported package. Optional account, AI, scanning, search and integration features can be avoided while using Paper Mode. A required SDK collection of the same type controls the single form answer.[1]

All selected rows: **processed ephemerally = No**.

| Play data type | Collected | Shared | Required / optional | Collection purposes | Sharing purposes, if selected |
|---|---|---|---|---|---|
| Personal info — Name | Yes | No | Optional | App functionality; Account management | — |
| Personal info — Email address | Yes | No | Optional | App functionality; Account management; Developer communications for requested support | — |
| Personal info — User IDs | Yes | No | Optional | App functionality; Account management; Fraud prevention, security and compliance | — |
| Personal info — Other personal info | Yes | No | Optional | Account management; Fraud prevention, security and compliance | — |
| Financial info — User payment info | Yes | No | Optional | App functionality | — |
| Financial info — Purchase history | Yes | No | Optional | App functionality; Account management | — |
| Messages — Other in-app messages | Yes | No | Optional | App functionality | — |
| App activity — In-app search history | Yes | No | Optional | App functionality | — |
| App activity — Other user-generated content | Yes | No | Optional | App functionality; Fraud prevention, security and compliance for moderation reports | — |
| App activity — App interactions | Yes | Yes | Required | App functionality; Analytics; Fraud prevention, security and compliance | App functionality; Analytics; Fraud prevention, security and compliance |
| App activity — Installed apps | Yes | No | Required for the enabled reCAPTCHA installation path | Fraud prevention, security and compliance | — |
| App info and performance — Diagnostics | Yes | Yes | Required | App functionality; Analytics; Fraud prevention, security and compliance | App functionality; Analytics; Fraud prevention, security and compliance |
| Device or other IDs | Yes | Yes | Required | App functionality; Analytics; Fraud prevention, security and compliance | App functionality; Analytics; Fraud prevention, security and compliance |

### What each potentially confusing row means

- **Other personal info:** authentication credentials submitted for the dedicated reviewer account and federated profile metadata, including any Google identity-provider profile-image reference. This is a proposed mapping of identity metadata to this residual category. Candidate 51 stops copying the unused image URL into Firestore. It neither downloads nor uploads a profile image or camera image. It does not alter Google/Firebase's provider-held identity metadata.
- **User payment info:** user-entered cryptocurrency wallet addresses and identifiers of financial accounts sent to the selected exchange/mining provider for read-only lookups. This is the precise financial-account-information flow supporting the selection. It does **not** mean LG Digital receives payment-card numbers, bank-card details or a private wallet seed. Google's payment-processor exception applies to card details that Play collects directly and the app never accesses.[1][3]
- **Purchase history:** Play product/entitlement information and purchase tokens used to acknowledge and restore paid access. Purchasing is optional, but the Billing connection and restore/query operations run at launch/resume. Therefore the purchase-history row's optionality must not be presented as an opt-out from all billing telemetry.
- **Other financial information:** **do not select** on the audited automatic flows. Cloud balances, holdings and orders are explicitly paper simulations. Real exchange balances are received and processed locally; AI is not automatically given those balances. Incidental financial details that someone might type into a free-form message do not establish a separate purposefully collected category. Reassess if the app starts soliciting real holdings, salary, debts or similar data.
- **Messages:** the user's AI prompt, up to eight recent turns and selected public market context. Signed-in requests may also include Firebase authentication identity.[4]
- **Other user-generated content:** optional synced paper workspace, watchlists, alerts and strategies; editable AI report excerpts. Reports contain a random report ID and chat surface, not an attached Firebase UID/email or whole conversation. A user can still put identifying material in the excerpt.
- **Search history:** user-entered DEX search terms sent to DexScreener when Search is tapped. The initial hard-coded `SOL` query is not a user's search history. The proposed UI identifies the recipient beside the search action.
- **Installed apps:** Google's reCAPTCHA Android disclosure lists some installed-app information. The binary's factory initializes `Recaptcha.fetchTaskClient` during startup on the non-Play installation path; it is not delayed until an optional AI question. The privacy policy distinguishes this path from Play Integrity. Include the enabled path in the package-wide proposal rather than infer absence from permissions.[5]
- **App interactions, Diagnostics and IDs:** Google SDK operation events, response/error information, performance metrics and session/installation/security identifiers. ML Kit discloses these categories even though QR images stay on-device. Billing's baseline operation is also automatic.[6]

### Unselected types

Do not select **Photos, Videos, Audio, Contacts, Calendar, Health, Fitness, Precise location, Approximate location, Web browsing history, SMS/MMS, Emails, Physical address, Phone number, Race/ethnicity, Political or religious beliefs, Sexual orientation, Credit score, Other financial info, Files/documents or Crash logs** from the audited Android paths.

No photo/video bytes leave the device in the audited scanner. A profile-image URL is disclosed above as identity metadata; this is not a claim that old URL records have already been purged. QR and local CSV/vault access are not off-device collection; user-directed exports have their own explicit recipient. No dedicated crash-upload pipeline was identified; handled SDK error diagnostics are still included. IP processing for security does not alone establish location derivation. Ordinary browsing of independent third-party sites in the portal is distinct from app-controlled collection.[1][3]

## Sharing decisions, with the actual exception identified

| Flow / recipient | Form treatment | Basis |
|---|---|---|
| Firebase Auth, Firestore, first-party report backend; App Check security service | Shared = No | Service-provider processing for authentication, storage and security under the applicable Firebase/Cloud terms.[4][5][7] |
| Paid Gemini prompt and response content | Shared = No | Live project Blaze/Tier 1 and billing were verified. Paid terms give content processor treatment and exclude product-improvement use of prompts/responses. Limited security/legal retention remains.[8] |
| Google SDK operational/usage/diagnostic data | Shared = Yes for the three rows shown | Do not extend the paid-content exception to all telemetry. Paid Gemini's operational/account/usage information is separately covered by controller terms; ML Kit metrics are processed under Google's own privacy terms to operate and improve its APIs. The proposed aggregate form conservatively discloses these transfers for functionality, analytics and security, with no advertising purpose asserted.[6][8] |
| User-selected exchange and mining account/wallet lookups | Shared = No | Specific user-initiated setup/lookup with the named provider; the user reasonably expects their chosen account/address to reach that provider. Saved connections may refresh until removed. No processor contract with an exchange is invented.[1] |
| DexScreener search | Shared = No | The proposed visible recipient notice plus explicit Search action supports the expected, user-initiated-transfer exception.[1] |
| User-chosen CSV export, support email or review submission | Shared = No for the deliberate transfer | The user chooses the recipient/action; the app does not silently email or publish that content. Any independent automatic SDK diagnostics remain declared separately.[1] |

**No sale or advertising use is identified in the audited app code.** Contains Ads remains Yes for partner promotions; this does not imply use of Advertising ID or behavioral advertising.

## Concrete evidence for automatic SDK behavior

The unchanged source starts Billing in `MainActivity` and queries/restores subscriptions and INAPP purchases on launch/resume. The verified 49 APK contains:

- `BillingClientImpl` generating a random billing-client session ID and creating its logging implementation.
- `zzcn` constructing a `PLAY_BILLING_LIBRARY` protobuf DataTransport channel.
- Billing logger payload construction from response codes/debug information and SDK operation events.
- App Check factory installation calling `RecaptchaAppCheckProvider.initializeRecaptchaClient`, which invokes `Recaptcha.fetchTaskClient` on the applicable startup branch.

Reproducible read-only method-reference extracts are in the working packet (`billing8-method-references.json`, `appcheck-method-references.json`). They support the proposed mapping; they are not a fabricated official Billing 8 Data Safety matrix or a substitute for checking the new artifact. Primary SDK disclosures support the remaining Firebase, ML Kit and reCAPTCHA data types.[4][5][6]

## Retention, deletion and old versions

Production CLI inspection on December 16 found **no TTL field overrides** in the named database. Current source expiry timestamps therefore do not establish automatic deletion. The proposed TTL plan is in `AI_REPORT_RETENTION.md` and `ops/ai-report-ttl-plan.json`; it requires separate approval, activation and a status check. Until then, no 30-day deletion guarantee is made.

The photo patch removes future Firestore writes and deletes an old `photoUrl` when that user's profile is next updated. It does not globally purge inactive profiles or provider-held photos. Old synced profiles remain subject to account deletion. The deletion fix must remove synced collections, profile and complimentary membership before Auth deletion, preserve recoverable failure state and report partial failure honestly.

The final website copy is prepared for the corrected candidate and activated TTL plan. Publish it only after those changes are true. It distinguishes successful cloud deletion from local clearing, preserves a support path for reauthentication failures, and explains that deleting LG Digital does not cancel a Play subscription or delete an exchange account.

## Finite release gates remaining

1. Apply the reviewed source patches, build/sign 2.5.24 (51), and confirm the artifact/dependencies match this sheet.
2. Approve and deploy the reviewed Firestore rule change; verify account deletion, including expired/missing complimentary grants and recent-login failure, on the intended environment.
3. Approve and enable the two named TTL policies; inspect/backfill legacy timestamps as described in the plan and verify policy state. Verify the deployed report endpoint using a disposable test report only with explicit authorization.
4. Enable/provision and test the dedicated reviewer login only after approval. Current production has Google sign-in enabled; email/password is not yet enabled.
5. Approve/publish matching privacy/deletion pages, adopt the cloud-only request fulfillment procedure, and confirm the public request contact works. A generated email draft is not evidence of delivery.
6. Confirm the in-scope Play version/track inventory; show the final form preview to the owner and obtain explicit approval before submission.

There is no remaining open-ended category research requirement in this proposal. Remaining gates are concrete implementation, deployment, account access, artifact verification and owner approval.

## Primary sources

1. [Google Play Data Safety definitions, exceptions, optionality and version scope](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
2. [Google Play account creation and deletion requirements](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en)
3. [Android data-type/code guidance](https://developer.android.com/privacy-and-security/declare-data-use)
4. [Firebase Android SDK data disclosure](https://firebase.google.com/docs/android/play-data-disclosure?hl=en)
5. [reCAPTCHA Android data disclosure](https://docs.cloud.google.com/recaptcha/docs/disclosure-requirements-android)
6. [ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure) and [ML Kit privacy terms](https://developers.google.com/ml-kit/terms)
7. [Google Cloud Service Specific Terms, Fraud Defense](https://cloud.google.com/terms/service-terms)
8. [Gemini API paid-service content and operational-data terms](https://aistudio.google.com/docs/terms)
9. [Play Integrity data safety](https://developer.android.com/google/play/integrity/terms)
10. [Google Play Billing integration](https://developer.android.com/google/play/billing/integrate)
