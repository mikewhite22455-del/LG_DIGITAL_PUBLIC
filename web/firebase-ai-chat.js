/**
 * LG Digital Web AI Chat — Firebase AI Logic via the official JS SDK.
 * Requires App Check (official ReCaptchaEnterpriseProvider) and a registered Web app.
 */
import {
  ensureAppCheckInitialized,
  getAppCheckStatus,
  getAppCheckToken,
  getFirebaseAppOrNull,
  isAppCheckConfigured
} from "./firebase-app-check.js";

const FIREBASE_JS_VERSION = "12.6.0";
const PRIMARY_MODEL = "gemini-4-hydrogen";
const FALLBACK_MODEL = "gemini-3.5-flash-lite";

const SYSTEM_INSTRUCTION = `You are the LG Digital Quantitative Trading Copilot on the lg-digital.ca owner desk.
Guidelines:
- Ground answers in the paper/live desk context the operator provides.
- Focus on risk management, position sizing, strategy metrics, and mining/trading research.
- Clearly distinguish Paper Mode from Live Mode. You never execute orders.
- Keep formatting crisp with concise bullets. Never give personalized legal or tax advice.`;

let aiModPromise = null;

async function loadAiSdk() {
  if (!aiModPromise) {
    aiModPromise = import(`https://www.gstatic.com/firebasejs/${FIREBASE_JS_VERSION}/firebase-ai.js`);
  }
  return aiModPromise;
}

export function isWebAiConfigured() {
  return isAppCheckConfigured();
}

export function getWebAiStatus() {
  const appCheck = getAppCheckStatus();
  return {
    configured: isWebAiConfigured(),
    appCheck
  };
}

async function generateWithModel(ai, modelName, prompt) {
  const { getGenerativeModel } = await loadAiSdk();
  const model = getGenerativeModel(ai, {
    model: modelName,
    systemInstruction: SYSTEM_INSTRUCTION
  });
  const result = await model.generateContent(prompt);
  const text = typeof result?.response?.text === "function"
    ? result.response.text()
    : (result?.response?.candidates?.[0]?.content?.parts || [])
      .map(part => part.text || "")
      .join("")
      .trim();
  if (!text) throw new Error("Firebase AI returned an empty response");
  return { text, model: modelName };
}

/**
 * Sends one AI Chat turn. Ensures App Check is initialized first so the Firebase
 * AI SDK attaches a valid attestation token under enforcement.
 */
export async function sendWebAiChat(userMessage, deskContext = "") {
  const prompt = String(userMessage || "").trim();
  if (!prompt) throw new Error("Enter a message for AI Chat.");
  if (!isWebAiConfigured()) {
    throw new Error(
      "Web AI Chat needs Firebase Web App Check config (apiKey, appId, recaptchaSiteKey)."
    );
  }

  await ensureAppCheckInitialized();
  // Warm / verify a token before the AI call so failures surface as App Check,
  // not opaque AI 401s — without force-refresh storms.
  await getAppCheckToken(false);

  const firebaseApp = getFirebaseAppOrNull();
  if (!firebaseApp) throw new Error("Firebase app failed to initialize for AI Chat.");

  const { getAI } = await loadAiSdk();
  const ai = getAI(firebaseApp);

  const contextBlock = String(deskContext || "").trim();
  const fullPrompt = contextBlock
    ? `Desk context:\n${contextBlock}\n\nOperator question:\n${prompt}`
    : prompt;

  try {
    return await generateWithModel(ai, PRIMARY_MODEL, fullPrompt);
  } catch (primaryErr) {
    const detail = primaryErr && primaryErr.message ? primaryErr.message : String(primaryErr);
    // Fall back once on model unavailability; do not force-refresh App Check.
    if (/404|not found|unsupported|unavailable|overloaded|503/i.test(detail)) {
      return await generateWithModel(ai, FALLBACK_MODEL, fullPrompt);
    }
    throw primaryErr;
  }
}
