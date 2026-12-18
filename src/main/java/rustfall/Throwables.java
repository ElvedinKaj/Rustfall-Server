package rustfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class Throwables implements Listener {
    static final int STACK = 4;
    static final int FADE = 20;
    static final int FULL = 500;
    static final int LIFE = 540;
    static final double BLAST = 5.0;
    static final double MAX_DAMAGE = 28.0;
    final RustfallCore core;
    final Arsenal arsenal;
    final NamespacedKey key;
    final List<Throwables.Flight> flights = new ArrayList<>();
    final List<Throwables.Cloud> clouds = new ArrayList<>();
    final Map<UUID, Long> last = new HashMap<>();
    long tick;

    static Throwables.Kind kind(String var0) {
        if (var0 == null) {
            return null;
        }

        return switch (var0.toLowerCase(Locale.ROOT)) {
            case "m67", "grenade", "frag_grenade" -> Throwables.Kind.FRAG;
            case "m18", "smoke", "smoke_grenade" -> Throwables.Kind.SMOKE;
            default -> null;
        };
    }

    static double damage(double var0) {
        return 28.0 * Math.max(0.0, 1.0 - Math.max(0.0, var0) / 5.0);
    }

    static double fade(int var0) {
        return Math.clamp(Math.min(var0, 540 - var0) / 20.0, 0.0, 1.0);
    }

    static Vector bounce(Vector var0, Vector var1) {
        double d0 = var0.dot(var1);
        return d0 < 0.0 ? var0.clone().subtract(var1.clone().multiply(1.48 * d0)).multiply(0.78) : var0.clone().multiply(0.78);
    }

    Throwables(RustfallCore var1, Arsenal var2) {
        this.core = var1;
        this.arsenal = var2;
        this.key = new NamespacedKey(var1, "arsenal_throwable");
        Bukkit.getPluginManager().registerEvents(this, var1);
    }

    Throwables.Kind kind(ItemStack var1) {
        return var1 != null && var1.hasItemMeta() ? kind(var1.getItemMeta().getPersistentDataContainer().get(this.key, PersistentDataType.STRING)) : null;
    }

    ItemStack item(Throwables.Kind var1, int var2) {
        ItemStack itemstack = new ItemStack(Material.PAPER, var2);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.displayName(Component.text(var1.name));
        itemmeta.setMaxStackSize(4);
        itemmeta.setItemModel(new NamespacedKey("rustfall", "weapon/" + var1.id));
        itemmeta.getPersistentDataContainer().set(this.key, PersistentDataType.STRING, var1.id);
        itemmeta.lore(
            List.of(
                Component.text("RUSTFALL / THROWABLE"),
                Component.text("Right-click to throw; bounces on blocks"),
                Component.text("Fuse: " + var1.fuse / 20.0 + " seconds from throw"),
                Component.text(var1 == Throwables.Kind.FRAG ? "Up to 28 HP; cover blocks damage" : "25 seconds full violet smoke; no damage")
            )
        );
        Rarity.gear(itemmeta, var1.id);
        itemstack.setItemMeta(itemmeta);
        return itemstack;
    }

    ItemStack puffItem() {
        ItemStack itemstack = new ItemStack(Material.PAPER);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.setItemModel(new NamespacedKey("rustfall", "projectile/violet_smoke"));
        itemstack.setItemMeta(itemmeta);
        return itemstack;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void interact(PlayerInteractEvent var1) {
        if (var1.getHand() == EquipmentSlot.HAND
            && this.kind(var1.getItem()) != null
            && (var1.getAction() == Action.RIGHT_CLICK_AIR || var1.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            var1.setCancelled(true);
            this.throwItem(var1.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void interactEntity(PlayerInteractEntityEvent var1) {
        if (var1.getHand() == EquipmentSlot.HAND
            && this.kind(var1.getPlayer().getInventory().getItemInMainHand()) != null
            && !var1.getRightClicked().hasMetadata("NPC")) {
            var1.setCancelled(true);
            this.throwItem(var1.getPlayer());
        }
    }

    private boolean loaded(Location var1) {
        World world = var1.getWorld();
        return world != null
            && var1.getY() >= world.getMinHeight()
            && var1.getY() < world.getMaxHeight()
            && world.getWorldBorder().isInside(var1)
            && world.isChunkLoaded(var1.getBlockX() >> 4, var1.getBlockZ() >> 4);
    }

    private boolean permitted(Location var1) {
        return this.loaded(var1) && !this.core.traderSafe(var1);
    }

    private boolean current(boolean var1) {
        return var1 == this.core.isRunning() && (var1 || this.core.getConfig().getBoolean("arsenal.admin-test"));
    }

    private void throwItem(Player var1) {
        if (!BubbleShields.blocksFire(var1)) {
            Throwables.Kind throwables$kind = this.kind(var1.getInventory().getItemInMainHand());
            if (throwables$kind != null) {
                if (this.arsenal.allowed(var1) && !this.core.traderSafe(var1.getLocation()) && this.permitted(var1.getEyeLocation())) {
                    if (this.tick - this.last.getOrDefault(var1.getUniqueId(), -100L) >= 8L) {
                        if (this.flights.size() + this.clouds.size() < 32
                            && this.flights.stream().filter(var1x -> var1x.owner.equals(var1.getUniqueId())).count() < 4L
                            && (
                                throwables$kind != Throwables.Kind.SMOKE
                                    || this.clouds.size() + this.flights.stream().filter(var0 -> var0.k == Throwables.Kind.SMOKE).count() < 8L
                            )) {
                            Location location = var1.getEyeLocation();
                            Vector vector = location.getDirection().normalize().multiply(1.1);
                            ItemDisplay itemdisplay = location.getWorld().spawn(location, ItemDisplay.class, var2x -> {
                                var2x.setItemStack(this.item(throwables$kind, 1));
                                var2x.setItemDisplayTransform(ItemDisplayTransform.FIXED);
                                var2x.setPersistent(false);
                                var2x.setTeleportDuration(1);
                                var2x.setViewRange(4.0F);
                            });
                            ItemStack itemstack = var1.getInventory().getItemInMainHand();
                            if (itemstack.getAmount() == 1) {
                                var1.getInventory().setItemInMainHand(null);
                            } else {
                                itemstack.setAmount(itemstack.getAmount() - 1);
                                var1.getInventory().setItemInMainHand(itemstack);
                            }

                            this.flights.add(new Throwables.Flight(throwables$kind, var1, itemdisplay, location, vector, this.core.isRunning()));
                            this.last.put(var1.getUniqueId(), this.tick);
                            var1.swingMainHand();
                            location.getWorld().playSound(location, Sound.ENTITY_SNOWBALL_THROW, 0.85F, 0.85F);
                        } else {
                            var1.sendActionBar(Component.text("Too many active throwables."));
                        }
                    }
                } else {
                    var1.sendActionBar(Component.text("Throwables unavailable here."));
                }
            }
        }
    }

    void clear() {
        for (Throwables.Flight throwables$flight : this.flights) {
            throwables$flight.d.remove();
        }

        for (Throwables.Cloud throwables$cloud : this.clouds) {
            this.remove(throwables$cloud);
        }

        this.flights.clear();
        this.clouds.clear();
        this.last.clear();
    }

    void update() {
        this.tick++;

        for (Throwables.Flight throwables$flight : new ArrayList<>(this.flights)) {
            if (this.flights.contains(throwables$flight)) {
                Player player = Bukkit.getPlayer(throwables$flight.owner);
                if (!this.current(throwables$flight.match)
                    || player == null
                    || player.getWorld() != throwables$flight.at.getWorld()
                    || !this.permitted(throwables$flight.at)
                    || !throwables$flight.d.isValid()) {
                    this.discard(throwables$flight);
                } else if (++throwables$flight.age >= throwables$flight.k.fuse) {
                    this.flights.remove(throwables$flight);

                    try {
                        if (throwables$flight.k == Throwables.Kind.FRAG) {
                            this.explode(throwables$flight, player);
                        } else {
                            this.startCloud(throwables$flight);
                        }
                    } finally {
                        throwables$flight.d.remove();
                    }
                } else if (!throwables$flight.resting && !this.step(throwables$flight)) {
                    this.discard(throwables$flight);
                }
            }
        }

        for (Throwables.Cloud throwables$cloud : new ArrayList<>(this.clouds)) {
            if (this.current(throwables$cloud.match) && this.permitted(throwables$cloud.at) && ++throwables$cloud.age < 540) {
                this.render(throwables$cloud);
            } else {
                this.remove(throwables$cloud);
                this.clouds.remove(throwables$cloud);
            }
        }

        if (this.tick % 200L == 0L) {
            this.last.entrySet().removeIf(var1 -> this.tick - var1.getValue() > 200L);
        }
    }

    private void discard(Throwables.Flight var1) {
        this.flights.remove(var1);
        var1.d.remove();
    }

    private boolean step(Throwables.Flight var1) {
        World world = var1.at.getWorld();
        var1.v.multiply(0.98).add(new Vector(0.0, -0.055, 0.0));
        double d0 = var1.v.length();
        Location location = var1.at.clone().add(var1.v);
        if (!this.loaded(location)) {
            return false;
        }

        RayTraceResult raytraceresult = d0 > 1.0E-5 ? world.rayTraceBlocks(var1.at, var1.v.clone().normalize(), d0, FluidCollisionMode.NEVER, true) : null;
        if (raytraceresult != null && raytraceresult.getHitBlockFace() != null) {
            Vector vector = raytraceresult.getHitBlockFace().getDirection();
            location = raytraceresult.getHitPosition().toLocation(world).add(vector.clone().multiply(0.07));
            var1.v = bounce(var1.v, vector);
            if (vector.getY() > 0.5 && Math.abs(var1.v.getY()) < 0.1 && var1.v.length() < 0.18) {
                var1.resting = true;
                var1.v.zero();
            }

            if (!var1.resting) {
                world.playSound(location, Sound.BLOCK_CHAIN_HIT, 0.35F, 1.2F);
            }
        }

        if (this.permitted(location) && this.permitted(var1.at.clone().add(location.toVector().subtract(var1.at.toVector()).multiply(0.5)))) {
            location.setYaw(var1.at.getYaw() + 18.0F);
            location.setPitch(var1.resting ? 0.0F : var1.at.getPitch() + 25.0F);
            var1.at = location;
            return var1.d.teleport(location);
        } else {
            return false;
        }
    }

    static boolean friendlyBlocked(boolean var0, boolean var1, String var2, String var3) {
        return !var0 && var1 && !var2.isEmpty() && var2.equals(var3);
    }

    static boolean bypassFragImmunity(boolean var0, Class<?> var1) {
        return var0 || Arsenal.bypassMobImmunity(var1);
    }

    private void fragDamage(Player var1, LivingEntity var2, double var3, Location var5, boolean var6) {
        DamageSource damagesource = var6
            ? DamageSource.builder(DamageType.EXPLOSION).withDamageLocation(var5).build()
            : DamageSource.builder(DamageType.PLAYER_EXPLOSION).withCausingEntity(var1).withDirectEntity(var1).withDamageLocation(var5).build();
        if (!bypassFragImmunity(var6, var2.getClass())) {
            this.dealFragHit(var1, var2, var3, damagesource);
        } else {
            int i = var2.getNoDamageTicks();
            double d0 = var2.getHealth() + var2.getAbsorptionAmount();
            var2.setNoDamageTicks(0);

            try {
                this.dealFragHit(var1, var2, var3, damagesource);
            } finally {
                if (!var2.isDead() && var2.getHealth() + var2.getAbsorptionAmount() >= d0) {
                    var2.setNoDamageTicks(Math.max(i, var2.getNoDamageTicks()));
                }
            }
        }
    }

    private void explode(Throwables.Flight var1, Player var2) {
        Location location = var1.at;
        World world = location.getWorld();
        if (!this.core.traderSafe(var2.getLocation()) && this.permitted(location)) {
            world.spawnParticle(Particle.EXPLOSION_EMITTER, location, 1, 0.0, 0.0, 0.0, 0.0);
            world.spawnParticle(Particle.SMOKE, location, 32, 0.8, 0.6, 0.8, 0.05);
            world.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 1.1F, 1.1F);
            var arraylist = new ArrayList<>(world.getNearbyEntities(location, 5.0, 5.0, 5.0));
            arraylist.removeIf(var1x -> var1x.getUniqueId().equals(var2.getUniqueId()));
            arraylist.add(var2);
            boolean flag = this.arsenal.shooting.add(var2.getUniqueId());

            try {
                for (Entity entity : arraylist) {
                    if (!this.current(var1.match)) {
                        break;
                    }

                    if (entity instanceof LivingEntity livingentity
                        && !(livingentity instanceof ArmorStand)
                        && !livingentity.isDead()
                        && !livingentity.hasMetadata("NPC")
                        && !this.core.traderSafe(livingentity.getLocation())
                        && !(livingentity instanceof Player player && player.getGameMode() != GameMode.SURVIVAL)) {
                        boolean flag1 = livingentity.getUniqueId().equals(var2.getUniqueId());
                        if (!(
                            livingentity instanceof Player player1
                                && friendlyBlocked(flag1, var1.match, this.core.matchSide(var2), this.core.matchSide(player1))
                        )) {
                            Vector vector = livingentity.getBoundingBox().getCenter().subtract(location.toVector());
                            double d0 = vector.length();
                            double d1 = damage(d0);
                            if (!(d1 <= 0.0)
                                && (!(d0 > 0.01) || world.rayTraceBlocks(location, vector.clone().normalize(), d0, FluidCollisionMode.NEVER, true) == null)) {
                                this.fragDamage(var2, livingentity, d1, location, flag1);
                            }
                        }
                    }
                }
            } finally {
                if (flag) {
                    this.arsenal.shooting.remove(var2.getUniqueId());
                }
            }
        }
    }

    private void startCloud(Throwables.Flight var1) {
        if (this.permitted(var1.at)) {
            Throwables.Cloud throwables$cloud = new Throwables.Cloud(var1.at.clone(), var1.match);
            World world = throwables$cloud.at.getWorld();
            ItemStack itemstack = this.puffItem();
            Random random = new Random(var1.d.getUniqueId().getLeastSignificantBits());

            for (int i = 0; i < 28; i++) {
                double d0 = i * 2.399963229728653;
                double d1 = Math.sqrt(i / 27.0) * 3.1;
                double d2 = 0.65 + random.nextDouble() * 2.4;
                Location location = throwables$cloud.at.clone().add(Math.cos(d0) * d1, d2, Math.sin(d0) * d1);
                double d3 = 2.7 + random.nextDouble() * 0.9;
                if (this.permitted(location) && location.getBlock().isPassable() && this.puffSafe(location, d3)) {
                    Vector vector = location.toVector().subtract(throwables$cloud.at.toVector());
                    if (!(vector.length() > 0.01)
                        || world.rayTraceBlocks(throwables$cloud.at, vector.clone().normalize(), vector.length(), FluidCollisionMode.NEVER, true) == null) {
                        ItemDisplay itemdisplay = world.spawn(location, ItemDisplay.class, var1x -> {
                            var1x.setItemStack(itemstack);
                            var1x.setItemDisplayTransform(ItemDisplayTransform.NONE);
                            var1x.setPersistent(false);
                            var1x.setBillboard(Billboard.CENTER);
                            var1x.setViewRange(8.0F);
                            var1x.setInterpolationDuration(5);
                            var1x.setShadowRadius(0.0F);
                            var1x.setShadowStrength(0.0F);
                            scale(var1x, 0.01);
                        });
                        throwables$cloud.puffs.add(new Throwables.Puff(itemdisplay, location, d3));
                    }
                }
            }

            if (!throwables$cloud.puffs.isEmpty()) {
                this.clouds.add(throwables$cloud);
                world.playSound(throwables$cloud.at, Sound.BLOCK_FIRE_EXTINGUISH, 0.9F, 0.7F);
            }
        }
    }

    private boolean puffSafe(Location var1, double var2) {
        if (!this.permitted(var1)) {
            return false;
        }

        double d0 = var2 * 0.65;

        for (int i : new int[]{-1, 1}) {
            for (int j : new int[]{-1, 1}) {
                for (int k : new int[]{-1, 1}) {
                    if (this.core.traderSafe(var1.clone().add(i * d0, j * d0, k * d0))) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    private static void scale(ItemDisplay var0, double var1) {
        float f = (float)Math.max(0.01, var1);
        var0.setInterpolationDelay(0);
        var0.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(f, f, f), new Quaternionf()));
    }

    private void render(Throwables.Cloud var1) {
        if (var1.age % 5 == 0) {
            double d0 = fade(var1.age);

            for (Throwables.Puff throwables$puff : var1.puffs) {
                if (throwables$puff.d.isValid()) {
                    if (!this.puffSafe(throwables$puff.at, throwables$puff.size)) {
                        throwables$puff.d.remove();
                    } else {
                        scale(throwables$puff.d, throwables$puff.size * d0);
                        if (d0 > 0.05) {
                            var1.at
                                .getWorld()
                                .spawnParticle(
                                    Particle.DUST,
                                    throwables$puff.at,
                                    Math.max(1, (int)(5.0 * d0)),
                                    0.38 * d0,
                                    0.38 * d0,
                                    0.38 * d0,
                                    0.0,
                                    new DustOptions(Color.fromRGB(135, 71, 171), (float)(2.5 + 1.3 * d0)),
                                    true
                                );
                        }
                    }
                }
            }
        }
    }

    private void remove(Throwables.Cloud var1) {
        for (Throwables.Puff throwables$puff : var1.puffs) {
            throwables$puff.d.remove();
        }
    }

    private void dealFragHit(Player var1, LivingEntity var2, double var3, DamageSource var5) {
        if (var2.getPersistentDataContainer().has(new NamespacedKey(this.core, "custom_enemy"), PersistentDataType.STRING)) {
            var2.damage(var3 * 3.142857142857143, var1);
        } else {
            var2.damage(var3, var5);
        }
    }

    static final class Cloud {
        final Location at;
        final boolean match;
        final List<Throwables.Puff> puffs = new ArrayList<>();
        int age;

        Cloud(Location var1, boolean var2) {
            this.at = var1;
            this.match = var2;
        }
    }

    static final class Flight {
        final Throwables.Kind k;
        final UUID owner;
        final ItemDisplay d;
        final boolean match;
        Location at;
        Vector v;
        int age;
        boolean resting;

        Flight(Throwables.Kind var1, Player var2, ItemDisplay var3, Location var4, Vector var5, boolean var6) {
            this.k = var1;
            this.owner = var2.getUniqueId();
            this.d = var3;
            this.at = var4;
            this.v = var5;
            this.match = var6;
        }
    }

    enum Kind {
        FRAG("m67", "M67 Frag Grenade", 100),
        SMOKE("m18", "M18 Violet Smoke Grenade", 40);

        final String id;
        final String name;
        final int fuse;

        Kind(String nullxx, String nullxxx, int nullxxxx) {
            this.id = nullxx;
            this.name = nullxxx;
            this.fuse = nullxxxx;
        }
    }

    record Puff(ItemDisplay d, Location at, double size) {
    }
}
