import { writeFile } from "node:fs/promises";

// Only public browser settings belong in the Hosting bundle.
let input = "";
for await (const chunk of process.stdin) input += chunk;
const { apiKey, appId, projectId } = JSON.parse(input).result.sdkConfig;
const { FIREBASE_WEB_RECAPTCHA_SITE_KEY: recaptchaSiteKey } = process.env;
if (projectId !== "gen-lang-client-0651956804" || appId !== process.env.FIREBASE_WEB_APP_ID) {
  throw new Error("Unexpected Firebase project or app");
}
if (!/^1:1087142581413:web:[a-f0-9]+$/i.test(appId || "") ||
    !/^AIza[\w-]{35}$/.test(apiKey || "") ||
    !/^[\w-]{30,}$/.test(recaptchaSiteKey || "") ||
    recaptchaSiteKey === "6LeVgCwuAAAAAAcfkBl6iwC8STAZtZl7fP-ieyeM") {
  throw new Error("Check FIREBASE_WEB_APP_ID, FIREBASE_WEB_API_KEY and FIREBASE_WEB_RECAPTCHA_SITE_KEY for LG Digital Web.");
}
await writeFile(new URL("../web/firebase-web-config.json", import.meta.url),
  JSON.stringify({ apiKey, appId, recaptchaSiteKey }));
