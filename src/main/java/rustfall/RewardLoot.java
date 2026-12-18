package rustfall;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

final class RewardLoot implements Listener {
    static final int MAX_ENTRIES = 27;
    private final RustfallCore core;
    private final Objectives objectives;
    private final NamespacedKey wandKey;
    private final Set<String> released = new HashSet<>();
    private final List<BukkitTask> effects = new ArrayList<>();
    private final Map<Inventory, RewardLoot.Menu> menus = new IdentityHashMap<>();
    private final Set<String> editing = new HashSet<>();

    private RewardLoot.Menu menu(Inventory var1) {
        return var1.getHolder() instanceof RewardLoot.MenuHolder rewardloot$menuholder ? this.menus.get(rewardloot$menuholder.inventory) : null;
    }

    RewardLoot(RustfallCore var1, Objectives var2) {
        this.core = var1;
        this.objectives = var2;
        this.wandKey = new NamespacedKey(var1, "reward_wand");
        Bukkit.getPluginManager().registerEvents(this, var1);
    }

    Set<String> pools() {
        ConfigurationSection configurationsection = this.core.getConfig().getConfigurationSection("reward-pools");
        return configurationsection == null ? Set.of() : configurationsection.getKeys(false);
    }

    private String path(String var1) {
        return "reward-pools." + var1;
    }

    private static boolean validId(String var0) {
        return var0.matches("[a-z][a-z0-9_-]{0,39}");
    }

    private List<RewardLoot.Entry> entries(String var1) {
        ArrayList arraylist = new ArrayList();

        for (Map map : this.core.getConfig().getMapList(this.path(var1) + ".items")) {
            if (map.get("item") instanceof ItemStack itemstack
                && !itemstack.getType().isAir()
                && map.get("chance") instanceof Number number
                && map.get("min") instanceof Number number1
                && map.get("max") instanceof Number number2) {
                int i = itemstack.getMaxStackSize();
                if (number.intValue() >= 0
                    && number.intValue() <= 100
                    && number1.intValue() >= 1
                    && number2.intValue() >= number1.intValue()
                    && number2.intValue() <= i) {
                    arraylist.add(new RewardLoot.Entry(itemstack.clone(), number.intValue(), number1.intValue(), number2.intValue()));
                    continue;
                }

                throw new IllegalArgumentException("Invalid loot probability/quantity in " + var1);
            }

            throw new IllegalArgumentException("Invalid loot entry in " + var1);
        }

        if (arraylist.size() > 27) {
            throw new IllegalArgumentException("Too many entries in " + var1);
        } else {
            return arraylist;
        }
    }

    private void save(String var1, List<RewardLoot.Entry> var2) {
        ArrayList arraylist = new ArrayList();

        for (RewardLoot.Entry rewardloot$entry : var2) {
            arraylist.add(
                Map.of("item", rewardloot$entry.item.clone(), "chance", rewardloot$entry.chance, "min", rewardloot$entry.min, "max", rewardloot$entry.max)
            );
        }

        this.core.getConfig().set(this.path(var1) + ".items", arraylist);
        this.core.saveConfig();
    }

    String enemyPool(String var1) {
        return this.core.getConfig().getString("enemy-drops.assignments." + var1, "none");
    }

    void ensureEnemyPool(String var1) {
        String s = "enemy-drops.assignments." + var1;
        if (!this.core.getConfig().contains(s)) {
            String s1 = "mob_" + var1;
            if (s1.length() > 40) {
                s1 = "mob_" + var1.substring(0, 26) + "_" + Integer.toUnsignedString(var1.hashCode(), 16);
            }

            String s2 = s1;
            int i = 2;

            while (this.pools().contains(s1)) {
                String s3 = "_" + i++;
                s1 = s2.substring(0, Math.min(s2.length(), 40 - s3.length())) + s3;
            }

            this.core.getConfig().set(s, s1);
            this.save(s1, List.of());
        }
    }

    boolean enemyCommand(CommandSender var1, String var2, String[] var3) {
        this.ensureEnemyPool(var2);
        String s = this.enemyPool(var2);
        String s1 = "enemy-drops.assignments." + var2;
        if (var3.length != 0 && !var3[0].equals("status")) {
            switch (var3[0]) {
                case "assign":
                    if (var3.length != 2 || !this.pools().contains(var3[1])) {
                        var1.sendMessage("Use loot assign <existing-pool>");
                        return true;
                    }

                    this.core.getConfig().set(s1, var3[1]);
                    this.core.saveConfig();
                    var1.sendMessage("Enemy loot assigned: " + var2 + " -> " + var3[1]);
                    break;
                case "off":
                    this.core.getConfig().set(s1, "none");
                    this.core.saveConfig();
                    var1.sendMessage("Enemy drops disabled for " + var2);
                    break;
                case "editor":
                case "preview":
                    if (s.equals("none")) {
                        var1.sendMessage("Assign a pool first with loot assign <pool>.");
                        return true;
                    }

                    return this.command(var1, new String[]{"loot", var3[0], s});
                default:
                    var1.sendMessage("Use loot status|editor|preview|assign <pool>|off");
            }

            return true;
        } else {
            var1.sendMessage("Enemy loot: " + var2 + " -> " + s);
            return true;
        }
    }

