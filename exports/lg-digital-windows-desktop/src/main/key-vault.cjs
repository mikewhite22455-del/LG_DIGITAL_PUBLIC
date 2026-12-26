"use strict";

const crypto = require("node:crypto");
const fs = require("node:fs");
const path = require("node:path");

const SUPPORTED_EXCHANGES = Object.freeze(["kraken", "coinbase", "ndax", "gemini"]);
const FORBIDDEN_SCOPE_RE = /\b(withdraw|withdrawal|withdrawals|transfer|transfers|send_funds|payout)\b/i;

function maskSecret(value) {
  const s = String(value || "").trim();
  if (!s) return "";
  if (s.length <= 4) return "****";
  return `${"*".repeat(Math.min(10, s.length - 4))}${s.slice(-4)}`;
}

function assertExchangeId(exchangeId) {
  const norm = String(exchangeId || "").trim().toLowerCase();
  if (!SUPPORTED_EXCHANGES.includes(norm)) {
    throw new Error(`Unsupported exchange '${exchangeId}'. Allowed: ${SUPPORTED_EXCHANGES.join(", ")}.`);
  }
  return norm;
}

function resolveConfinedPath(baseDir, relativeName) {
  const resolvedBase = path.resolve(baseDir);
  const resolvedTarget = path.resolve(resolvedBase, relativeName);
  if (resolvedTarget !== resolvedBase && !resolvedTarget.startsWith(resolvedBase + path.sep)) {
    throw new Error("Path escapes confined vault directory.");
  }
  return resolvedTarget;
}

function normalizeSecretInput(exchangeId, rawSecret) {
  const trimmed = String(rawSecret || "").trim();
  if (exchangeId === "coinbase" && (trimmed.includes("BEGIN EC PRIVATE KEY") || trimmed.includes("BEGIN PRIVATE KEY"))) {
    return trimmed.replace(/\\n/g, "\n");
  }
  return trimmed;
}

/**
 * On-device encrypted exchange key vault (main process only).
 * Supports Kraken Pro, Coinbase Advanced (CDP PEM JWT & legacy HMAC),
 * NDAX Canada (numeric User ID + API Key/Secret), and Gemini ActiveTrader.
 * Uses Electron safeStorage (Windows DPAPI / macOS Keychain / Linux libsecret)
 * when available, with an authenticated AES-256-GCM envelope fallback for
 * automated headless verification environments.
 */
class DeviceKeyVault {
  constructor({ baseDir, safeStorage = null } = {}) {
    if (!baseDir) throw new Error("DeviceKeyVault requires a baseDir.");
    this.baseDir = path.resolve(baseDir);
    this.safeStorage = safeStorage;
    this.vaultFile = resolveConfinedPath(this.baseDir, "exchange-keys.vault.json");
    this.localKeyFile = resolveConfinedPath(this.baseDir, ".vault-gcm.key");
    fs.mkdirSync(this.baseDir, { recursive: true, mode: 0o700 });
  }

  getEncryptionMode() {
    if (this.safeStorage && typeof this.safeStorage.isEncryptionAvailable === "function" && this.safeStorage.isEncryptionAvailable()) {
      return "os-safeStorage";
    }
    return "local-aes-256-gcm";
  }

  _getOrCreateGcmKey() {
    if (fs.existsSync(this.localKeyFile)) {
      const raw = fs.readFileSync(this.localKeyFile);
      if (raw.length === 32) return raw;
    }
    const key = crypto.randomBytes(32);
    fs.writeFileSync(this.localKeyFile, key, { mode: 0o600 });
    return key;
  }

  _encryptPlaintext(plaintext) {
    if (this.getEncryptionMode() === "os-safeStorage") {
      const buf = this.safeStorage.encryptString(plaintext);
      return {
        scheme: "os-safeStorage",
        ciphertext: Buffer.from(buf).toString("base64"),
      };
    }
    const key = this._getOrCreateGcmKey();
    const iv = crypto.randomBytes(12);
    const cipher = crypto.createCipheriv("aes-256-gcm", key, iv);
    const encrypted = Buffer.concat([cipher.update(plaintext, "utf8"), cipher.final()]);
    const tag = cipher.getAuthTag();
    return {
      scheme: "local-aes-256-gcm",
      iv: iv.toString("base64"),
      tag: tag.toString("base64"),
      ciphertext: encrypted.toString("base64"),
    };
  }

  _decryptEnvelope(envelope) {
    if (!envelope || typeof envelope !== "object" || !envelope.ciphertext) {
      throw new Error("Invalid encrypted vault envelope.");
    }
    if (envelope.scheme === "os-safeStorage") {
      if (!this.safeStorage || typeof this.safeStorage.decryptString !== "function") {
        throw new Error("OS safeStorage unavailable to decrypt stored credentials.");
      }
      return this.safeStorage.decryptString(Buffer.from(envelope.ciphertext, "base64"));
    }
    if (envelope.scheme === "local-aes-256-gcm") {
      const key = this._getOrCreateGcmKey();
      const iv = Buffer.from(envelope.iv, "base64");
      const tag = Buffer.from(envelope.tag, "base64");
      const data = Buffer.from(envelope.ciphertext, "base64");
      const decipher = crypto.createDecipheriv("aes-256-gcm", key, iv);
      decipher.setAuthTag(tag);
      return Buffer.concat([decipher.update(data), decipher.final()]).toString("utf8");
    }
    throw new Error(`Unsupported vault encryption scheme '${envelope.scheme}'.`);
  }

