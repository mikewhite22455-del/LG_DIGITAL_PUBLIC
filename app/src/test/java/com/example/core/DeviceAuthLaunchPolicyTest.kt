package com.example.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceAuthLaunchPolicyTest {
    @Test fun configuredDeviceLockNeverAllowsFallback() {
        for (capability in BiometricCapability.entries) {
            assertFalse(BiometricAuthManager.canContinueWithoutDeviceLock(capability, true))
        }
    }
    @Test fun unknownDeviceLockNeverAllowsFallback() {
        for (capability in BiometricCapability.entries) {
            assertFalse(BiometricAuthManager.canContinueWithoutDeviceLock(capability, null))
        }
    }
    @Test fun freeDashboardMayOpenOnlyWhenNoLockIsConfirmed() {
        assertTrue(BiometricAuthManager.canContinueWithoutDeviceLock(BiometricCapability.NOT_ENROLLED, false))
        assertTrue(BiometricAuthManager.canContinueWithoutDeviceLock(BiometricCapability.NO_HARDWARE, false))
        assertFalse(BiometricAuthManager.canContinueWithoutDeviceLock(BiometricCapability.READY, false))
        assertFalse(BiometricAuthManager.canContinueWithoutDeviceLock(BiometricCapability.TEMPORARILY_UNAVAILABLE, false))
        assertFalse(BiometricAuthManager.canContinueWithoutDeviceLock(BiometricCapability.SECURITY_UPDATE_REQUIRED, false))
    }
}