    void enemyDrops(String var1, List<ItemStack> var2) {
        String s = this.enemyPool(var1);
        if (!s.equals("none")) {
            try {
                if (!this.pools().contains(s)) {
                    throw new IllegalArgumentException("Unknown pool " + s);
                }

                Random random = new Random();
                ArrayList arraylist = new ArrayList();

                for (RewardLoot.Entry rewardloot$entry : this.entries(s)) {
                    if (succeeds(rewardloot$entry.chance, random.nextInt(100))) {
                        ItemStack itemstack = rewardloot$entry.item.clone();
                        itemstack.setAmount(quantity(rewardloot$entry.min, rewardloot$entry.max, random));
                        this.core.prepareLootItem(itemstack);
                        arraylist.add(itemstack);
                    }
                }

                var2.addAll(arraylist);
            } catch (RuntimeException runtimeexception) {
                this.core.getLogger().warning("Enemy loot " + var1 + ": " + runtimeexception.getMessage());
            }
        }
    }

    private String chestPath(String var1) {
        return "objectives." + var1 + ".reward-chests";
    }

    private List<RewardLoot.Cache> caches(String var1) {
        ArrayList arraylist = new ArrayList();

        for (Map map : this.core.getConfig().getMapList(this.chestPath(var1))) {
            if (map.get("pool") instanceof String s && map.get("anchor") instanceof Location location && location.getWorld() != null) {
                ArrayList arraylist1 = new ArrayList();
                Object object = map.get("blocks");
                if (object instanceof List) {
                    for (Object object1 : (List)object) {
                        if (object1 instanceof Location location1) {
                            arraylist1.add(location1);
                        }
                    }
                }

                if (!arraylist1.isEmpty() && arraylist1.contains(location) && arraylist1.size() <= 2) {
                    arraylist.add(new RewardLoot.Cache(var1, s, location, List.copyOf(arraylist1)));
                    continue;
                }

                throw new IllegalArgumentException("Invalid chest halves for " + var1);
            }

            throw new IllegalArgumentException("Invalid reward chest for " + var1);
        }

        return arraylist;
    }

    private List<RewardLoot.Cache> all() {
        ArrayList arraylist = new ArrayList();

        for (String s : this.objectives.ids()) {
            arraylist.addAll(this.caches(s));
        }

        return arraylist;
    }

    private List<RewardLoot.Cache> activeCaches() {
        ArrayList arraylist = new ArrayList();

        for (String s : this.objectives.enabledIds()) {
            arraylist.addAll(this.caches(s));
        }

        return arraylist;
    }

    private void saveCaches(String var1, List<RewardLoot.Cache> var2) {
        this.core
            .getConfig()
            .set(this.chestPath(var1), var2.stream().map(var0 -> Map.of("pool", var0.pool, "anchor", var0.anchor, "blocks", var0.blocks)).toList());
        this.core.saveConfig();
    }

    private static List<Location> halves(Inventory var0) {
        InventoryHolder inventoryholder = var0.getHolder();
        if (inventoryholder instanceof DoubleChest doublechest
            && doublechest.getLeftSide() instanceof Chest chest
            && doublechest.getRightSide() instanceof Chest chest1) {
            return List.of(chest.getLocation(), chest1.getLocation());
        } else {
            return inventoryholder instanceof Chest chest2 ? List.of(chest2.getLocation()) : List.of();
        }
    }

    private static Location canonical(Inventory var0) {
        return halves(var0)
            .stream()
            .min(Comparator.comparingInt(Location::getBlockX).thenComparingInt(Location::getBlockZ).thenComparingInt(Location::getBlockY))
            .orElseThrow(() -> new IllegalArgumentException("Not a chest"));
    }

    private Inventory inventory(RewardLoot.Cache var1) {
        if (var1.anchor.getBlock().getState() instanceof Chest chest) {
            Inventory inventory = chest.getInventory();
            if (new HashSet<>(halves(inventory)).equals(new HashSet<>(var1.blocks)) && canonical(inventory).equals(var1.anchor)) {
                return inventory;
            } else {
                throw new IllegalArgumentException("Chest changed; re-register at " + coords(var1.anchor));
            }
        } else {
            throw new IllegalArgumentException("Missing chest at " + coords(var1.anchor));
        }
    }

