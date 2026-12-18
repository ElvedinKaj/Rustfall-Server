package rustfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

final class Arsenal implements Listener {
    static final List<Arsenal.Gun> GUNS = appendM249(
        List.of(
            new Arsenal.Gun("glock17", "Glock 17", "9mm", 17, 1, 30, 4.0, 0.024, 40, false),
            new Arsenal.Gun("akm", "AKM", "762x39", 30, 4, 56, 7.0, 0.028, 64, true),
            new Arsenal.Gun("m4a1", "M4A1", "556", 30, 3, 44, 5.5, 0.014, 128, true),
            new Arsenal.Gun("g36", "G36", "556", 30, 3, 48, 5.0, 0.006, 108, true),
            new Arsenal.Gun("famas", "FAMAS", "556", 25, 2, 50, 4.5, 0.01, 92, true),
            new Arsenal.Gun("m1a", "M1A", "762x51", 20, 10, 60, 11.0, 0.006, 200, false),
            new Arsenal.Gun("scar17", "FN SCAR-17", "762x51", 20, 6, 60, 8.0, 0.008, 180, true),
            new Arsenal.Gun("svd", "SVD Dragunov", "762x51", 10, 20, 70, 16.0, 0.002, 170, false),
            new Arsenal.Gun("m1014", "M1014", "12g", 7, 8, 70, 2.5, 0.18, 32, false),
            new Arsenal.Gun("rpg7", "RPG-7", "warhead", 1, 20, 120, 60.0, 0.0, 0, false)
        )
    );
    static final Map<String, String> AMMO = Map.of(
        "9mm", "9mm", "556", "5.56", "762x39", "7.62×39", "762x51", "7.62×51", "warhead", "Anti-personnel warhead", "12g", "12 Gauge Shells"
    );
    final RustfallCore core;
    final Throwables throwables;
    final NamespacedKey gunKey;
    final NamespacedKey ammoKey;
    final NamespacedKey roundKey;
    final NamespacedKey serialKey;
    final NamespacedKey zoomKey;
    final Map<UUID, Arsenal.State> states = new HashMap<>();
    long tick;
    final Set<UUID> shooting = new HashSet<>();
    final Set<ItemDisplay> rockets = new HashSet<>();
    private final Map<UUID, Arsenal.ShieldHit> shieldHits = new HashMap<>();
    static final double TRACE_LIMIT = 768.0;
    static final double TRACE_STEP = 8.0;

    Arsenal(RustfallCore var1) {
        this.core = var1;
        this.gunKey = new NamespacedKey(var1, "arsenal_gun");
        this.ammoKey = new NamespacedKey(var1, "arsenal_ammo");
        this.roundKey = new NamespacedKey(var1, "arsenal_rounds");
        this.serialKey = new NamespacedKey(var1, "arsenal_serial");
        this.zoomKey = new NamespacedKey(var1, "arsenal_ads_zoom");
        this.throwables = new Throwables(var1, this);
        Bukkit.getPluginManager().registerEvents(this, var1);
        Bukkit.getScheduler().runTaskTimer(var1, this::update, 1L, 1L);
    }

    static Arsenal.Gun gun(String var0) {
        String s = "m14".equals(var0) ? "m1a" : var0;
        return GUNS.stream().filter(var1x -> var1x.id.equals(s)).findFirst().orElse(null);
    }

    String tag(ItemStack var1, NamespacedKey var2) {
        return var1 != null && var1.hasItemMeta() ? var1.getItemMeta().getPersistentDataContainer().get(var2, PersistentDataType.STRING) : null;
    }

    Arsenal.Gun gun(ItemStack var1) {
        return gun(this.tag(var1, this.gunKey));
    }

    int rounds(ItemStack var1, Arsenal.Gun var2) {
        return Math.clamp(var1.getItemMeta().getPersistentDataContainer().getOrDefault(this.roundKey, PersistentDataType.INTEGER, 0).intValue(), 0, var2.cap);
    }

    static String modelPath(Arsenal.Gun var0, int var1, boolean var2) {
        return "weapon/" + var0.id + (var0.id.equals("rpg7") && var1 > 0 ? "_loaded" : "") + (var2 ? "_aim" : "");
    }

    void appearance(ItemStack var1, Arsenal.Gun var2, int var3, boolean var4) {
        ItemMeta itemmeta = var1.getItemMeta();
        itemmeta.getPersistentDataContainer().set(this.roundKey, PersistentDataType.INTEGER, var3);
        itemmeta.getPersistentDataContainer().set(this.gunKey, PersistentDataType.STRING, var2.id);
        itemmeta.displayName(Component.text(var2.name));
        itemmeta.setItemModel(new NamespacedKey("rustfall", modelPath(var2, var3, var4)));
        writeStats(itemmeta, var2, var3);
        var1.setItemMeta(itemmeta);
    }

