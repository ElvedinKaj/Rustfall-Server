package rustfall;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public final class RustfallCore extends JavaPlugin implements Listener {
    private EnemyRegistry enemies;
    private Arsenal arsenal;
    private Traders traders;
    private PvpLoot pvpLoot;
    BreachZones breaches;
    private TacticalArmor tacticalArmor;
    private Objectives objectives;
    private ResourceGenerators generators;
    private Map<UUID, String> matchRoster = Map.of();
    private int remaining = -1;
    private Map<UUID, String> roster = Map.of();
    private boolean running;
    private final Map<UUID, RustfallCore.Playback> playback = new HashMap<>();
    private final Map<String, Integer> discs = Map.ofEntries(
        Map.entry("13", 178),
        Map.entry("cat", 185),
        Map.entry("blocks", 345),
        Map.entry("chirp", 185),
        Map.entry("far", 174),
        Map.entry("mall", 197),
        Map.entry("mellohi", 96),
        Map.entry("stal", 150),
        Map.entry("strad", 188),
        Map.entry("ward", 251),
        Map.entry("11", 71),
        Map.entry("wait", 238),
        Map.entry("pigstep", 149),
        Map.entry("otherside", 195),
        Map.entry("5", 178),
        Map.entry("relic", 218),
        Map.entry("creator", 176),
        Map.entry("creator_music_box", 73),
        Map.entry("precipice", 299)
    );

    boolean traderSafe(Location var1) {
        return this.traders != null && this.traders.inside(var1);
    }

    void ensureEnemyLoot(String var1) {
        this.objectives.loot.ensureEnemyPool(var1);
    }

    void customEnemyDrops(String var1, List<ItemStack> var2) {
        this.objectives.loot.enemyDrops(var1, var2);
    }

    boolean arsenalShot(Player var1) {
        return this.arsenal != null && this.arsenal.shooting.contains(var1.getUniqueId());
    }

    boolean reactionPoint(String var1, Location var2, Location var3) {
        return this.objectives == null || this.objectives.reactionPoint(var1, var2, var3);
    }

    boolean reactionAllies(String var1, String var2) {
        return this.objectives == null || this.objectives.reactionAllies(var1, var2);
    }

    boolean spawnSupportEnemy(String var1, Location var2) {
        return this.enemies != null && this.enemies.spawnSupport(var1, var2);
    }

    void prepareLootItem(ItemStack var1) {
        this.arsenal.prepareLootItem(var1);
    }

    boolean enemyLootCommand(CommandSender var1, String var2, String[] var3) {
        return this.objectives.loot.enemyCommand(var1, var2, var3);
    }

    Set<String> lootPools() {
        return this.objectives.loot.pools();
    }

    void generatorObjectiveCompleted(String var1) {
        this.generators.completed(var1);
    }

    void generatorAnnouncement(String var1, String var2) {
        this.objectives.queueProduction(var1, var2);
    }

    boolean isRunning() {
        return this.running;
    }

    String matchSide(Player var1) {
        return this.matchRoster.getOrDefault(var1.getUniqueId(), "");
    }

    String teamName(String var1) {
        return this.id(var1);
    }

    void screen(String var1, String var2) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendTitle(var1, var2, 5, 60, 5);
        }
    }

    void enemyDefeated(String var1, String var2) {
        if (this.enemies.recordDeath(var1)) {
            if (this.running) {
                this.objectives.defeated(var1, var2);
            } else if (this.objectives.isBoss(var1)) {
                this.screen("§6BOSS DEFEATED", "§f" + var2);
            }
        }
    }

    private Location lobbyReturn() {
        Location location = this.point("match.lobby");
        return location != null ? location : Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    private void clearInventory(Player var1) {
        var1.getInventory().clear();
        var1.getInventory().setArmorContents(new ItemStack[4]);
        var1.getInventory().setItemInOffHand(null);
        var1.setItemOnCursor(null);
    }

    private void returnPlayer(Player var1) {
        if (!var1.isDead() && var1.teleport(this.lobbyReturn())) {
            this.clearInventory(var1);
            this.getConfig().set("match.pending-return." + var1.getUniqueId(), null);
            this.saveConfig();
        }
    }

    void matchFailure(RuntimeException var1) {
        this.getLogger().log(Level.SEVERE, "Objective activation failed", var1);
        this.screen("§cMATCH ABORTED", "§fObjective spawn failed");
        this.endMatch();
    }

    void finishMatch(String var1) {
        this.screen("§6MATCH COMPLETE", "§f" + var1 + " defeated!");
        this.endMatch();
    }

    private void endMatch() {
        SpawnPrivacy.endMatch();
        BubbleShields.clear();
        PvpGrace.clear();
        if (this.arsenal != null) {
            this.arsenal.throwables.clear();
        }

        if (this.traders != null) {
            this.traders.reset();
        }

        if (this.pvpLoot != null) {
            this.pvpLoot.reset();
        }

        this.breaches.restoreAll();

        for (UUID uuid : this.matchRoster.keySet()) {
            this.getConfig().set("match.pending-return." + uuid, true);
        }

        this.running = false;
        this.getConfig().set("running", false);
        this.getConfig().set("enabled", false);
        this.getConfig().set("match.roster", null);
        this.matchRoster = Map.of();
        this.remaining = -1;
        this.roster = Map.of();
        this.enemies.resetAll();
        this.generators.clear();
        this.objectives.clear();
        this.saveConfig();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (this.getConfig().getBoolean("match.pending-return." + player.getUniqueId())) {
                this.returnPlayer(player);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void respawn(PlayerRespawnEvent var1) {
        if (!SpawnPrivacy.prepare(this, var1)) {
            Player player = var1.getPlayer();
            if (!this.running || this.matchSide(player).isEmpty()) {
                if (this.getConfig().getBoolean("match.pending-return." + player.getUniqueId()) || !this.running) {
                    var1.setRespawnLocation(this.lobbyReturn());
                    if (this.getConfig().getBoolean("match.pending-return." + player.getUniqueId())) {
                        Bukkit.getScheduler().runTask(this, () -> this.returnPlayer(player));
                    }
                }
            } else if (!var1.isBedSpawn() && !var1.isAnchorSpawn()) {
                Location location = this.point("teams." + this.matchSide(player) + ".start");
                if (location != null) {
                    var1.setRespawnLocation(location);
                }
            }
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent var1) {
        Player player = var1.getPlayer();
        if (this.getConfig().getBoolean("match.pending-return." + player.getUniqueId())) {
            Bukkit.getScheduler().runTask(this, () -> this.returnPlayer(player));
        }
    }

    private boolean muted(Player var1) {
        return this.getConfig().getBoolean("music-muted." + var1.getUniqueId());
    }

    private void stopMusic(Player var1) {
        RustfallCore.Playback rustfallcore$playback = this.playback.remove(var1.getUniqueId());
        if (rustfallcore$playback != null) {
            var1.stopSound(rustfallcore$playback.sound(), SoundCategory.RECORDS);
        }
    }

    @Override
    public void onDisable() {
        SpawnPrivacy.endMatch();
        BubbleShields.clear();
        PvpGrace.clear();
        if (this.traders != null) {
            this.traders.close();
        }

        if (this.breaches != null) {
            this.breaches.restoreAll();
        }

        if (this.tacticalArmor != null) {
            this.tacticalArmor.close();
        }

        if (this.generators != null) {
            this.generators.clear();
        }

        if (this.arsenal != null) {
            this.arsenal.close();
        }

        if (this.objectives != null) {
            this.objectives.close();
        }

        if (this.enemies != null) {
            this.enemies.clearAll();
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            this.stopMusic(player);
        }
    }

    private void musicTick() {
        HashSet hashset = new HashSet();
        long i = System.currentTimeMillis();

        for (Player player : Bukkit.getOnlinePlayers()) {
            hashset.add(player.getUniqueId());
            String s = null;
            String s1 = null;
            Location location = null;
            if (!this.muted(player) && !this.running) {
                for (String s2 : List.of("red", "blue", "main")) {
                    String s3 = "music." + s2;
                    Location location1 = this.point(s3 + ".pos1");
                    Location location2 = this.point(s3 + ".pos2");
                    if (location1 == null && location2 == null && !s2.equals("main")) {
                        location1 = this.point("teams." + s2 + ".pos1");
                        location2 = this.point("teams." + s2 + ".pos2");
                    }

                    Location location3 = this.point(s3 + ".source");
                    String s4 = this.getConfig().getString(s3 + ".sound");
                    if (this.getConfig().getBoolean(s3 + ".enabled")
                        && s4 != null
                        && location3 != null
                        && location3.getWorld().equals(player.getWorld())
                        && this.inBox(player, location1, location2)) {
                        s = s2;
                        s1 = s4;
                        location = location3;
                        break;
                    }
                }
            }

            RustfallCore.Playback rustfallcore$playback = this.playback.get(player.getUniqueId());
            if (s == null) {
                this.stopMusic(player);
            } else if (rustfallcore$playback == null
                || !rustfallcore$playback.zone().equals(s)
                || !rustfallcore$playback.sound().equals(s1)
                || i >= rustfallcore$playback.until()) {
                this.stopMusic(player);
                String s5 = "music." + s;
                player.playSound(location, s1, SoundCategory.RECORDS, (float)this.getConfig().getDouble(s5 + ".volume"), 1.0F);
                this.playback.put(player.getUniqueId(), new RustfallCore.Playback(s, s1, i + 1000L * Math.max(1, this.getConfig().getInt(s5 + ".seconds"))));
            }
        }

        this.playback.keySet().retainAll(hashset);
    }

    private void refreshMusic() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.stopMusic(player);
        }
    }

    boolean inBox(Player var1, Location var2, Location var3) {
        Location location = var1.getLocation();
        return var2 != null && var3 != null && var2.getWorld().equals(var3.getWorld()) && var2.getWorld().equals(location.getWorld())
            ? this.between(location.getBlockX(), var2.getBlockX(), var3.getBlockX())
                && this.between(location.getBlockY(), var2.getBlockY(), var3.getBlockY())
                && this.between(location.getBlockZ(), var2.getBlockZ(), var3.getBlockZ())
            : false;
    }

    private void giveKit(Player var1, String var2) {
        this.clearInventory(var1);
        String s = "kits." + var2;

        for (int i = 0; i < 41; i++) {
            ItemStack itemstack = this.getConfig().getItemStack(s + ".slot-" + i);
            if (itemstack != null && !itemstack.getType().isAir()) {
                var1.getInventory().setItem(i, itemstack.clone());
            }
        }
    }

    private Team resolveTeam(String var1) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(var1);
        if (team != null) {
            return team;
        }

        ArrayList arraylist = new ArrayList();

        for (Team team1 : scoreboard.getTeams()) {
            if (team1.getName().equalsIgnoreCase(var1) || var1.equalsIgnoreCase(ChatColor.stripColor(team1.getDisplayName()))) {
                arraylist.add(team1);
            }
        }

        return arraylist.size() == 1 ? (Team)arraylist.get(0) : null;
    }

    private boolean musicCommand(CommandSender var1, String[] var2) {
        if (var2.length == 1 || var2.length == 2 && List.of("on", "off", "toggle").contains(var2[1].toLowerCase(Locale.ROOT))) {
            if (var1 instanceof Player player) {
                String s2 = var2.length == 1 ? "toggle" : var2[1].toLowerCase(Locale.ROOT);
                boolean flag = s2.equals("off") || s2.equals("toggle") && !this.muted(player);
                this.getConfig().set("music-muted." + player.getUniqueId(), flag);
                this.saveConfig();
                this.stopMusic(player);
                var1.sendMessage("Lobby music " + (flag ? "OFF" : "ON"));
                return true;
            } else {
                var1.sendMessage("Players only.");
                return true;
            }
        } else {
            if (!var1.hasPermission("rustfall.admin")) {
                var1.sendMessage("You do not have permission.");
                return true;
            }

            if (var2.length >= 3 && List.of("red", "blue", "main").contains(var2[1])) {
                String s = "music." + var2[1];
                String s1 = var2[2];
                if (s1.equals("status")) {
                    var1.sendMessage(
                        var2[1]
                            + ": enabled="
                            + this.getConfig().getBoolean(s + ".enabled")
                            + ", sound="
                            + this.getConfig().getString(s + ".sound")
                            + ", volume="
                            + this.getConfig().getDouble(s + ".volume")
                            + ", duration="
                            + this.getConfig().getInt(s + ".seconds")
                            + ", source="
                            + (this.point(s + ".source") != null)
                    );
                    return true;
                }

                try {
                    switch (s1) {
                        case "pos1":
                        case "pos2":
                        case "source":
                            if (!(var1 instanceof Player player1)) {
                                var1.sendMessage("Run in game.");
                                return true;
                            }

                            this.store(s + "." + s1, player1.getLocation());
                            break;
                        case "disc":
                            if (var2.length < 4) {
                                throw new IllegalArgumentException();
                            }

                            String s3 = var2[3].toLowerCase(Locale.ROOT).replace("music_disc_", "");
                            int j = var2.length > 4 ? Integer.parseInt(var2[4]) : this.discs.getOrDefault(s3, 0);
                            if (s3.matches("[a-z0-9_]+") && j >= 1 && j <= 3600) {
                                this.getConfig().set(s + ".sound", "minecraft:music_disc." + s3);
                                this.getConfig().set(s + ".seconds", j);
                                break;
                            }

                            throw new IllegalArgumentException();
                        case "sound":
                            if (var2.length == 5 && var2[3].matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                                int k = Integer.parseInt(var2[4]);
                                if (k >= 1 && k <= 3600) {
                                    this.getConfig().set(s + ".sound", var2[3]);
                                    this.getConfig().set(s + ".seconds", k);
                                    break;
                                }

                                throw new IllegalArgumentException();
                            }

                            throw new IllegalArgumentException();
                        case "volume":
                            if (var2.length != 4) {
                                throw new IllegalArgumentException();
                            }

                            double d0 = Double.parseDouble(var2[3]);
                            if (Double.isFinite(d0) && !(d0 < 0.0) && !(d0 > 4.0)) {
                                this.getConfig().set(s + ".volume", d0);
                                break;
                            }

                            throw new IllegalArgumentException();
                        case "duration":
                            if (var2.length != 4) {
                                throw new IllegalArgumentException();
                            }

                            int i = Integer.parseInt(var2[3]);
                            if (i >= 1 && i <= 3600) {
                                this.getConfig().set(s + ".seconds", i);
                                break;
                            }

                            throw new IllegalArgumentException();
                        case "enable":
                        case "disable":
                            this.getConfig().set(s + ".enabled", s1.equals("enable"));
                            break;
                        default:
                            throw new IllegalArgumentException();
                    }
                } catch (IllegalArgumentException illegalargumentexception) {
                    var1.sendMessage("Invalid music setting. Disc: <name> [seconds]; sound: <namespace:key> <seconds>; volume: 0–4; duration: 1–3600.");
                    return true;
                }

                this.saveConfig();
                this.refreshMusic();
                var1.sendMessage("Saved music " + var2[1] + " " + s1);
                return true;
            } else {
                var1.sendMessage("/rustfall music <red|blue|main> <pos1|pos2|source|disc|sound|volume|duration|enable|disable|status>");
                return true;
            }
        }
    }

    private List<String> respawnKitLegacyTab(CommandSender var1, Command var2, String var3, String[] var4) {
        ArrayList<String> arraylist = new ArrayList<>();
        if (var4.length == 1) {
            arraylist.addAll(
                var1.hasPermission("rustfall.admin")
                    ? List.of(
                        "enemy",
                        "objective",
                        "breach",
                        "loot",
                        "weapon",
                        "ammo",
                        "armor",
                        "smelt",
                        "generator",
                        "trader",
                        "pvploot",
                        "performance",
                        "match",
                        "music",
                        "setkit",
                        "clearkit",
                        "teams",
                        "team",
                        "lobby",
                        "setspawn",
                        "status",
                        "countdown",
                        "enable",
                        "disable",
                        "reset",
                        "help"
                    )
                    : List.of("music", "armor")
            );
        } else if (var4[0].equals("music")) {
            if (var4.length == 2) {
                arraylist.addAll(List.of("on", "off", "toggle"));
                if (var1.hasPermission("rustfall.admin")) {
                    arraylist.addAll(List.of("main", "red", "blue"));
                }
            } else if (var1.hasPermission("rustfall.admin") && var4.length == 3) {
                arraylist.addAll(List.of("pos1", "pos2", "source", "disc", "sound", "volume", "duration", "enable", "disable", "status"));
            } else if (var1.hasPermission("rustfall.admin") && var4.length == 4 && var4[2].equals("disc")) {
                arraylist.addAll(this.discs.keySet());
            }
        } else if (var1.hasPermission("rustfall.admin")) {
            if (var4[0].equals("enemy")) {
                arraylist.addAll(this.enemies.complete(var4));
            }

            if (var4[0].equals("objective")) {
                if (var4.length == 2) {
                    arraylist.addAll(this.objectives.ids());
                    arraylist.addAll(List.of("create", "list", "final"));
                }

                if (var4.length == 3 && this.objectives.ids().contains(var4[1])) {
                    arraylist.addAll(
                        List.of(
                            "pos1",
                            "pos2",
                            "enemy",
                            "removeenemy",
                            "requires",
                            "label",
                            "labeltext",
                            "labelrange",
                            "labelbelow",
                            "labelscale",
                            "labelcolor",
                            "labelbold",
                            "labelbackground",
                            "labelbrightness",
                            "labelmode",
                            "labeldistance",
                            "labeloccupation",
                            "labelboss",
                            "boss",
                            "cooldown",
                            "wand",
                            "addpoint",
                            "undo",
                            "preview",
                            "savezone",
                            "addsection",
                            "sections",
                            "removesection",
                            "replacesection",
                            "previewall",
                            "miny",
                            "maxy",
                            "clearzone",
                            "loot",
                            "enable",
                            "disable",
                            "delete",
                            "remove"
                        )
                    );
                }

                if (var4.length == 4 && this.objectives.ids().contains(var4[1])) {
                    if (List.of("labelbold", "labelbackground", "labeldistance", "labeloccupation", "labelboss").contains(var4[2])) {
                        arraylist.addAll(List.of("on", "off"));
                    }

                    if (Set.of("delete", "remove").contains(var4[2])) {
                        arraylist.add("confirm");
                    }

                    if (var4[2].equals("labelmode")) {
                        arraylist.addAll(List.of("dynamic", "static", "off"));
                    }

                    if (var4[2].equals("removeenemy")) {
                        arraylist.addAll(this.getConfig().getStringList("objectives." + var4[1] + ".enemies"));
                    }

                    if (var4[2].equals("enemy")) {
                        arraylist.addAll(List.of("list", "none"));

                        for (String s : this.enemies.ids()) {
                            if (Objectives.assignmentConflict(this.getConfig(), var4[1], s) == null) {
                                arraylist.add(s);
                            }
                        }
                    }

                    if (var4[2].equals("boss")) {
                        arraylist.addAll(List.of("auto", "none"));
                        arraylist.addAll(this.getConfig().getStringList("objectives." + var4[1] + ".enemies"));
                    }

                    if (var4[2].equals("labelcolor")) {
                        arraylist.addAll(
                            List.of(
                                "black",
                                "dark_blue",
                                "dark_green",
                                "dark_aqua",
                                "dark_red",
                                "dark_purple",
                                "gold",
                                "gray",
                                "dark_gray",
                                "blue",
                                "green",
                                "aqua",
                                "red",
                                "light_purple",
                                "yellow",
                                "white"
                            )
                        );
                    }
                }

                if (var4.length == 3 && var4[1].equals("final")) {
                    arraylist.addAll(this.objectives.enabledIds());
                }
            }

            if (var4[0].equals("match") && var4.length == 2) {
                arraylist.addAll(List.of("setlobby", "worldspawn", "start", "end"));
            }

            if (var4.length == 2 && List.of("team", "lobby", "setspawn", "setkit", "clearkit").contains(var4[0])) {
                arraylist.addAll(List.of("red", "blue"));
            }

            if (var4.length == 3 && var4[0].equals("team")) {
                for (Team team : Bukkit.getScoreboardManager().getMainScoreboard().getTeams()) {
                    arraylist.add(team.getName());
                }
            }

            if (var4.length == 3 && var4[0].equals("lobby")) {
                arraylist.addAll(List.of("pos1", "pos2"));
            }
        }

        if (var1.hasPermission("rustfall.admin")) {
            if (var4[0].equals("loot")) {
                if (var4.length == 2) {
                    arraylist.addAll(List.of("create", "editor", "preview", "copy", "replace", "empty", "clear", "list"));
                }

                if (var4.length == 3 && List.of("editor", "preview", "copy", "replace", "empty", "clear").contains(var4[1])) {
                    arraylist.addAll(this.objectives.loot.pools());
                }

                if (var4.length == 4 && List.of("copy", "replace").contains(var4[1])) {
                    for (String s2 : this.objectives.loot.pools()) {
                        if (!s2.equals(var4[2])) {
                            arraylist.add(s2);
                        }
                    }
                }

                if (var4.length == 4 && List.of("empty", "clear").contains(var4[1])) {
                    arraylist.add("confirm");
                }

                if (var4.length == 5 && var4[1].equals("copy") && this.objectives.loot.pools().contains(var4[3]) && !var4[2].equals(var4[3])) {
                    arraylist.add("overwrite");
                }

                if (var4.length == 5 && var4[1].equals("replace")) {
                    arraylist.add("confirm");
                }
            }

            if (var4[0].equals("objective") && var4.length >= 4 && var4[2].equals("loot")) {
                if (var4.length == 4) {
                    arraylist.addAll(List.of("wand", "listchests", "preview", "clear", "effectduration"));
                }

                if (var4.length == 5 && var4[3].equals("wand")) {
                    arraylist.addAll(this.objectives.loot.pools());
                }
            }
        }

        if (var4.length == 2 && var4[0].equals("armor")) {
            arraylist.add("selfview");
            if (var1.hasPermission("rustfall.admin")) {
                arraylist.addAll(List.of("on", "off", "status"));
            }
        }

        if (var4.length == 3 && var4[0].equals("armor") && var4[1].equals("selfview")) {
            arraylist.addAll(List.of("on", "off", "status"));
        }

        if (var1.hasPermission("rustfall.admin") && var4.length == 2 && var4[0].equals("smelt")) {
            arraylist.addAll(List.of("on", "off", "status"));
        }

        if (var1.hasPermission("rustfall.admin") && var4[0].equals("breach")) {
            arraylist.addAll(this.breaches.complete(var4));
        }

        if (var1.hasPermission("rustfall.admin") && var4[0].equals("weapon") && var4.length == 3 && List.of("give", "info").contains(var4[1])) {
            arraylist.addAll(List.of("dynamite", "m67", "m18"));
            arraylist.addAll(Arsenal.GUNS.stream().map(Arsenal.Gun::id).toList());
        }

        if (var1.hasPermission("rustfall.admin") && var4[0].equals("generator")) {
            arraylist.addAll(this.generators.complete(var4));
        }

        if (var1.hasPermission("rustfall.admin") && var4[0].equals("trader") && var4.length == 2) {
            arraylist.addAll(Traders.COMMANDS);
        }

        if (var1.hasPermission("rustfall.admin") && var4[0].equals("pvploot") && var4.length == 2) {
            arraylist.addAll(PvpLoot.COMMANDS);
        }

        String s1 = var4[var4.length - 1].toLowerCase(Locale.ROOT);
        return PvpGrace.complete(var1, var4, arraylist.stream().filter(var1x -> var1x.toLowerCase(Locale.ROOT).startsWith(s1)).sorted().toList());
    }

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        this.getConfig().options().copyDefaults(true);
        this.saveConfig();
        this.running = false;
        this.enemies = new EnemyRegistry(this);
        PlaytestBalance.migrate(this);
        SapperPlaytest101.migrate(this);
        this.objectives = new Objectives(this, this.enemies);
        this.generators = new ResourceGenerators(this);

        for (String s : this.enemies.ids()) {
            this.ensureEnemyLoot(s);
        }

        this.objectives.loot.reset();
        this.breaches = new BreachZones(this);
        this.traders = new Traders(this);
        this.pvpLoot = new PvpLoot(this);
        this.arsenal = new Arsenal(this);
        this.tacticalArmor = new TacticalArmor(this);
        new InstantSmelt(this);
        new VanillaMobLoot(this);
        Bukkit.getPluginManager().registerEvents(this, this);
        if (this.getConfig().getBoolean("running")) {
            ConfigurationSection configurationsection = this.getConfig().getConfigurationSection("match.roster");
            if (configurationsection != null) {
                for (String s1 : configurationsection.getKeys(false)) {
                    this.getConfig().set("match.pending-return." + s1, true);
                }
            }

            this.getConfig().set("match.roster", null);
            this.getConfig().set("running", false);
            this.getConfig().set("enabled", false);
            this.enemies.resetAll();
            this.saveConfig();

            for (Player player : Bukkit.getOnlinePlayers()) {
                if (this.getConfig().getBoolean("match.pending-return." + player.getUniqueId())) {
                    this.returnPlayer(player);
                }
            }
        }

        Bukkit.getScheduler().runTaskTimer(this, this::tick, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, this::musicTick, 5L, 5L);
        BubbleShields.install(this);
        SpawnPrivacy.install(this);
    }

    private String id(String var1) {
        return this.getConfig().getString("teams." + var1 + ".id");
    }

    private String side(Player var1) {
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(var1.getName());
        if (team == null) {
            return "";
        }

        for (String s : List.of("red", "blue")) {
            if (team.getName().equals(this.id(s))) {
                return s;
            }
        }

        return "";
    }

    Location point(String var1) {
        if (!this.getConfig().contains(var1 + ".world")) {
            return null;
        }

        World world = Bukkit.getWorld(this.getConfig().getString(var1 + ".world"));
        return world == null
            ? null
            : new Location(
                world,
                this.getConfig().getDouble(var1 + ".x"),
                this.getConfig().getDouble(var1 + ".y"),
                this.getConfig().getDouble(var1 + ".z"),
                (float)this.getConfig().getDouble(var1 + ".yaw"),
                (float)this.getConfig().getDouble(var1 + ".pitch")
            );
    }

    void store(String var1, Location var2) {
        this.getConfig().set(var1 + ".world", var2.getWorld().getName());
        this.getConfig().set(var1 + ".x", var2.getX());
        this.getConfig().set(var1 + ".y", var2.getY());
        this.getConfig().set(var1 + ".z", var2.getZ());
        this.getConfig().set(var1 + ".yaw", var2.getYaw());
        this.getConfig().set(var1 + ".pitch", var2.getPitch());
        this.saveConfig();
    }

    private boolean inside(Player var1, String var2) {
        Location location = this.point("teams." + var2 + ".pos1");
        Location location1 = this.point("teams." + var2 + ".pos2");
        Location location2 = var1.getLocation();
        return location != null && location1 != null && location.getWorld().equals(location1.getWorld()) && location.getWorld().equals(location2.getWorld())
            ? this.between(location2.getBlockX(), location.getBlockX(), location1.getBlockX())
                && this.between(location2.getBlockY(), location.getBlockY(), location1.getBlockY())
                && this.between(location2.getBlockZ(), location.getBlockZ(), location1.getBlockZ())
            : false;
    }

    private boolean between(int var1, int var2, int var3) {
        return var1 >= Math.min(var2, var3) && var1 <= Math.max(var2, var3);
    }

    private List<Player> participants() {
        ArrayList arraylist = new ArrayList();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!this.getConfig().getBoolean("ignore-spectators") || player.getGameMode() != GameMode.SPECTATOR) {
                arraylist.add(player);
            }
        }

        return arraylist;
    }

    private boolean configured() {
        if (Objects.equals(this.id("red"), this.id("blue"))) {
            return false;
        }

        for (String s : List.of("red", "blue")) {
            Location location = this.point("teams." + s + ".pos1");
            Location location1 = this.point("teams." + s + ".pos2");
            if (location == null || location1 == null || !location.getWorld().equals(location1.getWorld()) || this.point("teams." + s + ".start") == null) {
                return false;
            }

            if (Bukkit.getScoreboardManager().getMainScoreboard().getTeam(this.id(s)) == null) {
                return false;
            }
        }

        return true;
    }

    private Map<UUID, String> eligible(List<Player> var1) {
        if (!this.configured()) {
            return null;
        }

        HashMap hashmap = new HashMap();

        for (Player player : var1) {
            String s = this.side(player);
            if (s.isEmpty() || !this.inside(player, s)) {
                return null;
            }

            hashmap.put(player.getUniqueId(), s);
        }

        return hashmap.containsValue("red") && hashmap.containsValue("blue") ? hashmap : null;
    }

    private void announce(String var1) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage("§6[Rustfall] §f" + var1);
        }
    }

    private void cancel() {
        if (this.remaining >= 0) {
            this.announce("Countdown cancelled. Waiting for everyone to be in their team lobby.");
        }

        this.remaining = -1;
        this.roster = Map.of();
    }

    private void tick() {
        PvpGrace.tick(this);
        if (!this.running && this.getConfig().getBoolean("enabled")) {
            var list = this.participants();
            Map map = this.eligible(list);
            if (map == null) {
                this.cancel();
            } else if (this.remaining >= 0 && !this.roster.equals(map)) {
                this.cancel();
            } else {
                if (this.remaining < 0) {
                    this.remaining = Math.max(1, this.getConfig().getInt("countdown-seconds"));
                    this.roster = Map.copyOf(map);
                    this.announce("Everyone is ready! Match starting in " + this.remaining + " seconds.");
                }

                if (this.remaining == 0) {
                    this.start(list, map);
                } else {
                    for (Player player : list) {
                        player.sendTitle("§6" + this.remaining, "§fMatch starting", 0, 25, 0);
                    }

                    this.remaining--;
                }
            }
        }
    }

    private void start(List<Player> var1, Map<UUID, String> var2) {
        String s = this.breaches.restoreAll() ? this.objectives.validate() : "Pending fence restoration";
        if (s == null) {
            s = this.generators.validate();
        }

        if (s != null) {
            this.getConfig().set("enabled", false);
            this.saveConfig();
            this.cancel();
            this.announce("Objective setup incomplete: " + s);
        } else {
            LinkedHashMap<Player, Location> linkedhashmap = new LinkedHashMap<>();

            for (Player player : var1) {
                linkedhashmap.put(player, player.getLocation());
                if (!player.teleport(this.point("teams." + (String)var2.get(player.getUniqueId()) + ".start"))) {
                    for (var entry : linkedhashmap.entrySet()) {
                        ((Player)entry.getKey()).teleport((Location)entry.getValue());
                    }

                    this.getConfig().set("enabled", false);
                    this.saveConfig();
                    this.cancel();
                    this.announce("Teleport failed; automatic start disabled. Admin: check spawn locations and /rustfall enable.");
                    return;
                }
            }

            if (this.arsenal != null) {
                this.arsenal.throwables.clear();
            }

            if (this.traders != null) {
                this.traders.reset();
            }

            if (this.pvpLoot != null) {
                this.pvpLoot.reset();
            }

            this.running = true;
            this.matchRoster = Map.copyOf(var2);
            SpawnPrivacy.startMatch(this);
            this.getConfig().set("running", true);
            this.getConfig().set("match.roster", null);
            var2.forEach((var1x, var2x) -> this.getConfig().set("match.roster." + var1x, var2x));
            this.saveConfig();
            this.remaining = -1;
            this.roster = Map.of();
            this.enemies.resetAll();

            try {
                this.objectives.start();
                this.generators.start();
            } catch (RuntimeException runtimeexception) {
                this.matchFailure(runtimeexception);
                return;
            }

            for (Player player1 : var1) {
                this.stopMusic(player1);
                this.giveKit(player1, (String)var2.get(player1.getUniqueId()));
                player1.sendTitle("§aRUSTFALL", "§fThe match has begun!", 10, 60, 10);
            }

            this.announce("Match started!");
            PvpGrace.start(this);
        }
    }

    private boolean respawnKitLegacyCommand(CommandSender var1, Command var2, String var3, String[] var4) {
        if (PvpGrace.command(this, var1, var4)) {
            return true;
        }

        if (var4.length > 0 && var4[0].equalsIgnoreCase("music")) {
            return this.musicCommand(var1, var4);
        }

        if (var4.length == 0 || var4[0].equalsIgnoreCase("help")) {
            var1.sendMessage(
                "/rustfall status | team <red|blue> <scoreboard-id> | lobby <red|blue> <pos1|pos2> | setspawn <red|blue> | countdown <seconds> | enable | disable | reset | teams | setkit <red|blue> | clearkit <red|blue> | music | enemy list | objective | breach | loot | weapon | ammo | armor | smelt | generator | trader | pvploot | performance | match | grace | respawnkit set <red|blue|both> | respawnkit clear <red|blue|both> | respawnkit status | bubble give [amount] | bubble status | bubble clear"
            );
            return true;
        }

        if (var4.length >= 2 && var4[0].equalsIgnoreCase("armor") && var4[1].equalsIgnoreCase("selfview")) {
            return this.tacticalArmor.selfCommand(var1, var4);
        }

        if (!var1.hasPermission("rustfall.admin")) {
            var1.sendMessage("You do not have permission.");
            return true;
        }

        String s = var4[0].toLowerCase(Locale.ROOT);
        if (s.equals("smelt")) {
            if (var4.length == 2 && List.of("on", "off").contains(var4[1])) {
                this.getConfig().set("instant-smelt.enabled", var4[1].equals("on"));
                this.saveConfig();
            } else if (var4.length > 1 && !var4[1].equals("status")) {
                var1.sendMessage("/rustfall smelt on|off|status");
                return true;
            }

            var1.sendMessage("Instant smelt: " + (this.getConfig().getBoolean("instant-smelt.enabled", true) ? "ON" : "OFF"));
            return true;
        } else {
            if (s.equals("armor")) {
                return this.tacticalArmor.command(var1, var4);
            }

            if (s.equals("breach")) {
                return this.breaches.command(var1, var4);
            }

            if (s.equals("weapon") || s.equals("ammo")) {
                return this.arsenal.command(var1, var4);
            }

            if (s.equals("loot")) {
                return this.objectives.loot.command(var1, var4);
            }

            if (s.equals("generator")) {
                return this.generators.command(var1, var4);
            }

            if (s.equals("trader")) {
                return this.traders.command(var1, var4);
            }

            if (s.equals("pvploot")) {
                return this.pvpLoot.command(var1, var4);
            }

            if (s.equals("performance")) {
                this.enemies.performance(var1);
                return true;
            }

            if (s.equals("objective")) {
                return this.objectives.command(var1, var4);
            }

            if (s.equals("match") && var4.length >= 2) {
                switch (var4[1]) {
                    case "setlobby":
                        if (this.running || !(var1 instanceof Player player2)) {
                            var1.sendMessage("Run in-game between matches.");
                            return true;
                        }

                        this.store("match.lobby", player2.getLocation());
                        var1.sendMessage("Lobby return saved.");
                        break;
                    case "worldspawn":
                        if (this.running) {
                            return true;
                        }

                        this.getConfig().set("match.lobby", null);
                        this.saveConfig();
                        var1.sendMessage("Using primary world spawn.");
                        break;
                    case "end":
                        if (this.running) {
                            this.screen("§6MATCH ENDED", "§fReturning to lobby");
                            this.endMatch();
                        }
                        break;
                    case "start":
                        if (this.running) {
                            return true;
                        }

                        List list = this.participants();
                        Map map = this.eligible(list);
                        if (map == null) {
                            var1.sendMessage("Both teams must be ready in their lobbies.");
                            return true;
                        }

                        this.start(list, map);
                        break;
                    default:
                        var1.sendMessage("/rustfall match setlobby | worldspawn | start | end");
                }

                return true;
            } else if (s.equals("enemy")) {
                if (!this.running || var4.length == 1 || var4[1].equals("list") || var4.length == 3 && var4[2].equals("status")) {
                    return this.enemies.command(var1, var4);
                }

                var1.sendMessage("End match before editing enemies.");
                return true;
            } else if (s.equals("teams")) {
                for (Team team : Bukkit.getScoreboardManager().getMainScoreboard().getTeams()) {
                    var1.sendMessage("ID: " + team.getName() + " | Display: " + team.getDisplayName());
                }

                return true;
            } else if (s.equals("status")) {
                var1.sendMessage(
                    "Rustfall: "
                        + (this.running ? "RUNNING" : (!this.getConfig().getBoolean("enabled") ? "DISABLED" : (this.remaining >= 0 ? "COUNTDOWN" : "WAITING")))
                        + " | configured="
                        + this.configured()
                );

                for (String s4 : List.of("red", "blue")) {
                    int k = 0;
                    int l = 0;

                    for (Player player3 : this.participants()) {
                        if (this.side(player3).equals(s4)) {
                            k++;
                            if (this.inside(player3, s4)) {
                                l++;
                            }
                        }
                    }

                    var1.sendMessage(s4 + " (" + this.id(s4) + "): " + l + "/" + k + " in lobby");
                }

                for (Player player1 : this.participants()) {
                    if (this.side(player1).isEmpty()) {
                        var1.sendMessage("Undecided: " + player1.getName());
                    } else if (!this.inside(player1, this.side(player1))) {
                        var1.sendMessage("Outside lobby: " + player1.getName());
                    }
                }

                return true;
            } else if (s.equals("enable") || s.equals("disable") || s.equals("reset")) {
                this.cancel();
                if (s.equals("reset")) {
                    if (this.arsenal != null) {
                        this.arsenal.throwables.clear();
                    }

                    if (this.traders != null) {
                        this.traders.reset();
                    }

                    if (this.pvpLoot != null) {
                        this.pvpLoot.reset();
                    }

                    if (this.running) {
                        this.endMatch();
                        return true;
                    }

                    this.breaches.restoreAll();
                    this.generators.clear();
                    this.objectives.clear();
                    this.enemies.resetAll();
                    this.running = false;
                    this.getConfig().set("running", false);
                    this.getConfig().set("enabled", false);
                } else {
                    this.getConfig().set("enabled", s.equals("enable"));
                }

                this.saveConfig();
                var1.sendMessage("Rustfall: " + s + " complete. Reset disables auto-start until enabled again.");
                return true;
            } else if (s.equals("countdown") && var4.length == 2) {
                try {
                    int j = Integer.parseInt(var4[1]);
                    if (j < 1 || j > 300) {
                        throw new NumberFormatException();
                    }

                    this.cancel();
                    this.getConfig().set("countdown-seconds", j);
                    this.saveConfig();
                    var1.sendMessage("Countdown: " + j + " seconds");
                } catch (NumberFormatException numberformatexception) {
                    var1.sendMessage("Use 1–300 seconds.");
                }

                return true;
            } else if (var4.length >= 2 && List.of("red", "blue").contains(var4[1].toLowerCase(Locale.ROOT))) {
                String s1 = var4[1].toLowerCase(Locale.ROOT);
                String s2 = "teams." + s1;
                if (s.equals("team") && var4.length == 3) {
                    Team team1 = this.resolveTeam(var4[2]);
                    if (team1 == null) {
                        var1.sendMessage("Team not found or ambiguous. Use /rustfall teams for exact IDs.");
                        return true;
                    } else {
                        this.cancel();
                        this.getConfig().set(s2 + ".id", team1.getName());
                        this.saveConfig();
                        var1.sendMessage("Team ID saved.");
                        return true;
                    }
                } else if (var1 instanceof Player player) {
                    if (s.equals("setkit") && var4.length == 2) {
                        if (this.running) {
                            var1.sendMessage("Reset the match before editing kits.");
                            return true;
                        }

                        String s3 = "kits." + s1;
                        this.getConfig().set(s3, null);

                        for (int i = 0; i < 41; i++) {
                            ItemStack itemstack = player.getInventory().getItem(i);
                            if (itemstack != null && !itemstack.getType().isAir()) {
                                this.getConfig().set(s3 + ".slot-" + i, itemstack.clone());
                            }
                        }

                        this.getConfig().set(s3 + ".saved", true);
                        this.saveConfig();
                        var1.sendMessage("Saved " + s1 + " kit including armor and offhand.");
                        return true;
                    } else if (s.equals("clearkit") && var4.length == 2) {
                        this.getConfig().set("kits." + s1, null);
                        this.saveConfig();
                        var1.sendMessage("Cleared " + s1 + " kit.");
                        return true;
                    } else if (s.equals("lobby") && var4.length == 3 && List.of("pos1", "pos2").contains(var4[2])) {
                        this.cancel();
                        this.store(s2 + "." + var4[2], player.getLocation());
                        var1.sendMessage("Saved " + s1 + " lobby " + var4[2]);
                        return true;
                    } else if (s.equals("setspawn") && var4.length == 2) {
                        this.cancel();
                        this.store(s2 + ".start", player.getLocation());
                        var1.sendMessage("Saved " + s1 + " match start.");
                        return true;
                    } else {
                        var1.sendMessage("Use /rustfall help");
                        return true;
                    }
                } else {
                    var1.sendMessage("Stand in the world and run this in-game.");
                    return true;
                }
            } else {
                var1.sendMessage("Use /rustfall help");
                return true;
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
        if (UnloadWeapons.command(this.arsenal, var1, var4)) {
            return true;
        } else if (BubbleShields.command(this, var1, var4)) {
            return true;
        } else {
            return RespawnKits.command(this, var1, var4) ? true : this.respawnKitLegacyCommand(var1, var2, var3, var4);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
        return UnloadWeapons.complete(
            BubbleShields.complete(RespawnKits.complete(this.respawnKitLegacyTab(var1, var2, var3, var4), var1, var4), var1, var4), var1, var4
        );
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void postRespawnKit(PlayerPostRespawnEvent var1) {
        RespawnKits.grant(this, var1);
    }

    String bubbleTestSide(Player var1) {
        return this.side(var1);
    }

    private record Playback(String zone, String sound, long until) {
    }
}