    private static String coords(Location var0) {
        return var0.getWorld().getName() + " " + var0.getBlockX() + " " + var0.getBlockY() + " " + var0.getBlockZ();
    }

    private RewardLoot.Cache registered(Inventory var1) {
        List list = halves(var1);
        if (list.isEmpty()) {
            return null;
        }

        for (RewardLoot.Cache rewardloot$cache : this.all()) {
            if (rewardloot$cache.blocks.stream().anyMatch(list::contains)) {
                return rewardloot$cache;
            }
        }

        return null;
    }

    private boolean locked(RewardLoot.Cache var1) {
        return var1 != null && (!this.core.isRunning() || !this.released.contains(var1.objective));
    }

    private void empty(RewardLoot.Cache var1) {
        Inventory inventory = this.inventory(var1);

        for (Location location : halves(inventory)) {
            if (location.getBlock().getState() instanceof Chest chest) {
                chest.setLootTable(null);
                chest.update();
            }
        }

        this.inventory(var1).clear();
    }

    String validate(String var1) {
        try {
            HashSet hashset = new HashSet();

            for (RewardLoot.Cache rewardloot$cache : this.activeCaches()) {
                if (rewardloot$cache.objective.equals(var1)) {
                    return "Final objective ends the match immediately; remove its reward chests.";
                }

                if (!this.pools().contains(rewardloot$cache.pool) || this.entries(rewardloot$cache.pool).isEmpty()) {
                    return "Missing/empty loot pool: " + rewardloot$cache.pool;
                }

                for (Location location : halves(this.inventory(rewardloot$cache))) {
                    if (!hashset.add(location)) {
                        return "Reward chest assigned twice at " + coords(location);
                    }
                }
            }

            return null;
        } catch (RuntimeException runtimeexception) {
            return "Reward setup: " + runtimeexception.getMessage();
        }
    }

    void reset() {
        this.released.clear();

        for (BukkitTask bukkittask : this.effects) {
            bukkittask.cancel();
        }

        this.effects.clear();

        for (Inventory inventory : List.copyOf(this.menus.keySet())) {
            for (HumanEntity humanentity : List.copyOf(inventory.getViewers())) {
                humanentity.closeInventory();
            }
        }

        this.menus.clear();
        this.editing.clear();

        try {
            for (RewardLoot.Cache rewardloot$cache : this.activeCaches()) {
                try {
                    for (HumanEntity humanentity1 : List.copyOf(this.inventory(rewardloot$cache).getViewers())) {
                        humanentity1.closeInventory();
                    }

                    this.empty(rewardloot$cache);
                } catch (RuntimeException runtimeexception) {
                    this.core.getLogger().warning("Reward reset: " + runtimeexception.getMessage());
                }
            }
        } catch (RuntimeException runtimeexception1) {
            this.core.getLogger().warning("Reward reset: " + runtimeexception1.getMessage());
        }
    }

    static boolean succeeds(int var0, int var1) {
        return var1 < var0;
    }

    static int quantity(int var0, int var1, Random var2) {
        return var0 + var2.nextInt(var1 - var0 + 1);
    }

    private static void generate(List<RewardLoot.Entry> var0, Inventory var1, Random var2) {
        var1.clear();
        ArrayList arraylist = new ArrayList();

        for (int i = 0; i < var1.getSize(); i++) {
            arraylist.add(i);
        }

        Collections.shuffle(arraylist, var2);
        int j = 0;

        for (RewardLoot.Entry rewardloot$entry : var0) {
            if (succeeds(rewardloot$entry.chance, var2.nextInt(100))) {
                ItemStack itemstack = rewardloot$entry.item.clone();
                itemstack.setAmount(quantity(rewardloot$entry.min, rewardloot$entry.max, var2));
                var1.setItem((Integer)arraylist.get(j++), itemstack);
            }
        }
    }

    boolean release(String var1) {
        if (this.released.contains(var1)) {
            return false;
        }

        var list = this.caches(var1);
        if (list.isEmpty()) {
            return false;
        }

        for (RewardLoot.Cache rewardloot$cache : list) {
            this.empty(rewardloot$cache);
            generate(this.entries(rewardloot$cache.pool), this.inventory(rewardloot$cache), new Random());
        }

        this.released.add(var1);
        int i = Math.max(1, Math.min(120, this.core.getConfig().getInt("objectives." + var1 + ".reward-effect-seconds", 20)));

        for (RewardLoot.Cache rewardloot$cache1 : list) {
            Location location = rewardloot$cache1.anchor.clone().add(0.5, 1.1, 0.5);
            location.getWorld().playSound(location, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0F, 1.2F);
            this.highlight(location, i);
        }

        return true;
    }

