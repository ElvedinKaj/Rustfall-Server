package rustfall;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;

final class EnemyRegistry implements Listener {
    private final RustfallCore core;
    private final Map<String, RangedSoldier> soldiers = new LinkedHashMap<>();
    private final Map<String, RangedSoldier> supportSoldiers = new LinkedHashMap<>();
    private List<RangedSoldier> rosterCache;
    private final EnemyHealthBars healthBars = new EnemyHealthBars();
    static final List<String> ACTIONS = List.of(
        "setspawn",
        "spawn",
        "reset",
        "respawn",
        "defaults",
        "status",
        "health",
        "damage",
        "radius",
        "range",
        "interval",
        "magazine",
        "reload",
        "retreat",
        "preferred",
        "loot",
        "reaction",
        "reactionrange",
        "alertradius",
        "alertduration",
        "pursuit",
        "pursuit-radius",
        "target-memory",
        "path-interval",
        "pace",
        "rolls",
        "rollcooldown",
        "accuracy",
        "knockback",
        "damagemode",
        "model",
        "modelid",
        "addspawn",
        "listspawns",
        "removespawn",
        "clearspawns",
        "spawnall",
        "resetall",
        "respawnall",
        "addsupportspawn",
        "listsupportspawns",
        "removesupportspawn",
        "clearsupportspawns"
    );
    private final Map<String, List<RangedSoldier>> groups = new HashMap<>();

    EnemyRegistry(RustfallCore var1) {
        this.core = var1;
        this.add(EnemyDefinition.PROSPEKTOR);
        this.add(EnemyDefinition.PROSPEKTOR_GUARD);
        this.add(EnemyDefinition.SLUGGER);
        this.add(EnemyDefinition.ROOKIE);
        this.add(EnemyDefinition.GROVE_WARDEN);
        this.add(EnemyDefinition.GROVE_WATCHER);
        this.add(EnemyDefinition.GROVE_RIFLEMAN);
        this.add(EnemyDefinition.GROVE_SLUGGER);
        this.add(EnemyDefinition.PRAETORIAN);
        this.add(EnemyDefinition.SAPPER);
        this.add(EnemyDefinition.GRENADIER);
        this.add(EnemyDefinition.CONTROLLER);
        this.add(EnemyDefinition.SILO_SNIPER);
        this.add(EnemyDefinition.SUPPRESSOR);
        this.add(EnemyDefinition.SILO_GUARDIAN);
        ConfigurationSection configurationsection = var1.getConfig().getConfigurationSection("enemies");
        if (configurationsection != null) {
            for (String s : configurationsection.getKeys(false)) {
                try {
                    if (!this.soldiers.containsKey(s)) {
                        String s1 = "enemies." + s;
                        this.add(EnemyDefinition.custom(s, var1.getConfig().getString(s1 + ".display-name"), var1.getConfig().getString(s1 + ".model-id")));
                    }
                } catch (IllegalArgumentException illegalargumentexception) {
                    var1.getLogger().warning("Skipping invalid enemy definition: " + s);
                }
            }
        }

        EnemyHealthBalance.migrate(var1.getConfig(), this.soldiers.keySet());
        var1.saveConfig();
        Bukkit.getPluginManager().registerEvents(this, var1);
        Bukkit.getScheduler().runTaskTimer(var1, this::tick, 1L, 1L);
    }

    private void add(EnemyDefinition var1) {
        if (var1 == EnemyDefinition.PROSPEKTOR_GUARD) {
            SoldierDefaults.fillMissingGuard(this.core.getConfig(), var1.path());
        } else if (var1 != EnemyDefinition.SLUGGER
            && var1 != EnemyDefinition.ROOKIE
            && var1 != EnemyDefinition.GROVE_WARDEN
            && var1 != EnemyDefinition.GROVE_WATCHER
            && var1 != EnemyDefinition.GROVE_RIFLEMAN
            && var1 != EnemyDefinition.GROVE_SLUGGER
            && var1 != EnemyDefinition.PRAETORIAN
            && var1 != EnemyDefinition.SAPPER
            && var1 != EnemyDefinition.GRENADIER
            && var1 != EnemyDefinition.CONTROLLER
            && var1 != EnemyDefinition.SILO_SNIPER
            && var1 != EnemyDefinition.SUPPRESSOR
            && var1 != EnemyDefinition.SILO_GUARDIAN) {
            SoldierDefaults.fillMissing(this.core.getConfig(), var1.path());
        } else {
            SoldierDefaults.fillNew(this.core.getConfig(), var1);
        }

        this.soldiers.put(var1.id(), new RangedSoldier(this.core, var1));
        this.rosterCache = null;
    }

