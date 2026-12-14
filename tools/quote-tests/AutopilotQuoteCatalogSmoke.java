package com.example.core;

import java.util.Objects;

public final class AutopilotQuoteCatalogSmoke {
    private static void expect(String expected, String actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) {
        var catalog = new AutopilotQuoteCatalog();
        catalog.register("XBT", "CAD", "XBTCAD");
        catalog.register("BTC", "USD", "XBTUSD");
        catalog.register("ETH", "USDC", "ETHUSDC");
        catalog.register("ETH", "USD", "ETHUSD");
        catalog.register("DOGE", "CAD", " ");
        catalog.register("BTC/USD", "CAD", "XBTUSD");
        expect("XBTCAD", catalog.resolve(" XXBT ", " cad "));
        expect("XBTUSD", catalog.resolve("BTC", "USD"));
        expect("ETHUSD", catalog.resolve("ETH", "USD"));
        expect(null, catalog.resolve("ETH", "CAD"));
        expect(null, catalog.resolve("ETH", "USDC"));
        expect(null, catalog.resolve("DOGE", "CAD"));
        expect(null, catalog.resolve("BTC/USD", "CAD"));
        expect(null, new AutopilotQuoteCatalog().resolve("BTC", "CAD"));
        System.out.println("8 exact-quote assertions passed; no network or order calls.");
    }
}
