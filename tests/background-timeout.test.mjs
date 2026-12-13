import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'

const src = readFileSync(new URL('../app/src/main/java/com/example/core/AutopilotForegroundService.kt', import.meta.url), 'utf8')
test('timeout and foreground promotion refusal disable background monitoring before stopping', () => {
  assert.match(src, /override fun onTimeout[^{]+\{\s*(?:\/\/[^\n]*\s*)?suspendBackgroundMonitoring\(\)/)
  assert.match(src, /onFailure \{\s*suspendBackgroundMonitoring\(\)\s*return START_NOT_STICKY/)
  assert.match(src, /fun suspendBackgroundMonitoring\(\) \{[^}]*disableBackgroundMonitoring\(applicationContext\)\s*stopSelfSafely\(\)/)
  assert.match(src, /fun disableBackgroundMonitoring[^}]*putBoolean\(KEY_BG_ENABLED, false\).apply\(\)/)
})
test('automatic requests and queued deliveries both check the persisted switch', () => {
  assert.match(src, /fun start\(context:[^{]+\{\s*if \(!isBackgroundEnabledPref\(context\)\) return/)
  assert.match(src, /fun onStartCommand[^}]*!= ACTION_PAUSE && intent\?\.action != ACTION_STOP &&\s*!isBackgroundEnabledPref\(applicationContext\)[^}]*return START_NOT_STICKY\s*\}\s*when \(intent\?\.action\)/)
  assert.match(src, /fun isBackgroundEnabledPref[^\n]*\n[^\n]*\n\s*.getBoolean\(KEY_BG_ENABLED, true\)/)
})
