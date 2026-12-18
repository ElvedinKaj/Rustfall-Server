package rustfall;

import java.util.UUID;

/** Server-free checks shared by Maven CI and the local Paper build. */
public final class GameplayChecks {
    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var pool = GuardianPhaseHealth.split(2000, 1000);
        check(pool.nativeHealth() == 1000 && pool.reserve() == 1000, "Guardian reserve");
        check(GuardianPhaseHealth.intercept(1000, 1000, 1100), "Guardian phase protection");
        var after = GuardianPhaseHealth.afterHit(1000, 1000, 1100, 1000);
        check(after.nativeHealth() == 900 && after.reserve() == 0, "Guardian carry-over");
        check(!GuardianPhaseHealth.intercept(900, 0, 900), "Finishing hit");

        var budget = new PraetorianVolleyBudget();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        check(budget.take(first, 12, 20) == 12, "First rocket");
        check(budget.take(first, 12, 20) == 8, "Per-target cap");
        check(budget.take(first, 1, 20) == 0, "Cap exhausted");
        check(budget.take(second, 5, 20) == 5, "Independent second target");
        budget.reset();
        check(budget.take(first, 12, 20) == 12, "Next volley");

        check(PvpGrace.secondsAt(0, 900, 0) == 900, "Grace start");
        check(PvpGrace.secondsAt(0, 900, 899_999_999_999L) == 1, "Last partial second");
        check(PvpGrace.secondsAt(0, 900, 900_000_000_000L) == 0, "Grace expiry");
        check(PvpGrace.secondsAt(0, 0, 0) == 0, "Disabled grace");
        System.out.println("Gameplay checks passed");
    }
}
