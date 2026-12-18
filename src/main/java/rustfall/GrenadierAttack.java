package rustfall;

final class GrenadierAttack {
    static final int COOLDOWN = 300;
    static final int WARNING = 20;
    static final double RANGE = 20.0;
    static final double MIN_RANGE = 5.0;
    static final double BLAST = 3.0;
    static final double DAMAGE = 12.0;
    static final double ARC_HEIGHT = 0.45;
    static final double GAME_STEP = 7.0;

    static boolean eligible(int var0, int var1, boolean var2, double var3, boolean var5) {
        return var0 >= var1 && var2 && !var5 && var3 >= 5.0 && var3 <= 20.0;
    }

    static int flightTicks(double var0) {
        return Math.max(1, (int)Math.ceil(Math.min(20.0, Math.max(0.0, var0)) / 7.0));
    }

    static double arc(double var0) {
        double d0 = Math.max(0.0, Math.min(1.0, var0));
        return 1.8 * d0 * (1.0 - d0);
    }

    static double damage(double var0) {
        return 12.0 * Math.max(0.0, 1.0 - var0 / 3.0);
    }

    private GrenadierAttack() {
    }
}
