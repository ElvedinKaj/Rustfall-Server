package rustfall;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class RifleCadence {
    private static boolean boosted(Arsenal.Gun var0) {
        if (var0.auto()) {
            switch (var0.id()) {
                case "akm":
                case "m4a1":
                case "g36":
                case "famas":
                case "scar17":
                    return true;
            }
        }

        return false;
    }

    static int interval(int var0, Arsenal.Gun var1, Arsenal.State var2) {
        if (!boosted(var1)) {
            return M249Cadence.interval(var0, var1, var2);
        }

        int i = var0 * 5 + var2.riflePhase;
        var2.riflePhase = i % 7;
        return Math.max(1, i / 7);
    }

    static double shotsPerSecond(double var0, Arsenal.Gun var2) {
        return boosted(var2) ? var0 * 7.0 / 5.0 : M249Cadence.shotsPerSecond(var0, var2);
    }

    static void reset(Arsenal.State var0) {
        var0.riflePhase = 3;
        var0.rifleHeld = false;
    }

    static void pulse(Arsenal.Gun var0, Arsenal.State var1, long var2) {
        if (!boosted(var0)) {
            M249Cadence.pulse(var0, var1, var2);
        } else {
            long i = var2 - var1.lastRight;
            if (var1.finish != 0L || i < 0L || i > 5L) {
                var1.rifleHeld = false;
            } else if (i > 0L) {
                var1.rifleHeld = true;
            }
        }
    }

    static void repeat(Arsenal var0, Player var1, ItemStack var2, Arsenal.Gun var3, Arsenal.State var4, long var5) {
        if (!boosted(var3)) {
            M249Cadence.repeat(var0, var1, var2, var3, var4, var5);
        } else if (var4.rifleHeld) {
            long i = var5 - var4.lastRight;
            if (i < 0L || i >= 5L || var4.finish != 0L) {
                var4.rifleHeld = false;
            } else if (var5 >= var4.next) {
                if (var0.rounds(var2, var3) <= 0) {
                    var4.rifleHeld = false;
                } else {
                    var0.fire(var1, var2, var3, var4);
                }
            }
        }
    }
}
