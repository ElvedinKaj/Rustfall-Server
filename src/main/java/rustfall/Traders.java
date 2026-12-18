package rustfall;

import io.papermc.paper.event.entity.EntityMoveEvent;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Ghast;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Slime;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.Display.Brightness;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

final class Traders implements Listener {
    static final List<String> COMMANDS = List.of("enable", "disable", "region", "setlabel", "labelrange", "labelscale", "labelname", "combatduration", "status");
    private final RustfallCore core;
    private final CombatTags tags = new CombatTags();
    private final Map<UUID, TextDisplay> labels = new HashMap<>();
    private final Map<UUID, Long> alerts = new HashMap<>();
    private final NamespacedKey customEnemy;
    private final NamespacedKey specialWeapon = new NamespacedKey("weaponsultimate", "weapon-id");
    private boolean regionWarning;

    Traders(RustfallCore var1) {
        this.core = var1;
        this.customEnemy = new NamespacedKey(var1, "custom_enemy");
        Bukkit.getPluginManager().registerEvents(this, var1);
        Bukkit.getScheduler().runTaskTimer(var1, this::tick, 5L, 5L);
    }

    private static long now() {
        return System.nanoTime() / 1000000L;
    }

    private boolean enabled() {
        return this.core.getConfig().getBoolean("trader.enabled", false);
    }

    private String id() {
        return this.core.getConfig().getString("trader.region", "trader_hub");
    }

    private World world() {
        String s = this.core.getConfig().getString("trader.world");
        return s == null ? null : Bukkit.getWorld(s);
    }

    private boolean available() {
        World world = this.world();
        if (world != null && Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            try {
                return TraderRegion.exists(world, this.id());
            } catch (LinkageError | RuntimeException linkageerror) {
                return false;
            }
        } else {
            return false;
        }
    }

