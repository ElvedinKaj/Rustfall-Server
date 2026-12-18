package rustfall;

import java.util.List;
import java.util.function.Predicate;
import org.bukkit.configuration.ConfigurationSection;

final class ReinforcementSpawns {
    private ReinforcementSpawns() {
    }

    static String section(String var0) {
        return var0 + ".support-spawns";
    }

    static List<String> keys(ConfigurationSection var0, String var1) {
        String s = section(var1);
        ConfigurationSection configurationsection = var0.getConfigurationSection(s);
        return configurationsection == null
            ? List.of()
            : configurationsection.getKeys(false).stream().map(var1x -> s + "." + var1x).filter(var1x -> var0.isString(var1x + ".world")).toList();
    }

    static List<String> available(ConfigurationSection var0, String var1, Predicate<String> var2) {
        return keys(var0, var1).stream().filter(var2).toList();
    }
}
