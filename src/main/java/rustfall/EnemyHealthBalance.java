package rustfall;

import java.util.Collection;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;

final class EnemyHealthBalance {
    static final double REGULAR = 1.25;
    static final double BOSS = 1.35;
    static final String REVISION = "enemy-health-balance-revision";

    static String path(String var0) {
        return var0.equals("prospektor") ? "prospektor" : "enemies." + var0;
    }

    static double scale(double var0, boolean var2) {
        return Math.round(var0 * (var2 ? 1.35 : 1.25) * 100.0) / 100.0;
    }

    static void migrate(ConfigurationSection var0, Collection<String> var1) {
        if (var0.getInt("enemy-health-balance-revision", 0) < 1) {
            Set set = Objectives.healthBarBossIds(var0);

            for (String s : var1) {
                String s1 = path(s);
                var0.set(s1 + ".health", scale(var0.getDouble(s1 + ".health", 350.0), set.contains(s)));
            }

            String s2 = path("silo_guardian") + ".phase-two-health";
            if (var1.contains("silo_guardian")) {
                var0.set(s2, scale(var0.getDouble(s2, 2000.0), true));
            }

            var0.set("enemy-health-balance-revision", 1);
        }
    }

    static void restoreDefault(ConfigurationSection var0, String var1) {
        String s = path(var1);
        SoldierDefaults.apply(var0, s);
        double d0 = Set.of("prospektor", "grove_warden").contains(var1) ? 700.0 : var0.getDouble(s + ".health", 350.0);
        var0.set(s + ".health", scale(d0, Objectives.healthBarBossIds(var0).contains(var1)));
        SapperPlaytest101.restore(var0, var1);
    }

    private EnemyHealthBalance() {
    }
}