    static String statNumber(double var0) {
        return String.format(Locale.ROOT, "%.2f", var0).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    static boolean shotgun(Arsenal.Gun var0) {
        return var0.id.equals("m1014");
    }

    static int pelletCount(Arsenal.Gun var0) {
        return shotgun(var0) ? 8 : 1;
    }

    static double pelletDamage(Arsenal.Gun var0, double var1) {
        return var0.damage * damageFactor(var0, var1);
    }

    static String accuracyLabel(Arsenal.Gun var0) {
        if (shotgun(var0)) {
            return "Wide pellet spread";
        } else if (var0.range == 0) {
            return "Straight flight";
        } else if (var0.spread <= 0.006) {
            return "Very high";
        } else {
            return var0.spread <= 0.014 ? "High" : "Moderate";
        }
    }

    static List<String> statValues(Arsenal.Gun var0, int var1) {
        return List.of(
            var1 + " / " + var0.cap,
            AMMO.get(var0.ammo),
            var0.range == 0 ? "Single shot" : (var0.auto ? "Automatic" : "Semi-auto"),
            shotgun(var0)
                ? statNumber(var0.damage) + " HP × " + pelletCount(var0) + " pellets"
                : statNumber(var0.damage) + " HP" + (var0.range == 0 ? " (area)" : ""),
            var0.range == 0 ? "Until impact" : var0.range + " blocks",
            accuracyLabel(var0),
            statNumber(RifleCadence.shotsPerSecond(20.0 / var0.interval, var0)) + " shots/s",
            statNumber(var0.reload / 20.0) + " s",
            shotgun(var0)
                ? "Full pellet damage through range; spread reduces hits."
                : (var0.range == 0 ? "No damage falloff" : "Full damage through listed range; falloff beyond.")
        );
    }

    static Component statLine(String var0, String var1, NamedTextColor var2) {
        return ((TextComponent)Component.text(var0 + ": ", NamedTextColor.GRAY).append(Component.text(var1, var2))).decoration(TextDecoration.ITALIC, false);
    }

    static List<Component> stats(Arsenal.Gun var0, int var1) {
        List list = statValues(var0, var1);
        ArrayList arraylist = new ArrayList();
        arraylist.add(Component.text("RUSTFALL  /  WEAPON STATS", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        Rarity.add(arraylist, var0);
        arraylist.add(statLine("Loaded", (String)list.get(0), NamedTextColor.WHITE));
        arraylist.add(statLine("Ammo", (String)list.get(1), NamedTextColor.WHITE));
        arraylist.add(statLine("Fire mode", (String)list.get(2), NamedTextColor.AQUA));
        arraylist.add(Component.empty());
        arraylist.add(statLine("Base damage", (String)list.get(3), NamedTextColor.RED));
        if (shotgun(var0)) {
            arraylist.add(statLine("Maximum per shot", statNumber(var0.damage * pelletCount(var0)) + " HP", NamedTextColor.RED));
        }

        arraylist.add(statLine("Effective range", (String)list.get(4), NamedTextColor.GREEN));
        arraylist.add(statLine("Accuracy", (String)list.get(5), NamedTextColor.GREEN));
        arraylist.add(statLine("Fire rate", (String)list.get(6), NamedTextColor.WHITE));
        arraylist.add(statLine("Reload time", (String)list.get(7), NamedTextColor.WHITE));
        return UnloadWeapons.controls(arraylist);
    }

    static void writeStats(ItemMeta var0, Arsenal.Gun var1, int var2) {
        Rarity.gun(var0, var1);
        var0.lore(stats(var1, var2));
        var0.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
    }

    boolean refreshStats(ItemStack var1) {
        Arsenal.Gun arsenal$gun = this.gun(var1);
        if (arsenal$gun == null) {
            return Rarity.refresh(this, var1);
        }

        ItemMeta itemmeta = var1.getItemMeta();
        int i = this.rounds(var1, arsenal$gun);
        if (stats(arsenal$gun, i).equals(itemmeta.lore()) && itemmeta.hasItemFlag(ItemFlag.HIDE_ATTRIBUTES) && itemmeta.hasItemFlag(ItemFlag.HIDE_UNBREAKABLE)) {
            return false;
        }

        writeStats(itemmeta, arsenal$gun, i);
        var1.setItemMeta(itemmeta);
        return true;
    }

    void refreshPlayerStats(Player var1) {
        PlayerInventory playerinventory = var1.getInventory();

        for (int i = 0; i < playerinventory.getSize(); i++) {
            ItemStack itemstack = playerinventory.getItem(i);
            if (this.refreshStats(itemstack)) {
                playerinventory.setItem(i, itemstack);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void statsInventoryOpen(InventoryOpenEvent var1) {
        if (var1.getPlayer() instanceof Player player) {
            this.refreshPlayerStats(player);
        }

        if (var1.getInventory() instanceof MerchantInventory merchantinventory) {
            Merchant merchant = merchantinventory.getMerchant();
            ArrayList arraylist = new ArrayList<>(merchant.getRecipes());
            boolean flag = false;

            for (int i = 0; i < arraylist.size(); i++) {
                MerchantRecipe merchantrecipe = (MerchantRecipe)arraylist.get(i);
                ItemStack itemstack = merchantrecipe.getResult();
                if (this.refreshStats(itemstack)) {
                    MerchantRecipe merchantrecipe1 = new MerchantRecipe(
                        itemstack,
                        merchantrecipe.getUses(),
                        merchantrecipe.getMaxUses(),
                        merchantrecipe.hasExperienceReward(),
                        merchantrecipe.getVillagerExperience(),
                        merchantrecipe.getPriceMultiplier(),
                        merchantrecipe.getDemand(),
                        merchantrecipe.getSpecialPrice(),
                        merchantrecipe.shouldIgnoreDiscounts()
                    );
                    merchantrecipe1.setIngredients(merchantrecipe.getIngredients());
                    arraylist.set(i, merchantrecipe1);
                    flag = true;
                }
            }

            if (flag) {
                merchant.setRecipes(arraylist);
            }
        }
    }

    void prepareLootItem(ItemStack var1) {
        Arsenal.Gun arsenal$gun = this.gun(var1);
        if (arsenal$gun != null) {
            ItemMeta itemmeta = var1.getItemMeta();
            itemmeta.getPersistentDataContainer().set(this.serialKey, PersistentDataType.STRING, UUID.randomUUID().toString());
            var1.setItemMeta(itemmeta);
            this.appearance(var1, arsenal$gun, this.rounds(var1, arsenal$gun), false);
        }
    }

    ItemStack makeGun(Arsenal.Gun var1) {
        ItemStack itemstack = new ItemStack(Material.CARROT_ON_A_STICK);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.displayName(Component.text(var1.name));
        itemmeta.setMaxStackSize(1);
        itemmeta.setUnbreakable(true);
        itemmeta.getPersistentDataContainer().set(this.gunKey, PersistentDataType.STRING, var1.id);
        itemmeta.getPersistentDataContainer().set(this.serialKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        itemstack.setItemMeta(itemmeta);
        this.appearance(itemstack, var1, 0, false);
        return itemstack;
    }

    ItemStack makeAmmo(String var1, int var2) {
        ItemStack itemstack = new ItemStack(Material.PAPER, var2);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.displayName(Component.text(AMMO.get(var1)));
        itemmeta.setMaxStackSize(var1.equals("warhead") ? 8 : 64);
        itemmeta.setItemModel(new NamespacedKey("rustfall", "ammo/" + var1));
        itemmeta.getPersistentDataContainer().set(this.ammoKey, PersistentDataType.STRING, var1);
        itemstack.setItemMeta(itemmeta);
        return itemstack;
    }

    int reserve(Player var1, String var2) {
        int i = 0;

        for (ItemStack itemstack : var1.getInventory().getStorageContents()) {
            if (var2.equals(this.tag(itemstack, this.ammoKey))) {
                i += itemstack.getAmount();
            }
        }

        return i;
    }

    int take(Player var1, String var2, int var3) {
        int i = var3;

        for (int j = 0; j < 36 && i > 0; j++) {
            ItemStack itemstack = var1.getInventory().getItem(j);
            if (var2.equals(this.tag(itemstack, this.ammoKey))) {
                int k = Math.min(i, itemstack.getAmount());
                i -= k;
                if (k == itemstack.getAmount()) {
                    var1.getInventory().setItem(j, null);
                } else {
                    itemstack.setAmount(itemstack.getAmount() - k);
                    var1.getInventory().setItem(j, itemstack);
                }
            }
        }

        return var3 - i;
    }

    boolean allowed(Player var1) {
        return !var1.isDead()
            && (
                this.core.isRunning() && var1.getGameMode() == GameMode.SURVIVAL && !this.core.matchSide(var1).isEmpty()
                    || !this.core.isRunning()
                        && (var1.getGameMode() == GameMode.SURVIVAL || var1.getGameMode() == GameMode.CREATIVE)
                        && var1.hasPermission("rustfall.admin")
                        && this.core.getConfig().getBoolean("arsenal.admin-test", false)
            );
    }

    Arsenal.State state(Player var1, ItemStack var2) {
        Arsenal.State arsenal$state = this.states.computeIfAbsent(var1.getUniqueId(), var0 -> new Arsenal.State());
        String s = this.tag(var2, this.serialKey);
        int i = var1.getInventory().getHeldItemSlot();
        if (!Objects.equals(s, arsenal$state.serial) || i != arsenal$state.slot) {
            arsenal$state.serial = s;
            arsenal$state.slot = i;
            arsenal$state.aim = false;
            arsenal$state.finish = 0L;
            arsenal$state.recoilUntil = 0L;
            arsenal$state.m249Burst = 0;
            arsenal$state.m249Clock = 0;
            arsenal$state.lastRight = -4611686018427387904L;
            RifleCadence.reset(arsenal$state);
        }

        return arsenal$state;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void interact(PlayerInteractEvent var1) {
        if (var1.getHand() == EquipmentSlot.HAND) {
            Player player = var1.getPlayer();
            ItemStack itemstack = player.getInventory().getItemInMainHand();
            Arsenal.Gun arsenal$gun = this.gun(itemstack);
            if (arsenal$gun != null) {
                boolean flag = var1.getAction() == Action.RIGHT_CLICK_AIR || var1.getAction() == Action.RIGHT_CLICK_BLOCK;
                if (flag) {
                    var1.setCancelled(true);
                    if (!this.allowed(player)) {
                        player.sendActionBar(Component.text("Weapons unavailable: enable admin testing or join a match."));
                    } else {
                        this.trigger(player, itemstack, arsenal$gun, this.state(player, itemstack));
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void rightEntity(PlayerInteractEntityEvent var1) {
        if (var1.getHand() == EquipmentSlot.HAND) {
            Player player = var1.getPlayer();
            ItemStack itemstack = player.getInventory().getItemInMainHand();
            Arsenal.Gun arsenal$gun = this.gun(itemstack);
            if (arsenal$gun != null) {
                var1.setCancelled(true);
                if (!this.allowed(player)) {
                    player.sendActionBar(Component.text("Weapons unavailable: enable admin testing or join a match."));
                } else {
                    this.trigger(player, itemstack, arsenal$gun, this.state(player, itemstack));
                }
            }
        }
    }

    static boolean triggerAllowed(boolean var0, long var1, long var3) {
        return var0 || var1 - var3 >= 6L;
    }

    static boolean triggerAllowed(Arsenal.Gun var0, long var1, long var3) {
        long i = var1 - var3;
        return triggerAllowed(var0.auto, var1, var3) || var0.id.equals("glock17") && i >= 1L && i <= 3L;
    }

    void trigger(Player var1, ItemStack var2, Arsenal.Gun var3, Arsenal.State var4) {
        RifleCadence.pulse(var3, var4, this.tick);
        long i = var4.lastRight;
        var4.lastRight = this.tick;
        if (triggerAllowed(var3, this.tick, i)) {
            this.fire(var1, var2, var3, var4);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void swing(PlayerAnimationEvent var1) {
        if (var1.getAnimationType() == PlayerAnimationType.ARM_SWING) {
            Player player = var1.getPlayer();
            ItemStack itemstack = player.getInventory().getItemInMainHand();
            Arsenal.Gun arsenal$gun = this.gun(itemstack);
            if (arsenal$gun != null) {
                if (this.allowed(player)) {
                    Arsenal.State arsenal$state = this.state(player, itemstack);
                    if (arsenal$state.finish == 0L && this.tick - arsenal$state.lastAim >= 5L && this.tick - arsenal$state.lastRight > 1L) {
                        arsenal$state.lastAim = this.tick;
                        arsenal$state.aim = !arsenal$state.aim;
                        arsenal$state.recoilUntil = 0L;
                        this.zoom(player, arsenal$state.aim ? zoomAmount(arsenal$gun) : 0.0);
                        this.appearance(itemstack, arsenal$gun, this.rounds(itemstack, arsenal$gun), arsenal$state.aim);
                        player.getInventory().setItemInMainHand(itemstack);
                        player.playSound(
                            player.getLocation(),
                            arsenal$state.aim ? Sound.ITEM_ARMOR_EQUIP_CHAIN : Sound.ITEM_ARMOR_EQUIP_LEATHER,
                            0.35F,
                            arsenal$state.aim ? 1.55F : 0.95F
                        );
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void blockDamage(BlockDamageEvent var1) {
        if (this.gun(var1.getPlayer().getInventory().getItemInMainHand()) != null) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void blockBreak(BlockBreakEvent var1) {
        if (this.gun(var1.getPlayer().getInventory().getItemInMainHand()) != null) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void swap(PlayerSwapHandItemsEvent var1) {
        Player player = var1.getPlayer();
        ItemStack itemstack = player.getInventory().getItemInMainHand();
        Arsenal.Gun arsenal$gun = this.gun(itemstack);
        if (arsenal$gun != null) {
            var1.setCancelled(true);
            if (!this.allowed(player)) {
                player.sendActionBar(Component.text("Weapons unavailable: enable admin testing or join a match."));
            } else {
                Arsenal.State arsenal$state = this.state(player, itemstack);
                if (arsenal$state.finish == 0L) {
                    if (this.rounds(itemstack, arsenal$gun) >= arsenal$gun.cap) {
                        player.sendActionBar(Component.text("Weapon already full."));
                    } else if (this.reserve(player, arsenal$gun.ammo) == 0) {
                        player.sendActionBar(Component.text("No compatible ammunition: " + AMMO.get(arsenal$gun.ammo)));
                    } else {
                        arsenal$state.aim = false;
                        arsenal$state.recoilUntil = 0L;
                        this.zoom(player, 0.0);
                        this.appearance(itemstack, arsenal$gun, this.rounds(itemstack, arsenal$gun), false);
                        player.getInventory().setItemInMainHand(itemstack);
                        arsenal$state.finish = this.tick + arsenal$gun.reload;
                        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_IRON, 0.6F, 1.2F);
                    }
                }
            }
        }
    }

    static double zoomAmount(Arsenal.Gun var0) {
        return switch (var0.id) {
            case "g36" -> 1.95;
            case "m1a" -> 6.0;
            case "svd" -> 10.0;
            default -> 0.0;
        };
    }

    void zoom(Player var1, double var2) {
        var2 = SniperZoom.translate(var1, var2);
        AttributeInstance attributeinstance = var1.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attributeinstance != null) {
            AttributeModifier attributemodifier = attributeinstance.getModifier(this.zoomKey);
            if (attributemodifier == null || Double.compare(attributemodifier.getAmount(), var2) != 0) {
                if (attributemodifier != null) {
                    attributeinstance.removeModifier(attributemodifier);
                }

                if (var2 != 0.0) {
                    attributeinstance.addTransientModifier(new AttributeModifier(this.zoomKey, var2, Operation.MULTIPLY_SCALAR_1));
                }
            }
        }
    }

    void clear(Player var1) {
        PickupHud.clearWeapon(var1);
        this.zoom(var1, 0.0);
        Arsenal.State arsenal$state = this.states.remove(var1.getUniqueId());
        ItemStack itemstack = var1.getInventory().getItemInMainHand();
        Arsenal.Gun arsenal$gun = this.gun(itemstack);
        if (arsenal$gun != null && arsenal$state != null && arsenal$state.aim) {
            this.appearance(itemstack, arsenal$gun, this.rounds(itemstack, arsenal$gun), false);
            var1.getInventory().setItemInMainHand(itemstack);
        }
    }

    @EventHandler
    public void held(PlayerItemHeldEvent var1) {
        this.clear(var1.getPlayer());
    }

    @EventHandler
    public void quit(PlayerQuitEvent var1) {
        this.clear(var1.getPlayer());
    }

    @EventHandler
    public void death(PlayerDeathEvent var1) {
        this.zoom(var1.getEntity(), 0.0);
        this.states.remove(var1.getEntity().getUniqueId());
    }

    @EventHandler
    public void changedWorld(PlayerChangedWorldEvent var1) {
        this.clear(var1.getPlayer());
    }

    @EventHandler
    public void joined(PlayerJoinEvent var1) {
        this.zoom(var1.getPlayer(), 0.0);
    }

    @EventHandler
    public void drop(PlayerDropItemEvent var1) {
        ItemStack itemstack = var1.getItemDrop().getItemStack();
        Arsenal.Gun arsenal$gun = this.gun(itemstack);
        if (arsenal$gun != null) {
            this.appearance(itemstack, arsenal$gun, this.rounds(itemstack, arsenal$gun), false);
            var1.getItemDrop().setItemStack(itemstack);
            this.states.remove(var1.getPlayer().getUniqueId());
            this.zoom(var1.getPlayer(), 0.0);
        }
    }

    void close() {
        this.throwables.clear();

        for (Player player : Bukkit.getOnlinePlayers()) {
            this.clear(player);
        }

        for (ItemDisplay itemdisplay : this.rockets) {
            itemdisplay.remove();
        }

        this.rockets.clear();
    }

    void removeRocket(ItemDisplay var1) {
        var1.remove();
        this.rockets.remove(var1);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void melee(EntityDamageByEntityEvent var1) {
        if (var1.getDamager() instanceof Player player
            && this.gun(player.getInventory().getItemInMainHand()) != null
            && !this.shooting.contains(player.getUniqueId())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void observeShieldBlock(EntityDamageByEntityEvent var1) {
        if (var1.getDamager() instanceof Player player) {
            Arsenal.ShieldHit arsenal$shieldhit = this.shieldHits.get(player.getUniqueId());
            if (arsenal$shieldhit != null
                && arsenal$shieldhit.target.equals(var1.getEntity())
                && var1.isApplicable(DamageModifier.BLOCKING)
                && !(var1.getDamage(DamageModifier.BLOCKING) >= 0.0)) {
                EquipmentSlot equipmentslot = arsenal$shieldhit.target.getActiveItemHand();
                if (equipmentslot != null
                    && (equipmentslot == EquipmentSlot.HAND || equipmentslot == EquipmentSlot.OFF_HAND)
                    && arsenal$shieldhit.target.getInventory().getItem(equipmentslot).getType() == Material.SHIELD) {
                    arsenal$shieldhit.event = var1;
                    arsenal$shieldhit.hand = equipmentslot;
                }
            }
        }
    }

    static boolean bypassMobImmunity(Class<?> var0) {
        return Mob.class.isAssignableFrom(var0) && !Player.class.isAssignableFrom(var0);
    }

    void damage(Player var1, LivingEntity var2, double var3, Arsenal.Gun var5) {
        if (!BubbleShields.blocksGunDamage(var1, var2)) {
            if (var2 != var1
                && !(var2 instanceof ArmorStand)
                && !var2.isDead()
                && !this.core.traderSafe(var1.getLocation())
                && !this.core.traderSafe(var2.getLocation())) {
                UUID uuid = var1.getUniqueId();
                boolean flag = this.shooting.add(uuid);
                Arsenal.ShieldHit arsenal$shieldhit = var2 instanceof Player player && player.getGameMode() == GameMode.SURVIVAL && var5.range() > 0
                    ? new Arsenal.ShieldHit(player, var5)
                    : null;
                Arsenal.ShieldHit arsenal$shieldhit1 = this.shieldHits.remove(uuid);
                if (arsenal$shieldhit != null) {
                    this.shieldHits.put(uuid, arsenal$shieldhit);
                }

                try {
                    if (bypassMobImmunity(var2.getClass())) {
                        int i = var2.getNoDamageTicks();
                        double d0 = var2.getHealth() + var2.getAbsorptionAmount();
                        var2.setNoDamageTicks(0);

                        try {
                            var2.damage(var3, var1);
                        } finally {
                            if (!var2.isDead() && var2.getHealth() + var2.getAbsorptionAmount() >= d0) {
                                var2.setNoDamageTicks(Math.max(i, var2.getNoDamageTicks()));
                            }
                        }
                    } else {
                        FirearmPvP.apply(var2, var3, var1, var5, this.core);
                    }

                    if (arsenal$shieldhit != null
                        && arsenal$shieldhit.event != null
                        && !arsenal$shieldhit.event.isCancelled()
                        && !arsenal$shieldhit.target.isDead()
                        && arsenal$shieldhit.target.getInventory().getItem(arsenal$shieldhit.hand).getType() == Material.SHIELD) {
                        int j = ShieldWear.extra(var5, -arsenal$shieldhit.event.getDamage(DamageModifier.BLOCKING));
                        if (j > 0) {
                            arsenal$shieldhit.target.damageItemStack(arsenal$shieldhit.hand, j);
                        }
                    }
                } finally {
                    this.shieldHits.remove(uuid);
                    if (arsenal$shieldhit1 != null) {
                        this.shieldHits.put(uuid, arsenal$shieldhit1);
                    }

                    if (flag) {
                        this.shooting.remove(uuid);
                    }
                }
            }
        }
    }

    private void playGunshot(World var1, Location var2, Arsenal.Gun var3) {
        if (RifleAudio.playerRifle(var3)) {
            RifleAudio.play(var2, SoundCategory.PLAYERS, 1.0F);
        } else {
            switch (var3.id) {
                case "m1014":
                    var1.playSound(var2, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0F, 0.62F);
                    var1.playSound(var2, Sound.ITEM_CROSSBOW_SHOOT, 0.55F, 0.65F);
                    break;
                case "glock17":
                    var1.playSound(var2, "rustfall:glock17.gunshot", SoundCategory.PLAYERS, 1.0F, 1.0F);
                    break;
                case "rpg7":
                    var1.playSound(var2, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0F, 0.75F);
                    var1.playSound(var2, Sound.ENTITY_BREEZE_SHOOT, 0.6F, 0.7F);
                    break;
                default:
                    var1.playSound(var2, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.95F, 1.05F);
                    var1.playSound(var2, Sound.ITEM_CROSSBOW_SHOOT, 0.35F, 0.7F);
            }
        }
    }

    static boolean optic(Arsenal.Gun var0) {
        return Set.of("m4a1", "g36", "m1a", "svd", "m249").contains(var0.id);
    }

    static String activeModel(Arsenal.Gun var0, int var1, boolean var2, boolean var3) {
        return modelPath(var0, var1, var2);
    }

    void applyKick(ItemStack var1, Arsenal.Gun var2, int var3) {
    }

    static int recoilTicks(Arsenal.Gun var0) {
        return 0;
    }

    static boolean rapidRecoilRecovery(Arsenal.Gun var0, long var1, long var3) {
        return (var0.id.equals("glock17") || var0.id.equals("famas")) && var3 > 0L && var1 <= var3;
    }

    void fire(Player var1, ItemStack var2, Arsenal.Gun var3, Arsenal.State var4) {
        if (!BubbleShields.blocksFire(var1)) {
            if (this.tick >= var4.next && var4.finish == 0L && this.allowed(var1)) {
                if (this.core.traderSafe(var1.getLocation())) {
                    var1.sendActionBar(Component.text("Weapons disabled in the safe zone.", NamedTextColor.RED));
                } else {
                    int i = this.rounds(var2, var3);
                    if (i == 0) {
                        var4.next = this.tick + 8L;
                        var1.playSound(var1.getLocation(), Sound.BLOCK_LEVER_CLICK, 0.5F, 0.7F);
                    } else {
                        var4.next = this.tick + RifleCadence.interval(var3.interval, var3, var4);
                        this.appearance(var2, var3, i - 1, var4.aim);
                        if (var4.aim) {
                            if (rapidRecoilRecovery(var3, this.tick, var4.recoilUntil)) {
                                var4.recoilUntil = 0L;
                            } else {
                                var4.recoilUntil = this.tick + recoilTicks(var3);
                                this.applyKick(var2, var3, i - 1);
                            }
                        }

                        var1.getInventory().setItemInMainHand(var2);
                        Location location = var1.getEyeLocation();
                        World world = var1.getWorld();
                        Vector vector = location.getDirection().clone();
                        m249Recoil(var3, var4, this.tick, vector);
                        ThreadLocalRandom threadlocalrandom = ThreadLocalRandom.current();
                        if (!shotgun(var3)) {
                            vector.add(
                                    new Vector(
                                        (threadlocalrandom.nextDouble() - 0.5) * var3.spread,
                                        (threadlocalrandom.nextDouble() - 0.5) * var3.spread,
                                        (threadlocalrandom.nextDouble() - 0.5) * var3.spread
                                    )
                                )
                                .normalize();
                        }

                        Vector vector1 = location.toVector().add(vector.clone().multiply(0.75));
                        Location location1 = vector1.toLocation(world);
                        this.playGunshot(world, location1, var3);
                        if (var3.id.equals("rpg7")) {
                            this.launchRpg(var1, var3, vector, location1);
                            CameraRecoil.kick(var1, var3, var4, this.tick);
                        } else if (shotgun(var3)) {
                            this.firePellets(var1, var3, location);
                            CameraRecoil.kick(var1, var3, var4, this.tick);
                        } else {
                            Arsenal.BulletTrace arsenal$bullettrace = this.traceBullet(var1, var3, location, vector);
                            RayTraceResult raytraceresult = arsenal$bullettrace.hit();
                            Location location2 = arsenal$bullettrace.end();
                            double d0 = arsenal$bullettrace.distance();
                            if (raytraceresult != null && raytraceresult.getHitEntity() instanceof LivingEntity livingentity) {
                                this.damage(var1, livingentity, var3.damage * damageFactor(var3, d0), var3);
                            }

                            Location location3 = location1.clone().add(0.0, -0.18, 0.0);
                            if (!var3.auto) {
                                world.spawnParticle(Particle.FLAME, location3, 1, 0.0, 0.0, 0.0, 0.0);
                            }

                            AutoFireVisuals.emit(world, Particle.SMOKE, location3, 1, 0.0, 0.0, 0.0, 0.0, var3.auto, i);
                            double d2 = Math.min(d0, Math.min(64, var3.range));

                            for (double d1 = AutoFireVisuals.start(0.9, var3.auto);
                                d1 < d2;
                                d1 += AutoFireVisuals.spacing(Math.max(0.45, d2 / 42.0), var3.auto)
                            ) {
                                this.tracer(world, bulletPoint(location, vector, var3, d1));
                            }

                            for (double d3 = d2 + 2.0; d3 < d0; d3 += AutoFireVisuals.spacing(Math.max(2.0, (d0 - d2) / 28.0), var3.auto)) {
                                this.tracer(world, bulletPoint(location, vector, var3, d3));
                            }

                            if (raytraceresult != null) {
                                AutoFireVisuals.emit(world, Particle.CRIT, location2, 8, 0.1, 0.1, 0.1, 0.08, var3.auto, i);
                            }

                            CameraRecoil.kick(var1, var3, var4, this.tick);
                        }
                    }
                }
            }
        }
    }

    static Vector pelletDirection(Vector var0, double var1, double var3, double var5) {
        Vector vector = var0.clone().normalize();
        Vector vector1 = vector.clone().crossProduct(Math.abs(vector.getY()) > 0.98 ? new Vector(0, 0, 1) : new Vector(0, 1, 0)).normalize();
        Vector vector2 = vector1.clone().crossProduct(vector).normalize();
        return vector.add(vector1.multiply(var1 * var5)).add(vector2.multiply(var3 * var5)).normalize();
    }

    void firePellets(Player var1, Arsenal.Gun var2, Location var3) {
        World world = var3.getWorld();
        Vector vector = var3.getDirection();
        ThreadLocalRandom threadlocalrandom = ThreadLocalRandom.current();
        LinkedHashMap<LivingEntity, Double> linkedhashmap = new LinkedHashMap<>();
        ArrayList arraylist = new ArrayList();
        ArrayList arraylist1 = new ArrayList();

        for (int i = 0; i < pelletCount(var2); i++) {
            double d0 = threadlocalrandom.nextDouble() * Math.PI * 2.0;
            double d1 = Math.sqrt(threadlocalrandom.nextDouble());
            Vector vector2 = pelletDirection(vector, Math.cos(d0) * d1, Math.sin(d0) * d1, var2.spread);
            Arsenal.BulletTrace arsenal$bullettrace = this.traceBullet(var1, var2, var3, vector2);
            arraylist.add(arsenal$bullettrace);
            arraylist1.add(vector2);
            if (arsenal$bullettrace.hit() != null && arsenal$bullettrace.hit().getHitEntity() instanceof LivingEntity livingentity) {
                linkedhashmap.merge(livingentity, pelletDamage(var2, arsenal$bullettrace.distance()), Double::sum);
            }
        }

        linkedhashmap.forEach((var3x, var4x) -> this.damage(var1, var3x, var4x, var2));

        for (int j = 0; j < arraylist.size(); j++) {
            Arsenal.BulletTrace arsenal$bullettrace1 = (Arsenal.BulletTrace)arraylist.get(j);
            Vector vector1 = (Vector)arraylist1.get(j);

            for (double d2 = 1.2; d2 < arsenal$bullettrace1.distance(); d2 += Math.max(1.4, arsenal$bullettrace1.distance() / 13.0)) {
                this.tracer(world, bulletPoint(var3, vector1, var2, d2));
            }

            if (arsenal$bullettrace1.hit() != null) {
                world.spawnParticle(Particle.CRIT, arsenal$bullettrace1.end(), 2, 0.05, 0.05, 0.05, 0.02);
            }
        }

        world.spawnParticle(Particle.SMOKE, var3.clone().add(vector.clone().multiply(0.8)).subtract(0.0, 0.18, 0.0), 1, 0.0, 0.0, 0.0, 0.0);
    }

    static double damageFactor(Arsenal.Gun var0, double var1) {
        return var0.range != 0 && !(var1 <= var0.range) ? Math.max(0.2, 1.0 - 0.8 * (var1 / var0.range - 1.0)) : 1.0;
    }

    static double arcadeDrop(Arsenal.Gun var0, double var1) {
        double d0 = Math.max(0.0, var1 - var0.range) / 100.0;
        return 3.0 * d0 * d0;
    }

    static Location bulletPoint(Location var0, Vector var1, Arsenal.Gun var2, double var3) {
        return var0.clone().add(var1.clone().multiply(var3)).subtract(0.0, arcadeDrop(var2, var3), 0.0);
    }

    static boolean loadedSegment(World var0, Location var1, Location var2) {
        if (!(var2.getY() < var0.getMinHeight()) && !(var2.getY() >= var0.getMaxHeight()) && var0.getWorldBorder().isInside(var2)) {
            int i = Math.min(var1.getBlockX(), var2.getBlockX()) >> 4;
            int j = Math.max(var1.getBlockX(), var2.getBlockX()) >> 4;
            int k = Math.min(var1.getBlockZ(), var2.getBlockZ()) >> 4;
            int l = Math.max(var1.getBlockZ(), var2.getBlockZ()) >> 4;

            for (int i1 = i; i1 <= j; i1++) {
                for (int j1 = k; j1 <= l; j1++) {
                    if (!EnemyChunkTickets.loadedForCombat(var0, i1, j1)) {
                        return false;
                    }
                }
            }

            return true;
        } else {
            return false;
        }
    }

    Arsenal.BulletTrace traceBullet(Player var1, Arsenal.Gun var2, Location var3, Vector var4) {
        World world = var3.getWorld();
        Location location = var3.clone();
        double d0 = 0.0;
        double d1 = shotgun(var2) ? 128.0 : 768.0;

        while (d0 < d1) {
            double d2 = Math.min(d1, d0 + 8.0);
            Location location1 = bulletPoint(var3, var4, var2, d2);
            if (!loadedSegment(world, location, location1)) {
                break;
            }

            Vector vector = location1.toVector().subtract(location.toVector());
            double d3 = vector.length();
            if (d3 < 1.0E-6) {
                break;
            }

            RayTraceResult raytraceresult = world.rayTrace(
                location,
                vector,
                d3,
                FluidCollisionMode.NEVER,
                true,
                0.12,
                var1x -> var1x instanceof LivingEntity && var1x != var1 && !(var1x instanceof ArmorStand)
            );
            if (raytraceresult != null) {
                Location location2 = raytraceresult.getHitPosition().toLocation(world);
                return new Arsenal.BulletTrace(raytraceresult, location2, d0 + (d2 - d0) * Math.min(1.0, location.distance(location2) / d3));
            }

            location = location1;
            d0 = d2;
        }

        return new Arsenal.BulletTrace(null, location, d0);
    }

    void tracer(World var1, Location var2) {
        var1.spawnParticle(Particle.DUST, var2, 1, 0.0, 0.0, 0.0, 0.0, new DustOptions(Color.fromRGB(255, 207, 94), 0.75F), true);
    }

    void launchRpg(final Player var1, final Arsenal.Gun var2, final Vector var3, final Location var4) {
        final World world = var4.getWorld();
        final Vector vector = var3.clone().multiply(2.3);
        final boolean flag = this.core.isRunning();
        ItemStack itemstack = new ItemStack(Material.PAPER);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.setItemModel(new NamespacedKey("rustfall", "projectile/rocket"));
        itemstack.setItemMeta(itemmeta);
        Location location = var4.clone();
        location.setDirection(var3);
        final ItemDisplay itemdisplay = world.spawn(location, ItemDisplay.class, var1x -> {
            var1x.setItemStack(itemstack);
            var1x.setItemDisplayTransform(ItemDisplayTransform.FIXED);
            var1x.setPersistent(false);
            var1x.setTeleportDuration(1);
        });
        this.rockets.add(itemdisplay);
        (new BukkitRunnable() {
                Location pos = var4.clone();
                int life = 0;

                @Override
                public void run() {
                    if (var1.isOnline() && !var1.isDead() && var1.getWorld() == world && Arsenal.this.core.isRunning() == flag && itemdisplay.isValid()) {
                        Location location1 = this.pos.clone().add(vector);
                        if (this.life < 1200
                            && !(location1.getY() < world.getMinHeight())
                            && !(location1.getY() >= world.getMaxHeight())
                            && world.getWorldBorder().isInside(location1)
                            && world.isChunkLoaded(location1.getBlockX() >> 4, location1.getBlockZ() >> 4)) {
                            RayTraceResult raytraceresult = world.rayTrace(
                                this.pos,
                                vector,
                                vector.length(),
                                FluidCollisionMode.NEVER,
                                true,
                                0.22,
                                var1xx -> var1xx instanceof LivingEntity && var1xx != var1 && !(var1xx instanceof ArmorStand)
                            );
                            world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, this.pos, 2, 0.03, 0.03, 0.03, 0.005);
                            world.spawnParticle(Particle.CLOUD, this.pos, 1, 0.01, 0.01, 0.01, 0.0);
                            world.spawnParticle(Particle.FLAME, this.pos, 1, 0.01, 0.01, 0.01, 0.0);
                            if (this.life % 2 == 0) {
                                world.playSound(this.pos, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.25F, 0.6F);
                            }

                            this.life++;
                            boolean flag1 = false;
                            Location location2 = location1;
                            if (raytraceresult != null) {
                                location2 = raytraceresult.getHitPosition().toLocation(world);
                                flag1 = true;
                            }

                            this.pos = location1;
                            this.pos.setDirection(var3);
                            itemdisplay.teleport(this.pos);
                            if (flag1) {
                                Arsenal.this.removeRocket(itemdisplay);

                                for (Entity entity : world.getNearbyEntities(location2, 4.0, 4.0, 4.0)) {
                                    if (entity instanceof LivingEntity livingentity && entity != var1) {
                                        double d0 = livingentity.getLocation().distance(location2);
                                        if (d0 <= 4.0) {
                                            Arsenal.this.damage(var1, livingentity, var2.damage, var2);
                                        }
                                    }
                                }

                                world.spawnParticle(Particle.EXPLOSION_EMITTER, location2, 1, 0.0, 0.0, 0.0, 0.0);
                                world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, location2, 30, 0.35, 0.35, 0.35, 0.01);
                                world.spawnParticle(Particle.FLAME, location2, 24, 0.25, 0.25, 0.25, 0.02);
                                world.spawnParticle(Particle.CLOUD, location2, 25, 0.35, 0.35, 0.35, 0.03);
                                world.playSound(location2, Sound.ENTITY_GENERIC_EXPLODE, 1.1F, 0.9F);
                                world.playSound(location2, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 0.8F, 1.15F);
                                this.cancel();
                            }
                        } else {
                            Arsenal.this.removeRocket(itemdisplay);
                            this.cancel();
                        }
                    } else {
                        Arsenal.this.removeRocket(itemdisplay);
                        this.cancel();
                    }
                }
            })
            .runTaskTimer(this.core, 1L, 1L);
    }

    void update() {
        this.tick++;
        this.throwables.update();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (this.tick % 20L == 0L) {
                this.refreshPlayerStats(player);
            }

            ItemStack itemstack = player.getInventory().getItemInMainHand();
            Arsenal.Gun arsenal$gun = this.gun(itemstack);
            if (arsenal$gun != null && this.allowed(player)) {
                Arsenal.State arsenal$state = this.state(player, itemstack);
                RifleCadence.repeat(this, player, itemstack, arsenal$gun, arsenal$state, this.tick);
                this.zoom(player, arsenal$state.aim && arsenal$state.finish == 0L ? zoomAmount(arsenal$gun) : 0.0);
                if (!arsenal$gun.id.equals(this.tag(itemstack, this.gunKey))
                    || !new NamespacedKey(
                            "rustfall", activeModel(arsenal$gun, this.rounds(itemstack, arsenal$gun), arsenal$state.aim, this.tick < arsenal$state.recoilUntil)
                        )
                        .equals(itemstack.getItemMeta().getItemModel())) {
                    this.appearance(itemstack, arsenal$gun, this.rounds(itemstack, arsenal$gun), arsenal$state.aim);
                    if (arsenal$state.aim && this.tick < arsenal$state.recoilUntil) {
                        this.applyKick(itemstack, arsenal$gun, this.rounds(itemstack, arsenal$gun));
                    }

                    player.getInventory().setItemInMainHand(itemstack);
                }

                if (arsenal$state.finish != 0L && this.tick >= arsenal$state.finish) {
                    arsenal$state.finish = 0L;
                    int i = this.rounds(itemstack, arsenal$gun);
                    this.appearance(itemstack, arsenal$gun, i + this.take(player, arsenal$gun.ammo, arsenal$gun.cap - i), arsenal$state.aim);
                    player.getInventory().setItemInMainHand(itemstack);
                    player.playSound(player.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.5F, 1.4F);
                }

                if (this.tick % 5L == 0L) {
                    PickupHud.weapon(
                        player,
                        arsenal$gun.name,
                        this.rounds(itemstack, arsenal$gun),
                        this.reserve(player, arsenal$gun.ammo),
                        arsenal$state.finish != 0L ? "" : ""
                    );
                }
            } else if (this.states.containsKey(player.getUniqueId())) {
                this.clear(player);
            } else {
                this.zoom(player, 0.0);
            }
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        if (BubbleShields.weaponCommand(this.core, var1, var2)) {
            return true;
        }

        boolean flag = var2[0].equals("weapon");
        if (var2.length >= 2 && !var2[1].equals("list")) {
            if (flag && var2[1].equals("test") && var2.length == 3 && !this.core.isRunning() && Set.of("on", "off").contains(var2[2])) {
                this.core.getConfig().set("arsenal.admin-test", var2[2].equals("on"));
                this.core.saveConfig();
                var1.sendMessage("Admin testing " + var2[2]);
                return true;
            }

            if (var2.length >= 3 && var2[1].equals("info") && flag) {
                Throwables.Kind throwables$kind = Throwables.kind(var2[2]);
                if (throwables$kind != null) {
                    var1.sendMessage(
                        throwables$kind.name
                            + ": "
                            + throwables$kind.fuse / 20.0
                            + "s fuse; "
                            + (throwables$kind == Throwables.Kind.FRAG ? "28 HP maximum, 5-block radius" : "25s full violet smoke plus fades")
                            + "; stack size 4."
                    );
                    return true;
                } else if (var2[2].equals("dynamite")) {
                    var1.sendMessage("Dynamite: one charge, 4-second fuse, designated iron bars only, stack size 4.");
                    return true;
                } else {
                    Arsenal.Gun arsenal$gun = gun(var2[2]);
                    var1.sendMessage(arsenal$gun == null ? "Unknown weapon" : arsenal$gun.toString());
                    return true;
                }
            } else if (var1 instanceof Player player && var2.length >= 3 && var2[1].equals("give") && !this.core.isRunning()) {
                if (flag) {
                    Throwables.Kind throwables$kind1 = Throwables.kind(var2[2]);
                    if (throwables$kind1 != null) {
                        try {
                            int i1 = var2.length == 4 ? Integer.parseInt(var2[3]) : 1;
                            if (i1 < 1 || i1 > 144) {
                                throw new IllegalArgumentException();
                            }

                            while (i1 > 0) {
                                int k1 = Math.min(i1, 4);
                                if (!player.getInventory().addItem(this.throwables.item(throwables$kind1, k1)).isEmpty()) {
                                    var1.sendMessage("Inventory full");
                                    break;
                                }

                                i1 -= k1;
                            }
                        } catch (IllegalArgumentException illegalargumentexception) {
                            var1.sendMessage("Amount: 1–144");
                        }

                        return true;
                    }

                    if (var2[2].equals("dynamite")) {
                        try {
                            int l = var2.length == 4 ? Integer.parseInt(var2[3]) : 1;
                            if (l < 1 || l > 144) {
                                throw new IllegalArgumentException();
                            }

                            while (l > 0) {
                                int j1 = Math.min(l, 4);
                                if (!player.getInventory().addItem(this.core.breaches.item(j1)).isEmpty()) {
                                    var1.sendMessage("Inventory full");
                                    break;
                                }

                                l -= j1;
                            }
                        } catch (IllegalArgumentException illegalargumentexception1) {
                            var1.sendMessage("Amount: 1–144");
                        }

                        return true;
                    }

                    Arsenal.Gun arsenal$gun1 = gun(var2[2]);
                    if (arsenal$gun1 == null) {
                        var1.sendMessage("Unknown weapon");
                        return true;
                    }

                    if (!player.getInventory().addItem(this.makeGun(arsenal$gun1)).isEmpty()) {
                        var1.sendMessage("Inventory full");
                    }
                } else {
                    if (!AMMO.containsKey(var2[2])) {
                        var1.sendMessage("Unknown ammo");
                        return true;
                    }

                    try {
                        int i = var2.length == 4 ? Integer.parseInt(var2[3]) : 1;
                        if (i < 1 || i > 2304) {
                            throw new IllegalArgumentException();
                        }

                        int j = var2[2].equals("warhead") ? 8 : 64;

                        while (i > 0) {
                            int k = Math.min(i, j);
                            if (!player.getInventory().addItem(this.makeAmmo(var2[2], k)).isEmpty()) {
                                var1.sendMessage("Inventory full; stopped giving ammo");
                                break;
                            }

                            i -= k;
                        }
                    } catch (IllegalArgumentException illegalargumentexception2) {
                        var1.sendMessage("Amount: 1–2304");
                    }
                }

                return true;
            } else {
                var1.sendMessage("Use list, info, give or weapon test on/off between matches.");
                return true;
            }
        } else {
            var1.sendMessage(
                flag
                    ? Stream.concat(GUNS.stream().map(Arsenal.Gun::id), Stream.of(BubbleShields.weaponNames(new String[]{"dynamite", "m67", "m18"})))
                        .toList()
                        .toString()
                    : AMMO.keySet().toString()
            );
            return true;
        }
    }

    private static List<Arsenal.Gun> appendM249(List<Arsenal.Gun> var0) {
        ArrayList arraylist = new ArrayList(var0);
        arraylist.add(new Arsenal.Gun("m249", "FN M249 Minimi", "556", 150, 2, 240, 5.0, 0.028, 160, true));
        return List.copyOf(arraylist);
    }

    private static void m249Recoil(Arsenal.Gun var0, Arsenal.State var1, long var2, Vector var4) {
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void inventoryUnload(InventoryClickEvent var1) {
        UnloadWeapons.click(this, var1);
    }

    record BulletTrace(RayTraceResult hit, Location end, double distance) {
    }

    record Gun(String id, String name, String ammo, int cap, int interval, int reload, double damage, double spread, int range, boolean auto) {
    }

    private static final class ShieldHit {
        final Player target;
        final Arsenal.Gun gun;
        EntityDamageByEntityEvent event;
        EquipmentSlot hand;

        ShieldHit(Player var1, Arsenal.Gun var2) {
            this.target = var1;
            this.gun = var2;
        }
    }

    static class State {
        String serial = "";
        long next;
        long finish;
        long recoilUntil;
        long lastAim = -4611686018427387904L;
        long lastRight = -4611686018427387904L;
        int slot = -1;
        boolean aim;
        long m249Last;
        int m249Burst;
        int riflePhase;
        boolean rifleHeld;
        int m249Clock;
    }
}
