package com.example.ui.components

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.local.EncryptedExchangeCredentials
import com.example.data.remote.ReviewTrading
import com.example.data.remote.SpotVenue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class ParallelReviewDeviceTest {
    @get:Rule val ui = createComposeRule()
    private val keys = EncryptedExchangeCredentials(
        krakenApiKey="fixture",krakenApiSecret="fake",
        coinbaseApiKey="fixture",coinbaseApiSecret="fake",
        ndaxUserId="1",ndaxApiKey="fixture",ndaxApiSecret="fake"
    )
    private fun start() = ui.onNodeWithText("CHECK ALL THREE BALANCES").performClick()

    @Test fun emptyVaultRequiresNoNetwork() {
        assertFalse(ReviewTrading.enabled)
        val flow = MutableStateFlow(EncryptedExchangeCredentials())
        ui.setContent { ReviewAccountRows(flow) { _,_ -> error("No credentials") } }
        start()
        ui.onAllNodesWithText("Add keys in Exchange Configuration").assertCountEquals(3)
    }

    @Test fun failureIsLocalAndSecretsAreNotDisplayed() {
        val flow = MutableStateFlow(keys)
        ui.setContent { ReviewAccountRows(flow) { v,_ ->
            when (v) {
                SpotVenue.KRAKEN -> "CAD 15.00"
                SpotVenue.NDAX -> error("fixture-secret")
                SpotVenue.COINBASE -> "USD 21.00"
            }
        } }
        start()
        ui.onNodeWithText("CAD 15.00").assertExists()
        ui.onNodeWithText("USD 21.00").assertExists()
        ui.onNodeWithText("Check unavailable. Verify account access.").assertExists()
        ui.onNodeWithText("fixture-secret",substring=true).assertDoesNotExist()
    }

    @Test fun changingCredentialsClearsBalancesAndCancelsOutstandingReads() {
        val flow = MutableStateFlow(keys)
        val gate = CompletableDeferred<Unit>()
        ui.setContent { ReviewAccountRows(flow) { v,_ ->
            if (v==SpotVenue.NDAX) gate.await()
            "fixture-" + v.name
        } }
        start()
        ui.onNodeWithText("fixture-KRAKEN").assertExists()
        ui.onNodeWithText("fixture-COINBASE").assertExists()
        ui.runOnIdle { flow.value = keys.copy(ndaxUserId="2") }
        ui.waitForIdle()
        gate.complete(Unit)
        ui.onAllNodesWithText("Not checked").assertCountEquals(3)
        ui.onNodeWithText("fixture-",substring=true).assertDoesNotExist()
    }
}
