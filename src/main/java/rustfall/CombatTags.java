package rustfall;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class CombatTags {
    private final Map<UUID, Long> until = new HashMap<>();

    void tag(UUID var1, long var2, int var4) {
        this.until.put(var1, var2 + var4 * 1000L);
    }

    int remaining(UUID var1, long var2) {
        return (int)Math.max(0L, (this.until.getOrDefault(var1, var2) - var2 + 999L) / 1000L);
    }

    void clear(UUID var1) {
        this.until.remove(var1);
    }

    void clear() {
        this.until.clear();
    }

    void expire(long var1) {
        this.until.values().removeIf(var2 -> var2 <= var1);
    }

    static boolean denied(boolean var0, boolean var1, boolean var2) {
        return var0 && !var1 && var2;
    }
}
