package com.example.domain.engine;

import java.math.BigDecimal;
import static com.example.domain.engine.FiatOrderPreview.*;

/** Deterministic Kraken BTC/CAD scenario. No credentials or transport. */
public final class FiatPaperRoundTrip {
    private static BigDecimal n(String v) { return new BigDecimal(v); }
    private static void assertAmount(String expected, BigDecimal actual) {
        if (n(expected).compareTo(actual) != 0) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        Market pair = new Market("Kraken", "XBTCAD", "BTC", "CAD");
        Rules rules = new Rules(pair, n(".10"), n(".000001"), n(".000001"), n("5"));
        Money startingCad = new Money("CAD", n("100.00"));
        Fee fee = new Fee("CAD", n(".002"));
        Entry entry = buy(rules, new Quote(pair, new Money("CAD", n("100000"))),
                new Balance("Kraken", startingCad), new Money("CAD", n("50")),
                fee, n(".05"));
        // Fixture assumes the buy fills at its cap and a later sell fills at its
        // simulated price. Do not interpret this as a forecast or actual fill.
        BigDecimal bought = entry.base();
        BigDecimal debit = entry.maxQuoteDebit().amount();
        Exit exitCheck = protectiveExit(rules, new Position(pair, bought),
                new Quote(pair, new Money("CAD", n("95000"))));
        BigDecimal fixtureSellPrice = n("102000");
        BigDecimal gross = bought.multiply(fixtureSellPrice);
        BigDecimal credit = gross.multiply(BigDecimal.ONE.subtract(fee.rate()));
        BigDecimal finalCad = startingCad.amount().subtract(debit).add(credit);
        assertAmount(".000499", bought);
        assertAmount("49.9998", debit);
        assertAmount(".000499", exitCheck.base());
        assertAmount("95000", exitCheck.trigger().amount());
        assertAmount("50.796204", credit);
        assertAmount("100.796404", finalCad);
        System.out.printf("BTC/CAD fixture filled %s BTC; buy CAD %s; sell CAD %s; ending CAD %s; net CAD %s%n",
                bought.toPlainString(), debit.stripTrailingZeros().toPlainString(),
                credit.stripTrailingZeros().toPlainString(), finalCad.stripTrailingZeros().toPlainString(),
                finalCad.subtract(startingCad.amount()).stripTrailingZeros().toPlainString());
        System.out.println("Six fixture assertions passed; no further actions or exchange requests.");
    }
}
