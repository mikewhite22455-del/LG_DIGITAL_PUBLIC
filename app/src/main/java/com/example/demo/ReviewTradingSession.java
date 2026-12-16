package com.example.demo;

/** Offline, ephemeral fixture. No credentials, Android services, storage or network dependencies. */
public final class ReviewTradingSession {
    public enum Venue { KRAKEN, NDAX, COINBASE }
    public enum Currency { CAD, USD }
    public enum State { EMPTY, FILLED, OPEN, CANCELLED }
    public final Venue venue;
    public final Currency currency;
    public final State state;
    public final int cashMinor;
    public final int units;
    public final int reservedMinor;

    private ReviewTradingSession(Venue venue, Currency currency, State state, int cashMinor, int units, int reservedMinor) {
        this.venue = venue;
        this.currency = currency;
        this.state = state;
        this.cashMinor = cashMinor;
        this.units = units;
        this.reservedMinor = reservedMinor;
    }

    public static ReviewTradingSession start(Venue venue, Currency currency) {
        return new ReviewTradingSession(venue, currency, State.EMPTY, 100_000, 0, 0);
    }

    public int marketPriceMinor() { return currency == Currency.CAD ? 2_000 : 1_500; }
    public int limitPriceMinor() { return marketPriceMinor() - 100; }
    public int feeMinor() { return 25; }

    public ReviewTradingSession buyMarket() {
        if (state == State.OPEN || cashMinor < marketPriceMinor() + feeMinor()) return this;
        return new ReviewTradingSession(venue, currency, State.FILLED, cashMinor - marketPriceMinor() - feeMinor(), units + 1, 0);
    }

    public ReviewTradingSession placeLimit() {
        int amount = limitPriceMinor() + feeMinor();
        if (state == State.OPEN || cashMinor < amount) return this;
        return new ReviewTradingSession(venue, currency, State.OPEN, cashMinor - amount, units, amount);
    }

    public ReviewTradingSession cancelLimit() {
        if (state != State.OPEN) return this;
        return new ReviewTradingSession(venue, currency, State.CANCELLED, cashMinor + reservedMinor, units, 0);
    }
}
