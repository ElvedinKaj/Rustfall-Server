package rustfall;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class M249Cadence {
    static boolean m249(Arsenal.Gun var0) {
        return "m249".equals(var0.id());
    }

    static int interval(int var0, Arsenal.Gun var1, Arsenal.State var2) {
        if (!m249(var1)) {
            return var0;
        }

        int i = var2.m249Clock & 1;
        var2.m249Clock ^= 1;
        return i == 0 ? 1 : 2;
    }

    static double shotsPerSecond(double var0, Arsenal.Gun var2) {
        return m249(var2) ? 13.333333333333334 : var0;
    }

    static void pulse(Arsenal.Gun var0, Arsenal.State var1, long var2) {
        if (m249(var0)) {
            long i = var2 - var1.lastRight;
            if (i >= 1L && i <= 5L && var1.finish == 0L) {
                var1.m249Clock |= 2;
            } else if (i > 5L || var1.finish != 0L) {
                var1.m249Clock &= 1;
            }
        }
    }

    static void repeat(Arsenal var0, Player var1, ItemStack var2, Arsenal.Gun var3, Arsenal.State var4, long var5) {
        if (m249(var3) && (var4.m249Clock & 2) != 0) {
            long i = var5 - var4.lastRight;
            if (i >= 0L && i < 5L && var4.finish == 0L && var0.rounds(var2, var3) > 0) {
                if (var5 >= var4.next) {
                    var0.fire(var1, var2, var3, var4);
                }
            } else {
                var4.m249Clock &= 1;
            }
        }
    }
}
