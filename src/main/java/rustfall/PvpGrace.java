package rustfall;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

final class PvpGrace {
    static final String KEY = "match.pvp-grace-seconds";
    static final int DEFAULT_SECONDS = 900;
    static final int MAX_SECONDS = 86400;
    private static long startedAt;
    private static int duration;
    private static int lastSeconds;
    private static boolean pending;

    static int configured(RustfallCore var0) {
        return Math.max(0, Math.min(86400, var0.getConfig().getInt("match.pvp-grace-seconds", 900)));
    }

    static int secondsAt(long var0, int var2, long var3) {
        long i = var3 - var0;
        if (var2 <= 0) {
            return 0;
        }

        if (i <= 0L) {
            return var2;
        }

        long j = var2 * 1000000000L - i;
        return j <= 0L ? 0 : (int)((j + 999999999L) / 1000000000L);
    }

    static int remaining(RustfallCore var0) {
        return pending && var0.isRunning() ? secondsAt(startedAt, duration, System.nanoTime()) : 0;
    }

    static boolean active(RustfallCore var0) {
        return remaining(var0) > 0;
    }

    static String format(int var0) {
        return var0 / 60 + "m " + String.format(Locale.ROOT, "%02d", var0 % 60) + "s";
    }

    private static void announce(String var0) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage("§6[Rustfall] §f" + var0);
        }
    }

    static void start(RustfallCore var0) {
        clear();
        duration = configured(var0);
        lastSeconds = duration;
        startedAt = System.nanoTime();
        pending = duration > 0;
        if (pending) {
            announce("§aPvP grace period active for " + format(duration) + ". Explore, trade and establish your base. PvE remains enabled.");
        }
    }

    static void clear() {
        pending = false;
        duration = 0;
        lastSeconds = 0;
        startedAt = 0L;
    }

    static int crossed(int var0, int var1) {
        for (int i : new int[]{10, 30, 60, 300}) {
            if (var0 > i && var1 <= i && var1 > 0) {
                return i;
            }
        }

        return 0;
    }

    static void tick(RustfallCore var0) {
        if (pending) {
            if (!var0.isRunning()) {
                clear();
            } else {
                int i = remaining(var0);
                if (i == 0) {
                    clear();
                    announce("§cPvP grace period ended! §fNormal combat rules are now active.");
                } else {
                    if (crossed(lastSeconds, i) > 0) {
                        announce("PvP grace period ends in §e" + format(i) + "§f.");
                    }

                    lastSeconds = i;
                }
            }
        }
    }

    static boolean blocks(RustfallCore var0, Entity var1, Entity var2) {
        return active(var0)
            && var1 instanceof Player
            && var2 instanceof Player
            && !var1.hasMetadata("NPC")
            && !var2.hasMetadata("NPC")
            && !var1.getUniqueId().equals(var2.getUniqueId());
    }

    static boolean command(RustfallCore var0, CommandSender var1, String[] var2) {
        if (var2.length == 0 || !var2[0].equalsIgnoreCase("grace")) {
            return false;
        }

        if (!var1.hasPermission("rustfall.admin")) {
            var1.sendMessage("You do not have permission.");
            return true;
        }

        if (var2.length != 1 && (var2.length != 2 || !var2[1].equalsIgnoreCase("status"))) {
            if (var2.length != 3 || !var2[1].equalsIgnoreCase("set")) {
                var1.sendMessage("/rustfall grace status | /rustfall grace set <minutes>");
                return true;
            }

            if (var0.isRunning()) {
                var1.sendMessage("End the match before changing the grace period.");
                return true;
            }

            try {
                int i = Integer.parseInt(var2[2]);
                if (i < 0 || i > 1440) {
                    throw new NumberFormatException();
                }

                var0.getConfig().set("match.pvp-grace-seconds", i * 60);
                var0.saveConfig();
                var1.sendMessage("PvP grace set to " + format(i * 60) + " for the next match.");
            } catch (NumberFormatException numberformatexception) {
                var1.sendMessage("Enter whole minutes from 0 to 1440 (0 disables grace).");
            }

            return true;
        } else {
            var1.sendMessage(
                "PvP grace: configured "
                    + format(configured(var0))
                    + " | "
                    + (var0.isRunning() ? (active(var0) ? format(remaining(var0)) + " remaining" : "inactive") : "waiting for next match")
            );
            return true;
        }
    }

    static List<String> complete(CommandSender var0, String[] var1, List<String> var2) {
        if (!var0.hasPermission("rustfall.admin")) {
            return var2;
        }

        if (var1.length == 1 && "grace".startsWith(var1[0].toLowerCase(Locale.ROOT))) {
            ArrayList arraylist = new ArrayList(var2 == null ? List.of() : var2);
            if (!arraylist.contains("grace")) {
                arraylist.add("grace");
            }

            return arraylist;
        } else if (var1.length == 2 && var1[0].equalsIgnoreCase("grace")) {
            return List.of("status", "set").stream().filter(var1x -> var1x.startsWith(var1[1].toLowerCase(Locale.ROOT))).toList();
        } else {
            return var1.length == 3 && var1[0].equalsIgnoreCase("grace") && var1[1].equalsIgnoreCase("set")
                ? List.of("0", "5", "10", "15", "20", "30").stream().filter(var1x -> var1x.startsWith(var1[2])).toList()
                : var2;
        }
    }
}
