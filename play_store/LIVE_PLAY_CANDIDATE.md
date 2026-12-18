# LG Digital 2.5.25 (52) live Spot Autopilot candidate

Candidate: 2.5.25 (52), using package `com.aistudio.lgdigital.kxrmqp`.
The explicit candidate build enables the account-bound Spot Autopilot path.
Ordinary builds retain the locked 2.5.24 (51) defaults; debug builds remain locked
even when the candidate version is selected. Existing user sessions are not armed.

This source branch and its build artifacts are a release candidate. A successful
build does not establish device behavior, exchange permission, regional eligibility
or public availability. This work does not submit a Google Play release or deploy
the website.

The candidate uses the existing opt-in, account-bound Spot Autopilot for Kraken
Pro, Coinbase Advanced, and NDAX. It does not enable legacy direct order routes
or resume a live session from old settings. A session requires a verified
Google sign-in, venue preflight, notifications, the user's explicit consent,
and START LIVE. The reviewer password account remains Paper-only. Buys use
fresh available cash in the selected quote currency, a 50% all-in ceiling
including estimated fees, downward lot rounding, and no daily cap. Protective
sells are not subject to the buy ceiling.

The legacy direct-order controls remain locked. The live entry point is the
three-exchange **Spot Autopilot** panel. Only eligible pairs verified by preflight
participate, with each venue's CAD and USD funds kept separate. The 50% limit is
per new buy, not an aggregate allocation or loss limit.

Monitoring lasts at most five hours and can end earlier because of Android,
connectivity, notification, account or credential changes. It does not restart
automatically. Stopping does not close positions or cancel submitted orders.

## Reproducible build and verification

The `Live trading candidate 52` workflow runs on pushes to
`review/live-trading-52-20261218`. It checks out the exact pushed commit and calls
the existing Android release workflow with `live_candidate: true`.

The workflow:

1. Sets `LG_PLAY_LIVE_CANDIDATE=1` and `LG_PARALLEL_REVIEW=0`.
2. Runs debug unit tests with the live gate expected locked.
3. Runs release unit tests with `LG_EXPECT_PLAY_LIVE_CANDIDATE=1`.
4. Uses the existing validated production signing credentials and Firebase checks.
5. Verifies package, version, generated gates, APK debuggability, APK/AAB signing
   certificates, exact source commit and both unit-test result sets.
6. Uploads distinct candidate APK, AAB and verification artifacts.

Expected signed filenames are `LG-Digital-2.5.25-52-live-candidate.apk` and
`LG-Digital-2.5.25-52-live-candidate.aab`. Ordinary release artifacts retain their
existing names. The workflow does not publish a GitHub Release, upload to Play,
change server flags or start a trading session.

For local offline checks with the Android dependencies already cached:

```sh
LG_PLAY_LIVE_CANDIDATE=1 LG_EXPECT_PLAY_LIVE_CANDIDATE=0 \
  ./gradlew :app:testDebugUnitTest --offline --no-daemon
LG_PLAY_LIVE_CANDIDATE=1 LG_EXPECT_PLAY_LIVE_CANDIDATE=1 \
  ./gradlew :app:testReleaseUnitTest \
  -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --offline --no-daemon
python3 tests/check_live_candidate_release.py --build-config-only
```

AGP 9 creates tests only for the tested build type by default. The scoped Gradle
property above exposes the actual release test task; it does not change release
minification, signing or runtime order permissions.

Local assembly uses the project test signing configuration. Only the CI signing
and verification steps establish that an artifact uses the existing production
certificate. Never distribute a test-signed assembly as the final release.

## Draft reviewer/financial features description

LG Digital is an Android portfolio analysis and spot-order client. Eligible users
may connect their own third-party exchange accounts and explicitly start or stop
automated spot order submission. The selected exchange executes the orders and
holds and settles assets. LG Digital does not custody, deposit, withdraw, transfer
or settle customer funds. Exchange API credentials are held on device. Live
trading requires the user to confirm trade permissions and disable withdrawals
and transfers. The dedicated reviewer does not need exchange credentials, a
funded exchange account, or a real order to inspect the Paper experience.

Do not claim an exemption or describe a live build as read-only. Confirm the
category and required documentation for each proposed launch region. Do not reuse
the Paper foreground-service video as proof of the live monitoring experience.

## Unsent verification questions

- **Google Play Console Help:** Does Play classify this on-device client as a
  Cryptocurrency exchange or Other when it sends user-authorized spot orders to
  users' own exchange accounts, without custody, deposits or withdrawals? What
  documentation and non-funded reviewer access are required, initially in Canada?
- **NDAX API/Compliance:** Are a paid distributed
  client and user-armed on-device spot automation permitted for customers trading
  as principal? Who must complete initial and annual DEA software testing? Is a
  non-funded provider sandbox available for reviewer validation?

Sources: [Google Play crypto policy](https://support.google.com/googleplay/android-developer/answer/16329703),
[financial declaration](https://support.google.com/googleplay/android-developer/answer/13849271),
[NDAX API Policy](https://ndax.io/en/legal/account-agreements/api-policy),
[NDAX User Agreement](https://ndax.io/en/legal/account-agreements/user-agreement).

## Gates before public distribution or Play upload

1. Verify the generated release package, 52 / 2.5.25, candidate flags and Play
   upload-key fingerprint; never upload an AAB signed with the development key.
2. Run offline regressions of quote currency, free funds, fee rounding, stale
   data, partial fills, duplicate prevention, revocation/sign-out and restart.
3. Verify the correct private Play install, reviewer sign-in and Paper access,
   notification/stop, and safe sandbox evidence for live capabilities.
4. Confirm provider permissions, Play eligibility and launch regions; update
   the listing, declarations and foreground-service video accordingly. The
   currently deployed website privacy and terms pages describe Phase A and must
   be aligned before distributing the live edition.

## Website corrections included in this branch

The Hashrate Lab startup crash caused by an undefined `offer` reference in the
sample chart title is corrected. The startup regression executes the real entry
point and confirms that comparison/strategy bindings and sample controls initialize.
Obsolete six/eight-exchange labels are corrected to the supported three venues.

These are source changes until the website is deployed. They do not resolve stale
provider snapshots or enable the optional owner-dashboard backend. The existing
25-minute snapshot rejection and delayed-data labels remain in force.
