const STORAGE_KEYS = [
  "lg-digital-paper-account-v1",
  "lg-digital-paper-history-v1",
  "lg-digital-paper-alerts-v1",
  "lg-digital-volatility-alert-v1",
  "lg-digital-strategy-rules-v1",
  "lg-digital-store-cart-v1",
];

const form = document.getElementById("deletion-request-form");
const resultBox = document.getElementById("del-result");
const summaryEl = document.getElementById("del-summary");
const payloadEl = document.getElementById("del-payload");
const mailtoLink = document.getElementById("del-mailto");
const copyBtn = document.getElementById("del-copy-btn");
const wipeBtn = document.getElementById("wipe-browser-data-btn");
const wipeStatus = document.getElementById("wipe-browser-status");

let lastRequestText = "";

if (form) {
  form.addEventListener("submit", event => {
    event.preventDefault();
    const email = String(document.getElementById("del-email")?.value || "").trim();
    const uid = String(document.getElementById("del-uid")?.value || "").trim();
    const scope = String(document.getElementById("del-scope")?.value || "full");
    if (!email) return;

    const ref = `DEL-${Date.now().toString(36).toUpperCase().slice(-6)}`;
    const scopeLabel = scope === "cloud_only"
      ? "Cloud Sync Data Only (Keep Account Active)"
      : "Full Account & All Cloud Sync Data";

    const lines = [
      "LG DIGITAL — ACCOUNT & DATA DELETION REQUEST",
      `Reference: ${ref}`,
      `Timestamp (UTC): ${new Date().toISOString()}`,
      `Account Email: ${email}`,
      `Firebase UID: ${uid || "Not provided (match by account email)"}`,
      `Requested Scope: ${scopeLabel}`,
      "",
      "Please permanently delete the requested LG Digital account and/or Firebase Cloud Sync records and confirm completion by email.",
    ];
    lastRequestText = lines.join("\n");

    if (summaryEl) {
      summaryEl.textContent = `Reference ${ref} prepared on this device. Open the email draft, review it, and send it from ${email}. Nothing has been submitted yet. We will verify ownership and confirm the outcome by email.`;
    }
    if (payloadEl) payloadEl.textContent = lastRequestText;
    if (mailtoLink) {
      const subject = encodeURIComponent(`Account & Data Deletion Request [${ref}] — LG Digital`);
      const body = encodeURIComponent(lastRequestText);
      mailtoLink.href = `mailto:lyle.gough@lg-digital.ca?subject=${subject}&body=${body}`;
    }
    if (resultBox) resultBox.hidden = false;
  });
}

if (copyBtn) {
  copyBtn.addEventListener("click", async () => {
    if (!lastRequestText) return;
    try {
      await navigator.clipboard.writeText(lastRequestText);
      copyBtn.textContent = "Copied";
      setTimeout(() => {
        copyBtn.textContent = "Copy Request Text";
      }, 2000);
    } catch {
      copyBtn.textContent = "Select & Copy Above";
    }
  });
}

if (wipeBtn) {
  wipeBtn.addEventListener("click", () => {
    try {
      for (const key of STORAGE_KEYS) {
        window.localStorage.removeItem(key);
      }
      if (wipeStatus) {
        wipeStatus.textContent = "Cleared the listed paper portfolio, alert, strategy, and cart records from this browser. This did not send an account or cloud-data deletion request.";
      }
    } catch {
      if (wipeStatus) {
        wipeStatus.textContent = "Browser storage is already restricted or empty.";
      }
    }
  });
}
