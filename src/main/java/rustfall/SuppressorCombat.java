package rustfall;

final class SuppressorCombat {
    static final double MELEE_RANGE = 3.5;
    static final double MELEE_DAMAGE = 4.0;
    static final double POST_RADIUS = 6.0;
    static final int COOLDOWN = 60;
    static final int RETALIATE_TICKS = 100;
    static final int RETURN_DELAY = 40;
    static final double RETALIATE_RANGE = 768.0;
    static final double CLOSE_THREAT_RANGE = 6.0;

    static boolean retaliate(double var0, double var2, int var4, int var5) {
        return var0 > var2 && var0 <= 768.0 && var4 < var5;
    }

    static double accuracyFactor(double var0, double var2) {
        return Math.max(0.25, Math.min(1.0, var2 / Math.max(0.01, var0)));
    }

    static boolean atPost(double var0) {
        return var0 <= 1.0;
    }

    static boolean shouldReturn(double var0, boolean var2, int var3, int var4) {
        return !atPost(var0) && !var2 && var3 >= var4;
    }

    static boolean withinPost(double var0, double var2, double var4) {
        return Math.abs(var2) <= 1.5 && var0 * var0 + var4 * var4 <= 36.0;
    }

    static boolean canMelee(double var0, boolean var2, int var3, int var4) {
        return var2 && var0 <= 3.5 && var3 >= var4;
    }

    static boolean canFire(double var0, double var2, boolean var4, int var5, int var6, int var7, int var8) {
        return var4 && var0 <= var2 && var5 > 0 && var6 == 0 && var7 >= var8;
    }

    private SuppressorCombat() {
    }
}
