package rustfall;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;

final class AutoFireVisuals {
    static double spacing(double var0, boolean var2) {
        return var2 ? var0 * 2.5 : var0;
    }

    static double start(double var0, boolean var2) {
        return var2 ? Math.max(1.8, var0) : var0;
    }

    static void emit(World var0, Particle var1, Location var2, int var3, double var4, double var6, double var8, double var10, boolean var12, int var13) {
        if (var12) {
            if (var1 == Particle.SMOKE) {
                int i = Math.floorMod(var13, 5);
                if (i != 0 && i != 2) {
                    return;
                }
            } else if (var1 == Particle.CRIT) {
                var3 = Math.max(1, (int)Math.round(var3 * 0.4));
            }
        }

        var0.spawnParticle(var1, var2, var3, var4, var6, var8, var10);
    }
}
