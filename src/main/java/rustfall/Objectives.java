package rustfall;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

final class Objectives {
    final RustfallCore core;
    final EnemyRegistry enemies;
    private final PolygonZones zones;
    final Set<String> activated = new HashSet<>();
    private final Set<String> completed = new HashSet<>();
    private final Map<String, Set<String>> inside = new HashMap<>();
    private final Map<String, Long> alerts = new HashMap<>();
    private final ObjectiveWaypoints waypoints;
    final RewardLoot loot;
    private final ArrayDeque<String[]> titles = new ArrayDeque<>();
    private long nextTitle;
    private final Set<Objectives.Ticket> tickets = new HashSet<>();
    private final FinalHud finalHud;

    private void pin(String var1) {
        for (Location location : this.enemies.spawnPoints(var1)) {
            double d0 = this.enemies.radius(var1) + 2.0;

            for (int i = (int)Math.floor(location.getX() - d0) >> 4; i <= (int)Math.floor(location.getX() + d0) >> 4; i++) {
                for (int j = (int)Math.floor(location.getZ() - d0) >> 4; j <= (int)Math.floor(location.getZ() + d0) >> 4; j++) {
                    Objectives.Ticket objectives$ticket = new Objectives.Ticket(location.getWorld(), i, j);
                    if (this.tickets.add(objectives$ticket)) {
                        EnemyChunkTickets.retainObjective(objectives$ticket.world(), i, j, this.core, this);
                    }
                }
            }
        }
    }

    Objectives(RustfallCore var1, EnemyRegistry var2) {
        this.core = var1;
        this.enemies = var2;
        this.zones = new PolygonZones(var1);
        this.waypoints = new ObjectiveWaypoints(var1, this);
        this.loot = new RewardLoot(var1, this);
        Bukkit.getScheduler().runTaskTimer(var1, this::tick, 10L, 10L);
        Bukkit.getScheduler().runTaskTimer(var1, this.waypoints::tick, 4L, 4L);
        this.finalHud = new FinalHud();
    }

    private String base(String var1) {
        return "objectives." + var1 + ".";
    }

    Set<String> ids() {
        return configuredIds(this.core.getConfig());
    }

    static Set<String> configuredIds(ConfigurationSection var0) {
        ConfigurationSection configurationsection = var0.getConfigurationSection("objectives");
        return configurationsection == null ? Set.of() : new LinkedHashSet<>(configurationsection.getKeys(false));
    }

    static Set<String> enabledIds(ConfigurationSection var0) {
        LinkedHashSet linkedhashset = new LinkedHashSet<>(configuredIds(var0));
        linkedhashset.removeIf(var1x -> !var0.getBoolean("objectives." + var1x + ".enabled", true));
        return linkedhashset;
    }

    Set<String> enabledIds() {
        return enabledIds(this.core.getConfig());
    }

    static List<String> effectiveRequirements(ConfigurationSection var0, String var1) {
        Set set = configuredIds(var0);
        Set set1 = enabledIds(var0);
        return var0.getStringList("objectives." + var1 + ".requires").stream().filter(var2x -> !set.contains(var2x) || set1.contains(var2x)).toList();
    }

    private List<String> effectiveRequires(String var1) {
        return effectiveRequirements(this.core.getConfig(), var1);
    }

    static void removeConfiguration(ConfigurationSection var0, String var1) {
        for (String s : configuredIds(var0)) {
            if (!s.equals(var1)) {
                String s1 = "objectives." + s + ".requires";
                List list = var0.getStringList(s1);
                if (list.removeIf(var1::equals)) {
                    var0.set(s1, list);
                }
            }
        }

        if (var1.equals(var0.getString("match.final-objective"))) {
            var0.set("match.final-objective", null);
        }

        ResourceGenerators.removeObjective(var0, var1);
        var0.set("objectives." + var1, null);
    }

    static boolean removeEnemyAssignment(ConfigurationSection var0, String var1, String var2) {
        String s = "objectives." + var1 + ".";
        List list = var0.getStringList(s + "enemies");
        String s1 = resolveBoss(var0.getString(s + "label-boss-id", "auto"), list);
        if (!list.removeIf(var2::equals)) {
            return false;
        }

        var0.set(s + "enemies", list);
        if (var2.equals(s1)) {
            var0.set(s + "label-boss-id", "none");
        }

        return true;
    }

