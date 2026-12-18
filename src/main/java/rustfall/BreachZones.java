package rustfall;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

final class BreachZones implements Listener {
    static final int MAX_BLOCKS = 64;
    static final int MAX_VOLUME = 4096;
    static final int FUSE_TICKS = 80;
    private final RustfallCore core;
    private final NamespacedKey key;
    private final Map<String, Integer> fuses = new HashMap<>();
    private final Map<String, Location> charges = new HashMap<>();
    private final Map<String, TextDisplay> labels = new HashMap<>();
    private final Map<String, BreachZones.Zone> zones = new LinkedHashMap<>();
    private int ticks;

    BreachZones(RustfallCore var1) {
        this.core = var1;
        this.key = new NamespacedKey(var1, "arsenal_breach_charge");
        this.load();
        this.restoreAll();
        Bukkit.getPluginManager().registerEvents(this, var1);
        Bukkit.getScheduler().runTaskTimer(var1, this::tick, 5L, 5L);
    }

    static boolean validId(String var0) {
        return var0.matches("[a-z0-9_-]{1,40}");
    }

    static boolean validBox(int var0, int var1, int var2, int var3, int var4, int var5) {
        long i = Math.abs((long)var0 - var3) + 1L;
        long j = Math.abs((long)var1 - var4) + 1L;
        long k = Math.abs((long)var2 - var5) + 1L;
        return i <= 4096L && j <= 4096L && k <= 4096L && i * j * k <= 4096L;
    }

    private String path(String var1) {
        return "breaches." + var1;
    }

    private Set<String> ids() {
        ConfigurationSection configurationsection = this.core.getConfig().getConfigurationSection("breaches");
        return configurationsection == null ? Set.of() : configurationsection.getKeys(false);
    }

    private boolean dirty(String var1) {
        return this.core.getConfig().getBoolean(this.path(var1) + ".dirty");
    }

    private void load() {
        this.zones.clear();

        for (String s : this.ids()) {
            String s1 = this.path(s);
            if (this.core.getConfig().contains(s1 + ".blocks")) {
                try {
                    UUID uuid = UUID.fromString(this.core.getConfig().getString(s1 + ".world"));
                    var list = this.core.getConfig().getStringList(s1 + ".blocks").stream().map(BreachZones.Cell::parse).toList();
                    if (list.isEmpty() || list.size() > 64) {
                        throw new IllegalArgumentException();
                    }

                    for (BreachZones.Cell breachzones$cell : list) {
                        if (Bukkit.createBlockData(breachzones$cell.data()).getMaterial() != Material.IRON_BARS) {
                            throw new IllegalArgumentException();
                        }
                    }

                    this.zones.put(s, new BreachZones.Zone(s, uuid, list));
                } catch (RuntimeException runtimeexception) {
                    this.core.getLogger().warning("Invalid breach zone: " + s);
                }
            }
        }
    }

