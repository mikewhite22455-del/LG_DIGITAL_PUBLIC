package com.example.domain.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Offline order sizing from exact native-currency inputs. This class cannot submit orders. */
public final class FiatOrderPreview {
    private FiatOrderPreview() {}

    public record Market(String venue, String productId, String base, String quote) {
        public Market {
            required(venue);
            required(productId);
            required(base);
            require("CAD".equals(quote) || "USD".equals(quote), "Expected explicit CAD or USD");
        }
    }

    public record Rules(Market market, BigDecimal tick, BigDecimal lot,
                        BigDecimal minimumQuantity, BigDecimal minimumNotional) {
        public Rules {
            Objects.requireNonNull(market);
            positive(tick);
            positive(lot);
            nonnegative(minimumQuantity);
            nonnegative(minimumNotional);
        }
    }

    public record Money(String currency, BigDecimal amount) {
        public Money {
            required(currency);
            nonnegative(amount);
        }
    }

    public record Balance(String venue, Money free) {
        public Balance {
            required(venue);
            Objects.requireNonNull(free);
        }
    }

    public record Quote(Market market, Money price) {
        public Quote {
            Objects.requireNonNull(market);
            require(market.quote().equals(price.currency()), "Price currency differs from market");
            positive(price.amount());
        }
    }

    public record Fee(String currency, BigDecimal rate) {
        public Fee {
            required(currency);
            nonnegative(rate);
            require(rate.compareTo(BigDecimal.ONE) < 0, "Fee rate must be less than one");
        }
    }

    public record Position(Market market, BigDecimal filledBase) {
        public Position {
            Objects.requireNonNull(market);
            positive(filledBase);
        }
    }

    public record Entry(Market market, BigDecimal base, Money limitPrice,
                        Money maxQuoteDebit, BigDecimal estimatedNetBase) {}

    public record Exit(Market market, BigDecimal base, Money trigger) {}

    /** Caller supplies the worst acceptable buy price, not an unbounded market quote. */
    public static Entry buy(Rules market, Quote limit, Balance free, Money allocation,
                            Fee fee, BigDecimal cashReserve) {
        Market pair = market.market();
        require(pair.equals(limit.market()), "Price belongs to a different market");
        require(pair.venue().equals(free.venue()), "Balance belongs to a different exchange");
        require(pair.quote().equals(free.free().currency()) && pair.quote().equals(allocation.currency()),
                "Funding must be in the selected quote currency");
        nonnegative(cashReserve);
        require(cashReserve.compareTo(BigDecimal.ONE) < 0, "Cash reserve must be less than one");
        boolean feeInQuote = pair.quote().equals(fee.currency());
        require(feeInQuote || pair.base().equals(fee.currency()), "Unknown fee currency");

        // Round the buy cap down, never above the price the user supplied.
        BigDecimal price = steps(limit.price().amount(), market.tick(), RoundingMode.DOWN);
        positive(price);
        BigDecimal spendable = allocation.amount().min(free.free().amount().multiply(BigDecimal.ONE.subtract(cashReserve)));
        BigDecimal quoteMultiplier = feeInQuote ? BigDecimal.ONE.add(fee.rate()) : BigDecimal.ONE;
        BigDecimal lots = spendable.divide(price.multiply(market.lot()).multiply(quoteMultiplier), 0, RoundingMode.DOWN);
        BigDecimal quantity = lots.multiply(market.lot());
        BigDecimal notional = quantity.multiply(price);
        minimums(market, quantity, notional);
        BigDecimal net = feeInQuote ? quantity : quantity.multiply(BigDecimal.ONE.subtract(fee.rate()));
        return new Entry(pair, quantity, new Money(pair.quote(), price),
                new Money(pair.quote(), notional.multiply(quoteMultiplier)), net);
    }

    /** Protective exit always stays on the actual fill's venue, product and currency. */
    public static Exit protectiveExit(Rules market, Position filled, Quote trigger) {
        Market pair = market.market();
        require(pair.equals(filled.market()) && pair.equals(trigger.market()),
                "Protective exit must stay on the original market");
        BigDecimal quantity = steps(filled.filledBase(), market.lot(), RoundingMode.DOWN);
        BigDecimal price = steps(trigger.price().amount(), market.tick(), RoundingMode.UP);
        minimums(market, quantity, price.multiply(quantity));
        return new Exit(pair, quantity, new Money(pair.quote(), price));
    }

    private static void minimums(Rules rules, BigDecimal quantity, BigDecimal notional) {
        positive(quantity);
        require(quantity.compareTo(rules.minimumQuantity()) >= 0, "Below minimum quantity");
        require(notional.compareTo(rules.minimumNotional()) >= 0, "Below minimum notional");
    }

    private static BigDecimal steps(BigDecimal value, BigDecimal step, RoundingMode mode) {
        return value.divide(step, 0, mode).multiply(step);
    }

    private static void required(String text) {
        require(text != null && !text.isBlank(), "Missing currency or market identifier");
    }

    private static void positive(BigDecimal amount) {
        require(amount != null && amount.signum() > 0, "Expected positive amount");
    }

    private static void nonnegative(BigDecimal amount) {
        require(amount != null && amount.signum() >= 0, "Expected nonnegative amount");
    }

    private static void require(boolean value, String reason) {
        if (!value) throw new IllegalArgumentException(reason);
    }
}
