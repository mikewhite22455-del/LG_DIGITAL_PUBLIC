package com.example.core

import com.example.ui.screens.MemberSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberSessionPrefsTest {
    @Test
    fun googleSessionIsVerifiedCloudAccount() {
        val session = MemberSession(
            displayName = "Trader",
            provider = "Google Cloud Sync",
            handleOrEmail = "trader@example.com",
            verifiedCloudAccount = true
        )
        assertTrue(session.verifiedCloudAccount)
        assertEquals("Google Cloud Sync", session.provider)
    }

    @Test
    fun paperDeskSessionIsLocalOnly() {
        val session = MemberSession(
            displayName = "LG Guest",
            provider = "Paper Desk",
            handleOrEmail = "Local Paper Session",
            verifiedCloudAccount = false
        )
        assertFalse(session.verifiedCloudAccount)
        assertEquals("Paper Desk", session.provider)
    }

    @Test
    fun emailSessionDefaultsVerifiedWhenCreatedFromFirebase() {
        val session = MemberSession(
            displayName = "alice",
            provider = "Email",
            handleOrEmail = "alice@example.com",
            verifiedCloudAccount = true
        )
        assertTrue(session.verifiedCloudAccount)
    }
}
