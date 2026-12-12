import { writeFile } from "node:fs/promises";

// Only public browser settings belong in the Hosting bundle.
const { FIREBASE_WEB_API_KEY: apiKey, FIREBASE_WEB_APP_ID: appId,
  FIREBASE_WEB_RECAPTCHA_SITE_KEY: recaptchaSiteKey } = process.env;
if (!/^1:1087142581413:web:[a-f0-9]+$/i.test(appId || "") ||
    !/^AIza[\w-]{35}$/.test(apiKey || "") ||
    !/^[\w-]{30,}$/.test(recaptchaSiteKey || "") ||
    recaptchaSiteKey === "6LeVgCwuAAAAAAcfkBl6iwC8STAZtZl7fP-ieyeM") {
  throw new Error("Check FIREBASE_WEB_APP_ID, FIREBASE_WEB_API_KEY and FIREBASE_WEB_RECAPTCHA_SITE_KEY for LG Digital Web.");
}
await writeFile(new URL("../web/firebase-web-config.json", import.meta.url),
  JSON.stringify({ apiKey, appId, recaptchaSiteKey }));