    private String pathFor(String var1) {
        return var1.equals("prospektor") ? "prospektor" : "enemies." + var1;
    }

    List<RangedSoldier> instances(String var1) {
        return this.groups.getOrDefault(var1, List.of(this.soldiers.get(var1)));
    }

    private List<RangedSoldier> all() {
        if (this.rosterCache == null) {
            ArrayList arraylist = new ArrayList();

            for (String s : this.soldiers.keySet()) {
                arraylist.addAll(this.instances(s));
            }

            arraylist.addAll(this.supportSoldiers.values());
            this.rosterCache = List.copyOf(arraylist);
        }

        return this.rosterCache;
    }

    private List<String> spawnKeys(String var1) {
        String s = this.pathFor(var1);
        ArrayList arraylist = new ArrayList();
        if (this.core.getConfig().contains(s + ".spawn.world")) {
            arraylist.add(s + ".spawn");
        }

        ConfigurationSection configurationsection = this.core.getConfig().getConfigurationSection(s + ".spawns");
        if (configurationsection != null) {
            for (String s1 : configurationsection.getKeys(false)) {
                arraylist.add(s + ".spawns." + s1);
            }
        }

        return arraylist;
    }

    List<Location> spawnPoints(String var1) {
        return this.spawnKeys(var1).stream().map(this.core::point).toList();
    }

    boolean ready(String var1) {
        if (!this.soldiers.containsKey(var1)) {
            return false;
        }

        var list = this.spawnPoints(var1);
        return !list.isEmpty() && list.stream().allMatch(var0 -> var0 != null && var0.getWorld().getDifficulty() != Difficulty.PEACEFUL);
    }

    Set<String> ids() {
        return Set.copyOf(this.soldiers.keySet());
    }

    boolean exists(String var1) {
        return this.soldiers.containsKey(var1);
    }

    boolean active(String var1) {
        return this.exists(var1) && this.instances(var1).stream().anyMatch(RangedSoldier::isActive);
    }

    boolean completed(String var1) {
        return this.soldiers.containsKey(var1) && this.core.getConfig().getBoolean(this.pathFor(var1) + ".completed");
    }

    boolean recordDeath(String var1) {
        if (!this.soldiers.containsKey(var1)) {
            return false;
        }

        boolean flag = this.instances(var1).stream().allMatch(RangedSoldier::defeated);
        this.core.getConfig().set(this.pathFor(var1) + ".completed", flag);
        this.core.saveConfig();
        return flag;
    }

    double radius(String var1) {
        return Math.max(1.0, Math.min(64.0, this.core.getConfig().getDouble(this.pathFor(var1) + ".radius", 16.0)));
    }

    void activate(String var1) {
        if (!this.ready(var1)) {
            throw new IllegalStateException("Invalid spawn for " + var1);
        }

        if (this.instances(var1).stream().anyMatch(RangedSoldier::isActive)) {
            throw new IllegalStateException("Already active: " + var1);
        }

        RangedSoldier rangedsoldier = this.soldiers.get(var1);
        ArrayList arraylist = new ArrayList();
        this.groups.put(var1, arraylist);
        this.rosterCache = null;

        for (Location location : this.spawnPoints(var1)) {
            RangedSoldier rangedsoldier1 = arraylist.isEmpty() ? rangedsoldier : new RangedSoldier(this.core, rangedsoldier.definition());
            arraylist.add(rangedsoldier1);
            this.rosterCache = null;
            rangedsoldier1.spawn(location);
        }
    }

