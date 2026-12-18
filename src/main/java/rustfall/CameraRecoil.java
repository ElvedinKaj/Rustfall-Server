package rustfall;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.entity.Player;

final class CameraRecoil {
    static void kick(Player var0, Arsenal.Gun var1, Arsenal.State var2, long var3) {
        float f;
        float f1;
        switch (var1.id()) {
            case "glock17":
                f = 0.65F;
                f1 = 0.2F;
                break;
            case "m4a1":
                f = 0.52F;
                f1 = 0.18F;
                break;
            case "g36":
                f = 0.48F;
                f1 = 0.16F;
                break;
            case "famas":
                f = 0.48F;
                f1 = 0.19F;
                break;
            case "akm":
                f = 1.05F;
                f1 = 0.33F;
                break;
            case "scar17":
                f = 1.35F;
                f1 = 0.38F;
                break;
            case "m1a":
                f = 1.65F;
                f1 = 0.32F;
                break;
            case "svd":
                f = 2.0F;
                f1 = 0.34F;
                break;
            case "m1014":
                f = 2.4F;
                f1 = 0.45F;
                break;
            case "rpg7":
                f = 1.3F;
                f1 = 0.25F;
                break;
            case "m249":
                var2.m249Burst = var2.m249Burst > 0 && var3 - var2.m249Last <= 6L ? Math.min(10, var2.m249Burst + 1) : 1;
                var2.m249Last = var3;
                f = 0.56F + 0.068F * (var2.m249Burst - 1);
                f1 = 0.24F + 0.035F * (var2.m249Burst - 1);
                break;
            default:
                return;
        }

        float f4 = (var2.aim ? 0.78F : 1.0F) * 3.0F;
        ThreadLocalRandom threadlocalrandom = ThreadLocalRandom.current();
        Location location = var0.getLocation();
        float f2 = location.getYaw() + f1 * f4 * (float)threadlocalrandom.nextDouble(-1.0, 1.0);
        float f3 = Math.max(-89.9F, Math.min(90.0F, location.getPitch() - f * f4 * (float)threadlocalrandom.nextDouble(0.9, 1.1)));
        var0.setRotation(f2, f3);
    }
}
