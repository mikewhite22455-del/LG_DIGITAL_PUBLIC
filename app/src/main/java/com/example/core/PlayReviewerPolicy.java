package com.example.core;

/**
 * Product review access policy.
 *
 * Allows dedicated verified Google Play reviewer accounts to enter the app in
 * Non-Trading Reviewer Mode (including on Phase B live-enabled builds), while
 * unconditionally prohibiting live exchange order submission during any reviewer session.
 */
public final class PlayReviewerPolicy {
    private PlayReviewerPolicy() {}

    public static boolean canEnter(boolean liveBuild, boolean verifiedEmail, String provider, Object claim) {
        return verifiedEmail && "password".equals(provider) && Boolean.TRUE.equals(claim);
    }

    public static boolean canSubmitLiveOrders(boolean liveBuild, boolean reviewerSession) {
        return liveBuild && !reviewerSession;
    }
}
