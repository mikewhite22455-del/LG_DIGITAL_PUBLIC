import com.example.data.remote.ComplimentaryAccessPolicy;
import java.util.Objects;

public class ComplimentaryAccessPolicyCheck {
    private static void same(Object a, Object b) {
        if (!Objects.equals(a, b)) throw new AssertionError(a + " != " + b);
    }
    public static void main(String[] args) {
        same("elite", ComplimentaryAccessPolicy.eligibleTier("alice", "alice", "elite", 100, 99));
        same(null, ComplimentaryAccessPolicy.eligibleTier("alice", "bob", "elite", 100, 99));
        same(null, ComplimentaryAccessPolicy.eligibleTier("alice", null, "elite", 100, 99));
        same(null, ComplimentaryAccessPolicy.eligibleTier("alice", "alice", "founder", 100, 99));
        same(null, ComplimentaryAccessPolicy.eligibleTier("alice", "alice", "elite", 100, 100));
        same("elite", ComplimentaryAccessPolicy.effectiveTier("starter", "elite"));
        same("founder", ComplimentaryAccessPolicy.effectiveTier("founder", "elite"));
        same("pro", ComplimentaryAccessPolicy.effectiveTier("pro", null));
        System.out.println("8 complimentary access checks passed");
    }
}
