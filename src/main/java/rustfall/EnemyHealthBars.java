package rustfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

final class EnemyHealthBars {
    static final double BOSS_RANGE = 24.0;
    static final long COMBAT_TICKS = 160L;
    private long now;
    private final Map<UUID, EnemyHealthBars.Viewer> viewers = new HashMap<>();

    static boolean nearbyBoss(double var0) {
        return var0 <= 576.0;
    }

    static boolean validViewer(Player var0) {
        return var0.isOnline() && !var0.isDead() && var0.getGameMode() == GameMode.SURVIVAL;
    }

    private static double fraction(LivingEntity var0) {
        AttributeInstance attributeinstance = var0.getAttribute(Attribute.MAX_HEALTH);
        return attributeinstance != null && !(attributeinstance.getValue() <= 0.0)
            ? Math.max(0.0, Math.min(1.0, var0.getHealth() / attributeinstance.getValue()))
            : 0.0;
    }

    private static Player playerSource(Entity var0) {
        if (var0 instanceof Player player1) {
            return player1;
        } else {
            return var0 instanceof Projectile projectile && projectile.getShooter() instanceof Player player ? player : null;
        }
    }

    void damage(EntityDamageEvent var1, List<RangedSoldier> var2, ConfigurationSection var3) {
        if (!var1.isCancelled()) {
            Entity entity = var1.getDamageSource().getCausingEntity();
            if (entity == null && var1 instanceof EntityDamageByEntityEvent entitydamagebyentityevent) {
                entity = entitydamagebyentityevent.getDamager();
            }

            Player player3 = playerSource(entity);
            Player player = var1.getEntity() instanceof Player player1 ? player1 : null;
            if (player3 != null || player != null) {
                Entity entity1 = player3 != null ? var1.getEntity() : entity;
                if (entity1 instanceof Husk) {
                    for (RangedSoldier rangedsoldier : var2) {
                        LivingEntity livingentity = rangedsoldier.healthEntity();
                        if (livingentity != null && livingentity.equals(entity1)) {
                            Player player2 = player3 != null ? player3 : player;
                            if (validViewer(player2) && !(var1.getFinalDamage() <= 0.0) && player2.getWorld().equals(livingentity.getWorld())) {
                                boolean flag = Objectives.healthBarBossIds(var3).contains(rangedsoldier.id());
                                if (flag) {
                                    if (player3 != null) {
                                        EnemyHealthBars.Viewer enemyhealthbars$viewer1 = this.viewers.get(player2.getUniqueId());
                                        if (enemyhealthbars$viewer1 != null) {
                                            enemyhealthbars$viewer1.focus.clear();
                                            enemyhealthbars$viewer1.regular.clear();
                                        }
                                    }

                                    return;
                                }

                                EnemyHealthBars.Viewer enemyhealthbars$viewer = this.viewers
                                    .computeIfAbsent(player2.getUniqueId(), var0 -> new EnemyHealthBars.Viewer());
                                enemyhealthbars$viewer.focus.hit(livingentity.getUniqueId(), player3 != null, this.now);
                                return;
                            }

                            return;
                        }
                    }
                }
            }
        }
    }

