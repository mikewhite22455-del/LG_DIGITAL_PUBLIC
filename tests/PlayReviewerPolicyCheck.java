import com.example.core.PlayReviewerPolicy;

public class PlayReviewerPolicyCheck {
    private static void expectEnter(boolean want, boolean live, boolean verified, String provider, Object claim) {
        if (PlayReviewerPolicy.canEnter(live, verified, provider, claim) != want) throw new AssertionError();
    }

    private static void expectLiveOrder(boolean want, boolean live, boolean reviewerSession) {
        if (PlayReviewerPolicy.canSubmitLiveOrders(live, reviewerSession) != want) throw new AssertionError();
    }

    public static void main(String[] args) {
        // Dedicated verified Play reviewer can enter Non-Trading Reviewer Mode on both Phase A and Phase B builds.
        expectEnter(true, false, true, "password", true);
        expectEnter(true, true, true, "password", true);
        // Any missing verification, wrong provider, or missing/invalid claim is strictly denied.
        expectEnter(false, false, false, "password", true);
        expectEnter(false, true, false, "password", true);
        expectEnter(false, false, true, "google.com", true);
        expectEnter(false, false, true, null, true);
        expectEnter(false, false, true, "password", "true");
        expectEnter(false, false, true, "password", null);
        expectEnter(false, false, true, "password", false);

        // Live orders are ONLY permitted on a live build when NOT in a reviewer session.
        expectLiveOrder(true, true, false);
        expectLiveOrder(false, true, true);
        expectLiveOrder(false, false, false);
        expectLiveOrder(false, false, true);
        System.out.println("13 reviewer eligibility and non-trading lock checks passed.");
    }
}
