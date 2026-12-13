/**
 * LG Digital — Built-In WebRTC Screen Recording Studio
 * Captures browser tabs, windows, or entire screens directly in the browser via
 * WebRTC MediaDevices (getDisplayMedia + optional getUserMedia mic narration)
 * and MediaRecorder — 100% client-side, never uploaded to any server.
 *
 * Mounts automatically into any element with [data-screen-recorder].
 */
import {
  CAPTURE_PRESETS,
  buildDisplayMediaConstraints,
  buildMediaRecorderOptions,
  buildRecordingFilename,
  createRecordingTimer,
  detectScreenRecorderSupport,
  formatByteSize,
  formatDurationMs,
  pickSupportedRecorderMimeType,
} from "./screen-recorder.mjs";

function el(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [key, val] of Object.entries(attrs)) {
    if (val === undefined || val === null || val === false) continue;
    if (key === "class") {
      node.className = val;
    } else if (key === "text") {
      node.textContent = String(val);
    } else if (key.startsWith("on") && typeof val === "function") {
      node.addEventListener(key.slice(2).toLowerCase(), val);
    } else if (val === true) {
      node.setAttribute(key, "");
    } else {
      node.setAttribute(key, String(val));
    }
  }
  for (const child of children) {
    if (child === undefined || child === null) continue;
    node.append(typeof child === "string" ? document.createTextNode(child) : child);
  }
  return node;
}

function stopAllTracks(stream) {
  if (!stream || typeof stream.getTracks !== "function") return;
  for (const track of stream.getTracks()) {
    try {
      track.stop();
    } catch {
      // Track may already be ended.
    }
  }
}

/**
 * Merges display video track + optional display audio + optional microphone audio
 * into a single MediaStream ready for MediaRecorder.
 */
function buildCompositeStream(displayStream, micStream) {
  const videoTracks = displayStream.getVideoTracks();
  const displayAudioTracks = displayStream.getAudioTracks();
  const micAudioTracks = micStream ? micStream.getAudioTracks() : [];

  if (displayAudioTracks.length === 0 && micAudioTracks.length === 0) {
    return {
      stream: new MediaStream(videoTracks),
      audioContext: null,
    };
  }

  if (displayAudioTracks.length > 0 && micAudioTracks.length === 0) {
    return {
      stream: new MediaStream([...videoTracks, ...displayAudioTracks]),
      audioContext: null,
    };
  }

  if (displayAudioTracks.length === 0 && micAudioTracks.length > 0) {
    return {
      stream: new MediaStream([...videoTracks, ...micAudioTracks]),
      audioContext: null,
    };
  }

  const AudioCtx = window.AudioContext || window.webkitAudioContext;
  if (typeof AudioCtx !== "function") {
    return {
      stream: new MediaStream([...videoTracks, ...micAudioTracks]),
      audioContext: null,
    };
  }

  const audioContext = new AudioCtx();
  const destination = audioContext.createMediaStreamDestination();
  const sysSource = audioContext.createMediaStreamSource(new MediaStream(displayAudioTracks));
  const micSource = audioContext.createMediaStreamSource(new MediaStream(micAudioTracks));
  sysSource.connect(destination);
  micSource.connect(destination);

  return {
    stream: new MediaStream([...videoTracks, ...destination.stream.getAudioTracks()]),
    audioContext,
  };
}

