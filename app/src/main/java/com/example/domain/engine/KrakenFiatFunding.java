package com.example.domain.engine;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Cash-only projection from Kraken BalanceEx; never blends currencies or includes margin credit. */
public final class KrakenFiatFunding {
    private KrakenFiatFunding() {}

    public record CashRow(String asset, BigDecimal balance, BigDecimal heldForTrades) {}

    /** No result means the app cannot prove fresh, unambiguous native cash. */
    public static Optional<FiatOrderPreview.Balance> verifiedCash(
            String quote, List<CashRow> rows, long receivedAtMs, long nowMs, long maxAgeMs) {
        if ((!"CAD".equals(quote) && !"USD".equals(quote)) || rows == null ||
                receivedAtMs <= 0 || nowMs < receivedAtMs || maxAgeMs <= 0 ||
                nowMs - receivedAtMs > maxAgeMs) return Optional.empty();
        CashRow match = null;
        for (CashRow row : rows) {
            if (row == null ||
                    (!Objects.equals(row.asset(), quote) && !Objects.equals(row.asset(), "Z" + quote))) continue;
            if (match != null) return Optional.empty();
            match = row;
        }
        if (match == null || match.balance() == null || match.heldForTrades() == null ||
                match.heldForTrades().signum() < 0) return Optional.empty();
        BigDecimal cash = match.balance().subtract(match.heldForTrades()).max(BigDecimal.ZERO);
        return Optional.of(new FiatOrderPreview.Balance("Kraken", new FiatOrderPreview.Money(quote, cash)));
    }
}
