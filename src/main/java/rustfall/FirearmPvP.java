package rustfall;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

final class FirearmPvP {
    private static final String ROOT = "firearm-pvp.";

    static double factor(FileConfiguration var0, String var1, double var2) {
        double d0 = switch (var1) {
            case "glock17" -> 0.42;
            case "akm" -> 0.352;
            case "m4a1" -> 0.425;
            case "g36" -> 0.466;
            case "famas" -> 0.54;
            case "scar17" -> 0.51;
            case "m249" -> 0.4;
            case "m1a" -> 0.675;
            case "svd" -> 0.69;
            case "m1014" -> 0.5;
            case "rpg7" -> 1.0;
            default -> -1.0;
        };
        if (d0 < 0.0) {
            return -1.0;
        }

        double d3 = var0.getDouble("firearm-pvp.multipliers." + var1, d0);
        if (!Double.isFinite(d3) || d3 < 0.0) {
            d3 = d0;
        }

        if (!(var2 <= 15.0) && Double.isFinite(var2) && !var1.equals("rpg7")) {
            double d1 = var0.getDouble("firearm-pvp.heavy-armor-multiplier", 1.44);
            if (!Double.isFinite(d1) || d1 < 1.0) {
                d1 = 1.0;
            }

            double d2 = Math.min(1.0, (var2 - 15.0) / 5.0);
            return d3 / (1.0 - d2 * (1.0 - 1.0 / d1));
        } else {
            return d3;
        }
    }

    static void apply(LivingEntity var0, double var1, Player var3, Arsenal.Gun var4, RustfallCore var5) {
        if (!(var0 instanceof Player player && player != var3 && var4 != null && !player.hasMetadata("NPC") && !var3.hasMetadata("NPC"))) {
            var0.damage(var1, var3);
        } else if (!PvpGrace.blocks(var5, var3, player)) {
            AttributeInstance attributeinstance = player.getAttribute(Attribute.ARMOR);
            double d0 = factor(var5.getConfig(), var4.id(), attributeinstance == null ? 0.0 : attributeinstance.getValue());
            if (d0 < 0.0) {
                var0.damage(var1, var3);
            } else if (d0 != 0.0) {
                double d1 = var1 * d0;
                if (Double.isFinite(d1) && !(d1 > Float.MAX_VALUE)) {
                    if (var4.id().equals("rpg7")) {
                        var0.damage(d1, var3);
                    } else {
                        int i = player.getNoDamageTicks();
                        double d2 = player.getLastDamage();

                        try {
                            player.setNoDamageTicks(0);
                            player.damage(d1, var3);
                        } finally {
                            player.setLastDamage(d2);
                            player.setNoDamageTicks(i);
                        }
                    }
                }
            }
        }
    }
}
