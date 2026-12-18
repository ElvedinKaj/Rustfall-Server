package rustfall;

import org.bukkit.configuration.file.FileConfiguration;

final class PlaytestBalance {
    static final String FLAG = "migrations.playtest-0-7-97";

    static void migrate(RustfallCore var0) {
        FileConfiguration fileconfiguration = var0.getConfig();
        if (!fileconfiguration.getBoolean("migrations.playtest-0-7-97", false)) {
            for (String s : new String[]{"slugger", "grove_slugger"}) {
                scale(fileconfiguration, "enemies." + s + ".pace", 1.0, 0.75);
                scale(fileconfiguration, "enemies." + s + ".damage", 12.0, 0.85);
            }

            String s1 = "enemies.prospektor_guard.accuracy";
            fileconfiguration.set(s1, Math.max(0.0, fileconfiguration.getDouble(s1, 60.0) - 3.0));
            scale(fileconfiguration, "enemies.praetorian.rocket-max-damage", 3.0, 1.1);
            scale(fileconfiguration, "enemies.praetorian.rocket-volley-cap", 20.0, 1.1);
            scale(fileconfiguration, "enemies.silo_guardian.damage", 2.5, 1.75);
            fileconfiguration.set("enemies.silo_guardian.guard-summon-cooldown", 25);
            fileconfiguration.set("migrations.playtest-0-7-97", true);
            var0.saveConfig();
        }
    }

    static void scale(FileConfiguration var0, String var1, double var2, double var4) {
        double d0 = var0.getDouble(var1, var2);
        if (!Double.isFinite(d0)) {
            d0 = var2;
        }

        var0.set(var1, Math.round(d0 * var4 * 1000000.0) / 1000000.0);
    }
}
