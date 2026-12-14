package com.example.domain.engine;

import java.util.Objects;

/** Fixed validate-only request. There is deliberately no live-submit flag or URL argument. */
public final class KrakenCadValidation {
    public static final String PATH = "/0/private/AddOrder";
    private KrakenCadValidation() {}

    public static String body(String nonce, String independentlyVerifiedPair,
                              FiatOrderPreview.Entry plan) {
        Objects.requireNonNull(plan);
        FiatOrderPreview.Market market = plan.market();
        if (nonce == null || !nonce.matches("[1-9][0-9]{0,18}") ||
                !"Kraken".equals(market.venue()) || !"CAD".equals(market.quote()) ||
                independentlyVerifiedPair == null ||
                !independentlyVerifiedPair.equals(market.productId()) ||
                !independentlyVerifiedPair.matches("[A-Z0-9]{3,31}CAD") ||
                !"CAD".equals(plan.limitPrice().currency()) ||
                !"CAD".equals(plan.maxQuoteDebit().currency()) ||
                plan.base().signum() <= 0 || plan.limitPrice().amount().signum() <= 0 ||
                plan.maxQuoteDebit().amount().compareTo(plan.limitPrice().amount().multiply(plan.base())) < 0) {
            throw new IllegalArgumentException("A verified native Kraken CAD limit preview is required");
        }
        return "nonce=" + nonce + "&validate=true&ordertype=limit&type=buy&timeinforce=IOC&pair=" +
                independentlyVerifiedPair + "&price=" + plan.limitPrice().amount().toPlainString() +
                "&volume=" + plan.base().toPlainString();
    }

}
