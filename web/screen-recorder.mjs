/**
 * LG Digital — Pure WebRTC Screen Recording Engine Helpers
 * Client-side, zero-upload helpers for getDisplayMedia + MediaRecorder capture,
 * codec negotiation, preset constraints, filename sanitization, and timer state.
 */

export const CAPTURE_PRESETS = Object.freeze({
  "1080p30": Object.freeze({
    id: "1080p30",
    label: "1080p Full HD (30 fps)",
    width: 1920,
    height: 1080,
    frameRate: 30,
    videoBitsPerSecond: 5_000_000,
    audioBitsPerSecond: 128_000,
  }),
  "720p30": Object.freeze({
    id: "720p30",
    label: "720p Compact (30 fps)",
    width: 1280,
    height: 720,
    frameRate: 30,
    videoBitsPerSecond: 2_800_000,
    audioBitsPerSecond: 128_000,
  }),
  "1080p60": Object.freeze({
    id: "1080p60",
    label: "1080p Smooth (60 fps)",
    width: 1920,
    height: 1080,
    frameRate: 60,
    videoBitsPerSecond: 7_500_000,
    audioBitsPerSecond: 160_000,
  }),
});

export const PREFERRED_MIME_TYPES = Object.freeze([
  "video/webm;codecs=vp9,opus",
  "video/webm;codecs=vp8,opus",
  "video/webm;codecs=h264,opus",
  "video/webm;codecs=vp9",
  "video/webm;codecs=vp8",
  "video/webm",
  "video/mp4;codecs=avc1.42E01E,mp4a.40.2",
  "video/mp4",
]);

/**
 * Checks whether the current runtime supports WebRTC display capture and MediaRecorder.
 * @param {{ mediaDevices?: { getDisplayMedia?: Function }, MediaRecorder?: Function, isSecureContext?: boolean }} env
 */
export function detectScreenRecorderSupport(env = globalThis) {
  const nav = env?.navigator ?? env;
  const mediaDevices = nav?.mediaDevices ?? env?.mediaDevices;
  const hasDisplayMedia = typeof mediaDevices?.getDisplayMedia === "function";
  const hasMediaRecorder = typeof env?.MediaRecorder === "function";
  const isSecureContext = env?.isSecureContext !== false;
  const hasGetUserMedia = typeof mediaDevices?.getUserMedia === "function";

  if (!isSecureContext) {
    return {
      supported: false,
      hasDisplayMedia,
      hasMediaRecorder,
      hasMicrophoneApi: hasGetUserMedia,
      reason: "Screen recording requires HTTPS (or localhost) for browser security.",
    };
  }
  if (!hasDisplayMedia || !hasMediaRecorder) {
    return {
      supported: false,
      hasDisplayMedia,
      hasMediaRecorder,
      hasMicrophoneApi: hasGetUserMedia,
      reason:
        "This browser does not expose WebRTC screen capture (getDisplayMedia + MediaRecorder). Open this page in desktop Chrome, Edge, Firefox, or Safari—or use your phone's system screen recorder on mobile.",
    };
  }
  return {
    supported: true,
    hasDisplayMedia,
    hasMediaRecorder,
    hasMicrophoneApi: hasGetUserMedia,
    reason: "",
  };
}

/**
 * Picks the highest-quality MediaRecorder MIME type supported by the browser.
 * @param {(mime: string) => boolean} isTypeSupported
 */
export function pickSupportedRecorderMimeType(isTypeSupported) {
  if (typeof isTypeSupported === "function") {
    for (const mime of PREFERRED_MIME_TYPES) {
      try {
        if (isTypeSupported(mime)) {
          return {
            mimeType: mime,
            extension: extensionForMimeType(mime),
            label: codecLabelForMimeType(mime),
          };
        }
      } catch {
        // Ignore broken browser probes and test next candidate.
      }
    }
  }
  return {
    mimeType: "",
    extension: "webm",
    label: "Browser Default (WebM)",
  };
}

export function extensionForMimeType(mimeType = "") {
  return String(mimeType).toLowerCase().includes("mp4") ? "mp4" : "webm";
}

export function codecLabelForMimeType(mimeType = "") {
  const lower = String(mimeType).toLowerCase();
  if (lower.includes("vp9")) return "WebM · VP9 + Opus";
  if (lower.includes("vp8")) return "WebM · VP8 + Opus";
  if (lower.includes("h264") && lower.includes("webm")) return "WebM · H.264 + Opus";
  if (lower.includes("mp4")) return "MP4 · H.264 + AAC";
  if (lower.includes("webm")) return "WebM";
  return "Browser Default (WebM)";
}

