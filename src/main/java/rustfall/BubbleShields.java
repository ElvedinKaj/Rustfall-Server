package rustfall;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import io.papermc.paper.event.entity.EntityMoveEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.Display.Brightness;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class BubbleShields implements Listener {
    static final double RADIUS = 3.0;
    static final double R2 = 9.0;
    static final int LIFETIME = 300;
    static final NamespacedKey TAG = new NamespacedKey("rustfall", "bubble_shield");
    static final NamespacedKey MODEL = new NamespacedKey("rustfall", "equipment/bubble_shield");
    static final NamespacedKey FIELD_MODEL = new NamespacedKey("rustfall", "equipment/bubble_field");
    static final int MAX_PER_TEAM = 2;
    static final int MAX_TOTAL = 4;
    static final int MAX_FLIGHT_TICKS = 40;
    static final double MAX_TRAVEL = 14.0;
    static BubbleShields instance;
    final RustfallCore core;
    final ArrayList<BubbleShields.Field> fields = new ArrayList<>(4);
    final ArrayList<BubbleShields.Flight> flights = new ArrayList<>(4);
    long ticks;

    private BubbleShields(RustfallCore var1) {
        this.core = var1;
    }

    static void install(RustfallCore var0) {
        BubbleShields bubbleshields = new BubbleShields(var0);
        instance = bubbleshields;
        Bukkit.getPluginManager().registerEvents(bubbleshields, var0);
        Bukkit.getScheduler().runTaskTimer(var0, bubbleshields::tick, 1L, 1L);
    }

    static void clear() {
        if (instance != null) {
            instance.clearAll(false);
        }
    }

    private void clearAll(boolean var1) {
        this.fields.removeIf(var1x -> {
            if (var1 && !var1x.testing) {
                return false;
            }

            var1x.remove();
            return true;
        });
        this.flights.removeIf(var1x -> {
            if (var1 && !var1x.testing) {
                return false;
            }

            var1x.remove();
            return true;
        });
    }

    private void purge() {
        this.fields.removeIf(var1 -> {
            if (this.live(var1)) {
                return false;
            }

            var1.remove();
            return true;
        });
        this.flights.removeIf(var1 -> {
            if (this.mode(var1.testing)) {
                return false;
            }

            var1.remove();
            return true;
        });
    }

    static boolean sameWorld(Location var0, Location var1) {
        return var0.getWorld() != null && var0.getWorld().equals(var1.getWorld());
    }

    static double dist2(Location var0, Location var1) {
        if (!sameWorld(var0, var1)) {
            return Double.POSITIVE_INFINITY;
        }

        double d0 = var0.getX() - var1.getX();
        double d1 = var0.getY() - var1.getY();
        double d2 = var0.getZ() - var1.getZ();
        return d0 * d0 + d1 * d1 + d2 * d2;
    }

    static Location body(Entity var0, Location var1) {
        return var1.clone().add(0.0, var0.getHeight() * 0.5, 0.0);
    }

    static boolean inside(BubbleShields.Field var0, Entity var1, Location var2) {
        return dist2(var0.center, body(var1, var2)) <= 9.0;
    }

    static boolean crosses(double var0, double var2, double var4, double var6, double var8, double var10) {
        double d0 = var6 - var0;
        double d1 = var8 - var2;
        double d2 = var10 - var4;
        double d3 = d0 * d0 + d1 * d1 + d2 * d2;
        double d4 = d3 > 0.0 ? Math.max(0.0, Math.min(1.0, -(var0 * d0 + var2 * d1 + var4 * d2) / d3)) : 0.0;
        d0 = var0 + d4 * d0;
        d1 = var2 + d4 * d1;
        d2 = var4 + d4 * d2;
        return d0 * d0 + d1 * d1 + d2 * d2 <= 9.0;
    }

    static boolean crosses(BubbleShields.Field var0, Location var1, Location var2) {
        return sameWorld(var0.center, var1) && sameWorld(var0.center, var2)
            ? crosses(
                var1.getX() - var0.center.getX(),
                var1.getY() - var0.center.getY(),
                var1.getZ() - var0.center.getZ(),
                var2.getX() - var0.center.getX(),
                var2.getY() - var0.center.getY(),
                var2.getZ() - var0.center.getZ()
            )
            : false;
    }

    boolean testEnabled() {
        return !this.core.isRunning() && this.core.getConfig().getBoolean("arsenal.admin-test", false);
    }

    String testSide(Player var1) {
        String s = this.core.bubbleTestSide(var1);
        return !s.equals("red") && !s.equals("blue") ? "solo:" + var1.getUniqueId() : s;
    }

    boolean mode(boolean var1) {
        return var1 ? this.testEnabled() : this.core.isRunning();
    }

    boolean live(BubbleShields.Field var1) {
        return this.ticks < var1.expiry && this.mode(var1.testing);
    }

    boolean authorized(BubbleShields.Field var1, Entity var2) {
        return var2 instanceof Player player
            && var1.side.equals(var1.testing ? this.testSide(player) : this.core.matchSide(player))
            && player.getGameMode() != GameMode.SPECTATOR;
    }

    boolean protectedPlayer(Player var1) {
        for (BubbleShields.Field bubbleshields$field : this.fields) {
            if (this.live(bubbleshields$field) && this.authorized(bubbleshields$field, var1) && inside(bubbleshields$field, var1, var1.getLocation())) {
                return true;
            }
        }

        return false;
    }

    static boolean blocksFire(Player var0) {
        return instance != null && !instance.fields.isEmpty() && instance.protectedPlayer(var0);
    }

    static boolean blocksGunDamage(Player var0, LivingEntity var1) {
        BubbleShields bubbleshields = instance;
        if (bubbleshields != null && !bubbleshields.fields.isEmpty()) {
            if (!bubbleshields.protectedPlayer(var0) && !(var1 instanceof Player player && bubbleshields.protectedPlayer(player))) {
                for (BubbleShields.Field bubbleshields$field : bubbleshields.fields) {
                    if (bubbleshields.live(bubbleshields$field) && crosses(bubbleshields$field, var0.getEyeLocation(), body(var1, var1.getLocation()))) {
                        return true;
                    }
                }

                return false;
            } else {
                return true;
            }
        } else {
            return false;
        }
    }

    static void playerVelocity(Player var0, Vector var1) {
        if (!blocksFire(var0)) {
            var0.setVelocity(var1);
        }
    }

    static boolean isItem(ItemStack var0) {
        return var0 != null && var0.getType() == Material.PRISMARINE_SHARD && var0.hasItemMeta()
            ? Byte.valueOf((byte)1).equals(var0.getItemMeta().getPersistentDataContainer().get(TAG, PersistentDataType.BYTE))
            : false;
    }

    static ItemStack item(int var0) {
        ItemStack itemstack = new ItemStack(Material.PRISMARINE_SHARD, var0);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.setDisplayName("§b§lBubble Shield");
        itemmeta.setLore(
            List.of(
                "§7Throwable defensive field",
                "§b3 block radius §8• §b15 seconds",
                "§7Team access only. Blocks incoming damage.",
                "§7No offensive attacks while inside.",
                "§eRight-click to throw §8• §7Single use",
                "§eSneak + right-click to deploy at your feet"
            )
        );
        itemmeta.setItemModel(MODEL);
        itemmeta.getPersistentDataContainer().set(TAG, PersistentDataType.BYTE, (byte)1);
        Rarity.gear(itemmeta, "bubble");
        itemstack.setItemMeta(itemmeta);
        return itemstack;
    }

    static String[] weaponNames(String[] var0) {
        String[] astring = Arrays.copyOf(var0, var0.length + 1);
        astring[var0.length] = "bubble_shield";
        return astring;
    }

    static boolean weaponCommand(RustfallCore var0, CommandSender var1, String[] var2) {
        if (var2.length < 3 || !var2[0].equalsIgnoreCase("weapon")) {
            return false;
        }

        if (var2.length == 3
            && var2[1].equalsIgnoreCase("test")
            && var2[2].equalsIgnoreCase("off")
            && !var0.isRunning()
            && var1.hasPermission("rustfall.admin")) {
            if (instance != null) {
                instance.clearAll(true);
            }

            return false;
        } else {
            String s = var2[2].toLowerCase(Locale.ROOT);
            if (!s.equals("bubble_shield") && !s.equals("bubbleshield") && !s.equals("bubble")) {
                return false;
            } else if (!var2[1].equalsIgnoreCase("give") && !var2[1].equalsIgnoreCase("info")) {
                return false;
            } else if (!var1.hasPermission("rustfall.admin")) {
                var1.sendMessage("§cNo permission.");
                return true;
            } else if (var2[1].equalsIgnoreCase("info")) {
                var1.sendMessage(
                    "§bBubble Shield: §73-block radius, 15 seconds, team-only defensive barrier. 2 active or in-flight per team. Right-click to throw; sneak + right-click to deploy at your feet."
                );
                return true;
            } else if (var0.isRunning()) {
                var1.sendMessage("§cUse weapon give between matches.");
                return true;
            } else if (var2.length > 4) {
                var1.sendMessage("§cUsage: /rustfall weapon give bubble_shield [1-64]");
                return true;
            } else {
                return command(var0, var1, var2.length == 4 ? new String[]{"bubble", "give", var2[3]} : new String[]{"bubble", "give"});
            }
        }
    }

    static boolean command(RustfallCore var0, CommandSender var1, String[] var2) {
        if (var2.length == 0 || !var2[0].equalsIgnoreCase("bubble")) {
            return false;
        }

        if (!var1.hasPermission("rustfall.admin")) {
            var1.sendMessage("§cNo permission.");
            return true;
        }

        if (var2.length == 1) {
            var1.sendMessage("§b/rustfall bubble give [amount] | status | clear");
            return true;
        }

        switch (var2[1].toLowerCase(Locale.ROOT)) {
            case "give":
                if (var1 instanceof Player player) {
                    int j = 1;

                    try {
                        if (var2.length == 3) {
                            j = Integer.parseInt(var2[2]);
                        } else if (var2.length != 2) {
                            throw new IllegalArgumentException();
                        }
                    } catch (IllegalArgumentException illegalargumentexception) {
                        var1.sendMessage("§cUsage: /rustfall bubble give [1-64]");
                        return true;
                    }

                    if (j >= 1 && j <= 64) {
                        var hashmap = player.getInventory().addItem(item(j));
                        int i = hashmap.values().stream().mapToInt(ItemStack::getAmount).sum();
                        var1.sendMessage("§bReceived " + (j - i) + " Bubble Shield(s)." + (i > 0 ? " §c" + i + " did not fit; make inventory space." : ""));
                        return true;
                    }

                    var1.sendMessage("§cAmount must be 1-64.");
                    return true;
                }

                var1.sendMessage("§cRun this in-game as a player.");
                return true;
            case "clear":
                if (var2.length == 2) {
                    clear();
                    var1.sendMessage("§bAll active bubble shields cleared.");
                    return true;
                }
                break;
            case "status":
                if (var2.length == 2) {
                    BubbleShields bubbleshields = instance;
                    if (bubbleshields != null && (!bubbleshields.fields.isEmpty() || !bubbleshields.flights.isEmpty())) {
                        for (BubbleShields.Field bubbleshields$field : bubbleshields.fields) {
                            if (bubbleshields.live(bubbleshields$field)) {
                                var1.sendMessage(
                                    "§b" + bubbleshields$field.side + ": " + (bubbleshields$field.expiry - bubbleshields.ticks + 19L) / 20L + "s remaining"
                                );
                            }
                        }

                        for (BubbleShields.Flight bubbleshields$flight : bubbleshields.flights) {
                            if (bubbleshields.mode(bubbleshields$flight.testing)) {
                                var1.sendMessage("§b" + bubbleshields$flight.side + ": shield in flight");
                            }
                        }
                    } else {
                        var1.sendMessage("§7No active bubble shields.");
                    }

                    return true;
                }
        }

        var1.sendMessage("§b/rustfall bubble give [amount] | status | clear");
        return true;
    }

    static List<String> complete(List<String> var0, CommandSender var1, String[] var2) {
        if (!var1.hasPermission("rustfall.admin")) {
            return var0;
        }

        if (var2.length == 3
            && var2[0].equalsIgnoreCase("weapon")
            && (var2[1].equalsIgnoreCase("give") || var2[1].equalsIgnoreCase("info"))
            && "bubble_shield".startsWith(var2[2].toLowerCase(Locale.ROOT))) {
            ArrayList arraylist1 = new ArrayList();
            if (var0 != null) {
                arraylist1.addAll(var0);
            }

            if (!arraylist1.contains("bubble_shield")) {
                arraylist1.add("bubble_shield");
            }

            return arraylist1;
        } else {
            if (var2.length == 4 && var2[0].equalsIgnoreCase("weapon") && var2[1].equalsIgnoreCase("give") && var2[2].equalsIgnoreCase("bubble_shield")) {
                return List.of("1", "5", "10", "64").stream().filter(var1x -> var1x.startsWith(var2[3])).toList();
            }

            if (var2.length == 1) {
                if (!"bubble".startsWith(var2[0].toLowerCase(Locale.ROOT))) {
                    return var0;
                }

                ArrayList arraylist = new ArrayList();
                if (var0 != null) {
                    arraylist.addAll(var0);
                }

                if (!arraylist.contains("bubble")) {
                    arraylist.add("bubble");
                }

                return arraylist;
            } else if (var2.length <= 1 || !var2[0].equalsIgnoreCase("bubble")) {
                return var0;
            } else if (var2.length == 2) {
                return List.of("give", "status", "clear").stream().filter(var1x -> var1x.startsWith(var2[1].toLowerCase(Locale.ROOT))).toList();
            } else {
                return var2.length == 3 && var2[1].equalsIgnoreCase("give")
                    ? List.of("1", "5", "10", "64").stream().filter(var1x -> var1x.startsWith(var2[2])).toList()
                    : List.of();
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent var1) {
        if (var1.getHand() == EquipmentSlot.HAND
            && (var1.getAction() == Action.RIGHT_CLICK_AIR || var1.getAction() == Action.RIGHT_CLICK_BLOCK)
            && isItem(var1.getItem())) {
            var1.setCancelled(true);
            this.deploy(var1.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interactEntity(PlayerInteractEntityEvent var1) {
        if (var1.getHand() == EquipmentSlot.HAND && isItem(var1.getPlayer().getInventory().getItemInMainHand())) {
            var1.setCancelled(true);
            this.deploy(var1.getPlayer());
        }
    }

    private void deploy(Player var1) {
        ItemStack itemstack = var1.getInventory().getItemInMainHand();
        if (isItem(itemstack)) {
            boolean flag = !this.core.isRunning();
            if (!flag
                || this.testEnabled()
                    && var1.hasPermission("rustfall.admin")
                    && (var1.getGameMode() == GameMode.SURVIVAL || var1.getGameMode() == GameMode.CREATIVE)) {
                String s = flag ? this.testSide(var1) : this.core.matchSide(var1);
                if ((flag || s.equals("red") || s.equals("blue")) && var1.getGameMode() != GameMode.SPECTATOR && !var1.isDead()) {
                    Location location = body(var1, var1.getLocation());
                    if (this.core.traderSafe(var1.getLocation())) {
                        var1.sendMessage("§cYou cannot deploy a Bubble Shield in the trader safe zone.");
                    } else {
                        this.purge();
                        int i = 0;

                        for (BubbleShields.Field bubbleshields$field : this.fields) {
                            if (bubbleshields$field.side.equals(s)) {
                                i++;
                            }
                        }

                        for (BubbleShields.Flight bubbleshields$flight : this.flights) {
                            if (bubbleshields$flight.side.equals(s)) {
                                i++;
                            }

                            if (bubbleshields$flight.owner.equals(var1.getUniqueId())) {
                                var1.sendMessage("§cWait for your thrown Bubble Shield to land.");
                                return;
                            }
                        }

                        if (i >= 2) {
                            var1.sendMessage("§cYour team already has two active or in-flight Bubble Shields.");
                        } else if (this.fields.size() + this.flights.size() >= 4) {
                            var1.sendMessage("§cMaximum active Bubble Shields reached.");
                        } else if (!var1.isSneaking()) {
                            Location location1 = var1.getEyeLocation();
                            if (!this.permitted(location1)) {
                                var1.sendMessage("§cBubble Shield cannot be thrown here.");
                            } else {
                                Vector vector = location1.getDirection().normalize().multiply(0.82);

                                ItemDisplay itemdisplay;
                                try {
                                    itemdisplay = this.spawnVisual(location1, item(1), 0.56F, false);
                                } catch (RuntimeException runtimeexception) {
                                    var1.sendMessage("§cBubble Shield could not be thrown.");
                                    return;
                                }

                                this.flights.add(new BubbleShields.Flight(var1, location1, vector, s, flag, itemdisplay));
                                this.consume(var1, itemstack);
                                var1.swingMainHand();
                                location1.getWorld().playSound(location1, Sound.ENTITY_SNOWBALL_THROW, 0.7F, 1.1F);
                                var1.sendMessage("§bBubble Shield thrown.");
                            }
                        } else if (!this.activate(location, s, flag)) {
                            var1.sendMessage("§cBubble Shield cannot deploy here.");
                        } else {
                            this.consume(var1, itemstack);
                            var1.sendMessage("§bBubble Shield deployed! §715 seconds.");
                        }
                    }
                } else {
                    var1.sendMessage("§cBubble Shields require an active team or admin weapon-test mode.");
                }
            } else {
                var1.sendMessage("§cBubble Shields require an active match or /rustfall weapon test on.");
            }
        }
    }

    private void consume(Player var1, ItemStack var2) {
        if (var2.getAmount() == 1) {
            var1.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        } else {
            var2.setAmount(var2.getAmount() - 1);
            var1.getInventory().setItemInMainHand(var2);
        }
    }

    private boolean permitted(Location var1) {
        return this.loaded(var1)
            && var1.getY() >= var1.getWorld().getMinHeight()
            && var1.getY() < var1.getWorld().getMaxHeight()
            && !this.core.traderSafe(var1);
    }

    private boolean activate(Location var1, String var2, boolean var3) {
        if (this.mode(var3) && this.permitted(var1) && this.permitted(var1.clone().add(0.0, -0.9, 0.0))) {
            int i = 0;
            int j = 0;

            for (BubbleShields.Field bubbleshields$field : this.fields) {
                if (this.live(bubbleshields$field)) {
                    if (dist2(bubbleshields$field.center, var1) < 36.0) {
                        return false;
                    }

                    j++;
                    if (bubbleshields$field.side.equals(var2)) {
                        i++;
                    }
                }
            }

            if (i < 2 && j < 4) {
                BubbleShields.Field bubbleshields$field1 = new BubbleShields.Field(var1, var2, this.ticks + 300L, var3);

                try {
                    bubbleshields$field1.display = this.spawnVisual(var1, fieldItem(), 6.0F, true);
                } catch (RuntimeException runtimeexception) {
                    return false;
                }

                this.fields.add(bubbleshields$field1);
                var1.getWorld().playSound(var1, Sound.BLOCK_BEACON_ACTIVATE, 0.8F, 1.4F);
                this.scan(bubbleshields$field1);
                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static ItemStack fieldItem() {
        ItemStack itemstack = new ItemStack(Material.PRISMARINE_SHARD, 1);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.setItemModel(FIELD_MODEL);
        itemstack.setItemMeta(itemmeta);
        return itemstack;
    }

    private ItemDisplay spawnVisual(Location var1, ItemStack var2, float var3, boolean var4) {
        Location location = var1.clone();
        location.setYaw(0.0F);
        location.setPitch(0.0F);
        return location.getWorld().spawn(location, ItemDisplay.class, var3x -> {
            var3x.setItemStack(var2);
            var3x.setItemDisplayTransform(ItemDisplayTransform.NONE);
            var3x.setPersistent(false);
            var3x.setBillboard(Billboard.FIXED);
            var3x.setViewRange(var4 ? 1.25F : 1.0F);
            var3x.setShadowRadius(0.0F);
            var3x.setShadowStrength(0.0F);
            var3x.setDisplayWidth(var4 ? 7.0F : 1.0F);
            var3x.setDisplayHeight(var4 ? 7.0F : 1.0F);
            var3x.setTeleportDuration(var4 ? 0 : 1);
            if (var4) {
                var3x.setBrightness(new Brightness(15, 15));
            }

            var3x.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(var3, var3, var3), new Quaternionf()));
        });
    }

    private void refund(Player var1) {
        if (var1 != null && !var1.isDead()) {
            var hashmap = var1.getInventory().addItem(item(1));

            for (ItemStack itemstack : hashmap.values()) {
                var1.getWorld().dropItemNaturally(var1.getLocation(), itemstack);
            }

            var1.sendMessage("§cBubble Shield could not deploy. Charge returned.");
        }
    }

    private boolean advance(BubbleShields.Flight var1) {
        Player player = Bukkit.getPlayer(var1.owner);
        if (!this.mode(var1.testing)
            || player == null
            || player.isDead()
            || !sameWorld(var1.pos, player.getLocation())
            || !var1.side.equals(var1.testing ? this.testSide(player) : this.core.matchSide(player))) {
            return false;
        }

        if (var1.display.isValid() && this.permitted(var1.pos)) {
            var1.age++;
            Vector vector = var1.v;
            Location location = var1.pos.clone().add(vector);
            double d0 = location.getX() - var1.start.getX();
            double d1 = location.getZ() - var1.start.getZ();
            if (d0 * d0 + d1 * d1 > 196.0) {
                vector = new Vector(0.0, Math.min(-0.15, vector.getY()), 0.0);
                var1.v = vector;
                location = var1.pos.clone().add(vector);
            }

            if (!this.permitted(location)) {
                this.refund(player);
                return false;
            }

            double d2 = vector.length();
            RayTraceResult raytraceresult = d2 > 1.0E-6
                ? var1.pos.getWorld().rayTraceBlocks(var1.pos, vector.clone().normalize(), d2, FluidCollisionMode.NEVER, true)
                : null;
            if (raytraceresult != null && raytraceresult.getHitBlockFace() != null) {
                Vector vector1 = raytraceresult.getHitBlockFace().getDirection();
                Location location1 = raytraceresult.getHitPosition().toLocation(var1.pos.getWorld()).add(vector1.clone().multiply(0.25));
                if (vector1.getY() > 0.5) {
                    location1.add(0.0, 0.65, 0.0);
                } else if (vector1.getY() < -0.5) {
                    location1.add(0.0, -0.3, 0.0);
                } else {
                    location1.add(0.0, 0.65, 0.0);
                }

                if (this.activate(location1, var1.side, var1.testing)) {
                    player.sendMessage("§bBubble Shield deployed! §715 seconds.");
                } else {
                    this.refund(player);
                }

                return false;
            } else if (var1.age >= 40) {
                this.refund(player);
                return false;
            } else {
                var1.pos = location;
                var1.v = new Vector(vector.getX() * 0.985, vector.getY() - 0.065, vector.getZ() * 0.985);
                if (!var1.display.teleport(location)) {
                    this.refund(player);
                    return false;
                } else {
                    return true;
                }
            }
        } else {
            this.refund(player);
            return false;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void damage(EntityDamageEvent var1) {
        if (!this.fields.isEmpty()) {
            if (var1.getEntity() instanceof Player player && this.protectedPlayer(player)) {
                var1.setCancelled(true);
            } else {
                Entity entity1 = var1.getDamageSource().getCausingEntity();
                if (entity1 == null && var1 instanceof EntityDamageByEntityEvent entitydamagebyentityevent) {
                    entity1 = entitydamagebyentityevent.getDamager();
                }

                if (entity1 instanceof Projectile projectile && projectile.getShooter() instanceof Entity entity) {
                    entity1 = entity;
                }

                if (entity1 instanceof Player player1 && this.protectedPlayer(player1)) {
                    var1.setCancelled(true);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void launch(ProjectileLaunchEvent var1) {
        if (!this.fields.isEmpty() && var1.getEntity().getShooter() instanceof Player player && this.protectedPlayer(player)) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void knockback(EntityKnockbackEvent var1) {
        if (!this.fields.isEmpty() && var1.getEntity() instanceof Player player && this.protectedPlayer(player)) {
            var1.setCancelled(true);
        }
    }

    static boolean intruder(Entity var0) {
        return var0 instanceof Mob || var0 instanceof Player player && player.getGameMode() != GameMode.SPECTATOR;
    }

    private BubbleShields.Field barrier(Entity var1, Location var2, Location var3, boolean var4) {
        if (!this.fields.isEmpty() && var3 != null && intruder(var1)) {
            for (BubbleShields.Field bubbleshields$field : this.fields) {
                if (this.live(bubbleshields$field) && !this.authorized(bubbleshields$field, var1) && sameWorld(bubbleshields$field.center, var3)) {
                    Location location = body(var1, var2);
                    Location location1 = body(var1, var3);
                    double d0 = dist2(bubbleshields$field.center, location);
                    double d1 = dist2(bubbleshields$field.center, location1);
                    if (!var4) {
                        if (!(d0 <= 9.0)) {
                            if (d1 <= 9.0 || crosses(bubbleshields$field, location, location1)) {
                                return bubbleshields$field;
                            }
                        } else if (d1 + 1.0E-7 < d0) {
                            return bubbleshields$field;
                        }
                    } else if (d1 <= 9.0) {
                        return bubbleshields$field;
                    }
                }
            }

            return null;
        } else {
            return null;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void playerMove(PlayerMoveEvent var1) {
        if (!this.fields.isEmpty() && !(var1 instanceof PlayerTeleportEvent) && var1.getTo() != null) {
            BubbleShields.Field bubbleshields$field = this.barrier(var1.getPlayer(), var1.getFrom(), var1.getTo(), false);
            if (bubbleshields$field != null) {
                var1.setCancelled(true);
                this.repel(bubbleshields$field, var1.getPlayer(), var1.getFrom());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void entityMove(EntityMoveEvent var1) {
        if (!this.fields.isEmpty()) {
            BubbleShields.Field bubbleshields$field = this.barrier(var1.getEntity(), var1.getFrom(), var1.getTo(), false);
            if (bubbleshields$field != null) {
                var1.setCancelled(true);
                this.repel(bubbleshields$field, var1.getEntity(), var1.getFrom());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void playerTeleport(PlayerTeleportEvent var1) {
        if (this.barrier(var1.getPlayer(), var1.getFrom(), var1.getTo(), true) != null) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void entityTeleport(EntityTeleportEvent var1) {
        if (this.barrier(var1.getEntity(), var1.getFrom(), var1.getTo(), true) != null) {
            var1.setCancelled(true);
        }
    }

    private void repel(BubbleShields.Field var1, Entity var2, Location var3) {
        double d0 = var3.getX() - var1.center.getX();
        double d1 = var3.getZ() - var1.center.getZ();
        double d2 = Math.sqrt(d0 * d0 + d1 * d1);
        if (d2 < 0.001) {
            double d3 = (var2.getEntityId() & 0xFF) * Math.PI / 128.0;
            d0 = Math.cos(d3);
            d1 = Math.sin(d3);
            d2 = 1.0;
        }

        var2.setVelocity(new Vector(d0 / d2 * 0.8, 0.12, d1 / d2 * 0.8));
    }

    private boolean loaded(Location var1) {
        World world = var1.getWorld();
        return world != null && world.isChunkLoaded(var1.getBlockX() >> 4, var1.getBlockZ() >> 4);
    }

    private boolean loaded(BubbleShields.Field var1) {
        return this.loaded(var1.center);
    }

    private void scan(BubbleShields.Field var1) {
        if (this.loaded(var1)) {
            for (Entity entity : var1.center.getWorld().getNearbyEntities(var1.center, 3.2, 4.0, 3.2)) {
                if (intruder(entity) && !this.authorized(var1, entity) && inside(var1, entity, entity.getLocation())) {
                    this.repel(var1, entity, entity.getLocation());
                }
            }
        }
    }

    private void tick() {
        if (!this.fields.isEmpty() || !this.flights.isEmpty()) {
            this.ticks++;
            Iterator iterator = this.fields.iterator();

            while (iterator.hasNext()) {
                BubbleShields.Field bubbleshields$field = (BubbleShields.Field)iterator.next();
                if (!this.live(bubbleshields$field)) {
                    bubbleshields$field.remove();
                    iterator.remove();
                    if (this.loaded(bubbleshields$field)) {
                        bubbleshields$field.center.getWorld().playSound(bubbleshields$field.center, Sound.BLOCK_BEACON_DEACTIVATE, 0.8F, 1.4F);
                    }
                } else if (!this.loaded(bubbleshields$field)) {
                    bubbleshields$field.remove();
                } else {
                    if (bubbleshields$field.display == null || !bubbleshields$field.display.isValid()) {
                        bubbleshields$field.remove();

                        try {
                            bubbleshields$field.display = this.spawnVisual(bubbleshields$field.center, fieldItem(), 6.0F, true);
                        } catch (RuntimeException runtimeexception) {
                            iterator.remove();
                            continue;
                        }
                    }

                    if (this.ticks % 2L == 0L) {
                        this.scan(bubbleshields$field);
                    }
                }
            }

            iterator = this.flights.iterator();

            while (iterator.hasNext()) {
                BubbleShields.Flight bubbleshields$flight = (BubbleShields.Flight)iterator.next();
                if (!this.advance(bubbleshields$flight)) {
                    bubbleshields$flight.remove();
                    iterator.remove();
                }
            }
        }
    }

    private static final class Field {
        final Location center;
        final String side;
        final long expiry;
        final boolean testing;
        ItemDisplay display;

        Field(Location var1, String var2, long var3, boolean var5) {
            this.center = var1;
            this.side = var2;
            this.expiry = var3;
            this.testing = var5;
        }

        void remove() {
            if (this.display != null) {
                this.display.remove();
                this.display = null;
            }
        }
    }

    private static final class Flight {
        final UUID owner;
        final Location start;
        final String side;
        final boolean testing;
        final ItemDisplay display;
        Location pos;
        Vector v;
        int age;

        Flight(Player var1, Location var2, Vector var3, String var4, boolean var5, ItemDisplay var6) {
            this.owner = var1.getUniqueId();
            this.start = var2.clone();
            this.pos = var2;
            this.v = var3;
            this.side = var4;
            this.testing = var5;
            this.display = var6;
        }

        void remove() {
            this.display.remove();
        }
    }
}
