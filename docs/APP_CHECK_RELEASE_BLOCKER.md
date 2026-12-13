# Firebase App Check — AI Chat Release Blocker

Firebase project: `gen-lang-client-0651956804`  
Android package: `com.aistudio.lgdigital.kxrmqp`  
Version target: `2.5.14` / `versionCode 41`

Observed historical error: `Firebase App Check token is invalid. [Provider=reCAPTCHA Enterprise (release) · Too many attempts.]`

## Play Integrity + sideloaded distribution (verified against Firebase docs)

Google Play installation is **not** mandatory. Official Firebase App Check docs state that the Play Integrity provider supports apps published on Google Play, **outside Google Play, or both**.

For sideloaded / off-Play APKs, set App Check → Android app → **Advanced settings** to:

| Setting | Value for exclusively outside Google Play |
|---------|-------------------------------------------|
| PLAY_RECOGNIZED | **Not required** |
| LICENSED | **Not required** |
| Minimum device integrity | **Device integrity** |

Also required:

1. Register the production signing **SHA-256** (`72:CC:D0:F0:…:00:38`, CN=LYLE GOUGH) on the Android App Check / Play Integrity registration.
2. Link the Play Integrity API Cloud project to this Firebase project (Play Console → App integrity → Play Integrity API).

Verify Play Integrity for Google Play installs and package-restricted Android reCAPTCHA Enterprise for direct installs. Test each distribution separately.

Source: https://firebase.google.com/docs/app-check/android/play-integrity-provider

## Root cause of the “Too many attempts” storm

1. AI failure handling historically called `getAppCheckToken(true)` on every App Check rejection, bypassing cache and burning assessments.
2. Rate-limit cooldown previously blocked only force-refresh paths; ordinary soft fetches still hit the network and deepened the limit.
3. Diagnosis probes could amplify the outage.

## Code fixes in this branch

### Android

- Default provider: **Play Integrity** (sideload-capable with console advanced settings).
- `ensureAppCheckToken`: while `rateLimitedUntilMs` is active, **never** calls Firebase App Check again — reuses in-memory last-good token or returns a cooldown error.
- Single-flight + cache-first warm token; diagnosis never force-refreshes.
- Keep rules preserve `default_web_client_id` and other Firebase strings under resource shrinking.
- Version bumped to **2.5.14 / 41**.

### Web

- Replaced custom `exchangeRecaptchaEnterpriseToken` logic with the **official** Firebase JS SDK (`initializeAppCheck` + `ReCaptchaEnterpriseProvider` + `getToken`).
- Added **Web AI Chat** panel that calls Firebase AI Logic after App Check init (not Firestore sync).
- Public config endpoint: `GET /api/firebase-web-config` (reads `FIREBASE_WEB_*` env).

## Required Firebase Console / Google Cloud steps (manual)

Do **not** disable App Check enforcement.

### A. Android Play Integrity (preferred for sideload + Play)

1. Firebase → App Check → Android app → register **Play Integrity** with production SHA-256.
2. Advanced settings: PLAY_RECOGNIZED / LICENSED **Not required**; device integrity = **Device integrity**.
3. Play Console → link Play Integrity API to `gen-lang-client-0651956804`.

### B. Android reCAPTCHA Enterprise (fallback / verify registration)

1. Google Cloud → Fraud Defense / reCAPTCHA Enterprise.
2. Confirm key `6LflIkYuAAAAAK-DTgma6lVp8ajZ4yiMxSttaYXx` is an **Android-type** score-based key bound to `com.aistudio.lgdigital.kxrmqp` (not a Web key).
3. Verify Play Integrity for Google Play installs and package-restricted Android reCAPTCHA Enterprise for direct installs. Test each distribution separately.

### C. Web App Check + AI Chat

1. Create/confirm a **Web-type** score-based reCAPTCHA Enterprise key.
2. Allowlist: `lg-digital.ca`, `www.lg-digital.ca` (never add localhost to the production key).
3. Firebase → App Check → register the Web app with that key.
4. Hosting reads the registered Web SDK settings through the Firebase CLI using the existing deployment credential. Only public client settings are written to /firebase-web-config.json. Local Node development uses FIREBASE_WEB_API_KEY, FIREBASE_WEB_APP_ID and FIREBASE_WEB_RECAPTCHA_SITE_KEY.

On December 12, LG Digital Web was registered, the Enterprise provider was linked to both production domains, and the documented Android release SHA-256 was added and read back. Production deployment and live AI replies remain unverified.

### D. OAuth / google-services.json

`app/google-services.json` is gitignored. CI injects the official file from `GOOGLE_SERVICES_JSON_BASE64` / `GOOGLE_SERVICES_JSON`. That file must include a real type-3 web OAuth client (no `placeholder` client id) so `default_web_client_id` is generated. Resource shrinking now keeps that string.

## Verified project facts

| Item | Value |
|------|-------|
| Project ID | `gen-lang-client-0651956804` |
| Project number | `1087142581413` |
| Android `mobilesdk_app_id` | `1:1087142581413:android:e94fc18dace75b3cd4e94c` |
| Package | `com.aistudio.lgdigital.kxrmqp` |
| Packaged Android reCAPTCHA site key | `6LflIkYuAAAAAK-DTgma6lVp8ajZ4yiMxSttaYXx` |
| Production signing DN | `CN=LYLE GOUGH, OU=LGDIGITAL, O=lg-digital, L=niagara falls, ST=ontario, C=ca` |
| Production SHA-1 | `6E:06:89:BE:E7:18:09:8B:BD:C7:1B:2B:1F:85:06:5B:5E:F6:9B:6C` |
| Production SHA-256 | `72:CC:D0:F0:0B:95:62:B6:96:C5:47:19:C3:05:CE:09:EE:F0:53:CC:05:45:1E:A9:6C:FC:3B:E7:70:96:00:38` |

Live probe (no App Check header) against Firebase AI still returns:

```text
401 UNAUTHENTICATED — "Firebase App Check token is invalid."
```

Enforcement remains ON.

## Verification checklist

- [x] Play Integrity officially supports off-Play / sideload with advanced settings.
- [x] Soft token fetches cannot network-call during rate-limit cooldown.
- [x] Web uses official Firebase App Check SDK (no custom exchange).
- [x] Web AI Chat UI + Firebase AI client path added (separate from Firestore sync).
- [x] Version 2.5.14 / 41; PR same-repo signed CI enabled (LYLE GOUGH key via secrets).
- [ ] Firebase login: confirm Android reCAPTCHA key type/package registration.
- [ ] Firebase login: download official `google-services.json` (real OAuth client) for local builds.
- [ ] Console: Play Integrity advanced settings applied for sideload.
- [x] Android device: AI chat confirmed returning live Gemini responses (v2.5.14).
- [ ] Web desk: Web AI Chat returns a real Gemini response with App Check configured.
- [ ] Trading, mining, branding, and account isolation unchanged.
