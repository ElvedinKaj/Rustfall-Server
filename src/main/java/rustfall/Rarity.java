package rustfall;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

enum Rarity {
    COMMON("Common", NamedTextColor.GRAY),
    UNCOMMON("Uncommon", NamedTextColor.GREEN),
    RARE("Rare", NamedTextColor.AQUA),
    EPIC("Epic", NamedTextColor.LIGHT_PURPLE),
    LEGENDARY("Legendary", NamedTextColor.GOLD);

    final NamedTextColor color;
    final Component line;

    Rarity(String nullxx, NamedTextColor nullxxx) {
        this.color = nullxxx;
        this.line = Component.text("Rarity • " + nullxx, nullxxx).decoration(TextDecoration.ITALIC, false);
    }

    static Rarity of(String var0) {
        return switch (var0) {
            case "m249", "rpg7" -> LEGENDARY;
            case "scar17", "svd", "famas", "m1014", "bubble" -> EPIC;
            case "m4a1", "g36", "m1a", "m67" -> RARE;
            case "akm", "m18", "dynamite" -> UNCOMMON;
            default -> COMMON;
        };
    }

    static void add(List<Component> var0, Arsenal.Gun var1) {
        var0.add(of(var1.id()).line);
    }

    static void gun(ItemMeta var0, Arsenal.Gun var1) {
        of(var1.id()).title(var0, var1.name());
    }

    void title(ItemMeta var1, String var2) {
        var1.displayName(Component.text(var2, this.color).decoration(TextDecoration.ITALIC, false));
    }

    static boolean gear(ItemMeta var0, String var1) {
        Rarity rarity = of(var1);
        List list = var0.lore();
        if (list != null && !list.isEmpty() && rarity.line.equals(list.getFirst())) {
            return false;
        }

        String s = switch (var1) {
            case "m67" -> "M67 Frag Grenade";
            case "m18" -> "M18 Violet Smoke Grenade";
            case "dynamite" -> "Dynamite";
            case "bubble" -> "Bubble Shield";
            default -> null;
        };
        if (s == null) {
            return false;
        }

        rarity.title(var0, s);
        ArrayList arraylist = new ArrayList();
        arraylist.add(rarity.line);
        if (list != null) {
            arraylist.addAll(list);
        }

        var0.lore(arraylist);
        return true;
    }

    static boolean refresh(Arsenal var0, ItemStack var1) {
        if (var1 == null) {
            return false;
        }

        String s;
        if (var1.getType() == Material.PAPER) {
            Throwables.Kind throwables$kind = var0.throwables.kind(var1);
            if (throwables$kind != null) {
                s = throwables$kind.id;
            } else {
                if (var0.core.breaches == null || !var0.core.breaches.isCharge(var1)) {
                    return false;
                }

                s = "dynamite";
            }
        } else {
            if (var1.getType() != Material.PRISMARINE_SHARD || !BubbleShields.isItem(var1)) {
                return false;
            }

            s = "bubble";
        }

        ItemMeta itemmeta = var1.getItemMeta();
        return itemmeta != null && gear(itemmeta, s) && var1.setItemMeta(itemmeta);
    }
}
