package rustfall;

import java.util.Locale;

final class ReactiveCombat {
    static final double OPENING_MULTIPLIER = 1.75;
    static final int SHARE_COOLDOWN = 100;
    static final int REACTION_DELAY = 5;

    static ReactiveCombat.Mode mode(String var0) {
        try {
            return ReactiveCombat.Mode.valueOf(var0.toUpperCase(Locale.ROOT));
        } catch (Exception exception) {
            return ReactiveCombat.Mode.AUTO;
        }
    }

    static double damage(double var0, boolean var2, boolean var3) {
        return var2 && !var3 ? var0 * 1.75 : var0;
    }

    static boolean active(int var0, int var1) {
        return var0 < var1;
    }

    static boolean share(int var0, int var1) {
        return var0 >= var1;
    }

    static ReactiveCombat.Decision decide(ReactiveCombat.Mode var0, boolean var1, boolean var2, boolean var3, boolean var4) {
        if (var0 == ReactiveCombat.Mode.HOLD) {
            return var3 ? ReactiveCombat.Decision.ENGAGE : ReactiveCombat.Decision.HOLD;
        } else if (var2 || var0 == ReactiveCombat.Mode.COVER) {
            return ReactiveCombat.Decision.COVER;
        } else if (var3) {
            return ReactiveCombat.Decision.ENGAGE;
        } else {
            return !var1 && var4 ? ReactiveCombat.Decision.APPROACH : ReactiveCombat.Decision.COVER;
        }
    }

    private ReactiveCombat() {
    }

    enum Decision {
        ENGAGE,
        APPROACH,
        COVER,
        HOLD;
    }

    enum Mode {
        AUTO,
        ADVANCE,
        RUSH,
        COVER,
        HOLD,
        OFF;
    }
}
