import test from "node:test";
import assert from "node:assert/strict";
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

test("detectScreenRecorderSupport validates secure context, getDisplayMedia, and MediaRecorder", () => {
  const supported = detectScreenRecorderSupport({
    isSecureContext: true,
    navigator: {
      mediaDevices: {
        getDisplayMedia: () => {},
        getUserMedia: () => {},
      },
    },
    MediaRecorder: function MockRecorder() {},
  });
  assert.equal(supported.supported, true);
  assert.equal(supported.hasMicrophoneApi, true);
  assert.equal(supported.reason, "");

  const insecure = detectScreenRecorderSupport({
    isSecureContext: false,
    navigator: { mediaDevices: { getDisplayMedia: () => {} } },
    MediaRecorder: function MockRecorder() {},
  });
  assert.equal(insecure.supported, false);
  assert.match(insecure.reason, /HTTPS/i);

  const mobileMissing = detectScreenRecorderSupport({
    isSecureContext: true,
    navigator: { mediaDevices: {} },
    MediaRecorder: function MockRecorder() {},
  });
  assert.equal(mobileMissing.supported, false);
  assert.match(mobileMissing.reason, /getDisplayMedia/i);
});

test("pickSupportedRecorderMimeType prefers VP9 WebM and falls back cleanly to MP4 or default", () => {
  const vp9 = pickSupportedRecorderMimeType((m) => m.includes("vp9,opus"));
  assert.equal(vp9.mimeType, "video/webm;codecs=vp9,opus");
  assert.equal(vp9.extension, "webm");
  assert.match(vp9.label, /VP9/);

  const safariMp4 = pickSupportedRecorderMimeType((m) => m === "video/mp4");
  assert.equal(safariMp4.mimeType, "video/mp4");
  assert.equal(safariMp4.extension, "mp4");
  assert.match(safariMp4.label, /MP4/);

  const fallback = pickSupportedRecorderMimeType(() => false);
  assert.equal(fallback.mimeType, "");
  assert.equal(fallback.extension, "webm");
});

test("buildDisplayMediaConstraints and buildMediaRecorderOptions honor presets and audio toggles", () => {
  assert.ok(CAPTURE_PRESETS["1080p30"]);
  assert.ok(CAPTURE_PRESETS["720p30"]);
  assert.ok(CAPTURE_PRESETS["1080p60"]);

  const hd = buildDisplayMediaConstraints({ presetId: "1080p60", includeSystemAudio: true });
  assert.equal(hd.video.width.ideal, 1920);
  assert.equal(hd.video.height.ideal, 1080);
  assert.equal(hd.video.frameRate.ideal, 60);
  assert.equal(typeof hd.audio, "object");

  const muted = buildDisplayMediaConstraints({ presetId: "720p30", includeSystemAudio: false });
  assert.equal(muted.video.width.ideal, 1280);
  assert.equal(muted.audio, false);

  const recOpts = buildMediaRecorderOptions({
    presetId: "1080p30",
    mimeType: "video/webm;codecs=vp9,opus",
  });
  assert.equal(recOpts.mimeType, "video/webm;codecs=vp9,opus");
  assert.equal(recOpts.videoBitsPerSecond, 5_000_000);
});

test("formatDurationMs, formatByteSize, and buildRecordingFilename format safe human values", () => {
  assert.equal(formatDurationMs(0), "00:00");
  assert.equal(formatDurationMs(65_000), "01:05");
  assert.equal(formatDurationMs(3_661_000), "01:01:01");

  assert.equal(formatByteSize(512), "512 B");
  assert.equal(formatByteSize(1536), "1.5 KB");
  assert.equal(formatByteSize(5 * 1024 * 1024), "5.00 MB");

  const fixedNow = Date.UTC(2026, 11, 13, 19, 45, 0);
  const name = buildRecordingFilename("  Autopilot Risk Guide #1! ", "webm", fixedNow);
  assert.equal(name, "autopilot-risk-guide-1-20261213-1945.webm");

  const fallback = buildRecordingFilename("!!!", "mp4", fixedNow);
  assert.equal(fallback, "lg-digital-walkthrough-20261213-1945.mp4");
});

test("createRecordingTimer excludes paused intervals accurately", () => {
  let clock = 10_000;
  const timer = createRecordingTimer(() => clock);
  timer.start();
  clock += 4_000;
  assert.equal(timer.elapsedMs(), 4_000);

  timer.pause();
  assert.equal(timer.isRunning(), false);
  clock += 10_000; // Paused for 10s — should not count
  assert.equal(timer.elapsedMs(), 4_000);

  timer.resume();
  assert.equal(timer.isRunning(), true);
  clock += 3_500;
  assert.equal(timer.stop(), 7_500);
  assert.equal(timer.isRunning(), false);
});