/**
 * Builds getDisplayMedia() constraints for the selected preset and audio options.
 * @param {{ presetId?: string, includeSystemAudio?: boolean }} options
 */
export function buildDisplayMediaConstraints({ presetId = "1080p30", includeSystemAudio = true } = {}) {
  const preset = CAPTURE_PRESETS[presetId] || CAPTURE_PRESETS["1080p30"];
  return {
    video: {
      width: { ideal: preset.width },
      height: { ideal: preset.height },
      frameRate: { ideal: preset.frameRate, max: preset.frameRate },
      cursor: "always",
    },
    audio: includeSystemAudio
      ? {
          echoCancellation: false,
          noiseSuppression: false,
          autoGainControl: false,
        }
      : false,
    preferCurrentTab: false,
    selfBrowserSurface: "include",
    surfaceSwitching: "include",
  };
}

/**
 * Builds MediaRecorder options object for a given preset and MIME type.
 */
export function buildMediaRecorderOptions({ presetId = "1080p30", mimeType = "" } = {}) {
  const preset = CAPTURE_PRESETS[presetId] || CAPTURE_PRESETS["1080p30"];
  const opts = {
    videoBitsPerSecond: preset.videoBitsPerSecond,
    audioBitsPerSecond: preset.audioBitsPerSecond,
  };
  if (mimeType) {
    opts.mimeType = mimeType;
  }
  return opts;
}

/**
 * Formats recording duration in milliseconds as MM:SS or HH:MM:SS.
 */
export function formatDurationMs(ms) {
  const safeMs = Math.max(0, Number.isFinite(ms) ? Math.floor(ms) : 0);
  const totalSeconds = Math.floor(safeMs / 1000);
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  const pad = (n) => String(n).padStart(2, "0");
  return hours > 0 ? `${pad(hours)}:${pad(minutes)}:${pad(seconds)}` : `${pad(minutes)}:${pad(seconds)}`;
}

/**
 * Formats byte count into a clean human-readable label (KB / MB / GB).
 */
export function formatByteSize(bytes) {
  const safe = Math.max(0, Number.isFinite(bytes) ? bytes : 0);
  if (safe < 1024) return `${safe} B`;
  if (safe < 1024 * 1024) return `${(safe / 1024).toFixed(1)} KB`;
  if (safe < 1024 * 1024 * 1024) return `${(safe / (1024 * 1024)).toFixed(2)} MB`;
  return `${(safe / (1024 * 1024 * 1024)).toFixed(2)} GB`;
}

/**
 * Sanitizes a user-provided guide title into a safe download filename.
 */
export function buildRecordingFilename(title, extension = "webm", nowMs = Date.now()) {
  const cleanTitle = String(title || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 64);

  const safeBase = cleanTitle || "lg-digital-walkthrough";
  const safeExt = String(extension || "webm").toLowerCase() === "mp4" ? "mp4" : "webm";
  const d = new Date(Number.isFinite(nowMs) ? nowMs : Date.now());
  const yyyy = d.getUTCFullYear();
  const mm = String(d.getUTCMonth() + 1).padStart(2, "0");
  const dd = String(d.getUTCDate()).padStart(2, "0");
  const hh = String(d.getUTCHours()).padStart(2, "0");
  const min = String(d.getUTCMinutes()).padStart(2, "0");
  return `${safeBase}-${yyyy}${mm}${dd}-${hh}${min}.${safeExt}`;
}

/**
 * Tracks accurate recording elapsed time across Pause / Resume cycles.
 */
export function createRecordingTimer(nowFn = () => Date.now()) {
  let accumulatedMs = 0;
  let runningSinceMs = null;

  return {
    start() {
      accumulatedMs = 0;
      runningSinceMs = nowFn();
    },
    pause() {
      if (runningSinceMs !== null) {
        accumulatedMs += Math.max(0, nowFn() - runningSinceMs);
        runningSinceMs = null;
      }
    },
    resume() {
      if (runningSinceMs === null) {
        runningSinceMs = nowFn();
      }
    },
    stop() {
      if (runningSinceMs !== null) {
        accumulatedMs += Math.max(0, nowFn() - runningSinceMs);
        runningSinceMs = null;
      }
      return accumulatedMs;
    },
    elapsedMs() {
      if (runningSinceMs === null) return accumulatedMs;
      return accumulatedMs + Math.max(0, nowFn() - runningSinceMs);
    },
    isRunning() {
      return runningSinceMs !== null;
    },
  };
}
