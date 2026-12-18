package rustfall;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Husk;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

final class EnemyChunkTickets {
    private static final Map<EnemyChunkTickets.Key, EnemyChunkTickets.Hold> holds = new HashMap<>();
    private static final Map<RangedSoldier, EnemyChunkTickets.Key> soldiers = new IdentityHashMap<>();
    private static final Map<RangedSoldier, EnemyChunkTickets.State> states = new IdentityHashMap<>();
    private static final Map<List<Player>, List<Location>> players = new IdentityHashMap<>();
    private static final Map<RustfallCore, Boolean> legacyModes = new IdentityHashMap<>();
    private static final Map<World, Map<Long, EnemyChunkTickets.Key>> eligible = new HashMap<>();
    private static final Map<EnemyChunkTickets.Key, Long> shotLeases = new HashMap<>();
    private static final Object shotOwner = new Object();
    private static long clock;

    private static long packed(int var0, int var1) {
        return (long)var0 << 32 | var1 & 4294967295L;
    }

    static void beginTick() {
        players.clear();
        legacyModes.clear();
        clock++;
        Iterator iterator = shotLeases.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry entry = (Entry)iterator.next();
            if ((Long)entry.getValue() <= clock) {
                release((EnemyChunkTickets.Key)entry.getKey(), shotOwner);
                iterator.remove();
            }
        }
    }

    static boolean retainObjective(World var0, int var1, int var2, Plugin var3, Object var4) {
        EnemyChunkTickets.Key enemychunktickets$key = new EnemyChunkTickets.Key(var0, var1, var2, var3);
        eligible.computeIfAbsent(var0, var0x -> new HashMap<>()).put(packed(var1, var2), enemychunktickets$key);
        return legacy((RustfallCore)var3) ? retain(enemychunktickets$key, var4) : true;
    }

    static boolean releaseObjective(World var0, int var1, int var2, Plugin var3, Object var4) {
        EnemyChunkTickets.Key enemychunktickets$key = new EnemyChunkTickets.Key(var0, var1, var2, var3);
        Map map = eligible.get(var0);
        if (map != null) {
            map.remove(packed(var1, var2));
            if (map.isEmpty()) {
                eligible.remove(var0);
            }
        }

        if (shotLeases.remove(enemychunktickets$key) != null) {
            release(enemychunktickets$key, shotOwner);
        }

        return release(enemychunktickets$key, var4);
    }

    static boolean loadedForCombat(World var0, int var1, int var2) {
        if (var0.isChunkLoaded(var1, var2)) {
            return true;
        }

        Map map = eligible.get(var0);
        if (map == null) {
            return false;
        }

        EnemyChunkTickets.Key enemychunktickets$key = (EnemyChunkTickets.Key)map.get(packed(var1, var2));
        if (enemychunktickets$key == null) {
            return false;
        }

        retain(enemychunktickets$key, shotOwner);
        shotLeases.put(enemychunktickets$key, clock + 40L);
        if (!var0.isChunkLoaded(var1, var2) && var0.addPluginChunkTicket(var1, var2, enemychunktickets$key.plugin)) {
            EnemyChunkTickets.Hold enemychunktickets$hold = holds.get(enemychunktickets$key);
            if (enemychunktickets$hold != null) {
                enemychunktickets$hold.added = true;
            }
        }

        return var0.isChunkLoaded(var1, var2);
    }

    static boolean legacy(RustfallCore var0) {
        return legacyModes.computeIfAbsent(var0, var0x -> var0x.getConfig().getBoolean("stability.legacy-objective-chunks", false));
    }

    static boolean retain(World var0, int var1, int var2, Plugin var3, Object var4) {
        return retain(new EnemyChunkTickets.Key(var0, var1, var2, var3), var4);
    }

    private static boolean retain(EnemyChunkTickets.Key var0, Object var1) {
        EnemyChunkTickets.Hold enemychunktickets$hold = holds.get(var0);
        if (enemychunktickets$hold == null) {
            enemychunktickets$hold = new EnemyChunkTickets.Hold(var0.world.addPluginChunkTicket(var0.x, var0.z, var0.plugin));
            holds.put(var0, enemychunktickets$hold);
        }

        return enemychunktickets$hold.owners.add(var1);
    }

    static boolean release(World var0, int var1, int var2, Plugin var3, Object var4) {
        return release(new EnemyChunkTickets.Key(var0, var1, var2, var3), var4);
    }

    private static boolean release(EnemyChunkTickets.Key var0, Object var1) {
        EnemyChunkTickets.Hold enemychunktickets$hold = holds.get(var0);
        if (enemychunktickets$hold != null && enemychunktickets$hold.owners.remove(var1)) {
            if (enemychunktickets$hold.owners.isEmpty()) {
                holds.remove(var0);
                if (enemychunktickets$hold.added) {
                    var0.world.removePluginChunkTicket(var0.x, var0.z, var0.plugin);
                }
            }

            return true;
        } else {
            return false;
        }
    }

    static void track(RangedSoldier var0, RustfallCore var1, Location var2) {
        World world = Objects.requireNonNull(var2.getWorld(), "Enemy spawn has no world");
        int i = var2.getBlockX() >> 4;
        int j = var2.getBlockZ() >> 4;
        EnemyChunkTickets.Key enemychunktickets$key = soldiers.get(var0);
        if (enemychunktickets$key == null
            || !enemychunktickets$key.world.equals(world)
            || enemychunktickets$key.x != i
            || enemychunktickets$key.z != j
            || enemychunktickets$key.plugin != var1) {
            EnemyChunkTickets.Key enemychunktickets$key1 = new EnemyChunkTickets.Key(world, i, j, var1);
            retain(enemychunktickets$key1, var0);
            soldiers.put(var0, enemychunktickets$key1);
            if (enemychunktickets$key != null) {
                release(enemychunktickets$key, var0);
            }
        }
    }

    private static void clearNavigation(EnemyChunkTickets.State var0) {
        for (EnemyChunkTickets.Key enemychunktickets$key : var0.navigation) {
            release(enemychunktickets$key, var0.navigationOwner);
        }

        var0.navigation.clear();
        var0.radius = -1.0;
        var0.wide = false;
    }

    static void untrack(RangedSoldier var0) {
        EnemyChunkTickets.State enemychunktickets$state = states.remove(var0);
        if (enemychunktickets$state != null) {
            clearNavigation(enemychunktickets$state);
        }

        EnemyChunkTickets.Key enemychunktickets$key = soldiers.remove(var0);
        if (enemychunktickets$key != null) {
            release(enemychunktickets$key, var0);
        }
    }

    private static boolean valid(Husk var0) {
        return var0 != null && !var0.isDead() && var0.isValid();
    }

    private static void snapshot(RangedSoldier var0, EnemyChunkTickets.State var1, Husk var2) {
        var1.last = var2.getLocation();
        var1.hp = var2.getHealth();
        AttributeInstance attributeinstance = var2.getAttribute(Attribute.MAX_HEALTH);
        var1.max = attributeinstance.getBaseValue();
        var1.phaseMax = var0.recoveryPhaseMax();
        var1.reserve = var0.recoveryReserve();
    }

    static void spawn(RangedSoldier var0, RustfallCore var1, Location var2) {
        untrack(var0);

        try {
            track(var0, var1, var2);
            var0.spawnInternal(var2);
            Husk husk = var0.recoveryBoss();
            if (!valid(husk)) {
                throw new IllegalStateException("Enemy entity did not become valid: " + var0.id());
            }

            EnemyChunkTickets.State enemychunktickets$state = new EnemyChunkTickets.State();
            snapshot(var0, enemychunktickets$state, husk);
            states.put(var0, enemychunktickets$state);
        } catch (RuntimeException runtimeexception2) {
            RuntimeException runtimeexception = runtimeexception2;

            try {
                var0.clear();
            } catch (RuntimeException runtimeexception1) {
                runtimeexception.addSuppressed(runtimeexception1);
            } finally {
                untrack(var0);
            }

            throw runtimeexception2;
        }
    }

    static void clear(RangedSoldier var0) {
        try {
            var0.clearInternal();
        } finally {
            untrack(var0);
        }
    }

    static void reconcile(RangedSoldier var0, RustfallCore var1, Husk var2, boolean var3) {
        if (!var3) {
            untrack(var0);
        } else {
            EnemyChunkTickets.State enemychunktickets$state = states.get(var0);
            if (valid(var2)) {
                if (enemychunktickets$state == null) {
                    enemychunktickets$state = new EnemyChunkTickets.State();
                    states.put(var0, enemychunktickets$state);
                }

                enemychunktickets$state.clock++;
                enemychunktickets$state.retryAt = 0;
                enemychunktickets$state.failures = 0;
                snapshot(var0, enemychunktickets$state, var2);
                track(var0, var1, enemychunktickets$state.last);
            } else if (enemychunktickets$state == null) {
                var1.getLogger().warning("Missing recovery snapshot for " + var0.id());
            } else {
                enemychunktickets$state.clock++;
                if (enemychunktickets$state.retryAt == 0) {
                    enemychunktickets$state.retryAt = enemychunktickets$state.clock + 1;
                } else if (enemychunktickets$state.clock >= enemychunktickets$state.retryAt) {
                    if (enemychunktickets$state.hp > 0.0 && enemychunktickets$state.max > 0.0 && enemychunktickets$state.last != null) {
                        try {
                            track(var0, var1, enemychunktickets$state.last);
                            EnemyChunkTickets.Key enemychunktickets$key = soldiers.get(var0);
                            if (enemychunktickets$key.world
                                .addPluginChunkTicket(enemychunktickets$key.x, enemychunktickets$key.z, enemychunktickets$key.plugin)) {
                                EnemyChunkTickets.Hold enemychunktickets$hold = holds.get(enemychunktickets$key);
                                if (enemychunktickets$hold != null) {
                                    enemychunktickets$hold.added = true;
                                }
                            }

                            if (valid(var0.recoveryBoss())) {
                                snapshot(var0, enemychunktickets$state, var0.recoveryBoss());
                                enemychunktickets$state.retryAt = 0;
                                return;
                            }

                            if (var2 != null) {
                                try {
                                    double d1 = var2.getHealth();
                                    if (d1 > 0.0 && Double.isFinite(d1)) {
                                        double d0 = var2.getAttribute(Attribute.MAX_HEALTH).getBaseValue();
                                        if (d0 > 0.0 && Double.isFinite(d0)) {
                                            enemychunktickets$state.max = d0;
                                        }

                                        enemychunktickets$state.hp = Math.min(enemychunktickets$state.max, d1);
                                    }
                                } catch (RuntimeException runtimeexception1) {
                                }
                            }

                            enemychunktickets$state.phaseMax = var0.recoveryPhaseMax();
                            enemychunktickets$state.reserve = var0.recoveryReserve();
                            var0.removeRecoveryBody();

                            try {
                                var0.spawnRecoveryBody(enemychunktickets$state.last);
                                Husk husk = var0.recoveryBoss();
                                if (!valid(husk)) {
                                    throw new IllegalStateException("Replacement not valid");
                                }

                                AttributeInstance attributeinstance = husk.getAttribute(Attribute.MAX_HEALTH);
                                attributeinstance.setBaseValue(enemychunktickets$state.max);
                                husk.setHealth(Math.min(enemychunktickets$state.hp, attributeinstance.getValue()));
                            } finally {
                                var0.restoreRecoveryPhase(enemychunktickets$state.phaseMax, enemychunktickets$state.reserve);
                            }

                            var0.resumeRecoveryNavigation();
                            enemychunktickets$state.retryAt = 0;
                            enemychunktickets$state.failures = 0;
                            enemychunktickets$state.warmUntil = enemychunktickets$state.clock + 100;
                            var1.getLogger()
                                .info(
                                    "Recovered Rustfall enemy "
                                        + var0.id()
                                        + " at "
                                        + enemychunktickets$state.hp
                                        + " native HP (reserve "
                                        + enemychunktickets$state.reserve
                                        + ")"
                                );
                        } catch (RuntimeException runtimeexception2) {
                            try {
                                var0.removeRecoveryBody();
                            } catch (RuntimeException runtimeexception) {
                                runtimeexception2.addSuppressed(runtimeexception);
                            }

                            enemychunktickets$state.failures++;
                            enemychunktickets$state.retryAt = enemychunktickets$state.clock + Math.min(200, 20 * enemychunktickets$state.failures);
                            if (enemychunktickets$state.failures == 1 || enemychunktickets$state.failures % 10 == 0) {
                                var1.getLogger().warning("Rustfall recovery retry " + var0.id() + ": " + runtimeexception2);
                            }
                        }
                    } else {
                        enemychunktickets$state.retryAt = enemychunktickets$state.clock + 20;
                    }
                }
            }
        }
    }

    static void captureHealth(RangedSoldier var0) {
        EnemyChunkTickets.State enemychunktickets$state = states.get(var0);
        Husk husk = var0.recoveryBoss();
        if (enemychunktickets$state != null && valid(husk)) {
            snapshot(var0, enemychunktickets$state, husk);
        }
    }

    static void captureRevive(RangedSoldier var0, double var1) {
        EnemyChunkTickets.State enemychunktickets$state = states.get(var0);
        Husk husk = var0.recoveryBoss();
        if (enemychunktickets$state != null && husk != null && var1 > 0.0) {
            enemychunktickets$state.hp = var1;
            enemychunktickets$state.max = husk.getAttribute(Attribute.MAX_HEALTH).getBaseValue();
            enemychunktickets$state.phaseMax = var0.recoveryPhaseMax();
            enemychunktickets$state.reserve = var0.recoveryReserve();
        }
    }

    static void afterDeath(RangedSoldier var0, boolean var1) {
        if (!var1) {
            untrack(var0);
        }
    }

    private static double horizontal(Location var0, Location var1) {
        if (!Objects.equals(var0.getWorld(), var1.getWorld())) {
            return Double.POSITIVE_INFINITY;
        }

        double d0 = var0.getX() - var1.getX();
        double d1 = var0.getZ() - var1.getZ();
        return d0 * d0 + d1 * d1;
    }

    private static List<Location> positions(List<Player> var0) {
        return players.computeIfAbsent(var0, var0x -> {
            ArrayList arraylist = new ArrayList(var0x.size());

            for (Player player : var0x) {
                arraylist.add(player.getLocation());
            }

            return arraylist;
        });
    }

    static void navigation(RangedSoldier var0, RustfallCore var1, List<Player> var2) {
        EnemyChunkTickets.State enemychunktickets$state = states.get(var0);
        if (enemychunktickets$state != null && valid(var0.recoveryBoss())) {
            if (legacy(var1)) {
                if (!enemychunktickets$state.navigation.isEmpty()) {
                    clearNavigation(enemychunktickets$state);
                }
            } else {
                Location location = var0.recoveryHome();
                if (location != null && enemychunktickets$state.last != null) {
                    boolean flag = var0.recoveryEngaged() || horizontal(location, enemychunktickets$state.last) > 16.0;
                    if (!flag) {
                        for (Location location1 : positions(var2)) {
                            if (horizontal(location, location1) <= 25600.0 || horizontal(enemychunktickets$state.last, location1) <= 25600.0) {
                                flag = true;
                                break;
                            }
                        }
                    }

                    if (flag) {
                        enemychunktickets$state.warmUntil = enemychunktickets$state.clock + 100;
                    }

                    try {
                        updateNavigation(
                            enemychunktickets$state,
                            var1,
                            location,
                            var0.recoveryRadius(),
                            flag || enemychunktickets$state.clock < enemychunktickets$state.warmUntil
                        );
                    } catch (RuntimeException runtimeexception) {
                        if (enemychunktickets$state.clock % 100 == 0) {
                            var1.getLogger().warning("Rustfall navigation ticket retry: " + runtimeexception);
                        }
                    }
                }
            }
        }
    }

    static void wake(RangedSoldier var0, RustfallCore var1) {
        EnemyChunkTickets.State enemychunktickets$state = states.get(var0);
        if (enemychunktickets$state != null && !legacy(var1)) {
            Location location = var0.recoveryHome();
            if (location != null) {
                enemychunktickets$state.warmUntil = enemychunktickets$state.clock + 100;

                try {
                    updateNavigation(enemychunktickets$state, var1, location, var0.recoveryRadius(), true);
                } catch (RuntimeException runtimeexception) {
                    var1.getLogger().warning("Rustfall combat ticket retry: " + runtimeexception);
                }
            }
        }
    }

    private static void updateNavigation(EnemyChunkTickets.State var0, RustfallCore var1, Location var2, double var3, boolean var5) {
        if (!Double.isFinite(var3)) {
            var3 = 64.0;
        }

        var3 = Math.max(1.0, Math.min(64.0, var3)) + 2.0;
        int i = var2.getBlockX();
        int j = var2.getBlockZ();
        if (var0.wide != var5 || var0.radius != var3 || var0.hx != i || var0.hz != j) {
            HashSet<Key> hashset = new HashSet<>();
            World world = var2.getWorld();
            int k = (int)Math.floor(var2.getX() - (var5 ? var3 : 0.0)) >> 4;
            int l = (int)Math.floor(var2.getX() + (var5 ? var3 : 0.0)) >> 4;
            int i1 = (int)Math.floor(var2.getZ() - (var5 ? var3 : 0.0)) >> 4;
            int j1 = (int)Math.floor(var2.getZ() + (var5 ? var3 : 0.0)) >> 4;

            for (int k1 = k; k1 <= l; k1++) {
                for (int l1 = i1; l1 <= j1; l1++) {
                    hashset.add(new EnemyChunkTickets.Key(world, k1, l1, var1));
                }
            }

            for (EnemyChunkTickets.Key enemychunktickets$key : hashset) {
                if (!var0.navigation.contains(enemychunktickets$key)) {
                    retain(enemychunktickets$key, var0.navigationOwner);
                    var0.navigation.add(enemychunktickets$key);
                }
            }

            Iterator iterator = var0.navigation.iterator();

            while (iterator.hasNext()) {
                EnemyChunkTickets.Key enemychunktickets$key1 = (EnemyChunkTickets.Key)iterator.next();
                if (!hashset.contains(enemychunktickets$key1)) {
                    release(enemychunktickets$key1, var0.navigationOwner);
                    iterator.remove();
                }
            }

            var0.wide = var5;
            var0.radius = var3;
            var0.hx = i;
            var0.hz = j;
        }
    }

    private static final class Hold {
        final Set<Object> owners = Collections.newSetFromMap(new IdentityHashMap<>());
        boolean added;

        Hold(boolean var1) {
            this.added = var1;
        }
    }

    private record Key(World world, int x, int z, Plugin plugin) {
    }

    private static final class State {
        Location last;
        double hp;
        double max;
        double phaseMax;
        double reserve;
        int clock;
        int retryAt;
        int failures;
        int warmUntil;
        final Object navigationOwner = new Object();
        final Set<EnemyChunkTickets.Key> navigation = new HashSet<>();
        boolean wide;
        double radius = -1.0;
        int hx;
        int hz;
    }
}