    static String assignmentConflict(ConfigurationSection var0, String var1, String var2) {
        var set = enabledIds(var0);
        if (!set.contains(var1)) {
            return null;
        }

        for (String s : set) {
            if (!s.equals(var1) && var0.getStringList("objectives." + s + ".enemies").contains(var2)) {
                return s;
            }
        }

        return null;
    }

    String name(String var1) {
        return this.core.getConfig().getString(this.base(var1) + "name", var1);
    }

    private List<String> members(String var1) {
        return this.core.getConfig().getStringList(this.base(var1) + "enemies");
    }

    private boolean containsPoint(String var1, Location var2) {
        if (this.zones.has(var1)) {
            return this.zones.contains(var1, var2);
        }

        Location location = this.core.point(this.base(var1) + "pos1");
        Location location1 = this.core.point(this.base(var1) + "pos2");
        return location != null && location1 != null && location.getWorld().equals(var2.getWorld()) && location1.getWorld().equals(var2.getWorld())
            ? between(var2.getBlockX(), location.getBlockX(), location1.getBlockX())
                && between(var2.getBlockY(), location.getBlockY(), location1.getBlockY())
                && between(var2.getBlockZ(), location.getBlockZ(), location1.getBlockZ())
            : false;
    }

    private static boolean between(int var0, int var1, int var2) {
        return var0 >= Math.min(var1, var2) && var0 <= Math.max(var1, var2);
    }

    boolean reactionPoint(String var1, Location var2, Location var3) {
        for (String s : this.enabledIds()) {
            if (this.members(s).contains(var1) && this.containsPoint(s, var2)) {
                return this.containsPoint(s, var3);
            }
        }

        return true;
    }

    boolean reactionAllies(String var1, String var2) {
        HashSet hashset = new HashSet();
        HashSet hashset1 = new HashSet();

        for (String s : this.enabledIds()) {
            List list = this.members(s);
            if (list.contains(var1)) {
                hashset.add(s);
            }

            if (list.contains(var2)) {
                hashset1.add(s);
            }
        }

        return hashset.isEmpty() && hashset1.isEmpty() || hashset.stream().anyMatch(hashset1::contains);
    }

    private List<String> requires(String var1) {
        return this.core.getConfig().getStringList(this.base(var1) + "requires");
    }

    static String resolveBoss(String var0, List<String> var1) {
        String s = var0.equals("auto")
            ? (
                var1.contains("prospektor")
                    ? "prospektor"
                    : (var1.contains("grove_warden") ? "grove_warden" : (var1.contains("silo_guardian") ? "silo_guardian" : "none"))
            )
            : var0;
        return !s.equals("none") && var1.contains(s) ? s : null;
    }

    String bossId(String var1) {
        return resolveBoss(this.core.getConfig().getString(this.base(var1) + "label-boss-id", "auto"), this.members(var1));
    }

    static Set<String> healthBarBossIds(ConfigurationSection var0) {
        HashSet hashset = new HashSet<>(List.of("prospektor", "grove_warden", "silo_guardian"));

        for (String s : enabledIds(var0)) {
            String s1 = "objectives." + s + ".";
            String s2 = resolveBoss(var0.getString(s1 + "label-boss-id", "auto"), var0.getStringList(s1 + "enemies"));
            if (s2 != null) {
                hashset.add(s2);
            }
        }

        return hashset;
    }

    boolean isBoss(String var1) {
        return var1.equals("prospektor")
            || var1.equals("grove_warden")
            || var1.equals("silo_guardian")
            || this.enabledIds().stream().anyMatch(var2 -> var1.equals(this.bossId(var2)));
    }

    String finalId() {
        return this.core.getConfig().getString("match.final-objective", "");
    }

    void queue(String var1, String var2) {
        this.titles.add(new String[]{var1, var2});
    }

    void queueProduction(String var1, String var2) {
        this.titles.addFirst(new String[]{var1, var2});
    }

    void clear() {
        this.finalHud.clear();
        this.zones.invalidate();
        this.loot.reset();
        this.waypoints.clear();

        for (Objectives.Ticket objectives$ticket : this.tickets) {
            EnemyChunkTickets.releaseObjective(objectives$ticket.world(), objectives$ticket.x(), objectives$ticket.z(), this.core, this);
        }

        this.tickets.clear();
        this.activated.clear();
        this.completed.clear();
        this.inside.clear();
        this.alerts.clear();
        this.titles.clear();
        this.nextTitle = 0L;
    }

    void close() {
        this.clear();
    }

