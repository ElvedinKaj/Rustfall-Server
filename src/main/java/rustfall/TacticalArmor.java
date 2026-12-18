package rustfall;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.Configuration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class TacticalArmor implements Listener {
    static final String KEY = "tactical-armor.backpacks";
    private final RustfallCore plugin;
    private final Map<UUID, TacticalArmor.Pack> packs = new HashMap<>();
    private final Map<UUID, TacticalArmor.Pack> selfPacks = new HashMap<>();
    private static final String SELF_KEY = "tactical-armor.self-view";
    private int clock;
    private int helmetClock;

    TacticalArmor(RustfallCore var1) {
        this.plugin = var1;
        Bukkit.getPluginManager().registerEvents(this, var1);
        Bukkit.getScheduler().runTaskTimer(var1, this::tick, 1L, 1L);
    }

    static String tier(String var0) {
        return switch (var0) {
            case "IRON_CHESTPLATE" -> "iron";
            case "GOLDEN_CHESTPLATE" -> "gold";
            case "DIAMOND_CHESTPLATE" -> "diamond";
            case "NETHERITE_CHESTPLATE" -> "netherite";
            default -> null;
        };
    }

    static String helmetTier(String var0) {
        return switch (var0) {
            case "IRON_HELMET" -> "iron";
            case "GOLDEN_HELMET" -> "gold";
            case "DIAMOND_HELMET" -> "diamond";
            case "NETHERITE_HELMET" -> "netherite";
            default -> null;
        };
    }

    static boolean supportedPose(Pose var0, boolean var1) {
        return !var1 && (var0 == Pose.STANDING || var0 == Pose.SNEAKING);
    }

    static double[] offset(float var0, boolean var1, double var2) {
        double d0 = Math.toRadians(var0);
        double d1 = (var1 ? 0.23 : 0.34) * var2;
        return new double[]{Math.sin(d0) * d1, (var1 ? 1.04 : 1.23) * var2, -Math.cos(d0) * d1};
    }

    private static void remove(Map<UUID, TacticalArmor.Pack> var0, UUID var1) {
        TacticalArmor.Pack tacticalarmor$pack = (TacticalArmor.Pack)var0.remove(var1);
        if (tacticalarmor$pack != null) {
            tacticalarmor$pack.display.remove();
        }
    }

    void close() {
        for (UUID uuid : new ArrayList<>(this.packs.keySet())) {
            remove(this.packs, uuid);
        }

        for (UUID uuid1 : new ArrayList<>(this.selfPacks.keySet())) {
            remove(this.selfPacks, uuid1);
        }
    }

    private void removeGear(UUID var1) {
        remove(this.packs, var1);
        remove(this.selfPacks, var1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent var1) {
        this.removeGear(var1.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent var1) {
        this.removeGear(var1.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent var1) {
        this.removeGear(var1.getPlayer().getUniqueId());
    }

    static boolean visibleTo(UUID var0, UUID var1, boolean var2) {
        return var2 == var0.equals(var1);
    }

    static boolean selfView(Configuration var0, UUID var1) {
        return var0.getBoolean("tactical-armor.self-view." + var1, true);
    }

    private boolean selfView(UUID var1) {
        return selfView(this.plugin.getConfig(), var1);
    }

    static Transformation mountedTransform(float var0, float var1, boolean var2, boolean var3, double var4, double var6, double var8) {
        float f = (float)var4;
        double[] adouble = var3 ? new double[]{0.0, var8 + 0.06 * var4, 0.0} : offset(var0, var2, var4);
        Quaternionf quaternionf = new Quaternionf().rotationY((float)(-Math.toRadians(var0))).rotateX((float)Math.toRadians(var3 ? var1 : (var2 ? -20 : 0)));
        return new Transformation(
            new Vector3f((float)adouble[0], (float)(adouble[1] - var6), (float)adouble[2]), quaternionf, new Vector3f(f, f, f), new Quaternionf()
        );
    }

    static boolean nativeEligible(String var0, String var1, String var2, String var3) {
        return var0 != null && ("minecraft:" + var0).equals(var1) && Objects.equals(var2, var3);
    }

    private void nativeHelmet(EntityEquipment var1) {
        if (var1 != null) {
            ItemStack itemstack = var1.getHelmet();
            if (itemstack != null && !itemstack.getType().isAir()) {
                String s = helmetTier(itemstack.getType().name());
                if (s != null) {
                    Equippable equippable = itemstack.getData(DataComponentTypes.EQUIPPABLE);
                    if (equippable != null && equippable.slot() == EquipmentSlot.HEAD && equippable.assetId() != null) {
                        Key key = itemstack.getData(DataComponentTypes.ITEM_MODEL);
                        String s1 = itemstack.getType().getKey().asString();
                        if (nativeEligible(s, equippable.assetId().asString(), key == null ? s1 : key.asString(), s1)) {
                            ItemStack itemstack1 = itemstack.clone();
                            itemstack1.setData(DataComponentTypes.EQUIPPABLE, equippable.toBuilder().assetId(null));
                            var1.setHelmet(itemstack1, true);
                        }
                    }
                }
            }
        }
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.nativeHelmet(player.getEquipment());
        }

        if (this.helmetClock++ % 20 == 0) {
            for (World world : Bukkit.getWorlds()) {
                for (ArmorStand armorstand : world.getEntitiesByClass(ArmorStand.class)) {
                    if (armorstand.isValid()) {
                        this.nativeHelmet(armorstand.getEquipment());
                    }
                }
            }
        }

        if (!this.plugin.getConfig().getBoolean("tactical-armor.backpacks", true)) {
            this.close();
        } else {
            this.clock++;
            HashSet hashset = new HashSet();

            for (Player player1 : Bukkit.getOnlinePlayers()) {
                UUID uuid2 = player1.getUniqueId();
                if (!player1.isDead()
                    && player1.getGameMode() != GameMode.SPECTATOR
                    && !player1.isInvisible()
                    && !player1.hasPotionEffect(PotionEffectType.INVISIBILITY)
                    && supportedPose(player1.getPose(), player1.isInsideVehicle())) {
                    hashset.add(uuid2);
                    boolean flag = player1.getPose() == Pose.SNEAKING;
                    AttributeInstance attributeinstance = player1.getAttribute(Attribute.SCALE);
                    double d0 = attributeinstance == null ? 1.0 : attributeinstance.getValue();
                    ItemStack itemstack = player1.getInventory().getChestplate();
                    String s = itemstack == null ? null : tier(itemstack.getType().name());
                    this.update(player1, this.packs, s, "backpack", d0, flag, false, false);
                    if (this.selfView(uuid2)) {
                        this.update(player1, this.selfPacks, s, "self_backpack", d0, flag, false, true);
                    } else {
                        remove(this.selfPacks, uuid2);
                    }
                } else {
                    this.removeGear(uuid2);
                }
            }

            for (UUID uuid : new ArrayList<>(this.packs.keySet())) {
                if (!hashset.contains(uuid)) {
                    remove(this.packs, uuid);
                }
            }

            for (UUID uuid1 : new ArrayList<>(this.selfPacks.keySet())) {
                if (!hashset.contains(uuid1)) {
                    remove(this.selfPacks, uuid1);
                }
            }
        }
    }

    private void update(Player var1, Map<UUID, TacticalArmor.Pack> var2, String var3, String var4, double var5, boolean var7, boolean var8, boolean var9) {
        UUID uuid = var1.getUniqueId();
        if (var3 == null) {
            remove(var2, uuid);
        } else {
            TacticalArmor.Pack tacticalarmor$pack = (TacticalArmor.Pack)var2.get(uuid);
            boolean flag = tacticalarmor$pack == null
                || !tacticalarmor$pack.display.isValid()
                || !tacticalarmor$pack.tier.equals(var3)
                || !tacticalarmor$pack.display.getWorld().equals(var1.getWorld());
            Location location = var1.getLocation();
            Location location1 = var1.getEyeLocation();
            Transformation transformation = mountedTransform(
                var8 ? location1.getYaw() : var1.getBodyYaw(), location1.getPitch(), var7, var8, var5, var1.getHeight(), location1.getY() - location.getY()
            );
            if (flag) {
                remove(var2, uuid);
                ItemStack itemstack = new ItemStack(Material.PAPER);
                ItemMeta itemmeta = itemstack.getItemMeta();
                itemmeta.setItemModel(new NamespacedKey("rustfall", "armor/" + var4 + "/" + var3));
                itemstack.setItemMeta(itemmeta);
                Location location2 = location.clone().add(0.0, var1.getHeight(), 0.0);
                location2.setYaw(0.0F);
                location2.setPitch(0.0F);
                ItemDisplay itemdisplay = var1.getWorld().spawn(location2, ItemDisplay.class, var2x -> {
                    var2x.setPersistent(false);
                    var2x.setVisibleByDefault(false);
                    var2x.setGravity(false);
                    var2x.setInvulnerable(true);
                    var2x.setItemStack(itemstack);
                    var2x.setItemDisplayTransform(ItemDisplayTransform.NONE);
                    var2x.setBillboard(Billboard.FIXED);
                    var2x.setTeleportDuration(0);
                    var2x.setInterpolationDuration(1);
                    var2x.setViewRange(1.0F);
                    var2x.setShadowRadius(0.0F);
                    var2x.setShadowStrength(0.0F);
                    var2x.setDisplayWidth(2.0F);
                    var2x.setDisplayHeight(3.0F);
                    var2x.setTransformation(transformation);
                });
                if (!var1.addPassenger(itemdisplay)) {
                    itemdisplay.remove();
                    return;
                }

                tacticalarmor$pack = new TacticalArmor.Pack(itemdisplay, var3);
                var2.put(uuid, tacticalarmor$pack);
            }

            ItemDisplay itemdisplay1 = tacticalarmor$pack.display;
            if (!var1.equals(itemdisplay1.getVehicle()) && !var1.addPassenger(itemdisplay1)) {
                remove(var2, uuid);
            } else {
                if (!flag) {
                    Transformation transformation1 = itemdisplay1.getTransformation();
                    if (!transformation1.getTranslation().equals(transformation.getTranslation(), 1.0E-4F)
                        || !transformation1.getScale().equals(transformation.getScale(), 1.0E-4F)
                        || !transformation1.getLeftRotation().equals(transformation.getLeftRotation(), 1.0E-4F)) {
                        itemdisplay1.setInterpolationDelay(0);
                        itemdisplay1.setTransformation(transformation);
                    }
                }

                if (flag || this.clock % 5 == 0) {
                    HashSet hashset = new HashSet();

                    for (Player player : Bukkit.getOnlinePlayers()) {
                        if (visibleTo(uuid, player.getUniqueId(), var9)
                            && player.getWorld() == var1.getWorld()
                            && !(player.getLocation().distanceSquared(location) > 4096.0)
                            && player.canSee(var1)) {
                            UUID uuid1 = player.getUniqueId();
                            hashset.add(uuid1);
                            if (!tacticalarmor$pack.viewers.contains(uuid1)) {
                                player.showEntity(this.plugin, itemdisplay1);
                            }
                        }
                    }

                    for (UUID uuid2 : tacticalarmor$pack.viewers) {
                        if (!hashset.contains(uuid2)) {
                            Player player1 = Bukkit.getPlayer(uuid2);
                            if (player1 != null) {
                                player1.hideEntity(this.plugin, itemdisplay1);
                            }
                        }
                    }

                    tacticalarmor$pack.viewers.clear();
                    tacticalarmor$pack.viewers.addAll(hashset);
                }
            }
        }
    }

    boolean selfCommand(CommandSender var1, String[] var2) {
        if (!(var1 instanceof Player player)) {
            var1.sendMessage("Run this command in-game.");
            return true;
        } else {
            if (var2.length == 3 && Set.of("on", "off").contains(var2[2])) {
                boolean flag = var2[2].equals("on");
                this.plugin.getConfig().set("tactical-armor.self-view." + player.getUniqueId(), flag);
                this.plugin.saveConfig();
                if (!flag) {
                    remove(this.selfPacks, player.getUniqueId());
                }
            } else if (var2.length != 2 && (var2.length != 3 || !var2[2].equals("status"))) {
                var1.sendMessage("/rustfall armor selfview on|off|status");
                return true;
            }

            var1.sendMessage(
                "Experimental own chest rig: "
                    + (this.selfView(player.getUniqueId()) ? "ON (requires 0.7.38 or compatible core shader pack)" : "OFF (safe mode)")
            );
            return true;
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        if (var2.length == 2 && Set.of("on", "off").contains(var2[1])) {
            this.plugin.getConfig().set("tactical-armor.backpacks", var2[1].equals("on"));
            this.plugin.saveConfig();
            if (var2[1].equals("off")) {
                this.close();
            }
        } else if (var2.length > 1 && (var2.length != 2 || !var2[1].equals("status"))) {
            var1.sendMessage("/rustfall armor on|off|status | selfview on|off|status");
            return true;
        }

        var1.sendMessage(
            "Tactical armor attachments: "
                + (this.plugin.getConfig().getBoolean("tactical-armor.backpacks", true) ? "ON" : "OFF")
                + " | Chest: "
                + this.packs.size()
                + " | Experimental self rigs: "
                + this.selfPacks.size()
                + " | Helmets: native head-slot rendering | Armor textures are controlled by the client resource pack."
        );
        return true;
    }

    private static final class Pack {
        final ItemDisplay display;
        final String tier;
        final Set<UUID> viewers = new HashSet<>();

        Pack(ItemDisplay var1, String var2) {
            this.display = var1;
            this.tier = var2;
        }
    }
}
