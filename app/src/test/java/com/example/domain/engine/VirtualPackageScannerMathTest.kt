package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualPackageScannerMathTest {

    @Test
    fun staticHintsCannotClaimRentalProfits() {
        val offers = listOf(
            VirtualPackageScannerMath.RentalOffer("SHA256", "SHA256", "PH", 0.0004, 0.000445, 10.0, 0.005),
            VirtualPackageScannerMath.RentalOffer("SCRYPT", "Scrypt", "GH", 0.003, 0.002, 5.0, 0.005)
        )
        val ranked = VirtualPackageScannerMath.rankRentals(offers, 5)
        assertEquals(2, ranked.size)
        assertEquals(listOf("SCRYPT", "SHA256"), ranked.map { it.algorithm })
        assertTrue(ranked.all { !it.worthIt && it.expectedEdgePct == null && it.expectedRevenueBtc == null })
    }

    @Test
    fun easyMiningEvUsesOneInNProbability() {
        val offers = listOf(
            VirtualPackageScannerMath.EasyMiningOffer(
                id = "1",
                name = "Solo Gold",
                kind = "solo",
                algorithm = "SHA256ASICBOOST",
                currency = "BTC",
                priceBtc = 0.05,
                probabilityDenominator = 10.0,
                blockRewardCoin = 3.125,
                durationSec = 14400,
                available = true
            )
        )
        val ranked = VirtualPackageScannerMath.rankEasyMining(offers, 5)
        assertEquals(1, ranked.size)
        // EV = 3.125/10 = 0.3125 vs cost 0.05 → strong positive edge
        assertTrue(ranked.first().expectedRevenueBtc!! > ranked.first().costBtc)
        assertTrue(!ranked.first().worthIt)
        assertEquals(0.3125, ranked.single().expectedRevenueBtc!!, 1e-12)
    }

    @Test
    fun rentalProjectionIncludesFees() {
        val (hours, spend, total) = VirtualPackageScannerMath.projectRentalPackage(0.001, 10.0, 0.01)
        assertTrue(hours > 0)
        assertTrue(total > spend)
    }

    @Test fun rejectIncompleteOddsAndUnverifiedRewards() {
        val client = com.example.data.remote.NiceHashVirtualPackageClient()
        val sample = """{"id":"a","name":"S","price":"0.05","probability":10,"duration":1200,
            "available":true,"status":"A","currencyAlgo":{"miningAlgorithm":"SHA256",
            "blockRewardWithNhFee":3.125,"currency":"BTC"}}"""
        val rows = client.parseSoloOffers(org.json.JSONArray("[$sample]"))
        val m = VirtualPackageScannerMath
        assertEquals(1, m.rankEasyMining(rows).size)
        val o = rows.single()
        assertTrue(m.rankEasyMining(listOf(o.copy(kind="team"),o.copy(currency="DOGE"),
            o.copy(probabilityDenominator=0.5),o.copy(probabilityDenominator=Double.NaN),
            o.copy(blockRewardCoin=Double.POSITIVE_INFINITY))).isEmpty())
        for (key in listOf("price","probability","duration","available","status","currency","blockRewardWithNhFee")) {
            val broken = sample.replace(key, "missing")
            assertTrue(key,m.rankEasyMining(client.parseSoloOffers(org.json.JSONArray("[$broken]"))).isEmpty())
        }
    }

    @Test fun rentalRankingUsesActualCapacityAndAllFees() {
        val m = VirtualPackageScannerMath
        val q = VirtualPackageScannerMath.PoolQuote("ZEC","A","Equihash","MSol/s","marketplace",
            0.001,0.0014,2.0,0.001,0.02,0.03,0.00001,0.00002,1000,true)
        fun rank(vararg rows: VirtualPackageScannerMath.PoolQuote) = m.rankPools(rows.toList(),0.01,24.0,1100)
        val best = rank(q,q.copy(pool="B",poolFeeRate=0.40,revenueBtcPerUnitDay=0.0016)).single()
        assertEquals("A",best.quote.pool)
        assertEquals(2.0,best.units,1e-12)
        assertEquals(0.00209,best.costBtc,1e-12)
        assertEquals(0.0028 * 0.98 - 0.00209,best.netBtc,1e-12)
        assertTrue(rank(q.copy(pool=""),q.copy(unit="TH/s"),q.copy(unit="MSol/s/s"),
            q.copy(minSpendBtc=0.003),q.copy(quotedAtMs=1101),q.copy(compatible=false),
            q.copy(poolFeeRate=Double.NaN)).isEmpty())
        assertTrue(m.rankPools(listOf(q),0.01,24.0,301001).isEmpty())
        assertEquals(0.0,m.projectRentalPackage(Double.NaN,10.0,0.1).third,0.0)
    }
}
