package rustfall;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

final class SapperPlaytest101 {
    static final String FLAG = "migrations.sapper-0-7-101";
    private static final String HEALTH = "enemies.sapper.health";
    private static final String RELOAD = "enemies.sapper.reload";

    static void migrate(RustfallCore var0) {
        FileConfiguration fileconfiguration = var0.getConfig();
        if (!fileconfiguration.getBoolean("migrations.sapper-0-7-101", false)) {
            apply(fileconfiguration);
            fileconfiguration.set("migrations.sapper-0-7-101", true);
            var0.saveConfig();
        }
    }

    static void restore(ConfigurationSection var0, String var1) {
        if ("sapper".equals(var1)) {
            apply(var0);
        }
    }

    private static void apply(ConfigurationSection var0) {
        double d0 = var0.getDouble("enemies.sapper.health", 218.75);
        double d1 = var0.getDouble("enemies.sapper.reload", 160.0);
        if (!Double.isFinite(d0)) {
            d0 = 218.75;
        }

        if (!Double.isFinite(d1)) {
            d1 = 160.0;
        }

        var0.set("enemies.sapper.health", d0 + 50.0);
        var0.set("enemies.sapper.reload", (int)Math.max(1L, Math.min(2147483647L, Math.round(d1 * 0.75))));
    }
}