    private boolean cycle(String var1, Set<String> var2, Set<String> var3) {
        if (var3.contains(var1)) {
            return false;
        }

        if (!var2.add(var1)) {
            return true;
        }

        for (String s : this.effectiveRequires(var1)) {
            if (this.cycle(s, var2, var3)) {
                return true;
            }
        }

        var2.remove(var1);
        var3.add(var1);
        return false;
    }

    String validate() {
        var set = this.enabledIds();
        if (this.ids().isEmpty()) {
            return null;
        }

        if (set.isEmpty()) {
            return "No enabled objectives; enable at least one objective before starting.";
        }

        if (!set.contains(this.finalId())) {
            return "Set an enabled final objective with /rustfall objective final <id>.";
        }

        HashSet hashset = new HashSet();

        for (String s : set) {
            String s1 = this.base(s);
            Location location = this.core.point(s1 + "pos1");
            Location location1 = this.core.point(s1 + "pos2");
            if (this.zones.has(s) ? this.zones.valid(s) : location != null && location1 != null && location.getWorld().equals(location1.getWorld())) {
                if (this.members(s).isEmpty()) {
                    return s + ": assign at least one enemy";
                }

                String s2 = this.bossId(s);
                if (s2 != null && this.enemies.exists(s2)) {
                    if (this.enemies.spawnPoints(s2).size() != 1) {
                        return s + ": boss must have exactly one spawn: " + s2;
                    }

                    for (String s3 : this.members(s)) {
                        if (!hashset.add(s3)) {
                            return "Enemy assigned more than once: " + s3;
                        }

                        if (!this.enemies.ready(s3)) {
                            return "Enemy missing or spawn invalid: " + s3;
                        }
                    }

                    for (String s4 : this.effectiveRequires(s)) {
                        if (!set.contains(s4)) {
                            return "Unknown prerequisite: " + s4;
                        }
                    }

                    if (this.cycle(s, new HashSet<>(), new HashSet<>())) {
                        return "Circular prerequisites: " + s;
                    }
                    continue;
                }

                return s + ": designate an assigned boss with /rustfall objective " + s + " boss <enemy-id>";
            }

            return s + ": set a valid polygon or both zone corners";
        }

        return this.loot.validate(this.finalId());
    }

    void start() {
        this.clear();
        this.activate();
    }

    private void activate() {
        for (String s : this.enabledIds()) {
            if (!this.activated.contains(s) && this.completed.containsAll(this.effectiveRequires(s))) {
                for (String s1 : this.members(s)) {
                    this.pin(s1);
                    this.enemies.activate(s1);
                }

                this.activated.add(s);
                if (!this.effectiveRequires(s).isEmpty()) {
                    this.queue("§aOBJECTIVE UNLOCKED", "§f" + this.name(s));
                }
            }
        }
    }

    void defeated(String var1, String var2) {
        if (this.core.isRunning()) {
            for (String s : List.copyOf(this.activated)) {
                if (var1.equals(this.bossId(s)) && this.enemies.completed(var1) && this.completed.add(s)) {
                    this.inside.remove(s);
                    if (s.equals(this.finalId())) {
                        this.core.finishMatch(this.name(s));
                        return;
                    }

                    this.queue("§aOBJECTIVE CLEARED", "§f" + this.name(s) + " — " + var2 + " defeated");
                    this.core.generatorObjectiveCompleted(s);

                    try {
                        if (this.loot.release(s)) {
                            for (Player player : Bukkit.getOnlinePlayers()) {
                                player.sendMessage("§6" + var2 + " defeated — reward caches unlocked! Collect the loot.");
                            }
                        }

                        this.activate();
                    } catch (RuntimeException runtimeexception) {
                        this.core.matchFailure(runtimeexception);
                    }

                    return;
                }
            }
        }
    }

    static boolean entered(Set<String> var0, Set<String> var1, String var2) {
        return var1.contains(var2) && !var0.contains(var2);
    }

