package com.example.data.remote;

/** Complimentary product access is not evidence of a purchase or trading permission. */
public final class ComplimentaryAccessPolicy {
    private ComplimentaryAccessPolicy() {}

    public static String eligibleTier(String grantUid, String currentUid, String tier, long expires, long now) {
        if (currentUid == null || !currentUid.equals(grantUid) || expires <= now) return null;
        return ("pro".equals(tier) || "elite".equals(tier)) ? tier : null;
    }

    public static String effectiveTier(String paidTier, String compTier) {
        return rank(compTier) > rank(paidTier) ? compTier : paidTier;
    }

    private static int rank(String tier) {
        if ("founder".equals(tier)) return 3;
        if ("elite".equals(tier)) return 2;
        if ("pro".equals(tier)) return 1;
        return 0;
    }
}
