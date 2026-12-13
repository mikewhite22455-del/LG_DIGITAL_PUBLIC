package com.example.domain.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveAutopilotRestrictionTest {

    @Test
    fun detectsKrakenOntarioRestrictionAndRegionalErrors() {
        assertTrue(
            AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(
                "LIVE Autopilot BUY note: Kraken Pro error: EAccount:Invalid permissions:TNSR trading restricted for CA:ON."
            )
        )
        assertTrue(
            AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(
                "Coinbase error: Asset is not available in your region"
            )
        )
        assertTrue(
            AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(
                "Kraken Pro error: EQuery:Unknown asset pair"
            )
        )
        assertTrue(
            AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(
                "Market is suspended for this symbol"
            )
        )
    }

    @Test
    fun doesNotFlagTransientOrFundingErrorsAsSymbolRestrictions() {
        assertFalse(
            AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(
                "Kraken Pro error: EOrder:Insufficient funds"
            )
        )
        assertFalse(
            AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(
                "Kraken Pro error: EAPI:Rate limit exceeded"
            )
        )
        assertFalse(
            AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(
                "EGeneral:Permission denied"
            )
        )
        assertFalse(AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(null))
        assertFalse(AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(""))
    }
}