    private void highlight(Location var1, int var2) {
        int[] aint = new int[]{0};
        BukkitTask bukkittask = Bukkit.getScheduler()
            .runTaskTimer(
                this.core,
                () -> {
                    if (var1.getWorld().isChunkLoaded(var1.getBlockX() >> 4, var1.getBlockZ() >> 4)) {
                        World world = var1.getWorld();
                        DustOptions dustoptions = new DustOptions(Color.fromRGB(255, 200, 55), 1.35F);

                        for (int i = 0; i < 8; i++) {
                            double d0 = i * Math.PI / 4.0 + aint[0] * 0.2;
                            world.spawnParticle(
                                Particle.DUST, var1.clone().add(Math.cos(d0) * 0.65, 0.0, Math.sin(d0) * 0.65), 2, 0.045, 0.105, 0.045, 0.0, dustoptions
                            );
                        }

                        world.spawnParticle(Particle.END_ROD, var1, rewardSparks(aint[0]), 0.25, 0.65, 0.25, 0.015);
                        aint[0]++;
                    }
                },
                0L,
                10L
            );
        this.effects.add(bukkittask);
        Bukkit.getScheduler().runTaskLater(this.core, () -> {
            bukkittask.cancel();
            this.effects.remove(bukkittask);
        }, var2 * 20L);
    }

    private static ItemStack icon(Material var0, String var1, String... var2) {
        ItemStack itemstack = new ItemStack(var0);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.setDisplayName(var1);
        itemmeta.setLore(List.of(var2));
        itemstack.setItemMeta(itemmeta);
        return itemstack;
    }

    private void open(Player var1, RewardLoot.Menu var2) {
        RewardLoot.MenuHolder rewardloot$menuholder = new RewardLoot.MenuHolder();
        Inventory inventory = Bukkit.createInventory(
            rewardloot$menuholder,
            var2.preview ? 27 : 54,
            var2.preview ? "Rustfall loot preview" : (var2.selected < 0 ? "Rustfall pool: " + var2.pool : "Rustfall item settings")
        );
        rewardloot$menuholder.inventory = inventory;
        if (var2.preview) {
            generate(var2.entries, inventory, new Random());
        } else if (var2.selected < 0) {
            for (int i = 0; i < var2.entries.size(); i++) {
                RewardLoot.Entry rewardloot$entry = var2.entries.get(i);
                ItemStack itemstack = rewardloot$entry.item.clone();
                ItemMeta itemmeta = itemstack.getItemMeta();
                ArrayList arraylist = new ArrayList<>(itemmeta.hasLore() ? itemmeta.getLore() : List.of());
                arraylist.add("§eChance: " + rewardloot$entry.chance + "% | Quantity: " + rewardloot$entry.min + "-" + rewardloot$entry.max);
                arraylist.add("§7Click to configure");
                itemmeta.setLore(arraylist);
                itemstack.setItemMeta(itemmeta);
                inventory.setItem(i, itemstack);
            }

            inventory.setItem(45, icon(Material.BARRIER, "§cDiscard changes"));
            inventory.setItem(47, icon(Material.BOOK, "§eShift-click your inventory to copy", "Maximum 27 entries; items are not consumed."));
            inventory.setItem(49, icon(Material.CHEST, "§6Random preview"));
            inventory.setItem(53, icon(Material.EMERALD_BLOCK, "§aSave pool"));
        } else {
            RewardLoot.Entry rewardloot$entry1 = var2.entries.get(var2.selected);
            inventory.setItem(4, rewardloot$entry1.item.clone());
            inventory.setItem(13, icon(Material.PAPER, "§eChance: " + rewardloot$entry1.chance + "%"));
            inventory.setItem(22, icon(Material.PAPER, "§eMinimum: " + rewardloot$entry1.min));
            inventory.setItem(31, icon(Material.PAPER, "§eMaximum: " + rewardloot$entry1.max));

            for (int j = 1; j <= 3; j++) {
                inventory.setItem(j * 9 + 1, icon(Material.RED_STAINED_GLASS_PANE, "§c-10"));
                inventory.setItem(j * 9 + 2, icon(Material.RED_STAINED_GLASS_PANE, "§c-1"));
                inventory.setItem(j * 9 + 6, icon(Material.LIME_STAINED_GLASS_PANE, "§a+1"));
                inventory.setItem(j * 9 + 7, icon(Material.LIME_STAINED_GLASS_PANE, "§a+10"));
            }

            inventory.setItem(45, icon(Material.BARRIER, "§cRemove entry"));
            inventory.setItem(53, icon(Material.ARROW, "§aBack to pool"));
        }

        this.menus.put(inventory, var2);
        Inventory inventory1 = var1.getOpenInventory().getTopInventory();
        RewardLoot.Menu rewardloot$menu = this.menu(inventory1);
        if (inventory1.getHolder() instanceof RewardLoot.MenuHolder rewardloot$menuholder1) {
            this.menus.remove(rewardloot$menuholder1.inventory);
        }

        if (var1.openInventory(inventory) == null) {
            this.menus.remove(inventory);
            if (!var2.standalone) {
                this.editing.remove(var2.pool);
            }
        }

        if (rewardloot$menu != null && !rewardloot$menu.standalone && (var2.standalone || !rewardloot$menu.pool.equals(var2.pool))) {
            this.editing.remove(rewardloot$menu.pool);
        }
    }