    boolean spawnSupport(String var1, Location var2) {
        RangedSoldier rangedsoldier = this.soldiers.get(var1);
        if (rangedsoldier != null && var2 != null && var2.getWorld() != null) {
            List list = ReinforcementSpawns.available(
                this.core.getConfig(),
                this.pathFor(var1),
                var2x -> {
                    Location location = this.core.point(var2x);
                    RangedSoldier rangedsoldier2 = this.supportSoldiers.get(var2x);
                    return location != null
                        && var2.getWorld().equals(location.getWorld())
                        && location.getWorld().getDifficulty() != Difficulty.PEACEFUL
                        && (rangedsoldier2 == null || !rangedsoldier2.isActive());
                }
            );
            if (list.isEmpty()) {
                return false;
            }

            String s = (String)list.get(ThreadLocalRandom.current().nextInt(list.size()));
            RangedSoldier rangedsoldier1 = new RangedSoldier(this.core, rangedsoldier.definition(), true);

            try {
                rangedsoldier1.spawn(this.core.point(s));
            } catch (RuntimeException runtimeexception) {
                rangedsoldier1.clear();
                this.core.getLogger().warning("Support spawn failed at " + s + ": " + runtimeexception.getMessage());
                return false;
            }

            this.supportSoldiers.put(s, rangedsoldier1);
            this.rosterCache = null;
            return true;
        } else {
            return false;
        }
    }

    private void tick() {
        EnemyChunkTickets.beginTick();
        HashMap<World, List<Player>> hashmap = new HashMap<>();

        for (RangedSoldier rangedsoldier : this.all()) {
            rangedsoldier.reconcileChunk();
            if (rangedsoldier.isActive()) {
                World world = rangedsoldier.activeWorld();
                if (world != null) {
                    rangedsoldier.tick(hashmap.computeIfAbsent(world, var0 -> new ArrayList<>(var0.getPlayers())));
                }
            }
        }

        this.healthBars.tick(this.all(), hashmap, Objectives.healthBarBossIds(this.core.getConfig()));
        if (this.supportSoldiers.values().removeIf(var0 -> !var0.isActive())) {
            this.rosterCache = null;
        }
    }

    void performance(CommandSender var1) {
        int i = 0;
        int j = 0;

        for (RangedSoldier rangedsoldier : this.all()) {
            if (rangedsoldier.isActive()) {
                i++;
                if (rangedsoldier.dormant()) {
                    j++;
                }
            }
        }

        var1.sendMessage(
            "Rustfall enemy processing: " + i + " alive | " + j + " idle fast-path | " + (i - j) + " full processing (includes nearby/returning soldiers)"
        );
    }

    private void clearGroup(String var1) {
        for (RangedSoldier rangedsoldier : this.instances(var1)) {
            rangedsoldier.clear();
        }

        this.groups.remove(var1);
        this.rosterCache = null;
        this.core.getConfig().set(this.pathFor(var1) + ".completed", false);
    }

    void clearAll() {
        this.healthBars.clear();

        for (RangedSoldier rangedsoldier : this.all()) {
            rangedsoldier.clear();
        }

        this.groups.clear();
        this.supportSoldiers.clear();
        this.rosterCache = null;
    }

    void resetAll() {
        this.healthBars.clear();

        for (String s : this.soldiers.keySet()) {
            this.clearGroup(s);
        }

        for (RangedSoldier rangedsoldier : this.supportSoldiers.values()) {
            rangedsoldier.clear();
        }

        this.supportSoldiers.clear();
        this.rosterCache = null;
    }

