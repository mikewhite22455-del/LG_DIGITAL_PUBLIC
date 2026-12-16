package com.example.core;

/** Product access only. Never use this as permission to submit live orders. */
public final class PlayReviewerPolicy {
    private PlayReviewerPolicy() {}

    public static boolean canEnter(boolean liveBuild, boolean verifiedEmail, String provider, Object claim) {
        return !liveBuild && verifiedEmail && "password".equals(provider) && Boolean.TRUE.equals(claim);
    }
}
