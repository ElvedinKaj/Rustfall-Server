package rustfall;

import java.util.Set;

record EnemyDefinition(String id, String path, String displayName, String modelId, String encounterName, boolean legacy) {
    static final EnemyDefinition PROSPEKTOR = new EnemyDefinition(
        "prospektor", "prospektor", "Critical Prospektor", "critical_prospektor", "Extraction Station", true
    );
    static final EnemyDefinition PROSPEKTOR_GUARD = new EnemyDefinition(
        "prospektor_guard", "enemies.prospektor_guard", "Prospektor", "prospektor_guard", "Extraction Station Guard", false
    );
    static final EnemyDefinition SLUGGER = new EnemyDefinition("slugger", "enemies.slugger", "Slugger", "slugger", "Extraction Station", false);
    static final EnemyDefinition ROOKIE = new EnemyDefinition(
        "rookie_rifleman", "enemies.rookie_rifleman", "Rookie Rifleman", "rookie_rifleman", "Extraction Station", false
    );
    static final EnemyDefinition GROVE_WARDEN = new EnemyDefinition("grove_warden", "enemies.grove_warden", "Grove Warden", "grove_warden", "Grove", false);
    static final EnemyDefinition GROVE_WATCHER = new EnemyDefinition("grove_watcher", "enemies.grove_watcher", "Grove Watcher", "grove_watcher", "Grove", false);
    static final EnemyDefinition GROVE_RIFLEMAN = new EnemyDefinition(
        "grove_rifleman", "enemies.grove_rifleman", "Grove Rifleman", "grove_rifleman", "Grove", false
    );
    static final EnemyDefinition GROVE_SLUGGER = new EnemyDefinition("grove_slugger", "enemies.grove_slugger", "Grove Slugger", "grove_slugger", "Grove", false);
    static final EnemyDefinition PRAETORIAN = new EnemyDefinition("praetorian", "enemies.praetorian", "Praetorian", "praetorian", "Missile Silo", false);
    static final EnemyDefinition SAPPER = new EnemyDefinition("sapper", "enemies.sapper", "Sapper", "sapper", "Sapper", false);
    static final EnemyDefinition GRENADIER = new EnemyDefinition("grenadier", "enemies.grenadier", "Grenadier", "grenadier", "Final Site", false);
    static final EnemyDefinition CONTROLLER = new EnemyDefinition("controller", "enemies.controller", "Controller", "controller", "Final Site", false);
    static final EnemyDefinition SILO_SNIPER = new EnemyDefinition("silo_sniper", "enemies.silo_sniper", "Silo Sniper", "silo_sniper", "Final Site", false);
    static final EnemyDefinition SUPPRESSOR = new EnemyDefinition("suppressor", "enemies.suppressor", "Suppressor", "suppressor", "Final Site", false);
    static final EnemyDefinition SILO_GUARDIAN = new EnemyDefinition(
        "silo_guardian", "enemies.silo_guardian", "Silo Guardian", "silo_guardian", "Missile Silo", false
    );
    static final Set<String> BUILT_INS = Set.of(
        "prospektor",
        "prospektor_guard",
        "slugger",
        "rookie_rifleman",
        "grove_warden",
        "grove_watcher",
        "grove_rifleman",
        "grove_slugger",
        "praetorian",
        "sapper",
        "grenadier",
        "controller",
        "silo_sniper",
        "suppressor",
        "silo_guardian"
    );

    boolean shotgun() {
        return this.id.equals("slugger") || this.id.equals("grove_slugger");
    }

    static boolean validId(String var0) {
        return var0 != null && var0.matches("[a-z][a-z0-9_-]{0,39}") && !Set.of("create", "copy", "list", "delete", "prospektor", "drone").contains(var0);
    }

    static boolean validModelId(String var0) {
        return var0 != null && var0.matches("[a-z0-9_-]{1,80}");
    }

    static boolean validName(String var0) {
        return var0 != null && !var0.isBlank() && var0.length() <= 64 && var0.chars().noneMatch(var0x -> Character.isISOControl(var0x) || var0x == 167);
    }

    static EnemyDefinition custom(String var0, String var1, String var2) {
        if (validId(var0) && validName(var1) && validModelId(var2)) {
            return new EnemyDefinition(var0, "enemies." + var0, var1, var2, var1, false);
        } else {
            throw new IllegalArgumentException("Invalid enemy identity");
        }
    }
}