    private boolean manageSupport(CommandSender var1, String var2, String[] var3) {
        String s = var3[1];
        String s1 = this.pathFor(var2);
        String s2 = ReinforcementSpawns.section(s1);
        var list = ReinforcementSpawns.keys(this.core.getConfig(), s1);
        if (s.equals("listsupportspawns")) {
            for (int i = 0; i < list.size(); i++) {
                String s5 = (String)list.get(i);
                RangedSoldier rangedsoldier1 = this.supportSoldiers.get(s5);
                var1.sendMessage(i + 1 + ": " + this.core.point(s5) + (rangedsoldier1 != null && rangedsoldier1.isActive() ? " (occupied)" : ""));
            }

            var1.sendMessage(list.size() + " reinforcement-only spawn points for " + var2);
            return true;
        } else {
            try {
                if (!s.equals("addsupportspawn")) {
                    if (s.equals("removesupportspawn")) {
                        if (var3.length != 3) {
                            throw new IllegalArgumentException();
                        }

                        String s4 = (String)list.get(Integer.parseInt(var3[2]) - 1);
                        RangedSoldier rangedsoldier = this.supportSoldiers.get(s4);
                        if (rangedsoldier != null && rangedsoldier.isActive()) {
                            var1.sendMessage("Reset the match or defeat the occupying guard before removing this point.");
                            return true;
                        }

                        this.core.getConfig().set(s4, null);
                    } else if (s.equals("clearsupportspawns")) {
                        if (var3.length != 3 || !var3[2].equals("confirm")) {
                            throw new IllegalArgumentException();
                        }

                        if (list.stream().anyMatch(var1x -> this.supportSoldiers.containsKey(var1x) && this.supportSoldiers.get(var1x).isActive())) {
                            var1.sendMessage("Reset the match or defeat the occupying guards first.");
                            return true;
                        }

                        this.core.getConfig().set(s2, null);
                    }
                } else {
                    if (!(var3.length == 2 && var1 instanceof Player player) || list.size() >= 64) {
                        throw new IllegalArgumentException();
                    }

                    Location location = player.getLocation();

                    for (String s3 : list) {
                        Location location1 = this.core.point(s3);
                        if (location1 != null && location1.getWorld().equals(location.getWorld()) && location1.distanceSquared(location) < 1.0) {
                            var1.sendMessage("A reinforcement point already exists within one block.");
                            return true;
                        }
                    }

                    for (Location location2 : this.spawnPoints(var2)) {
                        if (location2 != null && location2.getWorld().equals(location.getWorld()) && location2.distanceSquared(location) < 1.0) {
                            var1.sendMessage("Choose a point away from the normal spawn.");
                            return true;
                        }
                    }

                    this.core.store(s2 + "." + UUID.randomUUID(), location);
                }

                this.core.saveConfig();
                var1.sendMessage("Reinforcement-only spawn points saved: " + ReinforcementSpawns.keys(this.core.getConfig(), s1).size());
            } catch (RuntimeException runtimeexception) {
                var1.sendMessage(
                    "Use addsupportspawn (at your location, max 64), listsupportspawns, removesupportspawn <number>, or clearsupportspawns confirm."
                );
            }

            return true;
        }
    }

