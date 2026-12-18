package rustfall;

import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

final class ControllerCompanion {
    static final int REPLACE = 600;
    static final int DEPLOY = 100;
    static final int DIVE = 16;
    static final int COVER_TICKS = 100;
    static final int SEARCH_STALL = 240;
    static final double SEARCH_STEP = 0.4;
    static final double LOCK_RANGE = 4.0;
    static final double HEALTH = 7.25;
    static final double BLAST = 3.0;
    static final double DAMAGE = 18.0;

    static boolean mayLock(double var0, boolean var2) {
        return var2 && var0 <= 4.0;
    }

    static boolean searchStalled(int var0, int var1) {
        return var0 - var1 >= 240;
    }

    static double searchStep(double var0) {
        return Math.min(0.4, Math.max(0.0, var0));
    }

    static boolean coverActive(int var0, int var1, boolean var2) {
        return var2 && var0 < var1;
    }

    static boolean closeThreat(double var0, double var2, double var4, boolean var6) {
        return var6 && var0 <= Math.min(var2, Math.max(4.0, var4));
    }

    static double damage(double var0) {
        double d0 = Math.max(0.0, var0) / 3.0;
        return 18.0 * Math.max(0.0, 1.0 - d0 * d0);
    }

    static boolean readyToDeploy(int var0, int var1, boolean var2) {
        return var1 > 0 && var0 >= var1 - 100 && !var2;
    }

    static double progress(int var0, int var1) {
        return Math.max(0.0, Math.min(1.0, (var0 - var1) / 16.0));
    }

    static Vector closestPoint(BoundingBox var0, Vector var1) {
        return new Vector(
            Math.max(var0.getMinX(), Math.min(var0.getMaxX(), var1.getX())),
            Math.max(var0.getMinY(), Math.min(var0.getMaxY(), var1.getY())),
            Math.max(var0.getMinZ(), Math.min(var0.getMaxZ(), var1.getZ()))
        );
    }

    private ControllerCompanion() {
    }
}
