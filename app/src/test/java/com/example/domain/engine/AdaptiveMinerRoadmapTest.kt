package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AdaptiveMinerRoadmapTest {
    @Before
    fun resetQuotes() {
        MiningOrderQuoteService.resetForTests()
    }

    @Test
    fun livePurchasesAreEnabledForAuthorizedCheckout() {
        assertTrue(MiningOrderQuoteService.LIVE_PURCHASES_ENABLED)
    }

    @Test
    fun provenanceMarksExpiredQuotesStale() {
        val now = 1_000_000L
        assertEquals(MiningDataQuality.STALE, ProvenancedValue.classify(now - 200_000L, now).quality)
        assertEquals(MiningDataQuality.ESTIMATE, ProvenancedValue.classify(now - 10_000L, now).quality)
        assertEquals(
            MiningDataQuality.ACTUAL,
            ProvenancedValue.classify(now - 10_000L, now, isRecordedPayoutOrLiveWorker = true).quality
        )
    }

    @Test
    fun touScheduleProducesBlendedElectricityCost() {
        val tou = ElectricityTouSchedule.estimateDailyCost(3000.0)
        assertNotNull(tou)
        assertTrue(tou!!.energyKwh in 70.0..75.0)
        assertTrue(tou.blendedRateUsdPerKwh in 0.08..0.15)
        assertTrue(tou.costUsd > 5.0)
    }

    @Test
    fun strategyLabRanksPhysicalVsRentalAdvisoryOnly() {
        val plan = AdaptiveMinerStrategyLab.comparePhysicalVsRental(
            physical = PhysicalMinerInputs(
                profileId = "antminer-s21-pro",
                name = "Antminer S21 Pro",
                algorithm = "SHA256",
                hashrate = 234.0,
                hashrateUnit = "TH/s",
                powerWatts = 3510.0,
                grossRevenueUsdPerDay = 18.0,
                poolFeePercent = 2.0
            ),
            rental = RentalMinerInputs(
                label = "NiceHash SHA256 rent",
                algorithm = "SHA256",
                units = 1.0,
                unitLabel = "PH/s",
                marketPriceBtcPerUnitDay = 0.000412,
                poolRevenueBtcPerUnitDay = 0.000445,
                durationHours = 24.0,
                isEasyMining = false
            ),
            btcUsd = 100_000.0
        )
        assertTrue(plan.advisoryOnly)
        assertTrue(plan.livePurchasesEnabled)
        assertTrue(plan.ranked.size >= 2)
        assertNotNull(plan.recommended)
        assertTrue(plan.disclaimer.contains("official NiceHash"))
        assertTrue(plan.disclaimer.contains("private order"))
    }

    @Test
    fun quoteServiceIsIdempotentAndAuthorizesCheckout() {
        val req = MiningOrderQuoteRequest(
            accountId = "acct_public_1",
            algorithm = "SHA256",
            packageOrMarketId = "marketplace",
            spendUsd = 25.0,
            idempotencyKey = "idem-1"
        )
        val first = MiningOrderQuoteService.createQuote(req)
        assertEquals(MiningOrderQuoteStatus.QUOTED, first.status)
        val dup = MiningOrderQuoteService.createQuote(req)
        assertEquals(MiningOrderQuoteStatus.DUPLICATE_IDEMPOTENCY, dup.status)
        assertEquals(first.quoteId, dup.quoteId)
        val exec = MiningOrderQuoteService.executeQuote(first.quoteId, "acct_public_1")
        assertEquals(MiningOrderQuoteStatus.CHECKOUT_READY, exec.status)
        assertTrue(exec.officialBuyUrl.contains("nicehash.com"))
        assertEquals(25.0, MiningOrderQuoteService.spentTodayUsd("acct_public_1"), 0.001)
        val replay = MiningOrderQuoteService.executeQuote(first.quoteId, "acct_public_1")
        assertEquals(MiningOrderQuoteStatus.CHECKOUT_READY, replay.status)
        assertEquals(25.0, MiningOrderQuoteService.spentTodayUsd("acct_public_1"), 0.001)
        val actions = MiningOrderQuoteService.auditEntries().map { it.action }
        assertTrue(actions.contains("QUOTED"))
        assertTrue(actions.contains("CHECKOUT_READY"))
    }

    @Test
    fun quoteKeysAreScopedByAccountAndExpire() {
        val request = MiningOrderQuoteRequest(
            accountId = "test-alpha", algorithm = "SHA256", packageOrMarketId = "marketplace",
            spendUsd = 25.0, idempotencyKey = "shared"
        )
        val first = MiningOrderQuoteService.createQuote(request, nowMs = 100)
        val other = MiningOrderQuoteService.createQuote(request.copy(accountId = "test-beta"), nowMs = 100)
        assertTrue(first.quoteId != other.quoteId)
        assertEquals(first.quoteId, MiningOrderQuoteService.createQuote(request, nowMs = 101).quoteId)
        assertEquals(
            MiningOrderQuoteStatus.REJECTED_INVALID,
            MiningOrderQuoteService.createQuote(request.copy(spendUsd = 30.0), nowMs = 101).status
        )
        assertEquals(
            MiningOrderQuoteStatus.REJECTED_INVALID,
            MiningOrderQuoteService.executeQuote(first.quoteId, "test-beta", nowMs = 101).status
        )
        assertEquals(
            MiningOrderQuoteStatus.REJECTED_INVALID,
            MiningOrderQuoteService.executeQuote(first.quoteId, "test-alpha", nowMs = first.expiresAtMs).status
        )
    }
}