function mountScreenRecorder(container) {
  if (!container || container.dataset.recorderMounted === "true") return;
  container.dataset.recorderMounted = "true";

  const support = detectScreenRecorderSupport(window);
  const codecInfo = support.supported
    ? pickSupportedRecorderMimeType((mime) => MediaRecorder.isTypeSupported(mime))
    : { mimeType: "", extension: "webm", label: "Unavailable" };

  const uid = `sr-${Math.random().toString(36).slice(2, 8)}`;

  // State
  let displayStream = null;
  let micStream = null;
  let audioContext = null;
  let mediaRecorder = null;
  let recordedChunks = [];
  let recordedBytes = 0;
  let timerInterval = null;
  let countdownTimer = null;
  let recordingTitleSnapshot = "";
  let activePresetSnapshot = "1080p30";
  const timer = createRecordingTimer();
  const clips = [];

  // UI elements
  const statusPill = el("span", {
    class: "venue-pill recorder-status-pill",
    text: support.supported ? "READY · 100% LOCAL" : "DESKTOP BROWSER REQUIRED",
  });

  const titleInput = el("input", {
    id: `${uid}-title`,
    type: "text",
    maxlength: "64",
    placeholder: "e.g., LG Digital Autopilot Walkthrough",
    value: "LG Digital App Walkthrough",
  });

  const presetSelect = el(
    "select",
    { id: `${uid}-preset` },
    Object.values(CAPTURE_PRESETS).map((preset) =>
      el("option", {
        value: preset.id,
        selected: preset.id === "1080p30",
        text: preset.label,
      })
    )
  );

  const systemAudioCheck = el("input", {
    id: `${uid}-sys-audio`,
    type: "checkbox",
    checked: true,
  });

  const micAudioCheck = el("input", {
    id: `${uid}-mic-audio`,
    type: "checkbox",
    disabled: !support.hasMicrophoneApi,
  });

  const countdownCheck = el("input", {
    id: `${uid}-countdown`,
    type: "checkbox",
    checked: true,
  });

  const startBtn = el("button", {
    type: "button",
    class: "btn btn-teal btn-sm",
    disabled: !support.supported,
    text: "Start Screen Capture",
  });

  const pauseBtn = el("button", {
    type: "button",
    class: "btn btn-gold btn-sm",
    hidden: true,
    text: "Pause",
  });

  const stopBtn = el("button", {
    type: "button",
    class: "btn btn-outline btn-sm recorder-stop-btn",
    hidden: true,
    text: "Stop & Save Clip",
  });

  const timerValue = el("strong", { class: "recorder-timer-val", text: "00:00" });
  const sizeValue = el("strong", { class: "recorder-size-val", text: "0 KB" });
  const codecValue = el("strong", { text: codecInfo.label });
  const surfaceValue = el("strong", { text: "Waiting for screen selection" });

  const messageBox = el("p", {
    class: "recorder-message",
    role: "status",
    "aria-live": "polite",
    text: support.supported
      ? "Click Start Screen Capture to choose a browser tab, app window, or full monitor. Video stays 100% on your device."
      : support.reason,
  });

  const previewVideo = el("video", {
    class: "recorder-preview-video",
    autoplay: true,
    muted: true,
    playsinline: true,
    hidden: true,
  });

  const countdownOverlay = el("div", {
    class: "recorder-countdown-overlay",
    hidden: true,
    "aria-live": "assertive",
  });

  const previewPlaceholder = el("div", { class: "recorder-preview-empty" }, [
    el("span", { class: "recorder-preview-dot", "aria-hidden": "true" }),
    el("strong", { text: "Live WebRTC Preview Stage" }),
    el("p", {
      text: "Your chosen tab, window, or full screen streams here while recording (muted to prevent audio feedback).",
    }),
  ]);

  const previewStage = el("div", { class: "recorder-preview-stage" }, [
    previewPlaceholder,
    previewVideo,
    countdownOverlay,
  ]);

  const clipsContainer = el("div", { class: "recorder-clips-list" });
  const clipsEmpty = el("p", {
    class: "recorder-clips-empty",
    text: "No walkthrough clips captured in this session yet. Recorded clips appear here for instant playback and 1-click download.",
  });
  clipsContainer.append(clipsEmpty);

  function setStatus(label, mode = "idle") {
    statusPill.textContent = label;
    statusPill.classList.remove("live", "is-recording", "is-paused", "is-error");
    if (mode === "recording") statusPill.classList.add("is-recording");
    else if (mode === "paused") statusPill.classList.add("is-paused");
    else if (mode === "ready") statusPill.classList.add("live");
    else if (mode === "error") statusPill.classList.add("is-error");
  }

  function setMessage(text, isError = false) {
    messageBox.textContent = text;
    messageBox.classList.toggle("is-error", isError);
  }

  function setControlsDisabled(recording) {
    titleInput.disabled = recording;
    presetSelect.disabled = recording;
    systemAudioCheck.disabled = recording;
    micAudioCheck.disabled = recording || !support.hasMicrophoneApi;
    countdownCheck.disabled = recording;
    startBtn.hidden = recording;
    pauseBtn.hidden = !recording;
    stopBtn.hidden = !recording;
  }

  function clearIntervals() {
    if (timerInterval) {
      clearInterval(timerInterval);
      timerInterval = null;
    }
    if (countdownTimer) {
      clearInterval(countdownTimer);
      countdownTimer = null;
    }
  }

  function cleanupStreams() {
    stopAllTracks(displayStream);
    stopAllTracks(micStream);
    displayStream = null;
    micStream = null;
    if (audioContext) {
      audioContext.close().catch(() => {});
      audioContext = null;
    }
    previewVideo.srcObject = null;
    previewVideo.hidden = true;
    previewPlaceholder.hidden = false;
    countdownOverlay.hidden = true;
  }

  function renderClips() {
    clipsContainer.replaceChildren();
    if (clips.length === 0) {
      clipsContainer.append(clipsEmpty);
      return;
    }

    for (const clip of clips) {
      const nameInput = el("input", {
        type: "text",
        class: "recorder-clip-name-input",
        value: clip.filename,
        "aria-label": `Filename for ${clip.title}`,
      });

      const downloadBtn = el("button", {
        type: "button",
        class: "btn btn-gold btn-sm",
        text: "Download Video",
        onClick: () => {
          const rawName = nameInput.value.trim();
          const finalName = rawName.toLowerCase().endsWith(`.${clip.extension}`)
            ? rawName.replace(/[^a-zA-Z0-9._-]+/g, "-")
            : buildRecordingFilename(rawName || clip.title, clip.extension, clip.createdAt);
          const link = document.createElement("a");
          link.href = clip.url;
          link.download = finalName;
          document.body.append(link);
          link.click();
          link.remove();
          setMessage(`Saved "${finalName}" (${formatByteSize(clip.size)}) to your downloads folder.`);
        },
      });

      const removeBtn = el("button", {
        type: "button",
        class: "btn btn-ghost btn-sm",
        text: "Remove",
        onClick: () => {
          URL.revokeObjectURL(clip.url);
          const idx = clips.indexOf(clip);
          if (idx >= 0) clips.splice(idx, 1);
          renderClips();
        },
      });

      const playback = el("video", {
        class: "recorder-clip-video",
        controls: true,
        preload: "metadata",
        src: clip.url,
      });

      const card = el("article", { class: "recorder-clip-card" }, [
        el("div", { class: "recorder-clip-head" }, [
          el("div", {}, [
            el("strong", { text: clip.title }),
            el("span", {
              class: "recorder-clip-meta",
              text: `${formatDurationMs(clip.durationMs)} · ${formatByteSize(clip.size)} · ${clip.presetLabel} · ${clip.codecLabel}`,
            }),
          ]),
          el("span", { class: "venue-pill live", text: clip.extension.toUpperCase() }),
        ]),
        playback,
        el("div", { class: "recorder-clip-actions" }, [nameInput, downloadBtn, removeBtn]),
      ]);

      clipsContainer.append(card);
    }
  }

  function finalizeClip() {
    clearIntervals();
    const durationMs = timer.stop();
    const blobType =
      (mediaRecorder && mediaRecorder.mimeType) ||
      codecInfo.mimeType ||
      (codecInfo.extension === "mp4" ? "video/mp4" : "video/webm");
    const blob = new Blob(recordedChunks, { type: blobType });
    const ext = blobType.toLowerCase().includes("mp4") ? "mp4" : "webm";
    const createdAt = Date.now();
    const title = recordingTitleSnapshot || "LG Digital App Walkthrough";
    const presetLabel = CAPTURE_PRESETS[activePresetSnapshot]?.label || "1080p Full HD (30 fps)";

    if (blob.size > 0) {
      const url = URL.createObjectURL(blob);
      clips.unshift({
        id: `clip-${createdAt}`,
        title,
        filename: buildRecordingFilename(title, ext, createdAt),
        url,
        size: blob.size,
        durationMs,
        extension: ext,
        presetLabel,
        codecLabel: codecInfo.label,
        createdAt,
      });
      renderClips();
      setStatus("CLIP SAVED LOCALLY", "ready");
      setMessage(
        `Capture complete (${formatDurationMs(durationMs)}, ${formatByteSize(blob.size)}). Preview it below or click Download Video.`
      );
    } else {
      setStatus("READY · 100% LOCAL", "ready");
      setMessage("Capture stopped before video data was written. Try recording for at least 2 seconds.", true);
    }

    mediaRecorder = null;
    recordedChunks = [];
    recordedBytes = 0;
    timerValue.textContent = "00:00";
    sizeValue.textContent = "0 KB";
    surfaceValue.textContent = "Waiting for screen selection";
    pauseBtn.textContent = "Pause";
    cleanupStreams();
    setControlsDisabled(false);
  }

  function stopCapture() {
    clearIntervals();
    countdownOverlay.hidden = true;
    if (mediaRecorder && mediaRecorder.state !== "inactive") {
      try {
        mediaRecorder.stop();
      } catch {
        finalizeClip();
      }
    } else {
      cleanupStreams();
      setControlsDisabled(false);
      setStatus("READY · 100% LOCAL", "ready");
    }
  }

  function runCountdown(seconds, onComplete) {
    if (seconds <= 0) {
      onComplete();
      return;
    }
    let remaining = seconds;
    countdownOverlay.hidden = false;
    countdownOverlay.textContent = String(remaining);
    setStatus(`STARTING IN ${remaining}…`, "paused");
    setMessage(`Switching to capture in ${remaining}s — move to the tab or window you want to record.`);

    countdownTimer = setInterval(() => {
      remaining -= 1;
      if (remaining <= 0) {
        clearInterval(countdownTimer);
        countdownTimer = null;
        countdownOverlay.hidden = true;
        onComplete();
      } else {
        countdownOverlay.textContent = String(remaining);
        setStatus(`STARTING IN ${remaining}…`, "paused");
      }
    }, 1000);
  }

  async function startCapture() {
    if (!support.supported) {
      setMessage(support.reason, true);
      return;
    }

    activePresetSnapshot = presetSelect.value || "1080p30";
    recordingTitleSnapshot = titleInput.value.trim() || "LG Digital App Walkthrough";
    const includeSystemAudio = Boolean(systemAudioCheck.checked);
    const includeMic = Boolean(micAudioCheck.checked && support.hasMicrophoneApi);
    const useCountdown = Boolean(countdownCheck.checked);

    setMessage("Select the browser tab, application window, or monitor you want to capture…");

    try {
      const displayConstraints = buildDisplayMediaConstraints({
        presetId: activePresetSnapshot,
        includeSystemAudio,
      });
      displayStream = await navigator.mediaDevices.getDisplayMedia(displayConstraints);
    } catch (err) {
      const cancelled = err?.name === "NotAllowedError" || err?.name === "AbortError";
      setStatus("READY · 100% LOCAL", "ready");
      setMessage(
        cancelled
          ? "Screen capture permission was cancelled. Click Start Screen Capture whenever you are ready."
          : `Could not start screen capture: ${err?.message || "Unknown browser error"}`,
        !cancelled
      );
      return;
    }

    let micWarning = "";
    if (includeMic) {
      try {
        micStream = await navigator.mediaDevices.getUserMedia({
          audio: {
            echoCancellation: true,
            noiseSuppression: true,
            autoGainControl: true,
          },
          video: false,
        });
      } catch {
        micWarning = " (Microphone permission declined — continuing with screen capture only.)";
      }
    }

    const videoTrack = displayStream.getVideoTracks()[0];
    if (!videoTrack) {
      cleanupStreams();
      setMessage("No video track was shared by the browser.", true);
      return;
    }

    const trackSettings = typeof videoTrack.getSettings === "function" ? videoTrack.getSettings() : {};
    const surfaceName = trackSettings.displaySurface || "screen";
    const dims =
      trackSettings.width && trackSettings.height
        ? `${trackSettings.width}×${trackSettings.height}`
        : CAPTURE_PRESETS[activePresetSnapshot]?.label || "HD";
    surfaceValue.textContent = `${surfaceName.toUpperCase()} · ${dims}`;

    previewVideo.srcObject = displayStream;
    previewVideo.hidden = false;
    previewPlaceholder.hidden = true;
    previewVideo.play().catch(() => {});

    videoTrack.addEventListener("ended", () => {
      if (mediaRecorder && mediaRecorder.state !== "inactive") {
        stopCapture();
      } else {
        clearIntervals();
        cleanupStreams();
        setControlsDisabled(false);
        setStatus("READY · 100% LOCAL", "ready");
        setMessage("Screen sharing ended before recording began.");
      }
    });

    setControlsDisabled(true);

    const beginMediaRecording = () => {
      if (!displayStream || videoTrack.readyState === "ended") {
        cleanupStreams();
        setControlsDisabled(false);
        return;
      }

      const composite = buildCompositeStream(displayStream, micStream);
      audioContext = composite.audioContext;
      recordedChunks = [];
      recordedBytes = 0;

      const options = buildMediaRecorderOptions({
        presetId: activePresetSnapshot,
        mimeType: codecInfo.mimeType,
      });

      try {
        mediaRecorder = new MediaRecorder(composite.stream, options);
      } catch {
        mediaRecorder = new MediaRecorder(composite.stream);
      }

      mediaRecorder.addEventListener("dataavailable", (event) => {
        if (event.data && event.data.size > 0) {
          recordedChunks.push(event.data);
          recordedBytes += event.data.size;
          sizeValue.textContent = formatByteSize(recordedBytes);
        }
      });

      mediaRecorder.addEventListener("stop", () => {
        finalizeClip();
      });

      mediaRecorder.addEventListener("error", (event) => {
        setStatus("RECORDER ERROR", "error");
        setMessage(
          `Recording error: ${event?.error?.message || "Browser MediaRecorder stopped unexpectedly."}`,
          true
        );
        stopCapture();
      });

      timer.start();
      mediaRecorder.start(1000);
      setStatus("● RECORDING", "recording");
      setMessage(`Recording "${recordingTitleSnapshot}" locally in your browser.${micWarning}`);

      timerInterval = setInterval(() => {
        timerValue.textContent = formatDurationMs(timer.elapsedMs());
      }, 250);
    };

    runCountdown(useCountdown ? 3 : 0, beginMediaRecording);
  }

  function togglePause() {
    if (!mediaRecorder) return;
    if (mediaRecorder.state === "recording") {
      mediaRecorder.pause();
      timer.pause();
      pauseBtn.textContent = "Resume";
      setStatus("❚❚ PAUSED", "paused");
      setMessage("Recording paused. Click Resume when ready to continue.");
    } else if (mediaRecorder.state === "paused") {
      mediaRecorder.resume();
      timer.resume();
      pauseBtn.textContent = "Pause";
      setStatus("● RECORDING", "recording");
      setMessage("Recording resumed.");
    }
  }

  startBtn.addEventListener("click", startCapture);
  pauseBtn.addEventListener("click", togglePause);
  stopBtn.addEventListener("click", stopCapture);

  window.addEventListener("beforeunload", () => {
    clearIntervals();
    cleanupStreams();
    for (const clip of clips) {
      URL.revokeObjectURL(clip.url);
    }
  });

  // Assemble studio panel
  const controlsCard = el("div", { class: "tool-form-card recorder-controls-card" }, [
    el("div", { class: "tool-field" }, [
      el("label", { for: `${uid}-title`, text: "Walkthrough / Guide Title" }),
      titleInput,
    ]),
    el("div", { class: "tool-field" }, [
      el("label", { for: `${uid}-preset`, text: "Video Quality & Frame Rate" }),
      presetSelect,
    ]),
    el("div", { class: "recorder-toggle-list" }, [
      el("label", { class: "recorder-toggle-item", for: `${uid}-sys-audio` }, [
        systemAudioCheck,
        el("span", { text: "Capture tab / system audio (when supported by browser)" }),
      ]),
      el("label", { class: "recorder-toggle-item", for: `${uid}-mic-audio` }, [
        micAudioCheck,
        el("span", { text: "Record microphone voiceover narration" }),
      ]),
      el("label", { class: "recorder-toggle-item", for: `${uid}-countdown` }, [
        countdownCheck,
        el("span", { text: "3-second countdown before capture begins" }),
      ]),
    ]),
    el("div", { class: "recorder-btn-row" }, [startBtn, pauseBtn, stopBtn]),
    messageBox,
  ]);

  const telemetryStrip = el("div", { class: "recorder-telemetry-grid" }, [
    el("div", { class: "tool-kpi teal" }, [el("span", { text: "Elapsed Time" }), timerValue]),
    el("div", { class: "tool-kpi gold" }, [el("span", { text: "Captured Size" }), sizeValue]),
    el("div", { class: "tool-kpi" }, [el("span", { text: "Encoder Format" }), codecValue]),
    el("div", { class: "tool-kpi" }, [el("span", { text: "Active Source" }), surfaceValue]),
  ]);

  const stageColumn = el("div", { class: "tool-output-card recorder-stage-card" }, [
    previewStage,
    telemetryStrip,
  ]);

  const studioRoot = el("div", { class: "recorder-studio" }, [
    el("div", { class: "panel-heading" }, [
      el("div", {}, [
        el("p", { class: "eyebrow", text: "WEBRTC BROWSER CAPTURE · ZERO UPLOADS · ZERO EXTENSIONS" }),
        el("h2", { id: "screen-recorder-heading", text: "Built-In Video Guide & Walkthrough Recorder" }),
      ]),
      statusPill,
    ]),
    el("p", {
      class: "tool-note recorder-intro-note",
      text: "Record crisp app walkthroughs, Play Store feature demos, or strategy guides directly from Chrome, Edge, Firefox, or Safari. Everything encodes locally via WebRTC and MediaRecorder—nothing is ever sent to a server.",
    }),
    el("div", { class: "tool-grid recorder-grid" }, [controlsCard, stageColumn]),
    el("div", { class: "recorder-clips-section" }, [
      el("p", { class: "eyebrow", text: "SESSION RECORDINGS · INSTANT PLAYBACK & DOWNLOAD" }),
      clipsContainer,
    ]),
  ]);

  container.replaceChildren(studioRoot);
}

function initAllRecorders() {
  document.querySelectorAll("[data-screen-recorder]").forEach((node) => {
    mountScreenRecorder(node);
  });
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", initAllRecorders, { once: true });
} else {
  initAllRecorders();
}
