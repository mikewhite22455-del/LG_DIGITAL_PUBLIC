package com.example.ui.components

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.local.EncryptedExchangeCredentials
import com.example.data.remote.ReviewTrading
import com.example.data.remote.*
import java.math.BigDecimal as D
import kotlinx.coroutines.runBlocking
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

    @Test fun cadSessionExcludesUsdAndCannotRearmAfterColdStart() {
        val v=SpotVenue.KRAKEN
        val markets=Fiat.values().map { VerifiedMarket(v,"BTC",it,"XBT$it",D.ONE,D.ONE,D.ONE,D.ONE) }
        val p=SpotPlan(v,"test",markets,Funds(mapOf("USD" to D.TEN,"CAD" to D.ONE),1),D.ZERO)
        val cad=p.cadSession()
        org.junit.Assert.assertEquals(setOf(Fiat.CAD),cad.limits.keys)
        org.junit.Assert.assertEquals("XBTCAD",cad.markets.single().market)
        assertFalse(SpotMonitorService.active.value)
        assertFalse(runCatching { SpotPlan(v,"test",markets.filter { it.quote==Fiat.USD },p.funds,D.ZERO).cadSession() }.isSuccess)
    }
    @Test fun androidWorkerBooksStaySeparateAfterRestart() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val dir = java.io.File(context.cacheDir,java.util.UUID.randomUUID().toString())
        val now = 1800000000000L
        val ports = SpotVenue.values().map { v ->
            object : SpotPort {
                override val venue = v
                override val binding = "device-fixture-" + v.name
                override suspend fun funds() = Funds(mapOf("CAD" to D("100")),now)
                override suspend fun send(ticket: Ticket): String {
                    org.junit.Assert.assertEquals(v,ticket.signal.venue)
                    return "fixture-" + v.name
                }
                override suspend fun terminal(ticket: Ticket,orderId:String) =
                    Settlement(ticket.size,ticket.size*ticket.signal.limit,D.ZERO,D.ZERO)
            }
        }
        val limits = SpotVenue.values().associate { (it to Fiat.CAD) to QuoteLimits(D("25"),D("50"),D("0.01")) }
        fun tick() = runBlocking {
            ParallelSpot(dir){now}.cycle(ports,limits,{true}) { v ->
                listOf(SpotSignal(v,"BTC",Fiat.CAD,Action.BUY,now,D("100"),D("0.001"),D("0.001"),D.ONE,"fixture",D("25")))
            }
        }
        try {
            org.junit.Assert.assertEquals(3,tick().values.count { it==SpotResult.FILLED })
            org.junit.Assert.assertEquals(3,tick().values.count { it==SpotResult.SKIPPED })
        } finally { dir.deleteRecursively() }
    }

    @Test fun liveExecutionModePersistsWhenArmed() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val config = com.example.domain.engine.AutopilotConfigStore
        config.saveExecutionMode(context, com.example.domain.models.ExecutionMode.LIVE)
        org.junit.Assert.assertEquals(com.example.domain.models.ExecutionMode.LIVE,config.loadExecutionMode(context))
        config.saveExecutionMode(context, com.example.domain.models.ExecutionMode.PAPER)
    }

    @Test fun emptyVaultRequiresNoNetwork() {
        org.junit.Assert.assertTrue(ReviewTrading.enabled)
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
