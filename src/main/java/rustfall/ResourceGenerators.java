package rustfall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.boss.BossBar;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

final class ResourceGenerators implements Listener {
    static final List<String> IDS = List.of("ingots", "mobs");
    static final int BOOST_DELAY = 600;
    static final int STACK_LIMIT = 4;
    private final RustfallCore core;
    private final NamespacedKey marker;
    private final Map<String, ResourceGenerators.Pile> active = new LinkedHashMap<>();
    private final GeneratorLabels labels;
    private final PolygonZones zones;
    private static final List<String> ZONE_ACTIONS = List.of(
        "wand",
        "addpoint",
        "undo",
        "previewzone",
        "savezone",
        "miny",
        "maxy",
        "clearzone",
        "addsection",
        "sections",
        "removesection",
        "replacesection",
        "previewall",
        "pos1",
        "pos2"
    );
    private final Map<String, CollectorSession> sessions = new LinkedHashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<UUID, BossBar> collectionBars = new HashMap<>();
    private int previewTicks;
    private final Set<ResourceGenerators.Ticket> ownedTickets = new HashSet<>();
    private String token;
    private long tick;

    ResourceGenerators(RustfallCore var1) {
        this.core = var1;
        this.marker = new NamespacedKey(var1, "resource_generator");
        this.labels = new GeneratorLabels(var1, this.marker);
        this.zones = new PolygonZones(var1, "generators", "collector_wand");
        initialize(var1.getConfig());
        var1.saveConfig();

        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (this.tagged(entity)) {
                    entity.remove();
                }
            }
        }

        Bukkit.getPluginManager().registerEvents(this, var1);
        Bukkit.getScheduler().runTaskTimer(var1, this::tick, 1L, 1L);
    }

    static boolean previewEnabled(ConfigurationSection var0) {
        return var0.getBoolean("generators.preview-labels", true);
    }

    static boolean shouldPreview(boolean var0, boolean var1) {
        return !var0 && var1;
    }

    static String base(String var0) {
        return "generators." + var0;
    }

    static String name(String var0) {
        return var0.equals("ingots") ? "Ingot Generator" : "Mob Drop Generator";
    }

    static List<ResourceGenerators.Rate> defaults(String var0) {
        return var0.equals("ingots")
            ? List.of(
                new ResourceGenerators.Rate(Material.IRON_INGOT, 1, 12),
                new ResourceGenerators.Rate(Material.GOLD_INGOT, 1, 6),
                new ResourceGenerators.Rate(Material.EMERALD, 1, 60)
            )
            : List.of(
                new ResourceGenerators.Rate(Material.ROTTEN_FLESH, 1, 5),
                new ResourceGenerators.Rate(Material.BONE, 1, 8),
                new ResourceGenerators.Rate(Material.STRING, 1, 10),
                new ResourceGenerators.Rate(Material.GUNPOWDER, 1, 15),
                new ResourceGenerators.Rate(Material.SPIDER_EYE, 1, 20),
                new ResourceGenerators.Rate(Material.ENDER_PEARL, 1, 45)
            );
    }

    static void initialize(ConfigurationSection var0) {
        for (String s : IDS) {
            String s1 = base(s);
            if (!var0.getBoolean(s1 + ".initialized")) {
                for (ResourceGenerators.Rate resourcegenerators$rate : defaults(s)) {
                    setRate(var0, s, resourcegenerators$rate);
                }

                var0.set(s1 + ".initialized", true);
            }
        }

        if (var0.getInt("generators.rate-revision", 0) < 1) {
            setRate(var0, "ingots", new ResourceGenerators.Rate(Material.IRON_INGOT, 1, 12));
            setRate(var0, "ingots", new ResourceGenerators.Rate(Material.GOLD_INGOT, 1, 6));
            setRate(var0, "ingots", new ResourceGenerators.Rate(Material.EMERALD, 1, 60));
            setRate(var0, "mobs", new ResourceGenerators.Rate(Material.GUNPOWDER, 1, 15));
            var0.set(base("mobs") + ".rates.ender_eye", null);
            var0.set("generators.rate-revision", 1);
        }
    }

    static void setRate(ConfigurationSection var0, String var1, ResourceGenerators.Rate var2) {
        String s = base(var1) + ".rates." + var2.material().name().toLowerCase(Locale.ROOT);
        var0.set(s + ".amount", var2.amount());
        var0.set(s + ".seconds", var2.seconds());
    }

    static List<ResourceGenerators.Rate> rates(ConfigurationSection var0, String var1) {
        ConfigurationSection configurationsection = var0.getConfigurationSection(base(var1) + ".rates");
        if (configurationsection == null) {
            return List.of();
        }

        ArrayList arraylist = new ArrayList();

        for (String s : configurationsection.getKeys(false)) {
            Material material = Material.matchMaterial(s);
            arraylist.add(new ResourceGenerators.Rate(material, configurationsection.getInt(s + ".amount"), configurationsection.getInt(s + ".seconds")));
        }

        return arraylist;
    }

    static void removeObjective(ConfigurationSection var0, String var1) {
        for (String s : IDS) {
            if (var1.equals(var0.getString(base(s) + ".boost"))) {
                var0.set(base(s) + ".boost", null);
            }
        }
    }

    String validate() {
        for (String s : IDS) {
            String s1 = base(s);
            if (this.core.getConfig().contains(s1 + ".position.world")) {
                Location location = this.core.point(s1 + ".position");
                if (location == null) {
                    return name(s) + ": world unavailable";
                }

                if (!this.zones.has(s) || this.zones.valid(s) && this.zones.inWorld(s, location.getWorld())) {
                    Location location1 = this.core.point(s1 + ".pos1");
                    Location location2 = this.core.point(s1 + ".pos2");
                    if (this.zones.has(s)
                        || !this.core.getConfig().contains(s1 + ".pos1") && !this.core.getConfig().contains(s1 + ".pos2")
                        || location1 != null
                            && location2 != null
                            && location.getWorld().equals(location1.getWorld())
                            && location.getWorld().equals(location2.getWorld())) {
                        if (location.getBlockY() >= location.getWorld().getMinHeight() && location.getBlockY() + 3 < location.getWorld().getMaxHeight()) {
                            try {
                                var list = rates(this.core.getConfig(), s);
                                if (list.isEmpty()) {
                                    return name(s) + ": no resource rates";
                                }

                                if (list.stream().anyMatch(var0 -> var0.material().isLegacy() || !var0.material().isItem())) {
                                    return name(s) + ": non-item material in rates";
                                }
                                continue;
                            } catch (IllegalArgumentException illegalargumentexception) {
                                return name(s) + ": invalid rate";
                            }
                        }

                        return name(s) + ": invalid height";
                    }

                    return name(s) + ": set both collector corners in the generator world";
                }

                return name(s) + ": invalid collector polygon or wrong world";
            }
        }

        return null;
    }

    void start() {
        this.clear();
        this.token = UUID.randomUUID().toString();

        for (String s : IDS) {
            Location location = this.core.point(base(s) + ".position");
            if (location != null) {
                ResourceGenerators.Pile resourcegenerators$pile = new ResourceGenerators.Pile(
                    s, this.core.getConfig().getString(base(s) + ".boost", ""), location, rates(this.core.getConfig(), s)
                );
                resourcegenerators$pile.polygon = this.zones.has(s);
                resourcegenerators$pile.corner1 = this.core.point(base(s) + ".pos1");
                resourcegenerators$pile.corner2 = this.core.point(base(s) + ".pos2");
                this.active.put(s, resourcegenerators$pile);
                int i = location.getBlockX() >> 4;
                int j = location.getBlockZ() >> 4;
                World world = location.getWorld();
                if (EnemyChunkTickets.retain(world, i, j, this.core, this)) {
                    this.ownedTickets.add(new ResourceGenerators.Ticket(world, i, j));
                }
            }
        }

        this.refreshLabels();
    }

    void completed(String var1) {
        for (ResourceGenerators.Pile resourcegenerators$pile : this.active.values()) {
            if (resourcegenerators$pile.boost.equals(var1)) {
                resourcegenerators$pile.clock.schedule(this.tick);
            }
        }
    }

    private boolean tagged(Entity var1) {
        return var1.getPersistentDataContainer().has(this.marker, PersistentDataType.STRING);
    }

    private boolean ours(Entity var1) {
        return this.token != null && this.token.equals(var1.getPersistentDataContainer().get(this.marker, PersistentDataType.STRING));
    }

    private void tag(Entity var1) {
        var1.getPersistentDataContainer().set(this.marker, PersistentDataType.STRING, this.token);
        var1.setPersistent(false);
    }

    private Map<Material, Long> stock(ResourceGenerators.Pile var1) {
        LinkedHashMap linkedhashmap = new LinkedHashMap();
        CollectorSession collectorsession = this.sessions.get(var1.id);

        for (ResourceGenerators.Stock resourcegenerators$stock : var1.stocks) {
            linkedhashmap.put(
                resourcegenerators$stock.rate.material(),
                resourcegenerators$stock.reserve
                    + (collectorsession == null ? 0L : collectorsession.remaining.getOrDefault(resourcegenerators$stock.rate.material(), 0L))
            );
        }

        return linkedhashmap;
    }

    private CollectorSession teamSession(String var1) {
        for (CollectorSession collectorsession : this.sessions.values()) {
            if (collectorsession.team.equals(var1)) {
                return collectorsession;
            }
        }

        return null;
    }

    private boolean inside(ResourceGenerators.Pile var1, Player var2) {
        Location location = var2.getLocation();
        if (!location.getWorld().equals(var1.location.getWorld())) {
            return false;
        }

        if (var1.polygon) {
            return this.zones.contains(var1.id, location);
        }

        Location location1 = var1.corner1;
        Location location2 = var1.corner2;
        return location1 != null && location2 != null
            ? this.core.inBox(var2, location1, location2)
            : Math.abs(location.getBlockX() - var1.location.getBlockX()) <= 1
                && Math.abs(location.getBlockZ() - var1.location.getBlockZ()) <= 1
                && location.getBlockY() >= var1.location.getBlockY()
                && location.getBlockY() <= var1.location.getBlockY() + 2;
    }

    private boolean eligible(Player var1) {
        return !var1.isDead() && var1.getGameMode() == GameMode.SURVIVAL && List.of("red", "blue").contains(this.core.matchSide(var1));
    }

    private void notifyTeam(String var1, String var2) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (this.core.matchSide(player).equals(var1)) {
                player.sendMessage("§6[Rustfall] §f" + var2);
            }
        }
    }

    private List<Player> present(ResourceGenerators.Pile var1, String var2, List<Player> var3) {
        return var3.stream().filter(var3x -> this.core.matchSide(var3x).equals(var2) && this.inside(var1, var3x)).toList();
    }

    private void begin(ResourceGenerators.Pile var1, String var2, UUID var3) {
        LinkedHashMap linkedhashmap = new LinkedHashMap();

        for (ResourceGenerators.Stock resourcegenerators$stock : var1.stocks) {
            if (resourcegenerators$stock.reserve > 0L) {
                linkedhashmap.put(resourcegenerators$stock.rate.material(), resourcegenerators$stock.reserve);
            }
        }

        if (!linkedhashmap.isEmpty()) {
            CollectorSession collectorsession = new CollectorSession(var2, var1.id, linkedhashmap);

            for (ResourceGenerators.Stock resourcegenerators$stock1 : var1.stocks) {
                resourcegenerators$stock1.reserve = 0L;
            }

            collectorsession.collector = var3;
            this.sessions.put(var1.id, collectorsession);
            this.notifyTeam(
                var2,
                "Collecting "
                    + name(var1.id)
                    + " — "
                    + CollectorSession.seconds(collectorsession.totalTicks)
                    + "s. Stay until the halfway checkpoint for the first payout."
            );
        }
    }

    private void payout(CollectorSession var1, List<Player> var2, boolean var3) {
        var2 = new ArrayList(var2);
        var2.sort(Comparator.comparing(var1x -> !var1x.getUniqueId().equals(var1.collector)));
        long i = 0L;

        for (Entry entry : var1.remaining.entrySet()) {
            Material material = (Material)entry.getKey();
            long j = var1.requested(material, var3);
            long k = 0L;

            for (Player player : var2) {
                while (k < j) {
                    int l = (int)Math.min(material.getMaxStackSize(), j - k);
                    var hashmap = player.getInventory().addItem(new ItemStack(material, l));
                    int i1 = hashmap.values().stream().mapToInt(ItemStack::getAmount).sum();
                    k += l - i1;
                    if (i1 > 0) {
                        break;
                    }
                }

                if (k >= j) {
                    break;
                }
            }

            var1.paid(material, k);
            i += k;
        }

        this.notifyTeam(
            var1.team,
            (var3 ? "Halfway checkpoint: " : "Collection complete: ")
                + i
                + " items received."
                + (var3 ? " Other generator locked. Return within 15s if you leave." : "")
        );
    }

    private void endSession(ResourceGenerators.Pile var1, CollectorSession var2) {
        for (ResourceGenerators.Stock resourcegenerators$stock : var1.stocks) {
            resourcegenerators$stock.reserve = resourcegenerators$stock.reserve + var2.remaining.getOrDefault(resourcegenerators$stock.rate.material(), 0L);
        }

        this.sessions.remove(var1.id);
        if (var2.committed) {
            this.cooldowns.put(var2.team, CollectorSession.cooldownEnd(true, this.tick));
            this.notifyTeam(var2.team, "Both generators locked for 180 seconds. Uncollected stock remains at the generator.");
        } else {
            this.notifyTeam(var2.team, "Collection cancelled before halfway; no loot or cooldown.");
        }
    }

    private void collect() {
        for (String s : List.of("red", "blue")) {
            Long olong = this.cooldowns.get(s);
            if (olong != null && !CollectorSession.locked(olong, this.tick)) {
                this.cooldowns.remove(s);
                this.notifyTeam(s, "Generators available again.");
            }
        }

        List list1 = Bukkit.getOnlinePlayers()
            .stream()
            .map(var0 -> (Player)var0)
            .filter(this::eligible)
            .sorted(Comparator.comparing(OfflinePlayer::getUniqueId))
            .toList();

        for (ResourceGenerators.Pile resourcegenerators$pile : this.active.values()) {
            CollectorSession collectorsession = this.sessions.get(resourcegenerators$pile.id);
            if (collectorsession != null) {
                List list = this.present(resourcegenerators$pile, collectorsession.team, list1);
                switch (collectorsession.advance(!list.isEmpty(), this.tick)) {
                    case HALF:
                        this.payout(collectorsession, list, true);
                        break;
                    case FULL:
                        this.payout(collectorsession, list, false);
                        this.endSession(resourcegenerators$pile, collectorsession);
                        break;
                    case EXPIRE:
                        this.endSession(resourcegenerators$pile, collectorsession);
                    case WAIT:
                }
            }
        }

        label78:
        for (ResourceGenerators.Pile resourcegenerators$pile1 : this.active.values()) {
            if (!this.sessions.containsKey(resourcegenerators$pile1.id) && !resourcegenerators$pile1.stocks.stream().noneMatch(var0 -> var0.reserve > 0L)) {
                Iterator iterator = list1.iterator();

                String s1;
                Player player;
                while (true) {
                    if (!iterator.hasNext()) {
                        continue label78;
                    }

                    player = (Player)iterator.next();
                    if (this.inside(resourcegenerators$pile1, player)) {
                        s1 = this.core.matchSide(player);
                        if (!CollectorSession.locked(this.cooldowns.getOrDefault(s1, 0L), this.tick)) {
                            CollectorSession collectorsession1 = this.teamSession(s1);
                            if (collectorsession1 == null) {
                                break;
                            }

                            if (CollectorSession.canSwitch(
                                collectorsession1.committed, !this.present(this.active.get(collectorsession1.generator), s1, list1).isEmpty()
                            )) {
                                this.endSession(this.active.get(collectorsession1.generator), collectorsession1);
                                break;
                            }
                        }
                    }
                }

                this.begin(resourcegenerators$pile1, s1, player.getUniqueId());
            }
        }

        if (this.tick % 4L == 0L) {
            this.updateBars(list1);
        }
    }

    private void updateBars(List<Player> var1) {
        HashSet hashset = new HashSet();

        for (ResourceGenerators.Pile resourcegenerators$pile : this.active.values()) {
            CollectorSession collectorsession = this.sessions.get(resourcegenerators$pile.id);
            if (collectorsession != null) {
                for (Player player : this.present(resourcegenerators$pile, collectorsession.team, var1)) {
                    UUID uuid = player.getUniqueId();
                    hashset.add(uuid);
                    PickupHud.show(player, collectorsession);
                }
            }
        }

        PickupHud.retain(hashset);
    }

    private Component labelStatus(Player var1, String var2) {
        if (!this.core.isRunning()) {
            return Component.empty();
        }

        String s = this.core.matchSide(var1);
        CollectorSession collectorsession = this.sessions.get(var2);
        CollectorSession collectorsession1 = this.teamSession(s);
        Component object = Component.empty();
        if (collectorsession != null) {
            NamedTextColor namedtextcolor = collectorsession.team.equals("red") ? NamedTextColor.RED : NamedTextColor.BLUE;
            object = ((TextComponent)Component.text(
                        this.core.teamName(collectorsession.team) + (collectorsession.absentSince < 0L ? " collecting" : " paused"), namedtextcolor
                    )
                    .append(Component.newline()))
                .append(
                    Component.text(
                        CollectorSession.bar(collectorsession.fraction()) + " " + Math.round(collectorsession.fraction() * 100.0) + "%", NamedTextColor.YELLOW
                    )
                );
            if (collectorsession.committed) {
                object = object.append(Component.newline()).append(Component.text("Halfway reached", NamedTextColor.GREEN));
            }

            if (collectorsession.absentSince >= 0L) {
                object = object.append(Component.newline())
                    .append(Component.text("Return: " + CollectorSession.seconds(collectorsession.graceLeft(this.tick)) + "s", NamedTextColor.GOLD));
            }
        }

        if (!s.isEmpty()) {
            long i = this.cooldowns.getOrDefault(s, 0L) - this.tick;
            String s1 = null;
            NamedTextColor namedtextcolor1 = NamedTextColor.RED;
            if (i > 0L) {
                s1 = "Team cooldown: " + CollectorSession.seconds(i) + "s";
            } else if (collectorsession1 != null && !collectorsession1.generator.equals(var2) && collectorsession1.committed) {
                s1 = "Team locked — collecting elsewhere";
            } else if (collectorsession != null && !collectorsession.team.equals(s)) {
                s1 = "Other team collecting";
            } else if (collectorsession == null) {
                ResourceGenerators.Pile resourcegenerators$pile = this.active.get(var2);
                boolean flag = resourcegenerators$pile == null || resourcegenerators$pile.stocks.stream().noneMatch(var0 -> var0.reserve > 0L);
                s1 = flag ? "Accumulating — empty" : (collectorsession1 != null ? "Available if your team switches" : "Available to collect");
                namedtextcolor1 = flag ? NamedTextColor.GRAY : NamedTextColor.GREEN;
            }

            if (s1 != null) {
                if (collectorsession != null) {
                    object = object.append(Component.newline());
                }

                object = object.append(Component.text(s1, namedtextcolor1));
            }
        }

        return (Component)object;
    }

    private void refreshLabels() {
        ArrayList arraylist = new ArrayList();
        boolean flag = this.core.isRunning();
        if (flag) {
            for (ResourceGenerators.Pile resourcegenerators$pile : this.active.values()) {
                arraylist.add(
                    new GeneratorLabels.View(
                        resourcegenerators$pile.id,
                        resourcegenerators$pile.location,
                        GeneratorLabels.read(this.core.getConfig(), resourcegenerators$pile.id),
                        resourcegenerators$pile.clock.multiplier,
                        this.stock(resourcegenerators$pile)
                    )
                );
            }
        } else if (shouldPreview(flag, previewEnabled(this.core.getConfig()))) {
            for (String s : IDS) {
                Location location = this.core.point(base(s) + ".position");
                if (location != null) {
                    LinkedHashMap linkedhashmap = new LinkedHashMap();

                    try {
                        for (ResourceGenerators.Rate resourcegenerators$rate : rates(this.core.getConfig(), s)) {
                            linkedhashmap.put(resourcegenerators$rate.material(), 0L);
                        }
                    } catch (IllegalArgumentException illegalargumentexception) {
                    }

                    arraylist.add(new GeneratorLabels.View(s, location, GeneratorLabels.read(this.core.getConfig(), s), 1, linkedhashmap));
                }
            }
        }

        this.labels.refresh(arraylist, this::labelStatus);
    }

    private void tick() {
        if (!this.core.isRunning()) {
            if (++this.previewTicks >= 4) {
                this.previewTicks = 0;
                this.refreshLabels();
            }
        } else if (this.token != null) {
            this.tick++;
            boolean flag = false;

            for (ResourceGenerators.Pile resourcegenerators$pile : this.active.values()) {
                if (resourcegenerators$pile.clock.advance(this.tick)) {
                    flag = true;
                    String s = GeneratorLabels.read(this.core.getConfig(), resourcegenerators$pile.id).name();
                    String s1 = s + " production doubled (2x)!";

                    for (Player player : Bukkit.getOnlinePlayers()) {
                        player.sendMessage("§6[Rustfall] §a" + s1);
                    }

                    this.core.generatorAnnouncement("§a2× Output", "§f" + s);
                }

                for (ResourceGenerators.Stock resourcegenerators$stock : resourcegenerators$pile.stocks) {
                    resourcegenerators$stock.produce(resourcegenerators$pile.clock.multiplier);
                }
            }

            this.collect();
            if (this.tick % 10L == 0L) {
                for (ResourceGenerators.Pile resourcegenerators$pile1 : this.active.values()) {
                    for (ResourceGenerators.Stock resourcegenerators$stock1 : resourcegenerators$pile1.stocks) {
                        this.publish(resourcegenerators$pile1, resourcegenerators$stock1);
                    }
                }
            }

            if (flag || this.tick % 4L == 0L) {
                this.refreshLabels();
            }
        }
    }

    private void publish(ResourceGenerators.Pile var1, ResourceGenerators.Stock var2) {
        var list = var1.visible.computeIfAbsent(var2.rate.material(), var0 -> new ArrayList<>());
        list.removeIf(var0 -> !var0.isValid() || var0.isDead());
        CollectorSession collectorsession = this.sessions.get(var1.id);
        long i = var2.reserve + (collectorsession == null ? 0L : collectorsession.remaining.getOrDefault(var2.rate.material(), 0L));
        int j = var2.rate.material().getMaxStackSize();
        int k = (int)Math.min(4L, (i + j - 1L) / j);

        while (list.size() > k) {
            ((Item)list.remove(list.size() - 1)).remove();
        }

        Location location = var1.location.clone().add(0.0, 0.15, 0.0);

        for (int l = 0; l < k; l++) {
            int i1 = (int)Math.min(j, i - (long)l * j);
            if (l < list.size()) {
                Item item = (Item)list.get(l);
                if (!item.getWorld().equals(location.getWorld()) || item.getLocation().distanceSquared(location) > 0.16) {
                    item.teleport(location);
                    item.setVelocity(new Vector());
                }

                if (item.getItemStack().getAmount() != i1) {
                    item.setItemStack(new ItemStack(var2.rate.material(), i1));
                }
            } else {
                Item item1 = var1.location.getWorld().dropItem(location, new ItemStack(var2.rate.material(), i1), var1x -> {
                    this.tag(var1x);
                    var1x.setVelocity(new Vector());
                    var1x.setGravity(false);
                    var1x.setUnlimitedLifetime(true);
                    var1x.setInvulnerable(true);
                    var1x.setPickupDelay(32767);
                });
                if (!item1.isValid()) {
                    break;
                }

                list.add(item1);
            }
        }
    }

    void clear() {
        PickupHud.clear();
        this.labels.clear();
        this.zones.invalidate();
        this.sessions.clear();
        this.cooldowns.clear();
        this.collectionBars.values().forEach(BossBar::removeAll);
        this.collectionBars.clear();
        this.previewTicks = 0;

        for (ResourceGenerators.Pile resourcegenerators$pile : this.active.values()) {
            for (List<Item> list : resourcegenerators$pile.visible.values()) {
                for (Item item : list) {
                    item.remove();
                }
            }
        }

        this.active.clear();

        for (ResourceGenerators.Ticket resourcegenerators$ticket : this.ownedTickets) {
            EnemyChunkTickets.release(resourcegenerators$ticket.world(), resourcegenerators$ticket.x(), resourcegenerators$ticket.z(), this.core, this);
        }

        this.ownedTickets.clear();
        this.token = null;
        this.tick = 0L;
    }

    @EventHandler(ignoreCancelled = true)
    public void merge(ItemMergeEvent var1) {
        if (this.tagged(var1.getEntity()) || this.tagged(var1.getTarget())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent var1) {
        if (this.tagged(var1.getItem())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void hopper(InventoryPickupItemEvent var1) {
        if (this.tagged(var1.getItem())) {
            var1.setCancelled(true);
        }
    }

    @EventHandler
    public void loaded(EntitiesLoadEvent var1) {
        for (Entity entity : var1.getEntities()) {
            if (this.tagged(entity) && !this.ours(entity) && !this.labels.owns(entity)) {
                entity.remove();
            }
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        if (var2.length >= 2 && !var2[1].equals("help")) {
            if (var2[1].equals("list")) {
                for (String s3 : List.of("red", "blue")) {
                    CollectorSession collectorsession = this.teamSession(s3);
                    var1.sendMessage(
                        s3
                            + ": "
                            + (
                                collectorsession != null
                                    ? collectorsession.generator + " " + Math.round(collectorsession.fraction() * 100.0) + "%"
                                    : CollectorSession.seconds(this.cooldowns.getOrDefault(s3, 0L) - this.tick) + "s cooldown"
                            )
                    );
                }

                var1.sendMessage("Preparation label preview: " + (previewEnabled(this.core.getConfig()) ? "on" : "off"));

                for (String s4 : IDS) {
                    String s5 = base(s4);
                    ResourceGenerators.Pile resourcegenerators$pile = this.active.get(s4);
                    Location location3 = this.core.point(s5 + ".position");
                    var1.sendMessage(
                        "  Collector area: "
                            + (this.zones.has(s4) ? "polygon" : (this.core.getConfig().contains(s5 + ".pos1") ? "cuboid" : "default 3x3, 3 blocks high"))
                    );
                    var1.sendMessage(
                        name(s4)
                            + ": "
                            + (
                                location3 == null
                                    ? "not placed"
                                    : location3.getWorld().getName() + " " + location3.getBlockX() + "," + location3.getBlockY() + "," + location3.getBlockZ()
                            )
                            + " | boost="
                            + this.core.getConfig().getString(s5 + ".boost", "none")
                            + " | "
                            + (
                                resourcegenerators$pile == null
                                    ? "inactive"
                                    : resourcegenerators$pile.clock.multiplier + "x" + (resourcegenerators$pile.clock.due >= 0L ? " (boost pending)" : "")
                            )
                    );
                    GeneratorLabels.Style generatorlabels$style = GeneratorLabels.read(this.core.getConfig(), s4);
                    var1.sendMessage(
                        "  Label: "
                            + generatorlabels$style.name()
                            + " | "
                            + generatorlabels$style.mode()
                            + " | scale="
                            + generatorlabels$style.scale()
                            + " | height="
                            + generatorlabels$style.height()
                            + " | offset="
                            + generatorlabels$style.x()
                            + ","
                            + generatorlabels$style.z()
                            + " | range="
                            + generatorlabels$style.range()
                            + " | color="
                            + generatorlabels$style.color().asHexString()
                            + " | background="
                            + generatorlabels$style.background()
                            + " | shadow="
                            + generatorlabels$style.shadow()
                            + " | stock="
                            + generatorlabels$style.stock()
                            + " | columns="
                            + generatorlabels$style.columns()
                            + " | showdistance="
                            + generatorlabels$style.showDistance()
                    );

                    try {
                        Map map = resourcegenerators$pile == null ? Map.of() : this.stock(resourcegenerators$pile);

                        for (ResourceGenerators.Rate resourcegenerators$rate : rates(this.core.getConfig(), s4)) {
                            var1.sendMessage(
                                "  "
                                    + resourcegenerators$rate.material()
                                    + ": "
                                    + resourcegenerators$rate.amount()
                                    + " / "
                                    + resourcegenerators$rate.seconds()
                                    + "s"
                                    + (resourcegenerators$pile == null ? "" : " at 1x | available=" + map.getOrDefault(resourcegenerators$rate.material(), 0L))
                            );
                        }
                    } catch (IllegalArgumentException illegalargumentexception1) {
                        var1.sendMessage("Invalid rate configuration");
                    }
                }

                return true;
            } else if (GeneratorLabels.ACTIONS.contains(var2[1])) {
                if (var2.length >= 3 && IDS.contains(var2[2])) {
                    try {
                        GeneratorLabels.edit(this.core.getConfig(), var2[2], var2);
                        this.core.saveConfig();
                        this.refreshLabels();
                        var1.sendMessage(name(var2[2]) + ": label " + var2[1] + " saved.");
                    } catch (IllegalArgumentException illegalargumentexception) {
                        var1.sendMessage("Invalid label setting: " + illegalargumentexception.getMessage());
                    }

                    return true;
                } else {
                    var1.sendMessage("Choose ingots or mobs.");
                    return true;
                }
            } else {
                if (this.core.isRunning()) {
                    var1.sendMessage("End the match before editing generators.");
                    return true;
                }

                if (var2[1].equals("preview")) {
                    if (var2.length <= 3 && (var2.length != 3 || List.of("on", "off").contains(var2[2]))) {
                        boolean flag = var2.length == 2 || var2[2].equals("on");
                        this.core.getConfig().set("generators.preview-labels", flag);
                        this.core.saveConfig();
                        this.refreshLabels();
                        var1.sendMessage("Preparation label preview " + (flag ? "enabled (no resources produced)." : "disabled."));
                        return true;
                    } else {
                        var1.sendMessage("/rustfall generator preview [on|off]");
                        return true;
                    }
                } else if (var2.length >= 3 && IDS.contains(var2[2])) {
                    String s = var2[2];
                    String s1 = base(s);

                    try {
                        switch (var2[1]) {
                            case "pos1":
                            case "pos2":
                                if (var2.length == 3 && var1 instanceof Player player1) {
                                    this.zones.remove(s);
                                    this.core.store(s1 + "." + var2[1], player1.getLocation());
                                    break;
                                }

                                throw new IllegalArgumentException();
                            case "wand":
                            case "addpoint":
                            case "undo":
                            case "previewzone":
                            case "savezone":
                            case "miny":
                            case "maxy":
                            case "clearzone":
                            case "addsection":
                            case "sections":
                            case "removesection":
                            case "replacesection":
                            case "previewall":
                                String[] astring = (String[])var2.clone();
                                astring[1] = s;
                                astring[2] = var2[1].equals("previewzone") ? "preview" : var2[1];
                                return this.zones.command(var1, astring);
                            case "place":
                                if (var2.length == 3 && var1 instanceof Player player) {
                                    Location location = player.getLocation();
                                    Location location1 = new Location(
                                        location.getWorld(), location.getBlockX() + 0.5, location.getY(), location.getBlockZ() + 0.5
                                    );
                                    String s2 = IDS.get(1 - IDS.indexOf(s));
                                    Location location2 = this.core.point(base(s2) + ".position");
                                    if (location2 != null && location1.getWorld().equals(location2.getWorld()) && location1.distanceSquared(location2) < 1.0) {
                                        var1.sendMessage("Choose a different block from the other generator.");
                                        return true;
                                    }

                                    this.core.store(s1 + ".position", location1);
                                    break;
                                }

                                var1.sendMessage("Stand on the desired collection block and run in-game.");
                                return true;
                            case "boost":
                                if (var2.length != 4) {
                                    throw new IllegalArgumentException();
                                }

                                if (!var2[3].equals("none") && !Objectives.configuredIds(this.core.getConfig()).contains(var2[3])) {
                                    var1.sendMessage("Unknown objective ID. Use /rustfall objective list.");
                                    return true;
                                }

                                if (var2[3].equals(this.core.getConfig().getString("match.final-objective"))) {
                                    var1.sendMessage("The final objective ends the match; choose a sub-objective.");
                                    return true;
                                }

                                this.core.getConfig().set(s1 + ".boost", var2[3].equals("none") ? null : var2[3]);
                                break;
                            case "rate":
                                if (var2.length != 6) {
                                    throw new IllegalArgumentException();
                                }

                                Material material1 = Material.matchMaterial(var2[3]);
                                if (material1 != null && !material1.isLegacy() && material1.isItem()) {
                                    setRate(
                                        this.core.getConfig(), s, new ResourceGenerators.Rate(material1, Integer.parseInt(var2[4]), Integer.parseInt(var2[5]))
                                    );
                                    break;
                                }

                                throw new IllegalArgumentException();
                            case "unrate":
                                if (var2.length != 4) {
                                    throw new IllegalArgumentException();
                                }

                                Material material = Material.matchMaterial(var2[3]);
                                if (material == null) {
                                    throw new IllegalArgumentException();
                                }

                                this.core.getConfig().set(s1 + ".rates." + material.name().toLowerCase(Locale.ROOT), null);
                                break;
                            case "remove":
                                if (var2.length == 4 && var2[3].equals("confirm")) {
                                    this.core.getConfig().set(s1 + ".position", null);
                                    break;
                                }

                                throw new IllegalArgumentException();
                            default:
                                throw new IllegalArgumentException();
                        }

                        this.core.saveConfig();
                        this.refreshLabels();
                        var1.sendMessage(name(s) + ": " + var2[1] + " saved.");
                    } catch (IllegalArgumentException illegalargumentexception2) {
                        var1.sendMessage("Invalid arguments. /rustfall generator help (amount 1–64, interval 1–3600 seconds)");
                    }

                    return true;
                } else {
                    var1.sendMessage("Use /rustfall generator help (types: ingots, mobs)");
                    return true;
                }
            }
        } else {
            var1.sendMessage(
                "/rustfall generator place <ingots|mobs> | boost <type> <objective|none> | rate <type> <item> <amount> <seconds> | unrate <type> <item> | remove <type> confirm | preview [on|off] | list"
            );
            var1.sendMessage(
                "Collector areas: wand/addpoint/savezone/miny/maxy/previewzone/pos1/pos2 <type>; sections/addsection/previewall/clearzone <type>. Team lock: 180s after completion or committed abandonment."
            );
            var1.sendMessage("Label styling: name <type> <text> | scale/height/distance <type> <number> | offset <type> <x> <z> | color <type> <name|#RRGGBB>");
            var1.sendMessage(
                "background/shadow/stock/showdistance <type> <on|off> | columns <type> <1–3> | mode <type> <dynamic|static|off> | resetstyle <type>"
            );
            return true;
        }
    }

    List<String> complete(String[] var1) {
        if (var1.length == 2) {
            ArrayList arraylist1 = new ArrayList<>(List.of("place", "boost", "rate", "unrate", "remove", "preview", "list", "help"));
            arraylist1.addAll(GeneratorLabels.ACTIONS);
            arraylist1.addAll(ZONE_ACTIONS);
            return arraylist1;
        } else if (var1.length == 3 && var1[1].equals("preview")) {
            return List.of("on", "off");
        } else if (var1.length == 3) {
            return IDS;
        } else if (var1.length == 4 && List.of("background", "shadow", "stock", "showdistance").contains(var1[1])) {
            return List.of("on", "off");
        } else if (var1.length == 4 && var1[1].equals("color")) {
            return GeneratorLabels.COLORS;
        } else if (var1.length == 4 && var1[1].equals("mode")) {
            return List.of("dynamic", "static", "off");
        } else if (var1.length == 4 && var1[1].equals("columns")) {
            return List.of("1", "2", "3");
        } else if (var1.length == 4 && var1[1].equals("boost")) {
            ArrayList arraylist = new ArrayList<>(Objectives.configuredIds(this.core.getConfig()));
            arraylist.add("none");
            return arraylist;
        } else if (var1.length == 4 && List.of("remove", "clearzone").contains(var1[1])) {
            return List.of("confirm");
        } else if (var1.length == 4 && var1[1].equals("rate")) {
            return Arrays.stream(Material.values())
                .filter(var0 -> !var0.isLegacy() && var0.isItem() && !var0.isAir())
                .map(var0 -> var0.name().toLowerCase(Locale.ROOT))
                .toList();
        } else if (var1.length == 4 && var1[1].equals("unrate") && IDS.contains(var1[2])) {
            ConfigurationSection configurationsection = this.core.getConfig().getConfigurationSection(base(var1[2]) + ".rates");
            return configurationsection == null ? List.of() : new ArrayList<>(configurationsection.getKeys(false));
        } else {
            return List.of();
        }
    }

    static final class Clock {
        int multiplier = 1;
        long due = -1L;

        void schedule(long var1) {
            if (this.due < 0L && this.multiplier == 1) {
                this.due = var1 + 600L;
            }
        }

        boolean advance(long var1) {
            if (this.due >= 0L && var1 >= this.due) {
                this.due = -1L;
                this.multiplier = 2;
                return true;
            } else {
                return false;
            }
        }
    }

    private static final class Pile {
        final String id;
        final String boost;
        final Location location;
        Location corner1;
        Location corner2;
        boolean polygon;
        final ResourceGenerators.Clock clock = new ResourceGenerators.Clock();
        final List<ResourceGenerators.Stock> stocks = new ArrayList<>();
        final Map<Material, List<Item>> visible = new EnumMap<>(Material.class);

        Pile(String var1, String var2, Location var3, List<ResourceGenerators.Rate> var4) {
            this.id = var1;
            this.boost = var2;
            this.location = var3;
            var4.forEach(var1x -> this.stocks.add(new ResourceGenerators.Stock(var1x)));
        }
    }

    record Rate(Material material, int amount, int seconds) {
        Rate(Material material, int amount, int seconds) {
            if (material != null
                && material != Material.AIR
                && material != Material.CAVE_AIR
                && material != Material.VOID_AIR
                && amount >= 1
                && amount <= 64
                && seconds >= 1
                && seconds <= 3600) {
                this.material = material;
                this.amount = amount;
                this.seconds = seconds;
            } else {
                throw new IllegalArgumentException("Invalid resource rate");
            }
        }
    }

    static final class Stock {
        final ResourceGenerators.Rate rate;
        long progress;
        long reserve;

        Stock(ResourceGenerators.Rate var1) {
            this.rate = var1;
        }

        void produce(int var1) {
            this.progress += var1;
            long i = 20L * this.rate.seconds();
            if (this.progress >= i) {
                this.reserve = this.reserve + this.progress / i * this.rate.amount();
                this.progress %= i;
            }
        }

        int take(int var1) {
            int i = (int)Math.min(var1, this.reserve);
            this.reserve -= i;
            return i;
        }

        long available(long var1) {
            return this.reserve + Math.max(0L, var1);
        }
    }

    private record Ticket(World world, int x, int z) {
    }
}