    private boolean manage(CommandSender var1, String var2, String[] var3) {
        RangedSoldier rangedsoldier = this.soldiers.get(var2);
        if (var3.length < 2) {
            return rangedsoldier.command(var1, var3);
        }

        String s = var3[1];
        String s1 = this.pathFor(var2);
        List list = this.spawnKeys(var2);
        boolean flag = this.instances(var2).stream().anyMatch(RangedSoldier::isActive);
        if (Set.of("addsupportspawn", "listsupportspawns", "removesupportspawn", "clearsupportspawns").contains(s)) {
            return this.manageSupport(var1, var2, var3);
        }

        if (s.equals("loot")) {
            return this.core.enemyLootCommand(var1, var2, Arrays.copyOfRange(var3, 2, var3.length));
        }

        if (s.equals("listspawns")) {
            for (int i = 0; i < list.size(); i++) {
                var1.sendMessage(i + 1 + ": " + this.core.point((String)list.get(i)));
            }

            var1.sendMessage(list.size() + " spawn points");
            return true;
        } else if (Set.of("addspawn", "removespawn", "clearspawns", "setspawn").contains(s)) {
            if (flag) {
                var1.sendMessage("Reset enemy first.");
                return true;
            }

            try {
                if (s.equals("clearspawns")) {
                    if (var3.length != 3 || !var3[2].equals("confirm")) {
                        throw new IllegalArgumentException();
                    }

                    this.core.getConfig().set(s1 + ".spawn", null);
                    this.core.getConfig().set(s1 + ".spawns", null);
                } else if (s.equals("removespawn")) {
                    this.core.getConfig().set((String)list.get(Integer.parseInt(var3[2]) - 1), null);
                } else {
                    if (!(var1 instanceof Player player)) {
                        throw new IllegalArgumentException();
                    }

                    if (s.equals("addspawn")) {
                        if (list.size() >= 64) {
                            throw new IllegalArgumentException();
                        }

                        this.core.store(s1 + ".spawns." + UUID.randomUUID(), player.getLocation());
                    } else if (var3.length == 3) {
                        this.core.store((String)list.get(Integer.parseInt(var3[2]) - 1), player.getLocation());
                    } else {
                        this.core.store(list.isEmpty() ? s1 + ".spawn" : (String)list.get(0), player.getLocation());
                    }
                }

                this.core.saveConfig();
                var1.sendMessage("Spawn points saved: " + this.spawnKeys(var2).size());
            } catch (RuntimeException runtimeexception1) {
                var1.sendMessage("Invalid spawn selection. Use listspawns, addspawn, setspawn [number], removespawn <number>, clearspawns confirm (max 64).");
            }

            return true;
        } else if (Set.of("spawn", "spawnall", "respawn", "respawnall").contains(s)) {
            if (s.startsWith("respawn")) {
                this.clearGroup(var2);
            } else if (flag) {
                var1.sendMessage("Already active; reset first.");
                return true;
            }

            try {
                this.activate(var2);
                var1.sendMessage("Spawned " + this.instances(var2).size() + " " + rangedsoldier.name() + " instance(s).");
            } catch (RuntimeException runtimeexception) {
                this.clearGroup(var2);
                var1.sendMessage("Spawn failed: " + runtimeexception.getMessage());
            }

            return true;
        } else if (Set.of("reset", "resetall", "defaults").contains(s)) {
            this.clearGroup(var2);
            if (s.equals("defaults")) {
                return rangedsoldier.command(var1, var3);
            }

            this.core.saveConfig();
            var1.sendMessage("Enemy group reset.");
            return true;
        } else if (s.equals("status")) {
            var1.sendMessage("Reinforcement-only points: " + ReinforcementSpawns.keys(this.core.getConfig(), s1).size());
            var1.sendMessage("Group: " + this.instances(var2).stream().filter(RangedSoldier::isActive).count() + " active / " + list.size() + " saved spawns");
            return rangedsoldier.command(var1, var3);
        } else if (s.equals("modelid") && flag) {
            var1.sendMessage("Reset group first.");
            return true;
        } else {
            return rangedsoldier.command(var1, var3);
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        if (var2.length >= 2 && !var2[1].equalsIgnoreCase("list")) {
            String s = var2[1].toLowerCase(Locale.ROOT);
            if (s.equals("create")) {
                if (var2.length < 5) {
                    var1.sendMessage("Usage: /rustfall enemy create <id> <model-id> <display name>");
                    return true;
                } else {
                    String s7 = var2[2];
                    String s8 = var2[3];
                    String s9 = String.join(" ", Arrays.copyOfRange(var2, 4, var2.length));
                    if (EnemyDefinition.validId(s7)
                        && EnemyDefinition.validModelId(s8)
                        && EnemyDefinition.validName(s9)
                        && !this.soldiers.containsKey(s7)
                        && !this.core.getConfig().contains("enemies." + s7)) {
                        EnemyDefinition enemydefinition1 = EnemyDefinition.custom(s7, s9, s8);
                        this.core.getConfig().set(enemydefinition1.path() + ".display-name", s9);
                        this.core.getConfig().set(enemydefinition1.path() + ".model-id", s8);
                        this.add(enemydefinition1);
                        this.core
                            .getConfig()
                            .set(
                                enemydefinition1.path() + ".health",
                                EnemyHealthBalance.scale(this.core.getConfig().getDouble(enemydefinition1.path() + ".health", 350.0), false)
                            );
                        this.core.ensureEnemyLoot(s7);
                        this.core.saveConfig();
                        var1.sendMessage("Created " + s7 + ". Setspawn and spawn when ready; no model file was created.");
                        return true;
                    } else {
                        var1.sendMessage(
                            "Use a unique lowercase ID (letters, digits, _ or -), a lowercase model basename and a display name up to 64 characters."
                        );
                        return true;
                    }
                }
            } else if (!s.equals("copy")) {
                if (!s.equals("delete")) {
                    RangedSoldier rangedsoldier1 = this.soldiers.get(s);
                    if (rangedsoldier1 == null) {
                        var1.sendMessage("Unknown enemy. Use /rustfall enemy list.");
                        return true;
                    } else {
                        return this.manage(var1, s, Arrays.copyOfRange(var2, 1, var2.length));
                    }
                } else if (var2.length == 4 && var2[3].equals("confirm")) {
                    String s6 = var2[2];
                    if (!EnemyDefinition.BUILT_INS.contains(s6) && this.soldiers.containsKey(s6)) {
                        this.clearGroup(s6);
                        this.soldiers.remove(s6);
                        this.rosterCache = null;
                        this.core.getConfig().set("enemies." + s6, null);
                        this.core.saveConfig();
                        var1.sendMessage("Deleted " + s6);
                        return true;
                    } else {
                        var1.sendMessage("Cannot delete that enemy; built-in definitions are protected.");
                        return true;
                    }
                } else {
                    var1.sendMessage("Usage: /rustfall enemy delete <id> confirm (permanently removes that enemy definition)");
                    return true;
                }
            } else {
                if (var2.length < 5) {
                    var1.sendMessage("Usage: /rustfall enemy copy <template-id> <new-id> <display name>");
                    return true;
                }

                String s1 = var2[2];
                String s2 = var2[3];
                String s3 = String.join(" ", Arrays.copyOfRange(var2, 4, var2.length));
                RangedSoldier rangedsoldier = this.soldiers.get(s1);
                if (rangedsoldier == null) {
                    var1.sendMessage("Unknown template enemy. Use /rustfall enemy list.");
                    return true;
                }

                if (EnemyDefinition.validId(s2)
                    && EnemyDefinition.validName(s3)
                    && !this.soldiers.containsKey(s2)
                    && !this.core.getConfig().contains("enemies." + s2)) {
                    EnemyDefinition enemydefinition = EnemyDefinition.custom(s2, s3, rangedsoldier.currentModelId());
                    String s4 = enemydefinition.path();
                    this.core.getConfig().set(s4 + ".display-name", s3);
                    this.core.getConfig().set(s4 + ".model-id", rangedsoldier.currentModelId());

                    for (String s5 : List.of(
                        "health",
                        "damage",
                        "radius",
                        "range",
                        "interval",
                        "magazine",
                        "reload",
                        "retreat",
                        "preferred",
                        "pursuit",
                        "pursuit-radius",
                        "target-memory",
                        "path-interval",
                        "reaction",
                        "reactionrange",
                        "alertradius",
                        "alertduration",
                        "pace",
                        "rolls",
                        "rollcooldown",
                        "accuracy",
                        "knockback",
                        "damage-mode",
                        "custom-model"
                    )) {
                        this.core.getConfig().set(s4 + "." + s5, this.core.getConfig().get(this.pathFor(s1) + "." + s5));
                    }

                    this.add(enemydefinition);
                    this.core.ensureEnemyLoot(s2);
                    this.core.saveConfig();
                    var1.sendMessage("Copied " + s1 + " to " + s2 + ". Setspawn and spawn when ready.");
                    return true;
                } else {
                    var1.sendMessage("Use a unique lowercase ID (letters, digits, _ or -) and a display name up to 64 characters.");
                    return true;
                }
            }
        } else {
            var1.sendMessage("Registered ranged soldiers:");
            this.soldiers.forEach((var1x, var2x) -> var1.sendMessage(var1x + " — " + var2x.name() + " — " + (var2x.isActive() ? "ACTIVE" : "INACTIVE")));
            var1.sendMessage(
                "Built-in: prospektor, prospektor_guard, slugger, rookie_rifleman, grove_warden, grove_watcher, grove_rifleman, grove_slugger, praetorian, sapper, grenadier, controller, silo_sniper, suppressor, silo_guardian. Drone is a linked companion, not a separate spawn type. Also available: /rustfall enemy create <id> <model-id> <display name>, /rustfall enemy copy <template-id> <new-id> <display name>, /rustfall enemy <id> <action>"
            );
            return true;
        }
    }

    List<String> complete(String[] var1) {
        if (var1.length == 2) {
            ArrayList arraylist = new ArrayList<>(this.soldiers.keySet());
            arraylist.addAll(List.of("list", "create", "copy", "delete"));
            return arraylist;
        }

        if (var1.length == 3 && var1[1].equals("delete")) {
            return this.soldiers.keySet().stream().filter(var0 -> !EnemyDefinition.BUILT_INS.contains(var0)).toList();
        }

        if (var1.length == 3 && var1[1].equals("copy")) {
            return new ArrayList<>(this.soldiers.keySet());
        }

        if (var1.length == 3 && this.soldiers.containsKey(var1[1])) {
            return ACTIONS;
        }

        if (var1.length == 4 && this.soldiers.containsKey(var1[1])) {
            return switch (var1[2]) {
                case "clearsupportspawns", "clearspawns" -> List.of("confirm");
                case "loot" -> List.of("status", "editor", "preview", "assign", "off");
                case "damagemode" -> List.of("projectile", "native");
                case "model", "pursuit" -> List.of("on", "off");
                case "reaction" -> List.of("auto", "advance", "rush", "cover", "hold", "off");
                default -> List.of();
            };
        } else if (var1.length == 5 && this.soldiers.containsKey(var1[1]) && var1[2].equals("loot") && var1[3].equals("assign")) {
            return new ArrayList<>(this.core.lootPools());
        } else {
            return var1.length == 4 && var1[1].equals("delete") ? List.of("confirm") : List.of();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void knockback(EntityKnockbackEvent var1) {
        for (RangedSoldier rangedsoldier : this.all()) {
            rangedsoldier.reduceShotKnockback(var1);
        }
    }

    private Player attacker(EntityDamageByEntityEvent var1) {
        if (var1.getDamageSource().getCausingEntity() instanceof Player player1) {
            return player1;
        } else if (var1.getDamager() instanceof Player player) {
            return player;
        } else {
            return var1.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player player2 ? player2 : null;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void openingHit(EntityDamageByEntityEvent var1) {
        Player player = this.attacker(var1);
        if (player != null && !(var1.getDamage() <= 0.0)) {
            boolean flag = this.core.arsenalShot(player) || var1.getDamager() instanceof Projectile;
            if (flag) {
                for (RangedSoldier rangedsoldier : this.all()) {
                    if (var1.getEntity().equals(rangedsoldier.healthEntity())) {
                        if (rangedsoldier.reactionEnabled()) {
                            var1.setDamage(ReactiveCombat.damage(var1.getDamage(), true, rangedsoldier.alertedForHit(player)));
                        }
                        break;
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void incomingDamage(EntityDamageEvent var1) {
        for (RangedSoldier rangedsoldier : this.all()) {
            if (rangedsoldier.absorbPhaseTransition(var1)) {
                break;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void damage(EntityDamageEvent var1) {
        for (RangedSoldier rangedsoldier : this.all()) {
            rangedsoldier.observeShot(var1);
        }

        if (!var1.isCancelled() && var1.getFinalDamage() > 0.0 && var1 instanceof EntityDamageByEntityEvent entitydamagebyentityevent) {
            Player player = this.attacker(entitydamagebyentityevent);
            if (player != null) {
                for (RangedSoldier rangedsoldier1 : this.all()) {
                    if (var1.getEntity().equals(rangedsoldier1.healthEntity())
                        && rangedsoldier1.recordAttack(player, this.core.arsenalShot(player) || entitydamagebyentityevent.getDamager() instanceof Projectile)) {
                        Location location = rangedsoldier1.healthEntity().getLocation();
                        double d0 = rangedsoldier1.alertRadius();

                        for (RangedSoldier rangedsoldier2 : this.all()) {
                            if (rangedsoldier2 != rangedsoldier1
                                && rangedsoldier2.healthEntity() != null
                                && rangedsoldier2.activeWorld().equals(location.getWorld())
                                && rangedsoldier2.healthEntity().getLocation().distanceSquared(location) <= d0 * d0
                                && this.core.reactionAllies(rangedsoldier1.id(), rangedsoldier2.id())) {
                                rangedsoldier2.receiveAllyAlert(player);
                            }
                        }
                        break;
                    }
                }
            }
        }

        this.healthBars.damage(var1, this.all(), this.core.getConfig());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void melee(EntityDamageByEntityEvent var1) {
        for (RangedSoldier rangedsoldier : this.all()) {
            rangedsoldier.melee(var1);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void guardianDeathGuard(EntityDeathEvent var1) {
        for (RangedSoldier rangedsoldier : this.all()) {
            if (rangedsoldier.preventGuardianDeath(var1)) {
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void death(EntityDeathEvent var1) {
        this.healthBars.removeEnemy(var1.getEntity().getUniqueId());
        if (var1.getEntity() instanceof Player player) {
            this.healthBars.removePlayer(player.getUniqueId());
        }

        for (RangedSoldier rangedsoldier : this.all()) {
            rangedsoldier.death(var1);
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        this.healthBars.removePlayer(var1.getPlayer().getUniqueId());
    }

    @EventHandler
    public void playerWorld(PlayerChangedWorldEvent var1) {
        this.healthBars.removePlayer(var1.getPlayer().getUniqueId());
    }
}
