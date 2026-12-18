package rustfall;

import java.util.Set;
import org.bukkit.Location;
import org.bukkit.SoundCategory;

final class RifleAudio {
    static final String EVENT = "rustfall:guardian.gunshot";
    private static final Set<String> RIFLES = Set.of("akm", "m4a1", "g36", "famas", "m1a", "scar17", "svd", "m249");

    private RifleAudio() {
    }

    static boolean playerRifle(Arsenal.Gun var0) {
        return var0 != null && RIFLES.contains(var0.id());
    }

    static boolean enemyRifle(EnemyDefinition var0) {
        return !var0.shotgun() && !var0.id().equals("sapper");
    }

    static void play(Location var0, SoundCategory var1, float var2) {
        var0.getWorld().playSound(var0, "rustfall:guardian.gunshot", var1, var2, 1.0F);
    }
}
