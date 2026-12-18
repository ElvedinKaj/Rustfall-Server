package rustfall;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;

final class SoldierDefaults {
    static final Map<String, Number> COMBAT = Map.ofEntries(
        Map.entry("health", 350),
        Map.entry("damage", 10),
        Map.entry("radius", 16),
        Map.entry("range", 22),
        Map.entry("interval", 14),
        Map.entry("magazine", 6),
        Map.entry("reload", 30),
        Map.entry("retreat", 6),
        Map.entry("preferred", 10),
        Map.entry("rollcooldown", 140),
        Map.entry("rolls", 1),
        Map.entry("pace", 1.0),
        Map.entry("accuracy", 70),
        Map.entry("knockback", 0.35)
    );
    static final Map<String, Number> GUARD = Map.ofEntries(
        Map.entry("health", 400),
        Map.entry("damage", 2),
        Map.entry("radius", 16),
        Map.entry("range", 22),
        Map.entry("interval", 6),
        Map.entry("magazine", 24),
        Map.entry("reload", 80),
        Map.entry("retreat", 7),
        Map.entry("preferred", 11),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 1),
        Map.entry("pace", 0.95),
        Map.entry("accuracy", 60),
        Map.entry("knockback", 0.3)
    );
    static final Map<String, Number> SLUGGER = Map.ofEntries(
        Map.entry("health", 85),
        Map.entry("damage", 12),
        Map.entry("radius", 22),
        Map.entry("range", 7),
        Map.entry("interval", 20),
        Map.entry("magazine", 5),
        Map.entry("reload", 100),
        Map.entry("retreat", 3),
        Map.entry("preferred", 4),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 0),
        Map.entry("pace", 1.3),
        Map.entry("accuracy", 80),
        Map.entry("knockback", 0.45)
    );
    static final Map<String, Number> SNIPER = Map.ofEntries(
        Map.entry("damage", 12),
        Map.entry("radius", 30),
        Map.entry("range", 48),
        Map.entry("interval", 30),
        Map.entry("magazine", 5),
        Map.entry("reload", 80),
        Map.entry("retreat", 8),
        Map.entry("preferred", 16),
        Map.entry("accuracy", 85)
    );
    static final Map<String, Number> SAPPER = Map.ofEntries(
        Map.entry("health", 175),
        Map.entry("damage", 22),
        Map.entry("radius", 40),
        Map.entry("range", 48),
        Map.entry("interval", 20),
        Map.entry("magazine", 1),
        Map.entry("reload", 160),
        Map.entry("retreat", 18),
        Map.entry("preferred", 25),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 0),
        Map.entry("pace", 1.3),
        Map.entry("accuracy", 100),
        Map.entry("knockback", 0.65)
    );
    static final Map<String, Number> GRENADIER = Map.ofEntries(
        Map.entry("health", 240),
        Map.entry("damage", 2.5),
        Map.entry("radius", 25),
        Map.entry("range", 25),
        Map.entry("interval", 4),
        Map.entry("magazine", 25),
        Map.entry("reload", 80),
        Map.entry("retreat", 7),
        Map.entry("preferred", 16),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 1),
        Map.entry("pace", 0.85),
        Map.entry("accuracy", 75),
        Map.entry("knockback", 0.15)
    );
    static final Map<String, Number> CONTROLLER = Map.ofEntries(
        Map.entry("health", 315),
        Map.entry("damage", 7),
        Map.entry("radius", 25),
        Map.entry("range", 25),
        Map.entry("interval", 12),
        Map.entry("magazine", 12),
        Map.entry("reload", 90),
        Map.entry("retreat", 6),
        Map.entry("preferred", 14),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 0),
        Map.entry("pace", 0.95),
        Map.entry("accuracy", 70),
        Map.entry("knockback", 0.25)
    );
    static final Map<String, Number> SILO_SNIPER = Map.ofEntries(
        Map.entry("health", 250),
        Map.entry("damage", 12),
        Map.entry("radius", 45),
        Map.entry("range", 45),
        Map.entry("interval", 60),
        Map.entry("magazine", 5),
        Map.entry("reload", 100),
        Map.entry("retreat", 10),
        Map.entry("preferred", 20),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 0),
        Map.entry("pace", 0.85),
        Map.entry("accuracy", 85),
        Map.entry("knockback", 0.15)
    );
    static final Map<String, Number> SUPPRESSOR = Map.ofEntries(
        Map.entry("health", 250),
        Map.entry("damage", 2.5),
        Map.entry("radius", 40),
        Map.entry("range", 40),
        Map.entry("interval", 3),
        Map.entry("magazine", 150),
        Map.entry("reload", 200),
        Map.entry("retreat", 3.5),
        Map.entry("preferred", 7),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 0),
        Map.entry("pace", 0.85),
        Map.entry("accuracy", 65),
        Map.entry("knockback", 0.08)
    );
    static final Map<String, Number> PRAETORIAN = Map.ofEntries(
        Map.entry("health", 200),
        Map.entry("damage", 1),
        Map.entry("radius", 32),
        Map.entry("range", 26),
        Map.entry("interval", 3),
        Map.entry("magazine", 100),
        Map.entry("reload", 160),
        Map.entry("retreat", 5),
        Map.entry("preferred", 13),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 0),
        Map.entry("pace", 0.92),
        Map.entry("accuracy", 45),
        Map.entry("knockback", 0.1)
    );
    static final Map<String, Number> SILO_GUARDIAN = Map.ofEntries(
        Map.entry("health", 800),
        Map.entry("damage", 2.5),
        Map.entry("radius", 30),
        Map.entry("range", 30),
        Map.entry("interval", 13.333333333333334),
        Map.entry("magazine", 999),
        Map.entry("reload", 40),
        Map.entry("retreat", 7),
        Map.entry("preferred", 16),
        Map.entry("rollcooldown", 160),
        Map.entry("rolls", 0),
        Map.entry("pace", 0.92),
        Map.entry("accuracy", 78),
        Map.entry("knockback", 0.08)
    );
    private static final Map<String, Number> WATCHER_074 = Map.of("damage", 10, "interval", 40, "retreat", 12, "preferred", 20);

    static void upgradeWatcher(ConfigurationSection var0, String var1) {
        String s = var1 + ".balance-revision";
        if (var0.getInt(s, 0) < 1) {
            WATCHER_074.forEach((var2x, var3) -> {
                String s1 = var1 + "." + var2x;
                if (var0.contains(s1) && var0.getDouble(s1) == var3.doubleValue()) {
                    var0.set(s1, SNIPER.get(var2x));
                }
            });
        }

        if (var0.getInt(s, 0) < 2) {
            if (var0.getDouble(var1 + ".radius") == 40.0) {
                var0.set(var1 + ".radius", 30);
            }

            if (var0.getDouble(var1 + ".reload") == 100.0) {
                var0.set(var1 + ".reload", 80);
            }

            var0.set(s, 2);
        }
    }

    static Map<String, Number> profile(String var0) {
        if (var0.equals(EnemyDefinition.SAPPER.path())) {
            return SAPPER;
        }

        if (var0.equals(EnemyDefinition.GRENADIER.path())) {
            return GRENADIER;
        }

        if (var0.equals(EnemyDefinition.CONTROLLER.path())) {
            return CONTROLLER;
        }

        if (var0.equals(EnemyDefinition.SILO_SNIPER.path())) {
            return SILO_SNIPER;
        }

        if (var0.equals(EnemyDefinition.SUPPRESSOR.path())) {
            return SUPPRESSOR;
        }

        if (var0.equals(EnemyDefinition.PRAETORIAN.path())) {
            return PRAETORIAN;
        }

        if (var0.equals(EnemyDefinition.SILO_GUARDIAN.path())) {
            return SILO_GUARDIAN;
        }

        if (var0.equals(EnemyDefinition.GROVE_WATCHER.path())) {
            HashMap hashmap1 = new HashMap<>(GUARD);
            hashmap1.putAll(SNIPER);
            return hashmap1;
        }

        if (var0.equals("enemies.slugger") || var0.equals(EnemyDefinition.GROVE_SLUGGER.path())) {
            return SLUGGER;
        }

        if (!var0.equals("enemies.rookie_rifleman") && !var0.equals(EnemyDefinition.GROVE_RIFLEMAN.path())) {
            return var0.equals("enemies.prospektor_guard") ? GUARD : COMBAT;
        }

        HashMap hashmap = new HashMap<>(GUARD);
        hashmap.put("health", 85);
        hashmap.put("accuracy", 35);
        hashmap.put("rolls", 0);
        return hashmap;
    }

    static void fillNew(ConfigurationSection var0, EnemyDefinition var1) {
        String s = var1.path();
        if (!var0.contains(s + ".display-name")) {
            var0.set(s + ".display-name", var1.displayName());
        }

        if (!var0.contains(s + ".model-id")) {
            var0.set(s + ".model-id", var1.modelId());
        }

        if (var1 == EnemyDefinition.ROOKIE) {
            for (String s1 : GUARD.keySet()) {
                if (!Set.of("health", "accuracy", "rolls").contains(s1) && !var0.contains(s + "." + s1)) {
                    Object object = var0.get("enemies.prospektor_guard." + s1);
                    if (object != null) {
                        var0.set(s + "." + s1, object);
                    }
                }
            }
        }

        if (var1 == EnemyDefinition.ROOKIE && !var0.contains(s + ".accuracy")) {
            var0.set(s + ".accuracy", Math.max(0.0, var0.getDouble("enemies.prospektor_guard.accuracy", 60.0) - 25.0));
        }

        if (var1 == EnemyDefinition.ROOKIE && !var0.contains(s + ".damage-mode")) {
            var0.set(s + ".damage-mode", var0.getString("enemies.prospektor_guard.damage-mode", "projectile"));
        }

        if (var1 == EnemyDefinition.GROVE_WARDEN || var1 == EnemyDefinition.GROVE_WATCHER) {
            boolean flag = var1 == EnemyDefinition.GROVE_WATCHER;
            String s4 = flag ? EnemyDefinition.PROSPEKTOR_GUARD.path() : EnemyDefinition.PROSPEKTOR.path();
            var hashset1 = new HashSet<>((flag ? GUARD : COMBAT).keySet());
            hashset1.addAll(List.of("pursuit", "pursuit-radius", "target-memory", "path-interval", "damage-mode", "custom-model"));

            for (String s2 : hashset1) {
                if (!var0.contains(s + "." + s2)) {
                    Object object1 = flag && SNIPER.containsKey(s2) ? SNIPER.get(s2) : var0.get(s4 + "." + s2);
                    if (object1 != null) {
                        var0.set(s + "." + s2, object1);
                    }
                }
            }
        }

        if (var1 == EnemyDefinition.GROVE_RIFLEMAN || var1 == EnemyDefinition.GROVE_SLUGGER) {
            String s3 = (var1 == EnemyDefinition.GROVE_SLUGGER ? EnemyDefinition.SLUGGER : EnemyDefinition.ROOKIE).path();
            var hashset = new HashSet<>(profile(s).keySet());
            hashset.addAll(List.of("pursuit", "pursuit-radius", "target-memory", "path-interval", "damage-mode", "custom-model"));

            for (String s6 : hashset) {
                if (!var0.contains(s + "." + s6)) {
                    Object object2 = var0.get(s3 + "." + s6);
                    if (object2 != null) {
                        var0.set(s + "." + s6, object2);
                    }
                }
            }
        }

        if (var1 == EnemyDefinition.GROVE_WATCHER) {
            upgradeWatcher(var0, s);
        }

        if (var1 == EnemyDefinition.PRAETORIAN) {
            if (var0.getInt(s + ".praetorian-balance-revision", 0) < 1) {
                for (String s5 : List.of("health", "damage", "interval", "accuracy", "magazine", "reload")) {
                    var0.set(s + "." + s5, PRAETORIAN.get(s5));
                }

                var0.set(s + ".rocket-count", 6);
                var0.set(s + ".rocket-max-damage", 3.0);
                var0.set(s + ".rocket-cooldown", 25);
                var0.set(s + ".rocket-blast-radius", 3.5);
                var0.set(s + ".rocket-volley-cap", 20.0);
                var0.set(s + ".praetorian-balance-revision", 1);
            }

            if (var0.getInt(s + ".rocket-cap-revision", 0) < 1) {
                var0.set(s + ".rocket-volley-cap", 20.0);
                var0.set(s + ".rocket-cap-revision", 1);
            }

            if (!var0.contains(s + ".rocket-cooldown")) {
                var0.set(s + ".rocket-cooldown", 25);
            }

            if (!var0.contains(s + ".rocket-count")) {
                var0.set(s + ".rocket-count", 6);
            }

            if (!var0.contains(s + ".rocket-speed")) {
                var0.set(s + ".rocket-speed", 1.35);
            }

            if (!var0.contains(s + ".rocket-blast-radius")) {
                var0.set(s + ".rocket-blast-radius", 3.5);
            }

            if (!var0.contains(s + ".rocket-full-damage-radius")) {
                var0.set(s + ".rocket-full-damage-radius", 2.0);
            }

            if (!var0.contains(s + ".rocket-max-damage")) {
                var0.set(s + ".rocket-max-damage", 3.0);
            }

            if (!var0.contains(s + ".rocket-volley-cap")) {
                var0.set(s + ".rocket-volley-cap", 20.0);
            }

            if (!var0.contains(s + ".kick-cooldown")) {
                var0.set(s + ".kick-cooldown", 2);
            }
        }

        if (var1 == EnemyDefinition.SILO_GUARDIAN) {
            if (var0.getInt(s + ".fire-rate-revision", 0) < 1) {
                var0.set(s + ".interval", 13.333333333333334);
                var0.set(s + ".fire-rate-revision", 1);
            }

            if (!var0.contains(s + ".phase-two-health")) {
                var0.set(s + ".phase-two-health", 2000);
            }

            if (!var0.contains(s + ".phase-two-damage-multiplier")) {
                var0.set(s + ".phase-two-damage-multiplier", 1.5);
            }

            if (!var0.contains(s + ".guard-summon-cooldown")) {
                var0.set(s + ".guard-summon-cooldown", 45);
            }

            if (!var0.contains(s + ".guard-summon-count")) {
                var0.set(s + ".guard-summon-count", 2);
            }

            if (!var0.contains(s + ".grenade-cooldown")) {
                var0.set(s + ".grenade-cooldown", 10);
            }

            if (!var0.contains(s + ".grenade-count")) {
                var0.set(s + ".grenade-count", 3);
            }

            if (!var0.contains(s + ".grenade-fuse")) {
                var0.set(s + ".grenade-fuse", 2);
            }

            if (!var0.contains(s + ".support-ids")) {
                var0.set(s + ".support-ids", List.of("praetorian"));
            }

            if (!var0.contains(s + ".pursuit")) {
                var0.set(s + ".pursuit", false);
            }

            if (!var0.contains(s + ".pursuit-radius")) {
                var0.set(s + ".pursuit-radius", 30);
            }
        }

        if (var1 == EnemyDefinition.SAPPER && var0.getInt(s + ".balance-revision", 0) < 1) {
            var0.set(s + ".reload", 160);
            if (var0.getDouble(s + ".damage") == 28.0) {
                var0.set(s + ".damage", 22);
            }

            var0.set(s + ".balance-revision", 1);
        }

        if (var1 == EnemyDefinition.GRENADIER && var0.getInt(s + ".balance-revision", 0) < 1) {
            Map.of("interval", 2, "pace", 1.0, "knockback", 0.3).forEach((var2x, var3) -> {
                String s7 = s + "." + var2x;
                if (var0.contains(s7) && var0.getDouble(s7) == var3.doubleValue()) {
                    var0.set(s7, GRENADIER.get(var2x));
                }
            });
            var0.set(s + ".balance-revision", 1);
        }

        if (Set.of(EnemyDefinition.PRAETORIAN, EnemyDefinition.SAPPER, EnemyDefinition.GRENADIER, EnemyDefinition.CONTROLLER, EnemyDefinition.SILO_SNIPER)
                .contains(var1)
            && var0.getInt(s + ".final-health-revision", 0) < 1) {
            var0.set(s + ".health", profile(s).get("health"));
            var0.set(s + ".final-health-revision", 1);
            if (var1 == EnemyDefinition.SILO_SNIPER) {
                var0.set(s + ".pursuit", false);
            }
        }

        if (Set.of(EnemyDefinition.GROVE_WARDEN, EnemyDefinition.SILO_GUARDIAN).contains(var1) && var0.getInt(s + ".boss-health-revision", 0) < 1) {
            var0.set(s + ".health", var1 == EnemyDefinition.GROVE_WARDEN ? 700 : profile(s).get("health"));
            var0.set(s + ".boss-health-revision", 1);
        }

        if (var1 == EnemyDefinition.GRENADIER && var0.getInt(s + ".grenadier-health-revision", 0) < 1) {
            var0.set(s + ".health", 240);
            var0.set(s + ".grenadier-health-revision", 1);
        }

        if (var1 == EnemyDefinition.PRAETORIAN && var0.getInt(s + ".cadence-revision", 0) < 1) {
            var0.set(s + ".interval", 3);
            var0.set(s + ".cadence-revision", 1);
        }

        if (var1 == EnemyDefinition.PRAETORIAN && var0.getInt(s + ".accuracy-revision", 0) < 1) {
            var0.set(s + ".accuracy", 45);
            var0.set(s + ".accuracy-revision", 1);
        }

        if (var1 == EnemyDefinition.SILO_GUARDIAN && var0.getInt(s + ".phase-health-revision", 0) < 1) {
            var0.set(s + ".health", 800);
            var0.set(s + ".phase-two-health", 2000);
            var0.set(s + ".phase-health-revision", 1);
        }

        fillMissing(var0, s);
        if (var1 == EnemyDefinition.SUPPRESSOR) {
            var0.set(s + ".pursuit", false);
        }
    }

    private SoldierDefaults() {
    }

    static void apply(ConfigurationSection var0, String var1) {
        profile(var1).forEach((var2, var3) -> var0.set(var1 + "." + var2, var3));
        var0.set(var1 + ".damage-mode", "projectile");
        var0.set(var1 + ".reaction", "auto");
        var0.set(var1 + ".reactionrange", 80);
        var0.set(var1 + ".alertradius", 15);
        var0.set(var1 + ".alertduration", 20);
        if (var1.equals(EnemyDefinition.SILO_SNIPER.path()) || var1.equals(EnemyDefinition.SUPPRESSOR.path())) {
            var0.set(var1 + ".pursuit", false);
        }
    }

    static void fillMissing(ConfigurationSection var0, String var1) {
        profile(var1).forEach((var2, var3) -> {
            if (!var0.contains(var1 + "." + var2)) {
                var0.set(var1 + "." + var2, var3);
            }
        });
        if (!var0.contains(var1 + ".pursuit")) {
            var0.set(var1 + ".pursuit", true);
        }

        if (!var0.contains(var1 + ".pursuit-radius")) {
            var0.set(var1 + ".pursuit-radius", 48);
        }

        if (!var0.contains(var1 + ".target-memory")) {
            var0.set(var1 + ".target-memory", 15);
        }

        if (!var0.contains(var1 + ".path-interval")) {
            var0.set(var1 + ".path-interval", 20);
        }

        if (!var0.contains(var1 + ".reaction")) {
            var0.set(var1 + ".reaction", "auto");
        }

        if (!var0.contains(var1 + ".reactionrange")) {
            var0.set(var1 + ".reactionrange", 80);
        }

        if (!var0.contains(var1 + ".alertradius")) {
            var0.set(var1 + ".alertradius", 15);
        }

        if (!var0.contains(var1 + ".alertduration")) {
            var0.set(var1 + ".alertduration", 20);
        }

        if (!var0.contains(var1 + ".damage-mode")) {
            var0.set(var1 + ".damage-mode", "projectile");
        }

        if (!var0.contains(var1 + ".custom-model")) {
            var0.set(var1 + ".custom-model", true);
        }

        if (!var0.contains(var1 + ".completed")) {
            var0.set(var1 + ".completed", false);
        }

        if (var1.equals(EnemyDefinition.PROSPEKTOR.path()) && var0.getInt(var1 + ".boss-health-revision", 0) < 1) {
            var0.set(var1 + ".health", 700);
            var0.set(var1 + ".boss-health-revision", 1);
        }

        if (var1.equals(EnemyDefinition.PRAETORIAN.path())) {
            if (!var0.contains(var1 + ".rocket-cooldown")) {
                var0.set(var1 + ".rocket-cooldown", 25);
            }

            if (!var0.contains(var1 + ".rocket-count")) {
                var0.set(var1 + ".rocket-count", 6);
            }

            if (!var0.contains(var1 + ".rocket-speed")) {
                var0.set(var1 + ".rocket-speed", 1.35);
            }

            if (!var0.contains(var1 + ".rocket-blast-radius")) {
                var0.set(var1 + ".rocket-blast-radius", 3.5);
            }

            if (!var0.contains(var1 + ".rocket-full-damage-radius")) {
                var0.set(var1 + ".rocket-full-damage-radius", 2.0);
            }

            if (!var0.contains(var1 + ".rocket-max-damage")) {
                var0.set(var1 + ".rocket-max-damage", 3.0);
            }

            if (!var0.contains(var1 + ".rocket-volley-cap")) {
                var0.set(var1 + ".rocket-volley-cap", 20.0);
            }

            if (!var0.contains(var1 + ".kick-cooldown")) {
                var0.set(var1 + ".kick-cooldown", 2);
            }
        }

        if (var1.equals(EnemyDefinition.SILO_GUARDIAN.path())) {
            if (!var0.contains(var1 + ".phase-two-health")) {
                var0.set(var1 + ".phase-two-health", 2000);
            }

            if (!var0.contains(var1 + ".phase-two-damage-multiplier")) {
                var0.set(var1 + ".phase-two-damage-multiplier", 1.5);
            }

            if (!var0.contains(var1 + ".guard-summon-cooldown")) {
                var0.set(var1 + ".guard-summon-cooldown", 45);
            }

            if (!var0.contains(var1 + ".guard-summon-count")) {
                var0.set(var1 + ".guard-summon-count", 2);
            }

            if (!var0.contains(var1 + ".grenade-cooldown")) {
                var0.set(var1 + ".grenade-cooldown", 10);
            }

            if (!var0.contains(var1 + ".grenade-count")) {
                var0.set(var1 + ".grenade-count", 3);
            }

            if (!var0.contains(var1 + ".grenade-fuse")) {
                var0.set(var1 + ".grenade-fuse", 2);
            }

            if (!var0.contains(var1 + ".support-ids")) {
                var0.set(var1 + ".support-ids", List.of("praetorian"));
            }
        }
    }

    static void fillMissingGuard(ConfigurationSection var0, String var1) {
        GUARD.forEach((var2, var3) -> {
            if (!var0.contains(var1 + "." + var2)) {
                var0.set(var1 + "." + var2, var3);
            }
        });
        if (!var0.contains(var1 + ".pursuit")) {
            var0.set(var1 + ".pursuit", true);
        }

        if (!var0.contains(var1 + ".pursuit-radius")) {
            var0.set(var1 + ".pursuit-radius", 48);
        }

        if (!var0.contains(var1 + ".target-memory")) {
            var0.set(var1 + ".target-memory", 15);
        }

        if (!var0.contains(var1 + ".path-interval")) {
            var0.set(var1 + ".path-interval", 20);
        }

        if (!var0.contains(var1 + ".reaction")) {
            var0.set(var1 + ".reaction", "auto");
        }

        if (!var0.contains(var1 + ".reactionrange")) {
            var0.set(var1 + ".reactionrange", 80);
        }

        if (!var0.contains(var1 + ".alertradius")) {
            var0.set(var1 + ".alertradius", 15);
        }

        if (!var0.contains(var1 + ".alertduration")) {
            var0.set(var1 + ".alertduration", 20);
        }

        if (!var0.contains(var1 + ".damage-mode")) {
            var0.set(var1 + ".damage-mode", "projectile");
        }

        if (!var0.contains(var1 + ".custom-model")) {
            var0.set(var1 + ".custom-model", true);
        }

        if (!var0.contains(var1 + ".completed")) {
            var0.set(var1 + ".completed", false);
        }

        if (!var0.contains(var1 + ".display-name")) {
            var0.set(var1 + ".display-name", "Prospektor");
        }

        if (!var0.contains(var1 + ".model-id")) {
            var0.set(var1 + ".model-id", "prospektor_guard");
        }
    }
}