    private void next(Player var1, RewardLoot.Menu var2) {
        Inventory inventory = var1.getOpenInventory().getTopInventory();
        RewardLoot.Menu rewardloot$menu = this.menu(inventory);
        Bukkit.getScheduler()
            .runTask(
                this.core,
                () -> {
                    if (var1.isOnline()
                        && !this.core.isRunning()
                        && var1.hasPermission("rustfall.admin")
                        && this.menu(var1.getOpenInventory().getTopInventory()) == rewardloot$menu
                        && (var2.standalone || this.editing.contains(var2.pool))) {
                        this.open(var1, var2);
                    }
                }
            );
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void click(InventoryClickEvent var1) {
        Inventory inventory = var1.getView().getTopInventory();
        RewardLoot.Menu rewardloot$menu = this.menu(inventory);
        if (rewardloot$menu != null) {
            var1.setCancelled(true);
            if (var1.getWhoClicked() instanceof Player player
                && player.getUniqueId().equals(rewardloot$menu.owner)
                && !this.core.isRunning()
                && player.hasPermission("rustfall.admin")) {
                int k1 = var1.getRawSlot();
                if (rewardloot$menu.preview) {
                    if (!rewardloot$menu.standalone) {
                        this.next(player, new RewardLoot.Menu(rewardloot$menu.owner, rewardloot$menu.pool, rewardloot$menu.entries, -1, false, false));
                    }
                } else if (k1 >= 0) {
                    if (k1 >= 54) {
                        if (rewardloot$menu.selected < 0
                            && var1.isShiftClick()
                            && var1.getClickedInventory() instanceof PlayerInventory
                            && var1.getCurrentItem() != null
                            && !var1.getCurrentItem().getType().isAir()
                            && rewardloot$menu.entries.size() < 27) {
                            ItemStack itemstack = var1.getCurrentItem().clone();
                            if (itemstack.hasItemMeta() && itemstack.getItemMeta().getPersistentDataContainer().has(this.wandKey, PersistentDataType.STRING)) {
                                return;
                            }

                            int l1 = Math.min(itemstack.getAmount(), itemstack.getMaxStackSize());
                            rewardloot$menu.entries.add(new RewardLoot.Entry(itemstack, 100, l1, l1));
                            this.next(player, rewardloot$menu);
                        }
                    } else if (rewardloot$menu.selected < 0) {
                        if (k1 < rewardloot$menu.entries.size()) {
                            this.next(player, new RewardLoot.Menu(rewardloot$menu.owner, rewardloot$menu.pool, rewardloot$menu.entries, k1, false, false));
                        } else if (k1 == 45) {
                            Bukkit.getScheduler().runTask(this.core, () -> player.closeInventory());
                        } else if (k1 == 49) {
                            this.next(player, new RewardLoot.Menu(rewardloot$menu.owner, rewardloot$menu.pool, rewardloot$menu.entries, -1, true, false));
                        } else if (k1 == 53) {
                            this.save(rewardloot$menu.pool, rewardloot$menu.entries);
                            player.sendMessage("§aLoot pool saved.");
                            Bukkit.getScheduler().runTask(this.core, () -> player.closeInventory());
                        }
                    } else if (k1 == 45) {
                        rewardloot$menu.entries.remove(rewardloot$menu.selected);
                        this.next(player, new RewardLoot.Menu(rewardloot$menu.owner, rewardloot$menu.pool, rewardloot$menu.entries, -1, false, false));
                    } else if (k1 == 53) {
                        this.next(player, new RewardLoot.Menu(rewardloot$menu.owner, rewardloot$menu.pool, rewardloot$menu.entries, -1, false, false));
                    } else {
                        int i = k1 / 9;
                        int j = k1 % 9;

                        byte b0 = switch (j) {
                            case 1 -> -10;
                            case 2 -> -1;
                            default -> 0;
                            case 6 -> 1;
                            case 7 -> 10;
                        };
                        if (i >= 1 && i <= 3 && b0 != 0) {
                            RewardLoot.Entry rewardloot$entry = rewardloot$menu.entries.get(rewardloot$menu.selected);
                            int k = rewardloot$entry.chance;
                            int l = rewardloot$entry.min;
                            int i1 = rewardloot$entry.max;
                            int j1 = rewardloot$entry.item.getMaxStackSize();
                            if (i == 1) {
                                k = Math.clamp(k + b0, 0, 100);
                            }

                            if (i == 2) {
                                l = Math.clamp(l + b0, 1, j1);
                                i1 = Math.max(i1, l);
                            }

                            if (i == 3) {
                                i1 = Math.clamp(i1 + b0, 1, j1);
                                l = Math.min(l, i1);
                            }

                            rewardloot$menu.entries.set(rewardloot$menu.selected, new RewardLoot.Entry(rewardloot$entry.item, k, l, i1));
                            this.next(player, rewardloot$menu);
                        }
                    }
                }
            }
        } else {
            if (inventory.getHolder() instanceof RewardLoot.MenuHolder || this.locked(this.registered(inventory))) {
                var1.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void drag(InventoryDragEvent var1) {
        Inventory inventory = var1.getView().getTopInventory();
        if (inventory.getHolder() instanceof RewardLoot.MenuHolder || this.locked(this.registered(inventory))) {
            var1.setCancelled(true);
        }
    }

    @EventHandler
    public void close(InventoryCloseEvent var1) {
        RewardLoot.Menu rewardloot$menu = var1.getInventory().getHolder() instanceof RewardLoot.MenuHolder rewardloot$menuholder
            ? this.menus.remove(rewardloot$menuholder.inventory)
            : null;
        if (rewardloot$menu != null && !rewardloot$menu.standalone) {
            this.editing.remove(rewardloot$menu.pool);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void access(InventoryOpenEvent var1) {
        if (this.locked(this.registered(var1.getInventory()))) {
            var1.setCancelled(true);
            var1.getPlayer().sendMessage("§cReward cache locked until its boss is defeated.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void hopper(InventoryMoveItemEvent var1) {
        if (this.registered(var1.getSource()) != null || this.registered(var1.getDestination()) != null) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void wand(PlayerInteractEvent var1) {
        ItemStack itemstack = var1.getItem();
        if (itemstack != null && itemstack.hasItemMeta()) {
            String s = itemstack.getItemMeta().getPersistentDataContainer().get(this.wandKey, PersistentDataType.STRING);
            if (s != null) {
                var1.setCancelled(true);
                Player player = var1.getPlayer();
                if (var1.getHand() == EquipmentSlot.HAND && !this.core.isRunning() && player.hasPermission("rustfall.admin")) {
                    if (var1.getClickedBlock() != null && var1.getClickedBlock().getState() instanceof Chest chest) {
                        String[] astring = s.split(":", 2);
                        if (astring.length == 2 && this.objectives.ids().contains(astring[0]) && this.pools().contains(astring[1])) {
                            try {
                                Inventory inventory = chest.getInventory();
                                Location location = canonical(inventory);
                                RewardLoot.Cache rewardloot$cache = this.registered(inventory);
                                List list = this.caches(astring[0]);
                                if (var1.getAction() == Action.RIGHT_CLICK_BLOCK) {
                                    if (rewardloot$cache != null && rewardloot$cache.objective.equals(astring[0])) {
                                        this.empty(rewardloot$cache);
                                        list.remove(rewardloot$cache);
                                        this.saveCaches(astring[0], list);
                                        player.sendMessage("§eReward chest unregistered.");
                                        return;
                                    }

                                    player.sendMessage("Not assigned to this objective.");
                                    return;
                                }

                                if (var1.getAction() != Action.LEFT_CLICK_BLOCK) {
                                    return;
                                }

                                if (astring[0].equals(this.core.getConfig().getString("match.final-objective"))) {
                                    player.sendMessage("Final objective ends the match immediately; use a subobjective.");
                                    return;
                                }

                                if (rewardloot$cache != null) {
                                    player.sendMessage(
                                        "Already assigned to "
                                            + rewardloot$cache.objective
                                            + " / "
                                            + rewardloot$cache.pool
                                            + ". Right-click to unregister first."
                                    );
                                    return;
                                }

                                if (!inventory.isEmpty()) {
                                    player.sendMessage("Empty the chest before registering it.");
                                    return;
                                }

                                RewardLoot.Cache rewardloot$cache1 = new RewardLoot.Cache(astring[0], astring[1], location, List.copyOf(halves(inventory)));
                                this.empty(rewardloot$cache1);
                                list.add(rewardloot$cache1);
                                this.saveCaches(astring[0], list);
                                player.sendMessage("§aAssigned " + coords(location) + " to " + astring[1] + " (" + list.size() + " caches).");
                                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0F, 1.4F);
                                player.spawnParticle(Particle.HAPPY_VILLAGER, location.clone().add(0.5, 1.0, 0.5), 12, 0.4, 0.4, 0.4);
                            } catch (RuntimeException runtimeexception) {
                                player.sendMessage("Reward chest: " + runtimeexception.getMessage());
                            }
                        }
                    }
                }
            }
        }
    }

    static RewardLoot.PoolChange planPoolChange(Set<String> var0, Set<String> var1, String[] var2) {
        String s = var2[1];
        if (!s.equals("empty") && !s.equals("clear")) {
            boolean flag1 = s.equals("replace");
            if (flag1 ? var2.length == 5 && var2[4].equals("confirm") : var2.length == 4 || var2.length == 5 && var2[4].equals("overwrite")) {
                String s2 = var2[2];
                String s3 = var2[3];
                if (!var0.contains(s2)) {
                    throw new IllegalArgumentException("Unknown source pool: " + s2);
                } else if (!validId(s3)) {
                    throw new IllegalArgumentException("Invalid destination pool name: " + s3);
                } else if (s2.equals(s3)) {
                    throw new IllegalArgumentException("Source and destination must be different pools");
                } else {
                    boolean flag = var0.contains(s3);
                    if (flag1 && !flag) {
                        throw new IllegalArgumentException("Unknown destination pool: " + s3 + "; use loot copy to create it");
                    } else if (flag && !flag1 && var2.length == 4) {
                        throw new IllegalArgumentException("Destination already exists. Use loot copy " + s2 + " " + s3 + " overwrite");
                    } else if (!var1.contains(s2) && !var1.contains(s3)) {
                        return new RewardLoot.PoolChange(s2, s3, flag);
                    } else {
                        throw new IllegalArgumentException("Close the source and destination pool editors before copying");
                    }
                }
            } else {
                throw new IllegalArgumentException(
                    flag1 ? "Use loot replace <source> <destination> confirm" : "Use loot copy <source> <destination> [overwrite]"
                );
            }
        } else if (var2.length == 4 && var2[3].equals("confirm")) {
            String s1 = var2[2];
            if (!var0.contains(s1)) {
                throw new IllegalArgumentException("Unknown pool: " + s1);
            } else if (var1.contains(s1)) {
                throw new IllegalArgumentException("Close the editor for " + s1 + " before changing it");
            } else {
                return new RewardLoot.PoolChange(null, s1, true);
            }
        } else {
            throw new IllegalArgumentException("Use loot " + s + " <pool> confirm");
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        try {
            if (this.core.isRunning()) {
                var1.sendMessage("End match before editing loot.");
                return true;
            }

            if (var2.length < 2 || var2[1].equals("list")) {
                var1.sendMessage("Loot pools: " + this.pools());
                return true;
            }

            if (var2.length < 3) {
                throw new IllegalArgumentException("Use loot create/editor/preview/copy/replace/empty <pool>");
            }

            String s = var2[2];
            switch (var2[1]) {
                case "create":
                    if (validId(s) && !this.pools().contains(s)) {
                        this.save(s, List.of());
                        var1.sendMessage("Pool created: " + s);
                        break;
                    }

                    throw new IllegalArgumentException("Invalid or duplicate pool");
                case "copy":
                case "replace":
                case "empty":
                case "clear":
                    RewardLoot.PoolChange rewardloot$poolchange = planPoolChange(this.pools(), this.editing, var2);
                    List list1 = rewardloot$poolchange.source() == null ? List.of() : this.entries(rewardloot$poolchange.source());
                    this.save(rewardloot$poolchange.destination(), list1);
                    if (rewardloot$poolchange.source() == null) {
                        var1.sendMessage("Pool emptied: " + rewardloot$poolchange.destination() + ". Assignments preserved.");
                    } else {
                        var1.sendMessage(
                            "Pool "
                                + (rewardloot$poolchange.replacing() ? "replaced: " : "copied: ")
                                + rewardloot$poolchange.source()
                                + " -> "
                                + rewardloot$poolchange.destination()
                                + " ("
                                + list1.size()
                                + " entries). Assignments preserved."
                        );
                    }

                    if (list1.isEmpty()) {
                        var1.sendMessage("An empty pool assigned to an active reward chest must be refilled before starting a match.");
                    }
                    break;
                case "editor":
                case "preview":
                    if (var1 instanceof Player player && this.pools().contains(s)) {
                        boolean flag = var2[1].equals("preview");
                        List list = this.entries(s);
                        if (!flag && !this.editing.add(s)) {
                            throw new IllegalArgumentException("Pool is already being edited");
                        }

                        this.open(player, new RewardLoot.Menu(player.getUniqueId(), s, list, -1, flag, flag));
                        break;
                    }

                    throw new IllegalArgumentException("Run in game with an existing pool");
                default:
                    throw new IllegalArgumentException("Use loot create/editor/preview/copy/replace/empty/list");
            }
        } catch (RuntimeException runtimeexception) {
            var1.sendMessage("Loot: " + runtimeexception.getMessage());
        }

        return true;
    }

    boolean objectiveCommand(CommandSender var1, String[] var2) {
        try {
            String s = var2[1];
            if (var2.length < 4) {
                throw new IllegalArgumentException("Use loot wand/listchests/preview/clear/effectduration");
            }

            var list = this.caches(s);
            switch (var2[3]) {
                case "wand":
                    if (var1 instanceof Player player && var2.length == 5 && this.pools().contains(var2[4])) {
                        if (s.equals(this.core.getConfig().getString("match.final-objective"))) {
                            throw new IllegalArgumentException("Final boss ends the match immediately; reward caches are for subobjectives");
                        }

                        ItemStack itemstack = icon(Material.STICK, "§6Reward wand: " + s, "Pool: " + var2[4], "Left-click assign; right-click unregister");
                        ItemMeta itemmeta = itemstack.getItemMeta();
                        itemmeta.getPersistentDataContainer().set(this.wandKey, PersistentDataType.STRING, s + ":" + var2[4]);
                        itemstack.setItemMeta(itemmeta);
                        if (!player.getInventory().addItem(itemstack).isEmpty()) {
                            throw new IllegalArgumentException("Free an inventory slot");
                        }

                        var1.sendMessage("Click empty chests to assign; both halves count as one cache.");
                        break;
                    }

                    throw new IllegalArgumentException("Select an existing loot pool");
                case "listchests":
                    var1.sendMessage("Reward caches: " + list.size());

                    for (RewardLoot.Cache rewardloot$cache2 : list) {
                        var1.sendMessage(coords(rewardloot$cache2.anchor) + " | " + rewardloot$cache2.pool);
                    }
                    break;
                case "preview":
                    for (RewardLoot.Cache rewardloot$cache1 : list) {
                        this.highlight(rewardloot$cache1.anchor.clone().add(0.5, 1.1, 0.5), 5);
                    }

                    var1.sendMessage("Highlighting " + list.size() + " registered caches for 5 seconds.");
                    break;
                case "clear":
                    if (var2.length == 5 && var2[4].equals("confirm")) {
                        for (RewardLoot.Cache rewardloot$cache : list) {
                            this.empty(rewardloot$cache);
                        }

                        this.saveCaches(s, List.of());
                        var1.sendMessage("All reward caches cleared and unregistered.");
                        break;
                    }

                    throw new IllegalArgumentException("Use loot clear confirm");
                case "effectduration":
                    if (var2.length != 5) {
                        throw new IllegalArgumentException("Use effectduration 1-120");
                    }

                    int i = Integer.parseInt(var2[4]);
                    if (i >= 1 && i <= 120) {
                        this.core.getConfig().set("objectives." + s + ".reward-effect-seconds", i);
                        this.core.saveConfig();
                        var1.sendMessage("Effect duration saved.");
                        break;
                    }

                    throw new IllegalArgumentException("Duration 1-120 seconds");
                default:
                    throw new IllegalArgumentException("Use loot wand/listchests/preview/clear/effectduration");
            }
        } catch (RuntimeException runtimeexception) {
            var1.sendMessage("Loot: " + runtimeexception.getMessage());
        }

        return true;
    }

    private static int rewardSparks(int var0) {
        return 10 + (18 - Math.min(var0, 18));
    }

    record Cache(String objective, String pool, Location anchor, List<Location> blocks) {
    }

    record Entry(ItemStack item, int chance, int min, int max) {
    }

    private static final class Menu {
        final UUID owner;
        final String pool;
        final List<RewardLoot.Entry> entries;
        final int selected;
        final boolean preview;
        final boolean standalone;

        Menu(UUID var1, String var2, List<RewardLoot.Entry> var3, int var4, boolean var5, boolean var6) {
            this.owner = var1;
            this.pool = var2;
            this.entries = var3;
            this.selected = var4;
            this.preview = var5;
            this.standalone = var6;
        }
    }

    private static final class MenuHolder implements InventoryHolder {
        Inventory inventory;

        @Override
        public Inventory getInventory() {
            return this.inventory;
        }
    }

    record PoolChange(String source, String destination, boolean replacing) {
    }
}
