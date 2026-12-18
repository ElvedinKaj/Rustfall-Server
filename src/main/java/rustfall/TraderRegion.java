package rustfall;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import org.bukkit.Location;
import org.bukkit.World;

final class TraderRegion {
    static ProtectedRegion get(World var0, String var1) {
        RegionManager regionmanager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(var0));
        return regionmanager == null ? null : regionmanager.getRegion(var1);
    }

    static boolean exists(World var0, String var1) {
        return get(var0, var1) != null;
    }

    static boolean contains(World var0, String var1, Location var2) {
        if (var2 != null && var0.equals(var2.getWorld())) {
            ProtectedRegion protectedregion = get(var0, var1);
            return protectedregion != null && protectedregion.contains(BlockVector3.at(var2.getBlockX(), var2.getBlockY(), var2.getBlockZ()));
        } else {
            return false;
        }
    }
}
