package rustfall;

final class GuardianPhaseHealth {
    static final double NATIVE_CAP = 1000.0;

    static GuardianPhaseHealth.Pool split(double var0, double var2) {
        double d0 = Math.min(var0, var2);
        return new GuardianPhaseHealth.Pool(d0, Math.max(0.0, var0 - d0));
    }

    static boolean intercept(double var0, double var2, double var4) {
        return var4 >= var0 && var0 + var2 > var4;
    }

    static GuardianPhaseHealth.Pool afterHit(double var0, double var2, double var4, double var6) {
        return split(Math.max(0.0, var0 + var2 - var4), var6);
    }

    static int shotDelay(double var0, int var2) {
        if (Math.abs(var0 - 13.333333333333334) < 0.001) {
            return var2 % 3 == 0 ? 14 : 13;
        } else {
            return Math.max(2, (int)Math.round(var0));
        }
    }

    record Pool(double nativeHealth, double reserve) {
    }
}
