package com.example.domain.engine;

import java.math.BigDecimal;

import static com.example.domain.engine.FiatOrderPreview.*;

public final class KrakenCadValidationSmoke {
    private static int passed;
    private static BigDecimal n(String v) { return new BigDecimal(v); }
    private static void check(boolean b) { if (!b) throw new AssertionError(); passed++; }
    private static void deny(Runnable r) {
        try { r.run(); } catch (IllegalArgumentException expected) { passed++; return; }
        throw new AssertionError("Expected refusal");
    }

    public static void main(String[] args) {
        Market cad = new Market("Kraken", "XBTCAD", "BTC", "CAD");
        Entry plan = new Entry(cad, n(".001"), new Money("CAD", n("10000")), new Money("CAD", n("10.01")), n(".001"));
        String body = KrakenCadValidation.body("100", "XBTCAD", plan);
        check(body.equals("nonce=100&validate=true&ordertype=limit&type=buy&timeinforce=IOC&pair=XBTCAD&price=10000&volume=0.001"));
        check(body.split("validate=", -1).length == 2);
        deny(() -> KrakenCadValidation.body("100&validate=false", "XBTCAD", plan));
        deny(() -> KrakenCadValidation.body("100", "XBTUSD", plan));
        deny(() -> KrakenCadValidation.body("100", null, plan));
        deny(() -> KrakenCadValidation.body("100", "XBTCAD", new Entry(cad, n(".001"),
                new Money("USD", n("10000")), new Money("CAD", n("10.01")), n(".001"))));
        deny(() -> KrakenCadValidation.body("100", "XBTCAD", new Entry(cad, n(".001"),
                new Money("CAD", n("10000")), new Money("CAD", n("9.99")), n(".001"))));
        deny(() -> KrakenCadValidation.body("100", "XBTCAD", new Entry(new Market("Ndax", "XBTCAD", "BTC", "CAD"),
                n(".001"), new Money("CAD", n("10000")), new Money("CAD", n("10.01")), n(".001"))));
        System.out.println(passed + " fixed validation-only payload assertions passed; no requests sent.");
    }
}
