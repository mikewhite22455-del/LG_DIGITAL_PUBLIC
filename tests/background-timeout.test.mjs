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
  assert.match(src, /fun onStartCommand[^}]*!= ACTION_PAUSE && intent\?\.action != ACTION_STOP &&\s*!isBackgroundEnabledPref\(applicationContext\)[\s\S]*?return START_NOT_STICKY\s*\}\s*when \(intent\?\.action\)/)
  assert.match(src, /fun isBackgroundEnabledPref[^\n]*\n[^\n]*\n\s*.getBoolean\(KEY_BG_ENABLED, true\)/)
})

test('queued foreground starts satisfy promotion before stopping without a scan', () => {
  const guard = src.slice(src.indexOf('override fun onStartCommand'), src.indexOf('when (intent?.action)'))
  assert.ok(/ACTION_START && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O[\s\S]*promoteMonitor\([\s\S]*stopSelfSafely\(\)/.test(guard))
  assert.ok(!guard.includes('startMonitoringLoop('))
})
test('a rejected dispatch preserves the monitoring preference', () => {
  const dispatch = src.slice(src.indexOf('fun start(context:'), src.indexOf('fun stop(context:'))
  assert.ok(dispatch.includes('startForegroundService(intent)'))
  assert.ok(!dispatch.includes('disableBackgroundMonitoring('))
})
