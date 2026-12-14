package com.example.domain.engine;

import java.math.BigDecimal;
import static com.example.domain.engine.FiatOrderPreview.*;

public final class FiatOrderPreviewSmoke {
    private static int passed;
    private static BigDecimal n(String v) { return new BigDecimal(v); }
    private static Money m(String c, String v) { return new Money(c, n(v)); }
    private static void check(boolean b) { if (!b) throw new AssertionError(); passed++; }
    private static void eq(String v, BigDecimal a) { check(n(v).compareTo(a) == 0); }
    private static void reject(Runnable r) {
        try { r.run(); } catch (IllegalArgumentException expected) { passed++; return; }
        throw new AssertionError("Expected refusal");
    }

    public static void main(String[] args) {
        var krakenCad = new Market("Kraken", "XBTCAD", "BTC", "CAD");
        var krakenUsd = new Market("Kraken", "XBTUSD", "BTC", "USD");
        var ndaxCad = new Market("Ndax", "BTC_CAD", "BTC", "CAD");
        var cbUsd = new Market("Coinbase", "BTC-USD", "BTC", "USD");
        var cadRules = new Rules(krakenCad, n(".10"), n(".001"), n(".001"), n("5"));
        var usdRules = new Rules(krakenUsd, n(".10"), n(".001"), n(".001"), n("5"));
        var ndaxRules = new Rules(ndaxCad, n(".01"), n(".001"), n(".001"), n("5"));
        var cbRules = new Rules(cbUsd, n(".01"), n(".001"), n(".001"), n("5"));
        var cadLimit = new Quote(krakenCad, m("CAD","10000.09"));
        var usdLimit = new Quote(krakenUsd, m("USD","7500"));
        var cad = new Balance("Kraken", m("CAD","100"));
        var usd = new Balance("Kraken", m("USD","100"));
        var cadFee = new Fee("CAD", n(".002"));
        var usdFee = new Fee("USD", n(".002"));
        var reserve = n(".05");
        var plan = buy(cadRules, cadLimit, cad, m("CAD","100"), cadFee, reserve);
        eq(".009", plan.base());
        eq("10000", plan.limitPrice().amount());
        eq("90.18", plan.maxQuoteDebit().amount());
        check(plan.market().equals(krakenCad));
        check(buy(usdRules, usdLimit, usd, m("USD","100"), usdFee, reserve).market().equals(krakenUsd));
        reject(() -> buy(cadRules, cadLimit, usd, m("CAD","100"), cadFee, reserve));
        reject(() -> buy(cadRules, usdLimit, cad, m("CAD","100"), cadFee, reserve));
        reject(() -> buy(cadRules, cadLimit, cad, m("USD","100"), cadFee, reserve));
        reject(() -> buy(cadRules, cadLimit, new Balance("Ndax", m("CAD","100")), m("CAD","100"), cadFee, reserve));
        reject(() -> buy(cadRules, cadLimit, cad, m("CAD","4"), cadFee, reserve));
        reject(() -> buy(cadRules, cadLimit, cad, m("CAD","100"), new Fee("USDC", n(".002")), reserve));
        var bought = new Position(krakenCad, n(".0098"));
        var stop = protectiveExit(cadRules, bought, new Quote(krakenCad, m("CAD","8999.91")));
        eq(".009", stop.base());
        eq("9000", stop.trigger().amount());
        check(stop.market().equals(krakenCad));
        reject(() -> protectiveExit(usdRules, bought, usdLimit));
        reject(() -> protectiveExit(cadRules, bought, new Quote(ndaxCad, m("CAD","9000"))));
        reject(() -> new Quote(krakenCad, m("USD","9000")));
        reject(() -> new Market("Kraken","XBTUSDC","BTC","USDC"));
        var ndax = buy(ndaxRules, new Quote(ndaxCad, m("CAD","10000")),
            new Balance("Ndax", m("CAD","100")), m("CAD","100"), new Fee("BTC", n(".002")), reserve);
        eq(".008982", ndax.estimatedNetBase());
        eq("90", ndax.maxQuoteDebit().amount());
        var coinbase = buy(cbRules, new Quote(cbUsd, m("USD","10000")),
            new Balance("Coinbase", m("USD","100")), m("USD","100"), usdFee, reserve);
        eq("90.18", coinbase.maxQuoteDebit().amount());
        System.out.println(passed + " offline fiat preview assertions passed; no exchange requests.");
    }
}
