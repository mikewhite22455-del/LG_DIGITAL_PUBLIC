package com.example.core;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Exact observed spot markets. Never invent a pair or substitute a quote currency. */
final class AutopilotQuoteCatalog {
    private final Map<String, String> marketIds = new ConcurrentHashMap<>();

    void register(String asset, String quote, String marketId) {
        String key = key(asset, quote);
        if (key != null && !marketId.trim().isEmpty()) marketIds.put(key, marketId.trim());
    }

    String resolve(String asset, String quote) {
        String key = key(asset, quote);
        return key == null ? null : marketIds.get(key);
    }

    private static String key(String asset, String quote) {
        String base = switch (asset.trim().toUpperCase(Locale.ROOT)) {
            case "XBT", "XXBT" -> "BTC";
            case "XDG", "XXDG" -> "DOGE";
            default -> asset.trim().toUpperCase(Locale.ROOT);
        };
        String fiat = quote.trim().toUpperCase(Locale.ROOT);
        return base.matches("[A-Z0-9]{2,10}") && (fiat.equals("CAD") || fiat.equals("USD"))
            ? base + ":" + fiat : null;
    }
}
