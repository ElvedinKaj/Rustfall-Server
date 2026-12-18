package rustfall;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World.Environment;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

final class VanillaMobLoot implements Listener {
    private static final List<Integer> DEFAULT = List.of(70, 25, 5);
    private final NamespacedKey custom;

    VanillaMobLoot(RustfallCore var1) {
        this.custom = new NamespacedKey(var1, "custom_enemy");
        Bukkit.getPluginManager().registerEvents(this, var1);
    }

    static boolean validWeights(List<Integer> var0) {
        return var0.size() == 3 && var0.stream().allMatch(var0x -> var0x >= 0 && var0x <= 100) && var0.stream().mapToInt(Integer::intValue).sum() == 100;
    }

    static int ironQuantity(List<Integer> var0, int var1) {
        if (validWeights(var0) && var1 >= 0 && var1 < 100) {
            return var1 < var0.get(0) ? 1 : (var1 < var0.get(0) + var0.get(1) ? 2 : 3);
        } else {
            throw new IllegalArgumentException("Invalid weights or roll");
        }
    }

    static List<Integer> weights(EntityType var0) {
        return switch (var0) {
            case ZOMBIE -> DEFAULT;
            case SKELETON -> List.of(65, 25, 10);
            case SPIDER -> List.of(80, 18, 2);
            case CREEPER -> List.of(50, 40, 10);
            case WITCH -> List.of(30, 45, 25);
            case ENDERMAN -> List.of(25, 45, 30);
            case RAVAGER -> List.of(0, 25, 75);
            default -> DEFAULT;
        };
    }

    static boolean eligible(boolean var0, boolean var1, boolean var2, boolean var3) {
        return var0 && var1 && !var2 && var3;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void death(EntityDeathEvent var1) {
        LivingEntity livingentity = var1.getEntity();
        if (eligible(
            livingentity.getWorld().getEnvironment() == Environment.NORMAL,
            livingentity instanceof Enemy,
            livingentity.getPersistentDataContainer().has(this.custom, PersistentDataType.STRING),
            livingentity.getKiller() != null
        )) {
            int i = ironQuantity(weights(livingentity.getType()), ThreadLocalRandom.current().nextInt(100));
            var1.getDrops().add(new ItemStack(Material.IRON_INGOT, i));
            var1.getDrops().add(new ItemStack(Material.BAKED_POTATO));
        }
    }
}
