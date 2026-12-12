# Firebase App Check — AI Chat Release Blocker

Firebase project: `gen-lang-client-0651956804`  
Android package: `com.aistudio.lgdigital.kxrmqp`  
Observed error: `Firebase App Check token is invalid. [Provider=reCAPTCHA Enterprise (release) · Too many attempts.]`

## Root cause

1. **Why Android reports reCAPTCHA Enterprise instead of Play Integrity**  
   Commit `b5d529b` intentionally replaced `PlayIntegrityAppCheckProviderFactory` with `RecaptchaAppCheckProviderFactory` so **signed, sideloaded APKs** can attest **before Google Play approval**. Play Integrity does not reliably attest sideloaded builds. The provider label in the error is therefore expected for the pre-Play path and must stay reCAPTCHA Enterprise until a Play-installed channel is the only distribution method.

2. **Why tokens fail with “Too many attempts”**  
   AI failure handling called `getAppCheckToken(true)` (force refresh) on every App Check rejection. That bypasses the SDK cache, burns reCAPTCHA assessments, and trips App Check’s client rate limit. The bracketed `Too many attempts` text was often produced by the **diagnostic probe itself**, amplifying the outage.

3. **Console / key risks (must verify in Firebase + Google Cloud)**  
   - Android App Check must be registered with **reCAPTCHA Enterprise** using an **Android-type score-based key** bound to package `com.aistudio.lgdigital.kxrmqp`.  
   - A web-only key (or wrong package name) yields invalid tokens even when the client provider label looks correct.  
   - Web App Check for `lg-digital.ca` / `www.lg-digital.ca` needs a **separate Web-type** reCAPTCHA Enterprise key with those exact domains allowlisted.

## Code fixes in this branch

- Single-flight App Check token fetch with cache-first behavior (`ensureAppCheckToken`).
- Startup warm token (`forceRefresh=false`) after provider install.
- Diagnosis cooldown; **never** force-refresh during diagnosis.
- 120s cooldown after rate-limit signals.
- AI chat awaits a cached token before calling Firebase AI; App Check failures are non-retry storms.

## Required Firebase Console / Google Cloud steps (manual)

Do **not** disable App Check enforcement.

### A. Android (sideload + Play)

1. Google Cloud → **Fraud Defense / reCAPTCHA Enterprise** (project `gen-lang-client-0651956804`).
2. Ensure an **Android** score-based key exists for package `com.aistudio.lgdigital.kxrmqp`.
3. Copy that key into Firebase → **App Check** → Android app registration (reCAPTCHA Enterprise provider).
4. Confirm `app/src/main/res/values/firebase_applet_config.xml` `recaptcha_site_key` matches that Android key.
5. Add signing SHA-1 / SHA-256 for Google Sign-In (and future Play Integrity) from:
   - Upload / debug project keystore used for sideload builds
   - Play App Signing certificate (after Play enrollment)
6. Keep **Firebase AI Logic** App Check enforcement **ON**. Monitor metrics for spiked 401/403s after shipping.

### B. Web domains (`lg-digital.ca`, `www.lg-digital.ca`)

1. Create a **Web** score-based reCAPTCHA Enterprise key.
2. Allowlist domains: `lg-digital.ca`, `www.lg-digital.ca` (and `localhost` for local desk testing only).
3. Firebase → App Check → register the Web app with that key.
4. Set `window.__LG_FIREBASE_APPCHECK__` (see `web/firebase-app-check.js`) or Hosting env equivalents before enabling enforcement on web Firestore traffic.

### C. After quota storms

If “Too many attempts” persists project-wide, wait for the App Check / reCAPTCHA cooldown window, confirm no CI job is force-refreshing tokens, then retest with a single AI chat send.

## Verified project facts (from CI-signed APK + live API probes)

| Item | Value |
|------|-------|
| Project ID | `gen-lang-client-0651956804` |
| Project number | `1087142581413` |
| Android `mobilesdk_app_id` | `1:1087142581413:android:e94fc18dace75b3cd4e94c` |
| Package | `com.aistudio.lgdigital.kxrmqp` |
| Packaged reCAPTCHA site key | `6LeVgCwuAAAAAAcfkBl6iwC8STAZtZl7fP-ieyeM` |
| Production signing DN | `CN=LYLE GOUGH, OU=LGDIGITAL, O=lg-digital, L=niagara falls, ST=ontario, C=ca` |
| Production SHA-1 | `6E:06:89:BE:E7:18:09:8B:BD:C7:1B:2B:1F:85:06:5B:5E:F6:9B:6C` |
| Production SHA-256 | `72:CC:D0:F0:0B:95:62:B6:96:C5:47:19:C3:05:CE:09:EE:F0:53:CC:05:45:1E:A9:6C:FC:3B:E7:70:96:00:38` |

Live probe (no App Check header) against Firebase AI:

```text
401 UNAUTHENTICATED — "Firebase App Check token is invalid."
```

This confirms **App Check enforcement is ON** for Firebase AI and must stay on.

Auth `authorizedDomains` currently include Firebase Hosting / AI Studio Cloud Run hosts but **not** `lg-digital.ca` / `www.lg-digital.ca`. Add those if web Google Sign-In is required (desk REST sync with pasted Android ID tokens does not need them).

## Verification checklist

- [x] Backend rejects AI calls without App Check (enforcement preserved).
- [x] Android unit tests for App Check message helpers pass.
- [x] Web App Check host allowlist + module tests pass.
- [ ] Android release build shows provider `reCAPTCHA Enterprise (release)` (expected for sideload).
- [ ] First AI chat returns a real Gemini response (not App Check error).
- [ ] Rapid retry after one failure does **not** immediately show `Too many attempts`.
- [ ] Web desk Firestore sync (if App Check enforced) includes `X-Firebase-AppCheck` via `web/firebase-app-check.js`.
- [ ] Trading, mining, branding, and account isolation unchanged.
- [ ] Console: Android reCAPTCHA Enterprise key is **Android-type** for `com.aistudio.lgdigital.kxrmqp`.
- [ ] Console: Web reCAPTCHA Enterprise key allowlists `lg-digital.ca` + `www.lg-digital.ca`.
