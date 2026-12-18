package rustfall;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

final class UnloadWeapons {
    private static final List<Component> CONTROLS = List.of(
        Component.empty(), line("F", "Reload"), line("Right-click in inventory", "Unload"), line("Left-click", "Aim"), line("Right-click", "Shoot")
    );

    private static Component line(String var0, String var1) {
        return Component.text(var0, NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false).append(Component.text(" - " + var1, NamedTextColor.GRAY));
    }

    static List<Component> controls(List<Component> var0) {
        var0.addAll(CONTROLS);
        return List.copyOf(var0);
    }

    static void click(Arsenal var0, InventoryClickEvent var1) {
        if (!var1.isCancelled() && var1.getClick() == ClickType.RIGHT && var1.getWhoClicked() instanceof Player player) {
            PlayerInventory playerinventory = player.getInventory();
            if (playerinventory.equals(var1.getClickedInventory())) {
                int i = var1.getSlot();
                if (i >= 0 && i <= 35 || i == 40) {
                    ItemStack itemstack = var1.getCursor();
                    if (itemstack == null || itemstack.getAmount() <= 0 || itemstack.getType().isAir()) {
                        ItemStack itemstack1 = playerinventory.getItem(i);
                        if (itemstack1 != null && var0.gun(itemstack1) != null && !player.isDead() && var0.allowed(player)) {
                            var1.setCancelled(true);
                            unload(var0, player, i);
                        }
                    }
                }
            }
        }
    }

    static boolean command(Arsenal var0, CommandSender var1, String[] var2) {
        if (var2.length == 2 && var2[0].equalsIgnoreCase("weapon") && var2[1].equalsIgnoreCase("unload")) {
            if (var1 instanceof Player player && var0 != null) {
                unload(var0, player);
                return true;
            } else {
                var1.sendMessage("Hold a Rustfall weapon in game to unload it.");
                return true;
            }
        } else {
            return false;
        }
    }

    static List<String> complete(List<String> var0, CommandSender var1, String[] var2) {
        if (var1 instanceof Player && var2.length == 2 && var2[0].equalsIgnoreCase("weapon") && "unload".startsWith(var2[1].toLowerCase(Locale.ROOT))) {
            ArrayList arraylist = new ArrayList();
            if (var0 != null) {
                arraylist.addAll(var0);
            }

            if (!arraylist.contains("unload")) {
                arraylist.add("unload");
            }

            return arraylist;
        } else {
            return var0;
        }
    }

    static void unload(Arsenal var0, Player var1) {
        if (!var1.isDead() && var0.allowed(var1)) {
            unload(var0, var1, var1.getInventory().getHeldItemSlot());
        } else {
            var1.sendMessage("Weapons unavailable: enable admin testing or join a match.");
        }
    }

    private static void unload(Arsenal var0, Player var1, int var2) {
        PlayerInventory playerinventory = var1.getInventory();
        ItemStack itemstack = playerinventory.getItem(var2);
        Arsenal.Gun arsenal$gun = var0.gun(itemstack);
        if (arsenal$gun == null) {
            var1.sendMessage("Hold a Rustfall weapon in your main hand.");
        } else if (itemstack.getAmount() != 1) {
            var1.sendMessage("Separate the weapons before unloading.");
        } else {
            int i = var0.rounds(itemstack, arsenal$gun);
            if (i <= 0) {
                var1.sendMessage("Weapon is already empty.");
            } else {
                ItemStack itemstack1 = var0.makeAmmo(arsenal$gun.ammo(), 1);
                int j = itemstack1.getMaxStackSize();
                if (j <= 0) {
                    var1.sendMessage("Ammo cannot be unloaded.");
                } else {
                    if (var2 == playerinventory.getHeldItemSlot()) {
                        var0.clear(var1);
                        itemstack = playerinventory.getItem(var2);
                        if (itemstack == null
                            || itemstack.getAmount() != 1
                            || !arsenal$gun.equals(var0.gun(itemstack))
                            || var0.rounds(itemstack, arsenal$gun) != i) {
                            return;
                        }
                    }

                    itemstack = itemstack.clone();
                    var0.appearance(itemstack, arsenal$gun, 0, false);
                    playerinventory.setItem(var2, itemstack);
                    int k = 0;

                    try {
                        while (k < i) {
                            int l = Math.min(j, i - k);
                            ItemStack itemstack2 = itemstack1.clone();
                            itemstack2.setAmount(l);
                            int i1 = 0;

                            for (ItemStack itemstack3 : playerinventory.addItem(itemstack2).values()) {
                                i1 += itemstack3.getAmount();
                            }

                            k += l - i1;
                            if (i1 > 0) {
                                break;
                            }
                        }
                    } finally {
                        if (k < i) {
                            var0.appearance(itemstack, arsenal$gun, i - k, false);
                            playerinventory.setItem(var2, itemstack);
                        }
                    }

                    if (k == 0) {
                        var1.sendMessage("Inventory full — ammunition remains loaded.");
                    } else if (k < i) {
                        var1.sendMessage("Unloaded " + k + " rounds. " + (i - k) + " remain loaded (inventory full).");
                    } else {
                        var1.sendMessage("Unloaded " + k + " rounds. Weapon is empty.");
                    }
                }
            }
        }
    }
}