    boolean inside(Location var1) {
        if (this.enabled() && var1 != null && var1.getWorld() != null) {
            World world = this.world();
            if (world != null && world.equals(var1.getWorld()) && Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
                try {
                    return TraderRegion.contains(world, this.id(), var1);
                } catch (LinkageError | RuntimeException linkageerror) {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private int duration() {
        return Math.max(1, Math.min(600, this.core.getConfig().getInt("trader.combat-duration", 30)));
    }

    private boolean participant(Player var1) {
        return !var1.hasMetadata("NPC") && var1.getGameMode() == GameMode.SURVIVAL && this.core.isRunning() && !this.core.matchSide(var1).isEmpty();
    }

    private boolean hostile(Entity var1) {
        return var1 != null
            && !var1.hasMetadata("NPC")
            && (
                var1 instanceof Monster
                    || var1 instanceof Slime
                    || var1 instanceof Ghast
                    || var1 instanceof Phantom
                    || var1.getPersistentDataContainer().has(this.customEnemy, PersistentDataType.STRING)
            );
    }

    private Entity attacker(EntityDamageEvent var1) {
        Entity entity = var1.getDamageSource().getCausingEntity();
        if (entity == null && var1 instanceof EntityDamageByEntityEvent entitydamagebyentityevent) {
            entity = entitydamagebyentityevent.getDamager();
        }

        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Entity entity1) {
            entity = entity1;
        }

        if (entity instanceof TNTPrimed tntprimed && tntprimed.getSource() != null) {
            entity = tntprimed.getSource();
        }

        return entity;
    }

    private boolean blockedDamage(EntityDamageEvent var1) {
        if (PvpGrace.active(this.core) && PvpGrace.blocks(this.core, var1.getEntity(), this.attacker(var1))) {
            return true;
        }

        if (!this.enabled()) {
            return false;
        }

        Entity entity = var1.getEntity();
        Entity entity1 = this.attacker(var1);
        if (entity1 == null) {
            return false;
        }

        boolean flag = entity1 instanceof Player || entity instanceof Player || this.hostile(entity1) || this.hostile(entity);
        return flag && (this.inside(entity.getLocation()) || this.inside(entity1.getLocation()));
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void protectEarly(EntityDamageEvent var1) {
        if (this.blockedDamage(var1)) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectLate(EntityDamageEvent var1) {
        if (this.blockedDamage(var1)) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void tagDamage(EntityDamageEvent var1) {
        if (this.enabled() && !(var1.getDamage() <= 0.0) && !this.blockedDamage(var1)) {
            Entity entity = this.attacker(var1);
            Entity entity1 = var1.getEntity();
            if (entity != null && !entity.equals(entity1)) {
                long i = now();
                int j = this.duration();
                if (entity instanceof Player player
                    && entity1 instanceof Player player1
                    && this.participant(player)
                    && this.participant(player1)
                    && !this.core.matchSide(player).equals(this.core.matchSide(player1))) {
                    this.tags.tag(player.getUniqueId(), i, j);
                    this.tags.tag(player1.getUniqueId(), i, j);
                } else if (entity instanceof Player player2 && this.participant(player2) && this.hostile(entity1)) {
                    this.tags.tag(player2.getUniqueId(), i, j);
                } else if (entity1 instanceof Player player3 && this.participant(player3) && this.hostile(entity)) {
                    this.tags.tag(player3.getUniqueId(), i, j);
                }
            }
        }
    }

    private boolean crossed(Location var1, Location var2) {
        return var2 != null
            && (
                !var1.getWorld().equals(var2.getWorld())
                    || var1.getBlockX() != var2.getBlockX()
                    || var1.getBlockY() != var2.getBlockY()
                    || var1.getBlockZ() != var2.getBlockZ()
            );
    }

    private void entry(PlayerMoveEvent var1) {
        if (this.enabled() && this.crossed(var1.getFrom(), var1.getTo())) {
            Player player = var1.getPlayer();
            int i = this.tags.remaining(player.getUniqueId(), now());
            if (CombatTags.denied(i > 0, this.inside(var1.getFrom()), this.inside(var1.getTo()))) {
                var1.setCancelled(true);
                long j = now();
                if (j - this.alerts.getOrDefault(player.getUniqueId(), j - 2000L) >= 2000L) {
                    this.alerts.put(player.getUniqueId(), j);
                    player.sendTitle("§cACCESS DENIED", "§fCombat: §e" + i + "s §fremaining", 0, 35, 5);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void move(PlayerMoveEvent var1) {
        if (!(var1 instanceof PlayerTeleportEvent)) {
            this.entry(var1);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent var1) {
        this.entry(var1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void mobMove(EntityMoveEvent var1) {
        if (this.enabled()
            && this.hostile(var1.getEntity())
            && this.crossed(var1.getFrom(), var1.getTo())
            && this.inside(var1.getTo())
            && !this.inside(var1.getFrom())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void mobTeleport(EntityTeleportEvent var1) {
        if (this.enabled() && this.hostile(var1.getEntity()) && this.inside(var1.getTo()) && !this.inside(var1.getFrom())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void mobTarget(EntityTargetLivingEntityEvent var1) {
        if (this.hostile(var1.getEntity()) && var1.getTarget() instanceof Player player && this.inside(player.getLocation())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void projectile(ProjectileLaunchEvent var1) {
        if (var1.getEntity().getShooter() instanceof Player player
            && this.inside(player.getLocation())
            && !(
                var1.getEntity() instanceof ThrownPotion thrownpotion
                    && thrownpotion.getEffects()
                        .stream()
                        .allMatch(
                            var0 -> Set.of(
                                    "instant_health",
                                    "regeneration",
                                    "fire_resistance",
                                    "speed",
                                    "strength",
                                    "resistance",
                                    "absorption",
                                    "water_breathing",
                                    "night_vision",
                                    "slow_falling",
                                    "jump_boost",
                                    "invisibility",
                                    "luck",
                                    "haste",
                                    "saturation",
                                    "health_boost",
                                    "conduit_power",
                                    "dolphins_grace",
                                    "hero_of_the_village"
                                )
                                .contains(var0.getType().getKey().getKey())
                        )
            )) {
            var1.setCancelled(true);
        }
    }

    private boolean special(ItemStack var1) {
        return var1 != null && var1.hasItemMeta() && var1.getItemMeta().getPersistentDataContainer().has(this.specialWeapon, PersistentDataType.STRING);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void specialty(PlayerInteractEvent var1) {
        if (this.inside(var1.getPlayer().getLocation()) && this.special(var1.getItem())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler
    public void death(PlayerDeathEvent var1) {
        this.tags.clear(var1.getEntity().getUniqueId());
        this.alerts.remove(var1.getEntity().getUniqueId());
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        TextDisplay textdisplay = this.labels.remove(var1.getPlayer().getUniqueId());
        if (textdisplay != null) {
            textdisplay.remove();
        }

        this.alerts.remove(var1.getPlayer().getUniqueId());
    }

    void reset() {
        this.tags.clear();
        this.alerts.clear();
    }

    void close() {
        this.reset();
        this.labels.values().forEach(Entity::remove);
        this.labels.clear();
    }

    private void clearLabels() {
        this.labels.values().forEach(Entity::remove);
        this.labels.clear();
    }

    private void tick() {
        long i = now();
        this.tags.expire(i);
        if (!this.enabled()) {
            this.clearLabels();
        } else if (!this.available()) {
            if (!this.regionWarning) {
                this.core.getLogger().warning("Trader system has no available WorldGuard region; check /rustfall trader status.");
                this.regionWarning = true;
            }

            this.clearLabels();
        } else {
            this.regionWarning = false;
            Location location = this.core.point("trader.label");
            HashSet hashset = new HashSet();
            FileConfiguration fileconfiguration = this.core.getConfig();
            double d0 = fileconfiguration.getDouble("trader.label-range", 500.0);
            float f = (float)fileconfiguration.getDouble("trader.label-scale", 5.0);

            for (Player player : Bukkit.getOnlinePlayers()) {
                UUID uuid = player.getUniqueId();
                int j = this.tags.remaining(uuid, i);
                if (j > 0 && !player.isDead()) {
                    Component.text("IN COMBAT — " + j + "s | Safe zone entry restricted", NamedTextColor.RED);
                }

                if (location != null && !player.isDead() && !player.hasMetadata("NPC") && player.getWorld().equals(location.getWorld())) {
                    double d1 = player.getLocation().distance(location);
                    if (!(d1 > d0)) {
                        Location location1 = ObjectiveWaypoints.project(player.getEyeLocation().toVector(), location.toVector()).toLocation(player.getWorld());
                        if (location1.getWorld().isChunkLoaded(location1.getBlockX() >> 4, location1.getBlockZ() >> 4)) {
                            TextDisplay textdisplay = this.labels.get(uuid);
                            if (textdisplay != null && (!textdisplay.isValid() || !textdisplay.getWorld().equals(location1.getWorld()))) {
                                textdisplay.remove();
                                this.labels.remove(uuid);
                                textdisplay = null;
                            }

                            if (textdisplay == null) {
                                textdisplay = location1.getWorld().spawn(location1, TextDisplay.class, var0 -> {
                                    var0.setPersistent(false);
                                    var0.setVisibleByDefault(false);
                                    var0.setBillboard(Billboard.CENTER);
                                    var0.setSeeThrough(true);
                                    var0.setShadowed(true);
                                    var0.setViewRange(8.0F);
                                    var0.setTeleportDuration(4);
                                    var0.setLineWidth(1000);
                                    var0.setDefaultBackground(false);
                                    var0.setBackgroundColor(Color.fromARGB(0));
                                    var0.setBrightness(new Brightness(15, 15));
                                });
                                this.labels.put(uuid, textdisplay);
                                player.showEntity(this.core, textdisplay);
                            } else if (textdisplay.getLocation().distanceSquared(location1) > 0.0025 && !textdisplay.teleport(location1)) {
                                textdisplay.remove();
                                this.labels.remove(uuid);
                                continue;
                            }

                            hashset.add(uuid);
                            Component component = ((TextComponent)((TextComponent)((TextComponent)((TextComponent)((TextComponent)((TextComponent)((TextComponent)((TextComponent)Component.text(
                                                                    fileconfiguration.getString("trader.label-name", "Trader Outpost").toUpperCase(Locale.ROOT),
                                                                    NamedTextColor.AQUA
                                                                )
                                                                .decorate(TextDecoration.BOLD))
                                                            .append(Component.newline()))
                                                        .append(
                                                            Component.text(Math.round(d1) + "m", NamedTextColor.WHITE).decoration(TextDecoration.BOLD, false)
                                                        ))
                                                    .append(Component.newline()))
                                                .append(Component.text("SAFE ZONE", NamedTextColor.GREEN)))
                                            .append(Component.newline()))
                                        .append(
                                            Component.text("Weapons • Armor • Supplies • Exchange", NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false)
                                        ))
                                    .append(Component.newline()))
                                .append(
                                    Component.text(
                                            j > 0 ? "Entry Restricted — Combat: " + j + "s" : "Entry Available",
                                            j > 0 ? NamedTextColor.RED : NamedTextColor.GREEN
                                        )
                                        .decoration(TextDecoration.BOLD, false)
                                );
                            if (!component.equals(textdisplay.text())) {
                                textdisplay.text(component);
                            }

                            Transformation transformation = textdisplay.getTransformation();
                            if (!transformation.getScale().equals(new Vector3f(f))) {
                                transformation.getScale().set(f);
                                textdisplay.setTransformation(transformation);
                            }
                        }
                    }
                }
            }

            this.labels.entrySet().removeIf(var1x -> {
                if (hashset.contains(var1x.getKey())) {
                    return false;
                }

                var1x.getValue().remove();
                return true;
            });
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        if (var2.length < 2) {
            var1.sendMessage("/rustfall trader " + String.join(" | ", COMMANDS));
            return true;
        }

        FileConfiguration fileconfiguration = this.core.getConfig();
        String s = var2[1].toLowerCase(Locale.ROOT);

        try {
            switch (s) {
                case "enable":
                    if (!this.available()) {
                        var1.sendMessage("Assign a valid WorldGuard region first.");
                        return true;
                    }

                    fileconfiguration.set("trader.enabled", true);
                    break;
                case "disable":
                    fileconfiguration.set("trader.enabled", false);
                    this.close();
                    break;
                case "region":
                    if (var2.length == 3 && var1 instanceof Player player1 && Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
                        String s1 = var2[2].toLowerCase(Locale.ROOT);
                        if (!TraderRegion.exists(player1.getWorld(), s1)) {
                            throw new IllegalArgumentException("Region not found in this world.");
                        }

                        fileconfiguration.set("trader.region", s1);
                        fileconfiguration.set("trader.world", player1.getWorld().getName());
                        break;
                    }

                    throw new IllegalArgumentException("Use in-game: /rustfall trader region <id> with WorldGuard enabled.");
                case "setlabel":
                    if (var1 instanceof Player player && this.world() != null && this.world().equals(player.getWorld())) {
                        this.core.store("trader.label", player.getLocation());
                        break;
                    }

                    throw new IllegalArgumentException("Stand in the assigned region's world.");
                case "labelrange":
                    if (var2.length != 3) {
                        throw new IllegalArgumentException("Range: 1–1000 blocks");
                    }

                    int j = Integer.parseInt(var2[2]);
                    if (j >= 1 && j <= 1000) {
                        fileconfiguration.set("trader.label-range", j);
                        break;
                    }

                    throw new IllegalArgumentException("Range: 1–1000 blocks");
                case "labelscale":
                    if (var2.length != 3) {
                        throw new IllegalArgumentException("Scale: 0.25–20");
                    }

                    double d0 = Double.parseDouble(var2[2]);
                    if (Double.isFinite(d0) && !(d0 < 0.25) && !(d0 > 20.0)) {
                        fileconfiguration.set("trader.label-scale", d0);
                        break;
                    }

                    throw new IllegalArgumentException("Scale: 0.25–20");
                case "labelname":
                    String s2 = String.join(" ", Arrays.copyOfRange(var2, 2, var2.length)).trim();
                    if (!s2.isEmpty() && s2.length() <= 60) {
                        fileconfiguration.set("trader.label-name", s2);
                        break;
                    }

                    throw new IllegalArgumentException("Name: 1–60 characters");
                case "combatduration":
                    if (var2.length != 3) {
                        throw new IllegalArgumentException("Duration: 1–600 seconds");
                    }

                    int i = Integer.parseInt(var2[2]);
                    if (i >= 1 && i <= 600) {
                        fileconfiguration.set("trader.combat-duration", i);
                        break;
                    }

                    throw new IllegalArgumentException("Duration: 1–600 seconds");
                case "status":
                    var1.sendMessage(
                        "Trader: "
                            + (this.enabled() ? "enabled" : "disabled")
                            + " | region: "
                            + this.id()
                            + " | world: "
                            + fileconfiguration.getString("trader.world", "unset")
                            + " | region available: "
                            + this.available()
                            + " | label: "
                            + (this.core.point("trader.label") != null ? "set" : "unset")
                            + " | range: "
                            + fileconfiguration.getInt("trader.label-range", 500)
                            + " | scale: "
                            + fileconfiguration.getDouble("trader.label-scale", 5.0)
                            + " | name: "
                            + fileconfiguration.getString("trader.label-name", "Trader Outpost")
                            + " | combat: "
                            + this.duration()
                            + "s"
                    );
                    return true;
                default:
                    throw new IllegalArgumentException("/rustfall trader " + String.join(" | ", COMMANDS));
            }
        } catch (IllegalArgumentException illegalargumentexception) {
            var1.sendMessage(illegalargumentexception.getMessage());
            return true;
        } catch (LinkageError | IllegalStateException linkageerror) {
            var1.sendMessage("WorldGuard integration unavailable: " + linkageerror.getMessage());
            return true;
        }

        this.core.saveConfig();
        var1.sendMessage("Trader " + s + " saved.");
        return true;
    }
}