    private void tick() {
        this.finalHud.tick(this);
        long i = System.currentTimeMillis();
        if (this.core.isRunning()) {
            for (String s : this.enabledIds()) {
                if (this.activated.contains(s) && !this.completed.contains(s)) {
                    String s1 = this.base(s);
                    HashSet hashset = new HashSet();

                    for (Player player : Bukkit.getOnlinePlayers()) {
                        if (!player.isDead()
                            && player.getGameMode() == GameMode.SURVIVAL
                            && (
                                this.zones.has(s)
                                    ? this.zones.contains(s, player.getLocation())
                                    : this.core.inBox(player, this.core.point(s1 + "pos1"), this.core.point(s1 + "pos2"))
                            )) {
                            String s2 = this.core.matchSide(player);
                            if (!s2.isEmpty()) {
                                hashset.add(s2);
                            }
                        }
                    }

                    Set set = this.inside.getOrDefault(s, Set.of());

                    for (String s4 : List.of("red", "blue")) {
                        if (entered(set, hashset, s4)) {
                            String s3 = s + ":" + s4;
                            if (i >= this.alerts.getOrDefault(s3, 0L)) {
                                this.alerts.put(s3, i + 1000L * this.core.getConfig().getInt(s1 + "cooldown", 60));
                                this.queue(
                                    "§cOBJECTIVE UNDER ATTACK", (s4.equals("red") ? "§c" : "§9") + this.core.teamName(s4) + " §fis raiding " + this.name(s)
                                );
                            }
                        }
                    }

                    this.inside.put(s, hashset);
                }
            }

            if (i >= this.nextTitle && !this.titles.isEmpty()) {
                String[] astring = this.titles.remove();
                this.core.screen(astring[0], astring[1]);
                this.nextTitle = i + 3500L;
            }
        }
    }

    Component occupation(String var1) {
        if (!this.core.isRunning()) {
            return Component.text("Awaiting match", NamedTextColor.GRAY);
        } else if (this.completed.contains(var1)) {
            return Component.text("OBJECTIVE CLEARED", NamedTextColor.GREEN);
        } else if (!this.activated.contains(var1)) {
            return Component.text("LOCKED", NamedTextColor.GRAY);
        } else {
            Set set = this.inside.getOrDefault(var1, Set.of());
            if (set.contains("red") && set.contains("blue")) {
                return Component.text("CONTESTED", NamedTextColor.YELLOW);
            } else if (set.contains("red")) {
                return Component.text(this.core.teamName("red") + " RAIDING", NamedTextColor.RED);
            } else {
                return set.contains("blue")
                    ? Component.text(this.core.teamName("blue") + " RAIDING", NamedTextColor.BLUE)
                    : Component.text("Unoccupied", NamedTextColor.GRAY);
            }
        }
    }

