package com.example.data.remote

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class NdaxMarketPayloadsTest {
    @Test
    fun normalizesDocumentedAndLegacyInstrumentFields() {
        val modern = JSONObject("""{"instrumentId":3,"product1Symbol":"ETH","product2Symbol":"CAD"}""")
        val legacy = JSONObject("""{"InstrumentId":3,"Product1Symbol":"ETH","Product2Symbol":"CAD"}""")
        for (row in listOf(modern, legacy)) {
            val fields = row.withNdaxMarketKeys()
            assertEquals(3, fields.getInt("instrumentid"))
            assertEquals("ETH", fields.getString("product1symbol"))
            assertEquals("CAD", fields.getString("product2symbol"))
        }
    }

    @Test
    fun keepsAbsoluteAndPercentagePriceChangesDistinct() {
        val row = JSONObject("""{"rolling24HrPxChangePercent":1.5,"Rolling24HrPxChange":36}""").withNdaxMarketKeys()
        assertEquals(1.5, row.getDouble("rolling24hrpxchangepercent"), 0.0)
        assertEquals(36, row.getInt("rolling24hrpxchange"))
    }
}
