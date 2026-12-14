package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutopilotQuoteCatalogTest {
    @Test fun cadAndUsdNeverOverwriteEachOther() {
        val catalog = AutopilotQuoteCatalog()
        catalog.register("XBT", "CAD", "XBTCAD")
        catalog.register("BTC", "USD", "XBTUSD")
        assertEquals("XBTCAD", catalog.resolve(" xxbt ", " cad "))
        assertEquals("XBTUSD", catalog.resolve("BTC", "USD"))
    }

    @Test fun aMissingCadMarketNeverFallsBackToUsdOrStablecoins() {
        val catalog = AutopilotQuoteCatalog()
        catalog.register("ETH", "USD", "ETHUSD")
        catalog.register("ETH", "USDC", "ETHUSDC")
        assertNull(catalog.resolve("ETH", "CAD"))
        assertNull(catalog.resolve("ETH", "USDC"))
        assertEquals("ETHUSD", catalog.resolve("ETH", "USD"))
    }

    @Test fun missingMarketIdAndPairShapedAssetAreRejected() {
        val catalog = AutopilotQuoteCatalog()
        catalog.register("BTC", "CAD", "")
        catalog.register("BTC/USD", "CAD", "XBTUSD")
        assertNull(catalog.resolve("BTC", "CAD"))
        assertNull(catalog.resolve("BTC/USD", "CAD"))
    }

    @Test fun marketCatalogsRemainIndependent() {
        val first = AutopilotQuoteCatalog()
        val second = AutopilotQuoteCatalog()
        first.register("BTC", "CAD", "XBTCAD")
        assertNull(second.resolve("BTC", "CAD"))
    }
}