    Component bossStatus(String var1) {
        String s = this.bossId(var1);
        if (s == null || !this.enemies.exists(s)) {
            return null;
        } else if (this.core.isRunning() && !this.activated.contains(var1)) {
            return Component.text("Boss: locked", NamedTextColor.GRAY);
        } else if (this.enemies.completed(s)) {
            return Component.text("Boss defeated", NamedTextColor.GRAY);
        } else {
            return (Component)(this.enemies.active(s)
                ? FinalHud.label(Component.text("Boss alive", NamedTextColor.GREEN), this, var1)
                : Component.text("Boss not spawned", NamedTextColor.GRAY));
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        if (var2.length >= 2 && !var2[1].equals("list")) {
            if (var2.length == 4 && this.ids().contains(var2[1]) && var2[2].equals("enemy") && var2[3].equals("list")) {
                var1.sendMessage(var2[1] + " | enemies=" + this.members(var2[1]) + " | boss=" + Objects.toString(this.bossId(var2[1]), "UNSET"));
                return true;
            }

            if (this.core.isRunning()) {
                var1.sendMessage("End match before editing objectives.");
                return true;
            }

            if (var2[1].equals("final") && var2.length == 3 && this.ids().contains(var2[2])) {
                if (!this.enabledIds().contains(var2[2])) {
                    var1.sendMessage("Enable that objective before assigning it as final.");
                    return true;
                } else {
                    this.core.getConfig().set("match.final-objective", var2[2]);
                    this.core.saveConfig();
                    var1.sendMessage("Final objective set to " + var2[2]);
                    return true;
                }
            } else if (var2[1].equals("create") && var2.length >= 4) {
                String s3 = var2[2];
                if (s3.matches("[a-z][a-z0-9_-]{0,39}") && !this.ids().contains(s3) && !Set.of("create", "list", "final").contains(s3)) {
                    this.core.getConfig().set(this.base(s3) + "name", String.join(" ", Arrays.copyOfRange(var2, 3, var2.length)));
                    this.core.saveConfig();
                    return true;
                } else {
                    var1.sendMessage("Invalid or duplicate objective ID");
                    return true;
                }
            } else {
                if (var2.length < 3 || !this.ids().contains(var2[1])) {
                    var1.sendMessage(
                        "/rustfall objective create <id> <name> | list | final <id> | <id> <pos1|pos2|enemy|removeenemy|requires|label|labeltext|labelrange|labelbelow|labelscale|labelcolor|labelbold|labelbackground|labelbrightness|labelmode|labeldistance|labeloccupation|labelboss|boss|cooldown|wand|addpoint|undo|preview|savezone|addsection|sections|removesection|replacesection|previewall|miny|maxy|clearzone|loot|enable|disable|delete>"
                    );
                    return true;
                }

                if (Set.of("enable", "disable", "delete", "remove").contains(var2[2])) {
                    String s2 = var2[1];
                    String s4 = var2[2];
                    if (!s4.equals("delete") && !s4.equals("remove")) {
                        if (var2.length != 3) {
                            var1.sendMessage("Use /rustfall objective " + s2 + " " + s4);
                            return true;
                        }

                        boolean flag1 = s4.equals("enable");
                        this.core.getConfig().set(this.base(s2) + "enabled", flag1);
                        this.core.saveConfig();
                        var1.sendMessage(
                            "Objective " + s2 + " " + (flag1 ? "enabled." : "disabled; its prerequisites are temporarily bypassed by other objectives.")
                        );
                        if (!flag1 && s2.equals(this.finalId())) {
                            var1.sendMessage("Select another enabled final objective before starting, or re-enable this one.");
                        }
                    } else {
                        if (var2.length != 4 || !var2[3].equals("confirm")) {
                            var1.sendMessage("Use /rustfall objective " + s2 + " delete confirm (permanent; back up config first).");
                            return true;
                        }

                        boolean flag = s2.equals(this.finalId());
                        this.zones.remove(s2);
                        removeConfiguration(this.core.getConfig(), s2);
                        this.core.saveConfig();
                        var1.sendMessage(
                            "Deleted objective " + s2 + " and removed its prerequisite references. Enemy definitions, loot pools and world blocks preserved."
                        );
                        if (flag) {
                            var1.sendMessage("Final objective cleared. Select another enabled final objective before starting.");
                        }
                    }

                    return true;
                } else {
                    if (var2[2].equals("loot")) {
                        return this.loot.objectiveCommand(var1, var2);
                    }

                    if (this.zones.command(var1, var2)) {
                        return true;
                    }

                    String s1 = this.base(var2[1]);

                    try {
                        switch (var2[2]) {
                            case "pos1":
                            case "pos2":
                            case "label":
                                if (!(var1 instanceof Player player)) {
                                    throw new IllegalArgumentException();
                                }

                                if (!var2[2].equals("label")) {
                                    this.zones.remove(var2[1]);
                                }

                                this.core.store(s1 + var2[2], player.getLocation());
                                break;
                            case "labeltext":
                                if (var2.length < 4) {
                                    throw new IllegalArgumentException();
                                }

                                this.core.getConfig().set(s1 + "label-text", String.join(" ", Arrays.copyOfRange(var2, 3, var2.length)));
                                break;
                            case "labelscale":
                                if (var2.length != 4) {
                                    throw new IllegalArgumentException();
                                }

                                double d0 = Double.parseDouble(var2[3]);
                                if (Double.isFinite(d0) && !(d0 < 0.25) && !(d0 > 20.0)) {
                                    this.core.getConfig().set(s1 + "label-scale", d0);
                                    break;
                                }

                                throw new IllegalArgumentException();
                            case "labelcolor":
                                if (var2.length != 4) {
                                    throw new IllegalArgumentException();
                                }

                                String s6 = var2[3].toLowerCase(Locale.ROOT);
                                if (NamedTextColor.NAMES.value(s6) == null) {
                                    throw new IllegalArgumentException();
                                }

                                this.core.getConfig().set(s1 + "label-color", s6);
                                break;
                            case "labelmode":
                                if (var2.length == 4 && Set.of("dynamic", "static", "off").contains(var2[3])) {
                                    this.core.getConfig().set(s1 + "label-mode", var2[3]);
                                    break;
                                }

                                throw new IllegalArgumentException();
                            case "boss":
                                if (var2.length != 4
                                    || !Set.of("auto", "none").contains(var2[3]) && (!this.members(var2[1]).contains(var2[3]) || !this.enemies.exists(var2[3]))
                                    )
                                 {
                                    throw new IllegalArgumentException();
                                }

                                this.core.getConfig().set(s1 + "label-boss-id", var2[3]);
                                break;
                            case "labeldistance":
                            case "labeloccupation":
                            case "labelboss":
                                if (var2.length == 4 && Set.of("on", "off").contains(var2[3])) {
                                    FileConfiguration fileconfiguration = this.core.getConfig();

                                    fileconfiguration.set(s1 + switch (var2[2]) {
                                        case "labeldistance" -> "label-distance";
                                        case "labeloccupation" -> "label-occupation";
                                        default -> "label-boss";
                                    }, var2[3].equals("on"));
                                    break;
                                }

                                throw new IllegalArgumentException();
                            case "labelbold":
                            case "labelbackground":
                                if (var2.length == 4 && Set.of("on", "off").contains(var2[3])) {
                                    this.core.getConfig().set(s1 + (var2[2].equals("labelbold") ? "label-bold" : "label-background"), var2[3].equals("on"));
                                    break;
                                }

                                throw new IllegalArgumentException();
                            case "labelbrightness":
                                if (var2.length != 4) {
                                    throw new IllegalArgumentException();
                                }

                                int j = Integer.parseInt(var2[3]);
                                if (j >= 0 && j <= 15) {
                                    this.core.getConfig().set(s1 + "label-brightness", j);
                                    break;
                                }

                                throw new IllegalArgumentException();
                            case "removeenemy":
                                if (var2.length != 4) {
                                    var1.sendMessage("Use /rustfall objective " + var2[1] + " removeenemy <enemy-id>");
                                    return true;
                                }

                                boolean flag2 = var2[3].equals(this.bossId(var2[1]));
                                if (!removeEnemyAssignment(this.core.getConfig(), var2[1], var2[3])) {
                                    var1.sendMessage("Enemy " + var2[3] + " is not assigned to " + var2[1] + ".");
                                    return true;
                                }

                                this.core.saveConfig();
                                var1.sendMessage("Removed " + var2[3] + " from " + var2[1] + ". Enemy spawnpoints and settings preserved.");
                                if (flag2) {
                                    var1.sendMessage("Boss unset. Assign a new boss before starting a match.");
                                }

                                return true;
                            case "enemy":
                            case "requires":
                                if (var2.length != 4) {
                                    throw new IllegalArgumentException();
                                }

                                String s5 = s1 + (var2[2].equals("enemy") ? "enemies" : "requires");
                                List list = this.core.getConfig().getStringList(s5);
                                if (var2[3].equals("none")) {
                                    list.clear();
                                } else if (!list.contains(var2[3])) {
                                    if (var2[2].equals("enemy")) {
                                        if (!this.enemies.exists(var2[3])) {
                                            var1.sendMessage("Unknown enemy: " + var2[3]);
                                            return true;
                                        }

                                        String s7 = assignmentConflict(this.core.getConfig(), var2[1], var2[3]);
                                        if (s7 != null) {
                                            var1.sendMessage("Enemy already assigned to " + s7 + ". Remove it there first with removeenemy.");
                                            return true;
                                        }
                                    }

                                    list.add(var2[3]);
                                }

                                this.core.getConfig().set(s5, list);
                                break;
                            case "labelrange":
                            case "labelbelow":
                            case "cooldown":
                                if (var2.length != 4) {
                                    throw new IllegalArgumentException();
                                }

                                int i = Integer.parseInt(var2[3]);
                                if (i >= 1 && i <= 1000) {
                                    FileConfiguration fileconfiguration1 = this.core.getConfig();

                                    fileconfiguration1.set(s1 + switch (var2[2]) {
                                        case "labelrange" -> "label-range";
                                        case "labelbelow" -> "label-below";
                                        default -> "cooldown";
                                    }, i);
                                    break;
                                }

                                throw new IllegalArgumentException();
                            default:
                                throw new IllegalArgumentException();
                        }

                        this.core.saveConfig();
                        var1.sendMessage("Objective setting saved.");
                    } catch (IllegalArgumentException illegalargumentexception) {
                        var1.sendMessage("Invalid objective setting. Use /rustfall objective for help.");
                    }

                    return true;
                }
            }
        } else {
            for (String s : this.ids()) {
                var1.sendMessage(
                    s
                        + " — "
                        + this.name(s)
                        + (this.enabledIds().contains(s) ? " | ENABLED" : " | DISABLED")
                        + " | enemies="
                        + this.members(s)
                        + " | boss="
                        + Objects.toString(this.bossId(s), "UNSET")
                        + " | requires="
                        + this.requires(s)
                        + (s.equals(this.finalId()) ? " | FINAL" : "")
                );
            }

            return true;
        }
    }

    private record Ticket(World world, int x, int z) {
    }
}
