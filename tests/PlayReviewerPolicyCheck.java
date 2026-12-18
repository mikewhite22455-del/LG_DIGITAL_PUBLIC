import com.example.core.PlayReviewerPolicy;

public class PlayReviewerPolicyCheck {
    private static void expect(boolean want, boolean live, boolean verified, String provider, Object claim) {
        if (PlayReviewerPolicy.canEnter(live, verified, provider, claim) != want) throw new AssertionError();
    }

    public static void main(String[] args) {
        expect(true, false, true, "password", true);
        expect(false, true, true, "password", true);
        expect(false, false, false, "password", true);
        expect(false, false, true, "google.com", true);
        expect(false, false, true, null, true);
        expect(false, false, true, "password", "true");
        expect(false, false, true, "password", null);
        expect(false, false, true, "password", false);
        System.out.println("8 reviewer eligibility checks passed.");
    }
}