  _readStore() {
    if (!fs.existsSync(this.vaultFile)) return { version: 1, entries: {} };
    const parsed = JSON.parse(fs.readFileSync(this.vaultFile, "utf8"));
    return parsed && typeof parsed.entries === "object" ? parsed : { version: 1, entries: {} };
  }

  _writeStore(store) {
    const tmp = resolveConfinedPath(this.baseDir, `exchange-keys.${process.pid}.tmp`);
    fs.writeFileSync(tmp, JSON.stringify(store, null, 2), { mode: 0o600 });
    fs.renameSync(tmp, this.vaultFile);
  }

  saveCredentials({
    exchangeId,
    apiKey,
    apiSecret,
    userId = "",
    keyPermissionsLabel = "Spot Trade Only (Withdrawals OFF)",
    withdrawalsOffConfirmed = false,
  }) {
    const id = assertExchangeId(exchangeId);
    const cleanKey = String(apiKey || "").trim();
    const cleanSecret = normalizeSecretInput(id, apiSecret);
    const cleanUserId = String(userId || "").trim();
    const cleanScope = String(keyPermissionsLabel || "").trim();

    if (cleanKey.length < 8) {
      throw new Error("API key is required and must be at least 8 characters.");
    }
    if (cleanSecret.length < 8) {
      throw new Error("API secret is required and must be at least 8 characters.");
    }
    if (id === "ndax" && !/^\d{1,12}$/.test(cleanUserId)) {
      throw new Error("NDAX requires your numeric NDAX User ID alongside your trade-only API key.");
    }
    if (withdrawalsOffConfirmed !== true) {
      throw new Error("You must confirm that Withdrawals and Transfers are disabled on this API key.");
    }
    if (FORBIDDEN_SCOPE_RE.test(cleanScope.replace(/withdrawals\s+off/gi, ""))) {
      throw new Error("Withdrawal or fund-transfer permissions are prohibited. Use trade-only spot keys.");
    }

    const authType =
      id === "coinbase" && (cleanSecret.includes("BEGIN EC PRIVATE KEY") || cleanSecret.includes("BEGIN PRIVATE KEY"))
        ? "CDP-ES256-JWT"
        : id === "kraken"
        ? "HMAC-SHA512"
        : id === "gemini"
        ? "HMAC-SHA384"
        : "HMAC-SHA256";

    const payload = JSON.stringify({
      exchangeId: id,
      apiKey: cleanKey,
      apiSecret: cleanSecret,
      userId: cleanUserId,
      authType,
      withdrawalsOffConfirmed: true,
    });

    const store = this._readStore();
    const nowIso = new Date().toISOString();
    store.entries[id] = {
      exchangeId: id,
      maskedKey: maskSecret(cleanKey),
      hasUserId: Boolean(cleanUserId),
      authType,
      withdrawalsOffConfirmed: true,
      encryptionMode: this.getEncryptionMode(),
      updatedAt: nowIso,
      envelope: this._encryptPlaintext(payload),
    };
    this._writeStore(store);
    return this.getMaskedSummary(id);
  }

  /**
   * Internal main-process-only accessor. NEVER expose the return value over IPC.
   */
  getDecryptedCredentials(exchangeId) {
    const id = assertExchangeId(exchangeId);
    const store = this._readStore();
    const record = store.entries[id];
    if (!record) return null;
    const raw = JSON.parse(this._decryptEnvelope(record.envelope));
    if (raw.withdrawalsOffConfirmed !== true) {
      throw new Error(`Stored credentials for ${id} lack Withdrawals OFF confirmation.`);
    }
    return raw;
  }

  deleteCredentials(exchangeId) {
    const id = assertExchangeId(exchangeId);
    const store = this._readStore();
    if (store.entries[id]) {
      delete store.entries[id];
      this._writeStore(store);
    }
    return { deleted: true, exchangeId: id };
  }

  getMaskedSummary(exchangeId) {
    const id = assertExchangeId(exchangeId);
    const store = this._readStore();
    const record = store.entries[id];
    if (!record) {
      return {
        exchangeId: id,
        configured: false,
        maskedKey: "",
        authType: "",
        withdrawalsOffConfirmed: false,
        encryptionMode: this.getEncryptionMode(),
        updatedAt: null,
      };
    }
    return {
      exchangeId: id,
      configured: true,
      maskedKey: record.maskedKey,
      authType: record.authType || "",
      withdrawalsOffConfirmed: record.withdrawalsOffConfirmed === true,
      encryptionMode: record.encryptionMode,
      updatedAt: record.updatedAt,
    };
  }

  listMaskedSummaries() {
    return SUPPORTED_EXCHANGES.map((id) => this.getMaskedSummary(id));
  }
}

module.exports = {
  SUPPORTED_EXCHANGES,
  DeviceKeyVault,
  maskSecret,
  assertExchangeId,
};
