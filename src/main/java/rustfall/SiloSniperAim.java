package rustfall;

final class SiloSniperAim {
    static final int WARNING_TICKS = 20;
    static final int COVER_TICKS = 40;
    static final double POST_RADIUS = 4.0;
    static final double POST_HEIGHT = 1.0;
    static final double HOME_TOLERANCE = 0.9;

    static boolean ready(int var0, int var1) {
        return var0 - var1 >= 20;
    }

    static boolean withinPost(double var0, double var2, double var4) {
        return var0 * var0 + var4 * var4 <= 16.0 && Math.abs(var2) <= 1.0;
    }

    static boolean atPost(double var0) {
        return var0 <= 0.81;
    }

    static boolean showAim(boolean var0, boolean var1, boolean var2) {
        return !var0 && var1 && var2;
    }

    private SiloSniperAim() {
    }
}
