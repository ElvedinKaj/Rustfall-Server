package rustfall;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import org.bukkit.Material;

final class CollectorSession {
    static final long COOLDOWN = 3600L;
    static final long GRACE = 300L;
    final String team;
    final String generator;
    final Map<Material, Long> remaining = new LinkedHashMap<>();
    final Map<Material, Long> half = new LinkedHashMap<>();
    final long totalTicks;
    final long halfway;
    long progress;
    long absentSince = -1L;
    boolean committed;
    UUID collector;

    CollectorSession(String var1, String var2, Map<Material, Long> var3) {
        this.team = var1;
        this.generator = var2;
        long i = 0L;
        long j = 0L;

        for (Entry entry : var3.entrySet()) {
            if ((Long)entry.getValue() > 0L) {
                long k = (Long)entry.getValue();
                this.remaining.put((Material)entry.getKey(), k);
                this.half.put((Material)entry.getKey(), k / 2L);
                i += k;
                j += k / 2L;
            }
        }

        long l = i / 2L - j;

        for (Entry entry1 : this.remaining.entrySet()) {
            if (l > 0L && (Long)entry1.getValue() % 2L == 1L) {
                this.half.merge((Material)entry1.getKey(), 1L, Long::sum);
                l--;
            }
        }

        this.totalTicks = Math.min(Math.max(2L, i * (var2.equals("ingots") ? 20L : 3L)), 6000L);
        this.halfway = (this.totalTicks + 1L) / 2L;
    }

    CollectorSession.Step advance(boolean var1, long var2) {
        if (!var1) {
            if (this.absentSince < 0L) {
                this.absentSince = var2;
            }

            return var2 - this.absentSince >= 300L ? CollectorSession.Step.EXPIRE : CollectorSession.Step.WAIT;
        } else {
            if (this.absentSince >= 0L && var2 - this.absentSince >= 300L) {
                return CollectorSession.Step.EXPIRE;
            }

            this.absentSince = -1L;
            if (this.progress < this.totalTicks) {
                this.progress++;
            }

            if (!this.committed && this.progress >= this.halfway) {
                this.committed = true;
                return CollectorSession.Step.HALF;
            } else {
                return this.progress >= this.totalTicks ? CollectorSession.Step.FULL : CollectorSession.Step.WAIT;
            }
        }
    }

    long requested(Material var1, boolean var2) {
        long i = this.remaining.getOrDefault(var1, 0L);
        return var2 ? Math.min(i, this.half.getOrDefault(var1, 0L)) : i;
    }

    void paid(Material var1, long var2) {
        long i = this.remaining.getOrDefault(var1, 0L);
        if (var2 >= 0L && var2 <= i) {
            this.remaining.put(var1, i - var2);
        } else {
            throw new IllegalArgumentException("Payout exceeds reserved stock");
        }
    }

    double fraction() {
        return Math.min(1.0, (double)this.progress / this.totalTicks);
    }

    long graceLeft(long var1) {
        return this.absentSince < 0L ? 300L : Math.max(0L, 300L - (var1 - this.absentSince));
    }

    static long seconds(long var0) {
        return Math.max(0L, (var0 + 19L) / 20L);
    }

    static boolean locked(long var0, long var2) {
        return var0 > var2;
    }

    static boolean canSwitch(boolean var0, boolean var1) {
        return !var0 && !var1;
    }

    static long cooldownEnd(boolean var0, long var1) {
        return var0 ? var1 + 3600L : var1;
    }

    static String bar(double var0) {
        int i = (int)Math.floor(Math.max(0.0, Math.min(1.0, var0)) * 20.0);
        return "■".repeat(i) + "□".repeat(20 - i);
    }

    enum Step {
        WAIT,
        HALF,
        FULL,
        EXPIRE;
    }
}
