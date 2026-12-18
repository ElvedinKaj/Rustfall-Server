package rustfall;

final class SapperBalance {
    static final int WARNING_TICKS = 20;
    static final int COVER_TICKS = 40;
    static final double BLAST_RADIUS = 4.5;
    static final double SPEED = 2.8;

    static double splash(double var0) {
        double d0 = Math.clamp(var0 / 4.5, 0.0, 1.0);
        return 1.0 - d0 * d0;
    }

    static boolean canStartAim(double var0) {
        return var0 >= 5.0;
    }

    static double impactDamage(double var0, double var2, boolean var4) {
        return var4 ? var0 : (var2 >= 4.5 ? 0.0 : Math.min(6.0, var0) + (var0 - Math.min(6.0, var0)) * splash(var2));
    }

    static double desiredDamage(double var0, double var2) {
        var2 = Math.clamp(var2, 0.0, 20.0);
        return var0 * (1.0 - 0.5 * Math.min(15.0, var2) / 15.0 - 0.045 * Math.max(0.0, var2 - 15.0) / 5.0);
    }

    static double vanillaDamage(double var0, double var2, double var4) {
        return var0 * (1.0 - Math.clamp(var2 - var0 / (2.0 + var4 / 4.0), var2 * 0.2, 20.0) / 25.0);
    }

    static double calibratedRaw(double var0, double var2, double var4) {
        var2 = Math.clamp(var2, 0.0, 30.0);
        var4 = Math.max(0.0, var4);
        double d0 = 0.0;
        double d1 = var0 * 5.0 + 1.0;

        for (int i = 0; i < 32; i++) {
            double d2 = (d0 + d1) / 2.0;
            if (vanillaDamage(d2, var2, var4) < var0) {
                d0 = d2;
            } else {
                d1 = d2;
            }
        }

        return (d0 + d1) / 2.0;
    }

    private SapperBalance() {
    }
}