    private boolean persist() {
        try {
            Path path = this.core.getDataFolder().toPath().resolve("config.yml");
            Path path1 = this.core.getDataFolder().toPath().resolve("config.breach.tmp");
            this.core.getConfig().save(path1.toFile());

            try {
                Files.move(path1, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException atomicmovenotsupportedexception) {
                Files.move(path1, path, StandardCopyOption.REPLACE_EXISTING);
            }

            return true;
        } catch (IOException ioexception) {
            this.core.getLogger().log(Level.SEVERE, "Cannot save breach recovery state", ioexception);
            return false;
        }
    }

    ItemStack item(int var1) {
        ItemStack itemstack = new ItemStack(Material.PAPER, var1);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.displayName(Component.text("Dynamite"));
        itemmeta.lore(
            List.of(
                Component.text("Single-use breach equipment"),
                Component.text("Right-click marked iron bars"),
                Component.text("Only designated fences; 4-second fuse")
            )
        );
        itemmeta.setItemModel(new NamespacedKey("rustfall", "weapon/dynamite"));
        itemmeta.setMaxStackSize(4);
        itemmeta.getPersistentDataContainer().set(this.key, PersistentDataType.BYTE, (byte)1);
        Rarity.gear(itemmeta, "dynamite");
        itemstack.setItemMeta(itemmeta);
        return itemstack;
    }

    boolean isCharge(ItemStack var1) {
        return var1 != null && var1.hasItemMeta() && var1.getItemMeta().getPersistentDataContainer().has(this.key, PersistentDataType.BYTE);
    }

    private boolean allowed(Player var1) {
        return !var1.isDead()
            && (
                this.core.isRunning()
                    ? var1.getGameMode() == GameMode.SURVIVAL && !this.core.matchSide(var1).isEmpty()
                    : var1.hasPermission("rustfall.admin")
                        && this.core.getConfig().getBoolean("arsenal.admin-test")
                        && (var1.getGameMode() == GameMode.SURVIVAL || var1.getGameMode() == GameMode.CREATIVE)
            );
    }

    private boolean intact(BreachZones.Zone var1, World var2) {
        return var1.cells().stream().allMatch(var1x -> var1x.block(var2).getType() == Material.IRON_BARS);
    }

    private Location marker(BreachZones.Zone var1, World var2) {
        double d0 = 0.0;
        double d1 = 0.0;
        double d2 = 0.0;

        for (BreachZones.Cell breachzones$cell : var1.cells()) {
            d0 += breachzones$cell.x() + 0.5;
            d1 += breachzones$cell.y() + 0.5;
            d2 += breachzones$cell.z() + 0.5;
        }

        int i = var1.cells().size();
        return new Location(var2, d0 / i, d1 / i, d2 / i);
    }

    private boolean restore(String var1) {
        if (!this.dirty(var1)) {
            return true;
        }

        BreachZones.Zone breachzones$zone = this.zones.get(var1);
        if (breachzones$zone == null) {
            return false;
        }

        World world = Bukkit.getWorld(breachzones$zone.world());
        if (world == null) {
            return false;
        }

        try {
            for (BreachZones.Cell breachzones$cell : breachzones$zone.cells()) {
                breachzones$cell.block(world).setBlockData(Bukkit.createBlockData(breachzones$cell.data()), false);
            }

            world.save();
            this.core.getConfig().set(this.path(var1) + ".dirty", false);
            if (!this.persist()) {
                this.core.getConfig().set(this.path(var1) + ".dirty", true);
                return false;
            } else {
                return true;
            }
        } catch (RuntimeException runtimeexception) {
            this.core.getLogger().warning("Breach restore pending: " + var1 + " " + runtimeexception);
            return false;
        }
    }

    private void clearLabels() {
        for (TextDisplay textdisplay : this.labels.values()) {
            textdisplay.remove();
        }

        this.labels.clear();
    }

    boolean restoreAll() {
        this.fuses.clear();
        this.charges.clear();
        this.clearLabels();
        boolean flag = true;

        for (String s : this.ids()) {
            if (!this.restore(s)) {
                flag = false;
            }
        }

        return flag;
    }

    @EventHandler
    public void worldLoad(WorldLoadEvent var1) {
        for (String s : this.ids()) {
            BreachZones.Zone breachzones$zone = this.zones.get(s);
            if (breachzones$zone != null && breachzones$zone.world().equals(var1.getWorld().getUID()) && this.dirty(s) && !this.core.isRunning()) {
                Bukkit.getScheduler().runTask(this.core, () -> this.restore(s));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void interact(PlayerInteractEvent var1) {
        if (var1.getHand() != null && this.isCharge(var1.getItem())) {
            if (var1.getAction() == Action.RIGHT_CLICK_BLOCK || var1.getAction() == Action.RIGHT_CLICK_AIR) {
                var1.setCancelled(true);
                if (var1.getHand() == EquipmentSlot.HAND) {
                    Player player = var1.getPlayer();
                    if (!this.core.traderSafe(player.getLocation())
                        && (var1.getClickedBlock() == null || !this.core.traderSafe(var1.getClickedBlock().getLocation()))) {
                        if (!this.allowed(player)) {
                            player.sendActionBar(Component.text("Dynamite is available during a match."));
                        } else {
                            Block block = var1.getClickedBlock();
                            if (block != null && block.getType() == Material.IRON_BARS) {
                                BreachZones.Zone breachzones$zone = this.zones
                                    .values()
                                    .stream()
                                    .filter(
                                        var1x -> var1x.world().equals(block.getWorld().getUID())
                                            && var1x.cells().stream().anyMatch(var1xx -> var1xx.matches(block))
                                    )
                                    .findFirst()
                                    .orElse(null);
                                if (breachzones$zone != null
                                    && !this.dirty(breachzones$zone.id())
                                    && !this.fuses.containsKey(breachzones$zone.id())
                                    && this.intact(breachzones$zone, block.getWorld())) {
                                    ItemStack itemstack = player.getInventory().getItemInMainHand();
                                    if (this.isCharge(itemstack)) {
                                        if (itemstack.getAmount() == 1) {
                                            player.getInventory().setItemInMainHand(null);
                                        } else {
                                            itemstack.setAmount(itemstack.getAmount() - 1);
                                            player.getInventory().setItemInMainHand(itemstack);
                                        }

                                        this.fuses.put(breachzones$zone.id(), this.ticks + 80);
                                        this.charges.put(breachzones$zone.id(), block.getLocation().add(0.5, 0.5, 0.5));
                                        player.sendActionBar(Component.text("Dynamite placed! Stand clear."));
                                    }
                                } else {
                                    player.sendActionBar(Component.text("This fence is not available for breaching."));
                                }
                            } else {
                                player.sendActionBar(Component.text("Right-click a marked breachable fence."));
                            }
                        }
                    } else {
                        player.sendActionBar(Component.text("Dynamite disabled in the safe zone."));
                    }
                }
            }
        }
    }

    private void detonate(String var1) {
        BreachZones.Zone breachzones$zone = this.zones.get(var1);
        Location location = this.charges.remove(var1);
        if (breachzones$zone != null && location != null && !this.dirty(var1)) {
            World world = Bukkit.getWorld(breachzones$zone.world());
            if (world != null
                && this.intact(breachzones$zone, world)
                && !breachzones$zone.cells().stream().anyMatch(var2x -> this.core.traderSafe(var2x.block(world).getLocation()))) {
                this.core.getConfig().set(this.path(var1) + ".dirty", true);
                if (!this.persist()) {
                    this.core.getConfig().set(this.path(var1) + ".dirty", false);
                } else {
                    for (BreachZones.Cell breachzones$cell : breachzones$zone.cells()) {
                        if (breachzones$cell.block(world).getType() == Material.IRON_BARS) {
                            breachzones$cell.block(world).setType(Material.AIR, false);
                        }
                    }

                    world.spawnParticle(Particle.EXPLOSION, location, 8, 0.7, 0.7, 0.7, 0.0);
                    world.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 1.5F, 1.0F);

                    for (Player player : world.getPlayers()) {
                        if (player.getLocation().distanceSquared(location) <= 576.0) {
                            player.sendActionBar(Component.text("Fence breached — entrance open!"));
                        }
                    }
                }
            }
        }
    }

    private void tick() {
        this.ticks += 5;
        boolean flag = this.core.getConfig().getBoolean("arsenal.admin-test");
        if (!this.core.isRunning() && !flag) {
            this.fuses.clear();
            this.charges.clear();
            this.clearLabels();
        } else {
            for (String s : new ArrayList<>(this.fuses.keySet())) {
                Location location = this.charges.get(s);
                if (location == null) {
                    this.fuses.remove(s);
                } else if (this.ticks >= this.fuses.get(s)) {
                    this.fuses.remove(s);
                    this.detonate(s);
                } else {
                    location.getWorld().spawnParticle(Particle.SMOKE, location, 5, 0.15, 0.15, 0.15, 0.02);
                    if (this.ticks % 10 == 0) {
                        location.getWorld().playSound(location, Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.BLOCKS, 0.7F, 1.7F);
                    }
                }
            }

            if (this.ticks % 20 == 0) {
                HashSet hashset = new HashSet();

                for (BreachZones.Zone breachzones$zone1 : this.zones.values()) {
                    if (!this.dirty(breachzones$zone1.id())) {
                        World world = Bukkit.getWorld(breachzones$zone1.world());
                        if (world != null) {
                            Location location1 = this.marker(breachzones$zone1, world);
                            if (world.isChunkLoaded(location1.getBlockX() >> 4, location1.getBlockZ() >> 4)
                                && !world.getPlayers().stream().noneMatch(var2 -> this.allowed(var2) && var2.getLocation().distanceSquared(location1) <= 256.0)
                                )
                             {
                                hashset.add(breachzones$zone1.id());
                                double d0 = breachzones$zone1.cells().stream().mapToInt(BreachZones.Cell::y).max().orElse(location1.getBlockY());
                                location1.setY(d0 + 1.45);
                                TextDisplay textdisplay = this.labels.get(breachzones$zone1.id());
                                if (textdisplay == null || !textdisplay.isValid()) {
                                    textdisplay = world.spawn(location1, TextDisplay.class, var0 -> {
                                        var0.setPersistent(false);
                                        var0.setBillboard(Billboard.CENTER);
                                        var0.setSeeThrough(false);
                                        var0.setShadowed(true);
                                        var0.setViewRange(0.35F);
                                    });
                                    this.labels.put(breachzones$zone1.id(), textdisplay);
                                }

                                textdisplay.text(
                                    ((TextComponent)Component.text(
                                                this.fuses.containsKey(breachzones$zone1.id()) ? "CHARGE ARMED" : "BREACHABLE FENCE",
                                                this.fuses.containsKey(breachzones$zone1.id()) ? NamedTextColor.RED : NamedTextColor.GOLD
                                            )
                                            .append(Component.newline()))
                                        .append(
                                            Component.text(
                                                this.fuses.containsKey(breachzones$zone1.id()) ? "Stand clear" : "Use Dynamite", NamedTextColor.WHITE
                                            )
                                        )
                                );
                            }
                        }
                    }
                }

                for (String s1 : new ArrayList<>(this.labels.keySet())) {
                    if (!hashset.contains(s1)) {
                        this.labels.remove(s1).remove();
                    }
                }

                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (this.allowed(player)) {
                        BreachZones.Zone breachzones$zone2 = null;
                        Location location3 = null;
                        double d2 = 144.0;

                        for (BreachZones.Zone breachzones$zone : this.zones.values()) {
                            if (breachzones$zone.world().equals(player.getWorld().getUID()) && !this.dirty(breachzones$zone.id())) {
                                Location location2 = this.marker(breachzones$zone, player.getWorld());
                                double d1 = player.getLocation().distanceSquared(location2);
                                if (d1 <= d2) {
                                    breachzones$zone2 = breachzones$zone;
                                    location3 = location2;
                                    d2 = d1;
                                }
                            }
                        }

                        if (breachzones$zone2 != null && location3.getWorld().isChunkLoaded(location3.getBlockX() >> 4, location3.getBlockZ() >> 4)) {
                            for (BreachZones.Cell breachzones$cell : breachzones$zone2.cells()) {
                                player.spawnParticle(
                                    Particle.DUST, breachzones$cell.center(player.getWorld()), 2, 0.12, 0.12, 0.12, 0.0, new DustOptions(Color.ORANGE, 1.1F)
                                );
                            }

                            if (this.ticks % 40 == 0) {
                                player.sendActionBar(
                                    Component.text(
                                        this.fuses.containsKey(breachzones$zone2.id())
                                            ? "BREACH CHARGE ARMED — stand clear"
                                            : "BREACHABLE FENCE — right-click with Dynamite"
                                    )
                                );
                            }
                        }
                    }
                }
            }
        }
    }

    List<String> complete(String[] var1) {
        if (var1.length == 2) {
            ArrayList arraylist = new ArrayList<>(this.ids());
            arraylist.addAll(List.of("create", "list"));
            return arraylist;
        } else if (var1.length == 3 && this.ids().contains(var1[1])) {
            return List.of("pos1", "pos2", "save", "preview", "restore", "delete");
        } else {
            return var1.length == 4 && Set.of("save", "delete", "restore").contains(var1[2]) ? List.of("confirm") : List.of();
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        if (var2.length >= 2 && !var2[1].equals("list")) {
            if (var2.length == 3 && var2[2].equals("preview") && var1 instanceof Player player) {
                BreachZones.Zone breachzones$zone = this.zones.get(var2[1]);
                if (breachzones$zone != null && breachzones$zone.world().equals(player.getWorld().getUID())) {
                    for (BreachZones.Cell breachzones$cell : breachzones$zone.cells()) {
                        player.spawnParticle(
                            Particle.DUST, breachzones$cell.center(player.getWorld()), 12, 0.18, 0.18, 0.18, 0.0, new DustOptions(Color.ORANGE, 1.4F)
                        );
                    }

                    var1.sendMessage("Preview: " + breachzones$zone.cells().size() + " iron bars.");
                    return true;
                } else {
                    var1.sendMessage("No saved fence in this world.");
                    return true;
                }
            } else {
                if (this.core.isRunning()) {
                    var1.sendMessage("End the match before editing breaches.");
                    return true;
                }

                if (var2.length == 3 && var2[1].equals("create")) {
                    if (validId(var2[2]) && !this.ids().contains(var2[2])) {
                        this.core.getConfig().set(this.path(var2[2]) + ".created", true);
                        this.core.saveConfig();
                        var1.sendMessage("Created " + var2[2] + ". Set pos1 and pos2 while looking at opposite iron-bar corners.");
                        return true;
                    } else {
                        var1.sendMessage("Invalid or existing breach ID.");
                        return true;
                    }
                } else if (var2.length >= 3 && this.ids().contains(var2[1])) {
                    String s2 = var2[1];
                    String s3 = this.path(s2);
                    String s1 = var2[2];
                    if (this.fuses.containsKey(s2)) {
                        var1.sendMessage("Wait until the test charge finishes or reset.");
                        return true;
                    }

                    if (s1.equals("restore") && var2.length == 4 && var2[3].equals("confirm")) {
                        var1.sendMessage(this.restore(s2) ? "Fence restored (or already intact)." : "Restore pending; check world/config.");
                        return true;
                    }

                    if (this.dirty(s2)) {
                        var1.sendMessage("Restore this fence before editing it.");
                        return true;
                    }

                    if (s1.equals("delete") && var2.length == 4 && var2[3].equals("confirm")) {
                        this.core.getConfig().set(s3, null);
                        this.core.saveConfig();
                        this.clearLabels();
                        this.load();
                        var1.sendMessage("Breach designation deleted; world unchanged.");
                        return true;
                    }

                    if (Set.of("pos1", "pos2").contains(s1) && var1 instanceof Player player1) {
                        Block block1 = player1.getTargetBlockExact(12);
                        if (block1 != null && block1.getType() == Material.IRON_BARS) {
                            this.core.store(s3 + "." + s1, block1.getLocation());
                            var1.sendMessage("Saved " + s1 + " at " + block1.getX() + ", " + block1.getY() + ", " + block1.getZ());
                            return true;
                        } else {
                            var1.sendMessage("Look directly at an iron bar within 12 blocks.");
                            return true;
                        }
                    } else if (s1.equals("save") && var2.length == 4 && var2[3].equals("confirm")) {
                        Location location = this.core.point(s3 + ".pos1");
                        Location location1 = this.core.point(s3 + ".pos2");
                        if (location != null
                            && location1 != null
                            && location.getWorld().equals(location1.getWorld())
                            && validBox(
                                location.getBlockX(),
                                location.getBlockY(),
                                location.getBlockZ(),
                                location1.getBlockX(),
                                location1.getBlockY(),
                                location1.getBlockZ()
                            )) {
                            World world = location.getWorld();
                            ArrayList<Cell> arraylist = new ArrayList<>();

                            for (int i = Math.min(location.getBlockX(), location1.getBlockX()); i <= Math.max(location.getBlockX(), location1.getBlockX()); i++) {
                                for (int j = Math.min(location.getBlockY(), location1.getBlockY());
                                    j <= Math.max(location.getBlockY(), location1.getBlockY());
                                    j++
                                ) {
                                    for (int k = Math.min(location.getBlockZ(), location1.getBlockZ());
                                        k <= Math.max(location.getBlockZ(), location1.getBlockZ());
                                        k++
                                    ) {
                                        Block block = world.getBlockAt(i, j, k);
                                        if (block.getType() == Material.IRON_BARS) {
                                            if (this.zones
                                                .values()
                                                .stream()
                                                .anyMatch(
                                                    var3 -> !var3.id().equals(s2)
                                                        && var3.world().equals(world.getUID())
                                                        && var3.cells().stream().anyMatch(var1xx -> var1xx.matches(block))
                                                )) {
                                                var1.sendMessage("Fence overlaps another breach zone.");
                                                return true;
                                            }

                                            arraylist.add(new BreachZones.Cell(i, j, k, block.getBlockData().getAsString()));
                                        }
                                    }
                                }
                            }

                            if (!arraylist.isEmpty() && arraylist.size() <= 64) {
                                this.core.getConfig().set(s3 + ".world", world.getUID().toString());
                                this.core.getConfig().set(s3 + ".blocks", arraylist.stream().map(BreachZones.Cell::encode).toList());
                                this.core.saveConfig();
                                this.clearLabels();
                                this.load();
                                var1.sendMessage("Saved " + arraylist.size() + " iron bars as one breachable opening.");
                                return true;
                            } else {
                                var1.sendMessage("Select 1–64 iron bars.");
                                return true;
                            }
                        } else {
                            var1.sendMessage("Select two corners in the same world; maximum box volume 4096.");
                            return true;
                        }
                    } else {
                        var1.sendMessage("Use pos1, pos2, save confirm, preview, restore confirm or delete confirm.");
                        return true;
                    }
                } else {
                    var1.sendMessage("/rustfall breach create <id> | list | <id> pos1|pos2|save confirm|preview|restore confirm|delete confirm");
                    return true;
                }
            }
        } else {
            for (String s : this.ids()) {
                var1.sendMessage(
                    s
                        + " | "
                        + (this.zones.containsKey(s) ? this.zones.get(s).cells().size() + " iron bars" : "not saved")
                        + " | "
                        + (this.dirty(s) ? "BREACHED / restore pending" : (this.fuses.containsKey(s) ? "ARMED" : "ready"))
                );
            }

            return true;
        }
    }

    record Cell(int x, int y, int z, String data) {
        static BreachZones.Cell parse(String var0) {
            String[] astring = var0.split(";", 4);
            return new BreachZones.Cell(Integer.parseInt(astring[0]), Integer.parseInt(astring[1]), Integer.parseInt(astring[2]), astring[3]);
        }

        String encode() {
            return this.x + ";" + this.y + ";" + this.z + ";" + this.data;
        }

        Location center(World var1) {
            return new Location(var1, this.x + 0.5, this.y + 0.5, this.z + 0.5);
        }

        Block block(World var1) {
            return var1.getBlockAt(this.x, this.y, this.z);
        }

        boolean matches(Block var1) {
            return var1.getX() == this.x && var1.getY() == this.y && var1.getZ() == this.z;
        }
    }

    record Zone(String id, UUID world, List<BreachZones.Cell> cells) {
    }
}
