package rustfall;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

final class PickupHud {
    private static final Map<UUID, PickupHud> active = new HashMap<>();
    private Component progress;
    private Component ammo;
    private Component normal;

    static void show(Player var0, CollectorSession var1) {
        PickupHud pickuphud = active.computeIfAbsent(var0.getUniqueId(), var0x -> new PickupHud());
        int i = (int)Math.floor(100.0 * var1.progress / var1.totalTicks);
        i = Math.clamp(i, 0, 100);
        int j = i / 10;
        String s = "ingots".equals(var1.generator) ? "Ingots" : "Mob drops";
        long k = CollectorSession.seconds(var1.totalTicks - var1.progress);
        NamedTextColor namedtextcolor = var1.committed ? NamedTextColor.GREEN : NamedTextColor.YELLOW;
        pickuphud.progress = Component.text(s + " [", NamedTextColor.WHITE)
            .append(Component.text("|".repeat(j), namedtextcolor))
            .append(Component.text("|".repeat(10 - j), NamedTextColor.DARK_GRAY))
            .append(Component.text("] ", NamedTextColor.WHITE))
            .append(Component.text(i + "%  " + k + "s", namedtextcolor));
        pickuphud.draw(var0);
    }

    private void draw(Player var1) {
        var1.sendActionBar(this.ammo == null ? this.progress : this.progress.append(this.ammo));
    }

    static void weapon(Player var0, String var1, int var2, int var3, String var4) {
        TextComponent textcomponent = Component.text(var1 + "  |  " + var2 + " / " + var3);
        PickupHud pickuphud = active.get(var0.getUniqueId());
        if (pickuphud == null) {
            var0.sendActionBar(textcomponent);
        } else {
            pickuphud.normal = textcomponent;
            pickuphud.ammo = Component.text("   " + var2 + "/" + var3, NamedTextColor.WHITE);
            pickuphud.draw(var0);
        }
    }

    static void clearWeapon(Player var0) {
        PickupHud pickuphud = active.get(var0.getUniqueId());
        if (pickuphud != null) {
            pickuphud.ammo = null;
            pickuphud.normal = null;
        }
    }

    static void retain(Set<UUID> var0) {
        Iterator iterator = active.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry entry = (Entry)iterator.next();
            if (!var0.contains(entry.getKey())) {
                Player player = Bukkit.getPlayer((UUID)entry.getKey());
                Component component = ((PickupHud)entry.getValue()).normal;
                iterator.remove();
                if (player != null) {
                    player.sendActionBar((Component)(component == null ? Component.empty() : component));
                }
            }
        }
    }

    static void clear() {
        retain(Collections.emptySet());
    }
}
