package rustfall;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.GameMode;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

final class RespawnKits {
    static final int SLOTS = 41;
    static final String ROOT = "respawn-kits.";
    static final List<String> SIDES = List.of("red", "blue", "both");
    static final List<String> COMMANDS = List.of("setrespawnkit", "clearrespawnkit", "respawnkit");
    static final String USAGE = "/rustfall respawnkit set <red|blue|both> | clear <red|blue|both> | status";

    static boolean hasItem(ItemStack var0) {
        return var0 != null && !var0.getType().isAir() && var0.getAmount() > 0;
    }

    static String lower(String var0) {
        return var0.toLowerCase(Locale.ROOT);
    }

    static String slot(String var0, int var1) {
        return "respawn-kits." + var0 + "." + var1;
    }

    static boolean command(RustfallCore var0, CommandSender var1, String[] var2) {
        if (var2.length == 0 || !COMMANDS.contains(lower(var2[0]))) {
            return false;
        }

        if (!var1.hasPermission("rustfall.admin")) {
            var1.sendMessage("You do not have permission.");
            return true;
        }

        String s = lower(var2[0]);
        String s1;
        String s2;
        if (s.equals("respawnkit")) {
            if (var2.length == 1 || var2.length == 2 && lower(var2[1]).equals("status")) {
                status(var0, var1);
                return true;
            }

            if (var2.length != 3) {
                var1.sendMessage("/rustfall respawnkit set <red|blue|both> | clear <red|blue|both> | status");
                return true;
            }

            s1 = lower(var2[1]);
            s2 = lower(var2[2]);
        } else {
            if (var2.length != 2) {
                var1.sendMessage("/rustfall respawnkit set <red|blue|both> | clear <red|blue|both> | status");
                return true;
            }

            s1 = s.equals("setrespawnkit") ? "set" : "clear";
            s2 = lower(var2[1]);
        }

        if (!s1.equals("set") && !s1.equals("clear") || !SIDES.contains(s2)) {
            var1.sendMessage("/rustfall respawnkit set <red|blue|both> | clear <red|blue|both> | status");
            return true;
        }

        if (var0.isRunning()) {
            var1.sendMessage("Reset the match before editing respawn kits.");
            return true;
        }

        List<String> list = s2.equals("both") ? List.of("red", "blue") : List.of(s2);
        FileConfiguration fileconfiguration = var0.getConfig();
        if (s1.equals("clear")) {
            for (String s3 : list) {
                fileconfiguration.set("respawn-kits." + s3, null);
            }

            var0.saveConfig();
            var1.sendMessage("Cleared respawn kit for " + s2 + ". Starting kits unchanged.");
            return true;
        } else if (!(var1 instanceof Player player)) {
            var1.sendMessage("Use this in-game with your desired kit in your inventory.");
            return true;
        } else {
            PlayerInventory playerinventory = player.getInventory();
            ItemStack[] aitemstack = new ItemStack[41];
            int i = 0;

            for (int j = 0; j < 41; j++) {
                ItemStack itemstack = playerinventory.getItem(j);
                if (hasItem(itemstack)) {
                    aitemstack[j] = itemstack.clone();
                    i++;
                }
            }

            if (i == 0) {
                var1.sendMessage("Inventory is empty. Use clearrespawnkit to disable a kit.");
                return true;
            }

            for (String s4 : list) {
                fileconfiguration.set("respawn-kits." + s4, null);

                for (int k = 0; k < 41; k++) {
                    if (aitemstack[k] != null) {
                        fileconfiguration.set(slot(s4, k), aitemstack[k].clone());
                    }
                }
            }

            var0.saveConfig();
            var1.sendMessage("Saved respawn kit for " + s2 + " (" + i + " occupied slots). Starting kits unchanged.");
            return true;
        }
    }

    static void status(RustfallCore var0, CommandSender var1) {
        for (String s : List.of("red", "blue")) {
            int i = 0;

            for (int j = 0; j < 41; j++) {
                if (hasItem(var0.getConfig().getItemStack(slot(s, j)))) {
                    i++;
                }
            }

            var1.sendMessage(s + " respawn kit: " + (i == 0 ? "not configured" : i + " occupied slots"));
        }

        var1.sendMessage("/rustfall respawnkit set <red|blue|both> | clear <red|blue|both> | status");
    }

    static void grant(RustfallCore var0, PlayerPostRespawnEvent var1) {
        if (var1.getRespawnReason() == RespawnReason.DEATH && var0.isRunning()) {
            Player player = var1.getPlayer();
            if (player.getGameMode() != GameMode.SPECTATOR) {
                String s = var0.matchSide(player);
                if ("red".equals(s) || "blue".equals(s)) {
                    PlayerInventory playerinventory = player.getInventory();

                    for (int i = 0; i < 41; i++) {
                        if (hasItem(playerinventory.getItem(i))) {
                            return;
                        }
                    }

                    FileConfiguration fileconfiguration = var0.getConfig();
                    ItemStack[] aitemstack = new ItemStack[41];
                    int j = 0;

                    for (int k = 0; k < 41; k++) {
                        ItemStack itemstack = fileconfiguration.getItemStack(slot(s, k));
                        if (hasItem(itemstack)) {
                            ItemStack itemstack1 = itemstack.clone();
                            var0.prepareLootItem(itemstack1);
                            aitemstack[k] = itemstack1;
                            j++;
                        }
                    }

                    if (j != 0) {
                        for (int l = 0; l < 41; l++) {
                            if (aitemstack[l] != null) {
                                playerinventory.setItem(l, aitemstack[l]);
                            }
                        }

                        player.sendMessage("Respawn kit received.");
                    }
                }
            }
        }
    }

    static List<String> complete(List<String> var0, CommandSender var1, String[] var2) {
        if (var1.hasPermission("rustfall.admin") && var2.length != 0) {
            String s = lower(var2[0]);
            if (var2.length == 1) {
                ArrayList arraylist = new ArrayList(var0 == null ? List.of() : var0);

                for (String s2 : COMMANDS) {
                    if (s2.startsWith(s) && !arraylist.contains(s2)) {
                        arraylist.add(s2);
                    }
                }

                return arraylist;
            } else {
                if (!COMMANDS.contains(s)) {
                    return var0;
                }

                List<String> list = List.of();
                if (var2.length == 2) {
                    list = s.equals("respawnkit") ? List.of("set", "clear", "status") : SIDES;
                } else if (var2.length == 3 && s.equals("respawnkit") && List.of("set", "clear").contains(lower(var2[1]))) {
                    list = SIDES;
                }

                String s1 = lower(var2[var2.length - 1]);
                return list.stream().filter(var1x -> var1x.startsWith(s1)).toList();
            }
        } else {
            return var0;
        }
    }
}
