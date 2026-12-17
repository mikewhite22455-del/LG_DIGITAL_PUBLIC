import com.example.demo.ReviewTradingSession;
import static com.example.demo.ReviewTradingSession.State.*;

public class ReviewTradingSessionCheck {
    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        int count = 0;
        for (var venue : ReviewTradingSession.Venue.values()) {
            for (var currency : ReviewTradingSession.Currency.values()) {
                var seed = ReviewTradingSession.start(venue, currency);
                check(seed.state == EMPTY && seed.cashMinor == 100000 && seed.units == 0, "isolated synthetic opening balance");
                check(seed.marketPriceMinor() == (currency == ReviewTradingSession.Currency.CAD ? 2000 : 1500), "quote currency");
                var filled = seed.buyMarket();
                check(filled.state == FILLED && filled.units == 1 && filled.cashMinor == seed.cashMinor - seed.marketPriceMinor() - seed.feeMinor(), "fill and fee");
                var open = filled.placeLimit();
                check(open.state == OPEN && open.units == 1 && open.cashMinor + open.reservedMinor == filled.cashMinor, "cash reserved without fill");
                check(open.placeLimit() == open && open.buyMarket() == open, "no duplicate or parallel order while open");
                var cancelled = open.cancelLimit();
                check(cancelled.state == CANCELLED && cancelled.units == 1 && cancelled.cashMinor == filled.cashMinor && cancelled.reservedMinor == 0, "cancellation releases reservation once");
                check(cancelled.cancelLimit() == cancelled, "duplicate cancel noop");
                check(seed.cashMinor == 100000 && seed.units == 0, "session operations cannot mutate an earlier session");
                var drained = seed;
                while (drained.cashMinor >= drained.marketPriceMinor() + drained.feeMinor()) drained = drained.buyMarket();
                check(drained.buyMarket() == drained && drained.cashMinor >= 0, "no overdraft");
                check(ReviewTradingSession.start(venue, currency).cashMinor == 100000, "reset starts new fixture");
                count += 10;
            }
        }
        System.out.println("Passed " + count + " offline checks across six illustrative venue/currency selections.");
    }
}
