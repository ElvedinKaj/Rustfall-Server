package rustfall;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;
import org.bukkit.event.world.WorldLoadEvent;

final class SpawnPrivacy implements Listener {
    private static final Map<String, Location> startPoints = new HashMap<>();
    private static long matchGeneration;
    private final RustfallCore core;

    SpawnPrivacy(RustfallCore var1) {
        this.core = var1;
    }

    static void install(RustfallCore var0) {
        endMatch();
        disableLocator(var0);
        Bukkit.getPluginManager().registerEvents(new SpawnPrivacy(var0), var0);
    }

    static void disableLocator(RustfallCore var0) {
        for (World world : Bukkit.getWorlds()) {
            disableLocator(var0, world);
        }
    }

    static void disableLocator(RustfallCore var0, World var1) {
        if (!Boolean.FALSE.equals(var1.getGameRuleValue(GameRules.LOCATOR_BAR)) && !var1.setGameRule(GameRules.LOCATOR_BAR, false)) {
            var0.getLogger().warning("Could not disable player locator bar in " + var1.getName());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void worldLoad(WorldLoadEvent var1) {
        disableLocator(this.core, var1.getWorld());
    }

    static boolean team(String var0) {
        return "red".equals(var0) || "blue".equals(var0);
    }

    static boolean valid(Location var0) {
        return var0 != null && var0.isFinite() && var0.isWorldLoaded() && var0.getWorld() != null;
    }

    static void startMatch(RustfallCore var0) {
        endMatch();

        for (String s : List.of("red", "blue")) {
            Location location = var0.point("teams." + s + ".start");
            if (valid(location)) {
                startPoints.put(s, location.clone());
            }
        }

        disableLocator(var0);
    }

    static void endMatch() {
        matchGeneration++;
        startPoints.clear();
    }

    static String activeTeam(RustfallCore var0, Player var1) {
        if (var0.isRunning() && var1.getGameMode() != GameMode.SPECTATOR) {
            String s = var0.matchSide(var1);
            return team(s) ? s : "";
        } else {
            return "";
        }
    }

    static Location destination(RustfallCore var0, String var1) {
        if (!team(var1)) {
            return null;
        }

        Location location = var0.point("teams." + var1 + ".start");
        if (valid(location)) {
            return location.clone();
        }

        Location location1 = startPoints.get(var1);
        if (valid(location1)) {
            return location1.clone();
        }

        Location location2 = var0.point("teams." + var1 + ".pos1");
        if (!valid(location2)) {
            location2 = var0.point("match.lobby");
        }

        return valid(location2) ? location2.clone() : null;
    }

    static boolean personalSpawn(boolean var0, boolean var1, boolean var2) {
        return (var0 || var1) && !var2;
    }

    static boolean prepare(RustfallCore var0, PlayerRespawnEvent var1) {
        if (var1.getRespawnReason() != RespawnReason.DEATH) {
            return false;
        }

        Player player = var1.getPlayer();
        String s = activeTeam(var0, player);
        if (s.isEmpty()) {
            return false;
        }

        if (personalSpawn(var1.isBedSpawn(), var1.isAnchorSpawn(), var1.isMissingRespawnBlock())) {
            return true;
        }

        Location location = destination(var0, s);
        if (valid(location)) {
            var1.setRespawnLocation(location);
        } else {
            var0.getLogger().warning("Missing " + s + " Rustfall respawn point for " + player.getName() + ". Configure /rustfall setspawn " + s);
        }

        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void postRespawn(PlayerPostRespawnEvent var1) {
        verify(this.core, var1);
    }

    static void verify(RustfallCore var0, PlayerPostRespawnEvent var1) {
        if (var1.getRespawnReason() == RespawnReason.DEATH) {
            if (!personalSpawn(var1.isBedSpawn(), var1.isAnchorSpawn(), var1.isMissingRespawnBlock())) {
                Player player = var1.getPlayer();
                String s = activeTeam(var0, player);
                if (!s.isEmpty()) {
                    Location location = destination(var0, s);
                    if (valid(location)) {
                        long i = matchGeneration;
                        Bukkit.getScheduler()
                            .runTask(
                                var0,
                                () -> {
                                    if (i == matchGeneration && player.isOnline() && !player.isDead() && s.equals(activeTeam(var0, player)) && valid(location)) {
                                        Location location1 = player.getLocation();
                                        if (!valid(location1)
                                            || !Objects.equals(location1.getWorld(), location.getWorld())
                                            || !(location1.distanceSquared(location) <= 4.0)) {
                                            if (!player.teleport(location)) {
                                                var0.getLogger()
                                                    .warning(
                                                        "Team respawn correction cancelled for "
                                                            + player.getName()
                                                            + " ("
                                                            + s
                                                            + "). Check other teleport/respawn plugins."
                                                    );
                                                player.sendMessage("Rustfall: team respawn blocked; contact an admin.");
                                            } else {
                                                var0.getLogger().info("Corrected overridden Rustfall team respawn for " + player.getName() + " (" + s + ").");
                                            }
                                        }
                                    }
                                }
                            );
                    }
                }
            }
        }
    }
}