    void tick(List<RangedSoldier> var1, Map<World, List<Player>> var2, Set<String> var3) {
        this.now++;
        HashMap<UUID, Snapshot> hashmap = new HashMap<>();
        HashMap<World, List<Snapshot>> hashmap1 = new HashMap<>();
        HashSet hashset = new HashSet();

        for (EnemyHealthBars.Viewer enemyhealthbars$viewer : this.viewers.values()) {
            if (enemyhealthbars$viewer.focus.active(this.now)) {
                hashset.add(enemyhealthbars$viewer.focus.target);
            }
        }

        for (RangedSoldier rangedsoldier : var1) {
            if (rangedsoldier.isActive()) {
                LivingEntity livingentity = rangedsoldier.healthEntity();
                if (livingentity != null) {
                    boolean flag = var3.contains(rangedsoldier.id());
                    UUID uuid = livingentity.getUniqueId();
                    if (flag || hashset.contains(uuid)) {
                        EnemyHealthBars.Snapshot enemyhealthbars$snapshot = new EnemyHealthBars.Snapshot(
                            uuid, rangedsoldier.healthBarName(), livingentity.getLocation(), rangedsoldier.healthFraction(), flag
                        );
                        hashmap.put(uuid, enemyhealthbars$snapshot);
                        if (flag) {
                            hashmap1.computeIfAbsent(enemyhealthbars$snapshot.location().getWorld(), var0 -> new ArrayList<>()).add(enemyhealthbars$snapshot);
                        }
                    }
                }
            }
        }

        HashSet hashset1 = new HashSet();

        for (var entry : var2.entrySet()) {
            for (Player player : entry.getValue()) {
                if (validViewer(player)) {
                    UUID uuid1 = player.getUniqueId();
                    Location location = player.getLocation();
                    EnemyHealthBars.Snapshot enemyhealthbars$snapshot1 = null;
                    double d0 = Double.POSITIVE_INFINITY;
                    EnemyHealthBars.Viewer enemyhealthbars$viewer1 = this.viewers.get(uuid1);

                    for (EnemyHealthBars.Snapshot enemyhealthbars$snapshot2 : hashmap1.getOrDefault(location.getWorld(), List.of())) {
                        double d1 = location.distanceSquared(enemyhealthbars$snapshot2.location());
                        if (nearbyBoss(d1)
                            && (
                                d1 < d0
                                    || d1 == d0
                                        && enemyhealthbars$viewer1 != null
                                        && enemyhealthbars$snapshot2.id().equals(enemyhealthbars$viewer1.boss.target)
                            )) {
                            enemyhealthbars$snapshot1 = enemyhealthbars$snapshot2;
                            d0 = d1;
                        }
                    }

                    if (enemyhealthbars$viewer1 != null || enemyhealthbars$snapshot1 != null) {
                        if (enemyhealthbars$viewer1 == null) {
                            enemyhealthbars$viewer1 = new EnemyHealthBars.Viewer();
                            this.viewers.put(uuid1, enemyhealthbars$viewer1);
                        }

                        hashset1.add(uuid1);
                        if (enemyhealthbars$snapshot1 == null) {
                            enemyhealthbars$viewer1.boss.clear();
                        } else {
                            enemyhealthbars$viewer1.boss.show(player, enemyhealthbars$snapshot1, BarColor.RED);
                        }

                        EnemyHealthBars.Snapshot enemyhealthbars$snapshot3 = enemyhealthbars$viewer1.focus.active(this.now)
                            ? (EnemyHealthBars.Snapshot)hashmap.get(enemyhealthbars$viewer1.focus.target)
                            : null;
                        if (enemyhealthbars$snapshot3 != null
                            && !enemyhealthbars$snapshot3.boss()
                            && location.getWorld().equals(enemyhealthbars$snapshot3.location().getWorld())) {
                            enemyhealthbars$viewer1.regular.show(player, enemyhealthbars$snapshot3, BarColor.YELLOW);
                        } else {
                            enemyhealthbars$viewer1.focus.clear();
                            enemyhealthbars$viewer1.regular.clear();
                        }

                        if (enemyhealthbars$viewer1.boss.bar == null
                            && enemyhealthbars$viewer1.regular.bar == null
                            && !enemyhealthbars$viewer1.focus.active(this.now)) {
                            enemyhealthbars$viewer1.clear();
                            this.viewers.remove(uuid1);
                        }
                    }
                }
            }
        }

        this.viewers.entrySet().removeIf(var1x -> {
            if (hashset1.contains(var1x.getKey())) {
                return false;
            }

            var1x.getValue().clear();
            return true;
        });
    }

    void removeEnemy(UUID var1) {
        for (EnemyHealthBars.Viewer enemyhealthbars$viewer : this.viewers.values()) {
            if (var1.equals(enemyhealthbars$viewer.focus.target)) {
                enemyhealthbars$viewer.focus.clear();
                enemyhealthbars$viewer.regular.clear();
            }

            if (var1.equals(enemyhealthbars$viewer.boss.target)) {
                enemyhealthbars$viewer.boss.clear();
            }
        }
    }

    void removePlayer(UUID var1) {
        EnemyHealthBars.Viewer enemyhealthbars$viewer = this.viewers.remove(var1);
        if (enemyhealthbars$viewer != null) {
            enemyhealthbars$viewer.clear();
        }
    }

    void clear() {
        for (EnemyHealthBars.Viewer enemyhealthbars$viewer : this.viewers.values()) {
            enemyhealthbars$viewer.clear();
        }

        this.viewers.clear();
    }

    static final class Focus {
        UUID target;
        long expires;
        boolean outgoing;

        boolean active(long var1) {
            return this.target != null && var1 < this.expires;
        }

        void clear() {
            this.target = null;
            this.expires = 0L;
            this.outgoing = false;
        }

        void hit(UUID var1, boolean var2, long var3) {
            if (var2 || !this.active(var3) || var1.equals(this.target)) {
                boolean flag = this.active(var3) && var1.equals(this.target) && this.outgoing;
                this.target = var1;
                this.expires = var3 + 160L;
                this.outgoing = var2 || flag;
            }
        }
    }

    private static final class Slot {
        BossBar bar;
        UUID target;
        String title;
        double progress = -1.0;

        void show(Player var1, EnemyHealthBars.Snapshot var2, BarColor var3) {
            if (this.bar == null) {
                this.bar = Bukkit.createBossBar(var2.name(), var3, BarStyle.SEGMENTED_10);
                this.bar.addPlayer(var1);
                this.title = var2.name();
            }

            this.target = var2.id();
            if (!var2.name().equals(this.title)) {
                this.bar.setTitle(var2.name());
                this.title = var2.name();
            }

            if (Double.compare(this.progress, var2.progress()) != 0) {
                this.bar.setProgress(var2.progress());
                this.progress = var2.progress();
            }
        }

        void clear() {
            if (this.bar != null) {
                this.bar.removeAll();
            }

            this.bar = null;
            this.target = null;
            this.title = null;
            this.progress = -1.0;
        }
    }

    private record Snapshot(UUID id, String name, Location location, double progress, boolean boss) {
    }

    private static final class Viewer {
        final EnemyHealthBars.Focus focus = new EnemyHealthBars.Focus();
        final EnemyHealthBars.Slot boss = new EnemyHealthBars.Slot();
        final EnemyHealthBars.Slot regular = new EnemyHealthBars.Slot();

        void clear() {
            this.focus.clear();
            this.boss.clear();
            this.regular.clear();
        }
    }
}
