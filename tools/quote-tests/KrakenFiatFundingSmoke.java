package com.example.domain.engine;

import java.math.BigDecimal;
import java.util.List;
import static com.example.domain.engine.KrakenFiatFunding.*;

public final class KrakenFiatFundingSmoke {
    private static int passed;
    private static CashRow row(String s, String b, String h) {
        return new CashRow(s, new BigDecimal(b), h == null ? null : new BigDecimal(h));
    }
    private static void check(boolean b) { if (!b) throw new AssertionError(); passed++; }
    public static void main(String[] args) {
        var rows = List.of(row("ZCAD","100","27.32"), row("ZUSD","250","11"),
                          row("USDC","20000","0"), row("CAD.F","500","0"));
        var cad = verifiedCash("CAD", rows, 1000, 2000, 1500).orElseThrow();
        check(cad.free().amount().compareTo(new BigDecimal("72.68")) == 0);
        check(cad.free().currency().equals("CAD"));
        check(verifiedCash("USD", rows, 1000, 2000, 1500).orElseThrow().free().amount().compareTo(new BigDecimal("239")) == 0);
        check(verifiedCash("USDC", rows, 1000, 2000, 1500).isEmpty());
        check(verifiedCash("CAD", rows, 1000, 3000, 1500).isEmpty());
        check(verifiedCash("CAD", rows, 3000, 2000, 1500).isEmpty());
        check(verifiedCash("CAD", List.of(row("ZUSD","100","0")), 1000, 2000, 1500).isEmpty());
        check(verifiedCash("CAD", List.of(row("ZCAD","100",null)), 1000, 2000, 1500).isEmpty());
        check(verifiedCash("CAD", List.of(row("ZCAD","100","-5")), 1000, 2000, 1500).isEmpty());
        check(verifiedCash("CAD", List.of(row("ZCAD","10","15")), 1000, 2000, 1500).orElseThrow().free().amount().signum() == 0);
        check(verifiedCash("CAD", List.of(row("ZCAD","10","0"),row("CAD","100","0")), 1000, 2000, 1500).isEmpty());
        System.out.println(passed + " offline Kraken native funding assertions passed.");
    }
}
