package rustfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

final class PolygonZones implements Listener {
    private final RustfallCore core;
    private final NamespacedKey key;
    private final String namespace;
    private final Map<UUID, PolygonZones.Draft> drafts = new HashMap<>();
    private final Map<String, List<PolygonZones.Prepared>> geometry = new HashMap<>();
    private static final int MAX_SECTIONS = 64;

    void invalidate() {
        this.geometry.clear();
    }

    PolygonZones(RustfallCore var1) {
        this(var1, "objectives", "zone_wand");
    }

    PolygonZones(RustfallCore var1, String var2, String var3) {
        this.core = var1;
        this.namespace = var2;
        this.key = new NamespacedKey(var1, var3);
        Bukkit.getPluginManager().registerEvents(this, var1);
    }

    private String path(String var1) {
        return this.namespace + "." + var1 + ".polygon";
    }

    boolean has(String var1) {
        return this.core.getConfig().contains(this.path(var1));
    }

    void remove(String var1) {
        this.geometry.remove(var1);
        this.core.getConfig().set(this.path(var1), null);
        this.drafts.values().removeIf(var1x -> var1x.id.equals(var1));
    }

    private static List<Location> locations(Object var0) {
        ArrayList arraylist = new ArrayList();
        if (var0 instanceof List) {
            for (Object object : (List)var0) {
                if (object instanceof Location location) {
                    arraylist.add(location);
                }
            }
        }

        return arraylist;
    }

    private List<PolygonZones.Section> sections(String var1) {
        FileConfiguration fileconfiguration = this.core.getConfig();
        String s = this.path(var1);
        ArrayList arraylist = new ArrayList();
        if (fileconfiguration.contains(s + ".sections")) {
            for (Map map : fileconfiguration.getMapList(s + ".sections")) {
                Object object = map.get("miny");
                Object object1 = map.get("maxy");
                if (object instanceof Number number && object1 instanceof Number number1) {
                    arraylist.add(new PolygonZones.Section(locations(map.get("points")), number.intValue(), number1.intValue()));
                } else {
                    arraylist.add(new PolygonZones.Section(List.of(), 1, 0));
                }
            }
        } else if (fileconfiguration.contains(s + ".points")) {
            arraylist.add(
                new PolygonZones.Section(
                    locations(fileconfiguration.getList(s + ".points")), fileconfiguration.getInt(s + ".miny"), fileconfiguration.getInt(s + ".maxy")
                )
            );
        }

        return arraylist;
    }

    private void save(String var1, List<PolygonZones.Section> var2) {
        this.geometry.remove(var1);
        String s = this.path(var1);
        FileConfiguration fileconfiguration = this.core.getConfig();
        fileconfiguration.set(s, null);
        ArrayList arraylist = new ArrayList();

        for (PolygonZones.Section polygonzones$section : var2) {
            arraylist.add(Map.of("points", new ArrayList<>(polygonzones$section.points), "miny", polygonzones$section.min, "maxy", polygonzones$section.max));
        }

        fileconfiguration.set(s + ".sections", arraylist);
        this.core.saveConfig();
    }

    boolean inWorld(String var1, World var2) {
        return this.sections(var1).stream().allMatch(var1x -> !var1x.points.isEmpty() && Objects.equals(var1x.points.get(0).getWorld(), var2));
    }

    boolean valid(String var1) {
        var list = this.sections(var1);
        return !list.isEmpty()
            && list.size() <= 64
            && list.stream().allMatch(PolygonZones.Section::valid)
            && list.stream().allMatch(var1x -> Objects.equals(var1x.points.get(0).getWorld(), ((PolygonZones.Section)list.get(0)).points.get(0).getWorld()));
    }

    static boolean unionContains(List<PolygonZones.Section> var0, Location var1) {
        return var0.stream().anyMatch(var1x -> var1x.contains(var1));
    }

    static boolean simple(List<Location> var0) {
        if (var0.size() >= 3 && var0.size() <= 128) {
            World world = ((Location)var0.get(0)).getWorld();
            double d0 = 0.0;
            HashSet hashset = new HashSet();

            for (int i = 0; i < var0.size(); i++) {
                Location location = (Location)var0.get(i);
                Location location1 = (Location)var0.get((i + 1) % var0.size());
                if (!Objects.equals(world, location.getWorld()) || !hashset.add(location.getBlockX() + ":" + location.getBlockZ())) {
                    return false;
                }

                d0 += (double)location.getBlockX() * location1.getBlockZ() - (double)location1.getBlockX() * location.getBlockZ();
            }

            if (Math.abs(d0) < 1.0) {
                return false;
            }

            for (int j = 0; j < var0.size(); j++) {
                for (int k = j + 1; k < var0.size(); k++) {
                    if (k != j + 1
                        && (j != 0 || k != var0.size() - 1)
                        && intersects(
                            (Location)var0.get(j), (Location)var0.get((j + 1) % var0.size()), (Location)var0.get(k), (Location)var0.get((k + 1) % var0.size())
                        )) {
                        return false;
                    }
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static double cross(Location var0, Location var1, Location var2) {
        return (double)(var1.getBlockX() - var0.getBlockX()) * (var2.getBlockZ() - var0.getBlockZ())
            - (double)(var1.getBlockZ() - var0.getBlockZ()) * (var2.getBlockX() - var0.getBlockX());
    }

    private static boolean on(Location var0, Location var1, double var2, double var4) {
        double d0 = var0.getBlockX();
        double d1 = var0.getBlockZ();
        double d2 = var1.getBlockX();
        double d3 = var1.getBlockZ();
        return Math.abs((d2 - d0) * (var4 - d1) - (d3 - d1) * (var2 - d0)) < 1.0E-8
            && var2 >= Math.min(d0, d2)
            && var2 <= Math.max(d0, d2)
            && var4 >= Math.min(d1, d3)
            && var4 <= Math.max(d1, d3);
    }

    private static boolean intersects(Location var0, Location var1, Location var2, Location var3) {
        double d0 = cross(var0, var1, var2);
        double d1 = cross(var0, var1, var3);
        double d2 = cross(var2, var3, var0);
        double d3 = cross(var2, var3, var1);
        return d0 * d1 < 0.0 && d2 * d3 < 0.0
            || on(var0, var1, var2.getBlockX(), var2.getBlockZ())
            || on(var0, var1, var3.getBlockX(), var3.getBlockZ())
            || on(var2, var3, var0.getBlockX(), var0.getBlockZ())
            || on(var2, var3, var1.getBlockX(), var1.getBlockZ());
    }

    static boolean inside(List<Location> var0, double var1, double var3) {
        boolean flag = false;
        int i = 0;

        for (int j = var0.size() - 1; i < var0.size(); j = i++) {
            Location location = (Location)var0.get(i);
            Location location1 = (Location)var0.get(j);
            if (on(location, location1, var1, var3)) {
                return true;
            }

            double d0 = location.getBlockX();
            double d1 = location.getBlockZ();
            double d2 = location1.getBlockX();
            double d3 = location1.getBlockZ();
            if (d1 > var3 != d3 > var3 && var1 < (d2 - d0) * (var3 - d1) / (d3 - d1) + d0) {
                flag = !flag;
            }
        }

        return flag;
    }

    boolean contains(String var1, Location var2) {
        for (PolygonZones.Prepared polygonzones$prepared : this.geometry
            .computeIfAbsent(var1, var1x -> this.sections(var1x).stream().map(PolygonZones.Prepared::of).toList())) {
            if (polygonzones$prepared.contains(var2)) {
                return true;
            }
        }

        return false;
    }

    private PolygonZones.Draft draft(Player var1, String var2) {
        PolygonZones.Draft polygonzones$draft = this.drafts.get(var1.getUniqueId());
        if (polygonzones$draft == null || !polygonzones$draft.id.equals(var2)) {
            polygonzones$draft = new PolygonZones.Draft(var2, new ArrayList<>());
            this.drafts.put(var1.getUniqueId(), polygonzones$draft);
        }

        return polygonzones$draft;
    }

    private void add(Player var1, PolygonZones.Draft var2, Location var3) {
        if (var2.points.size() < 128 && (var2.points.isEmpty() || Objects.equals(var2.points.get(0).getWorld(), var3.getWorld()))) {
            var2.points.add(var3.toBlockLocation());
            var1.sendMessage("Corner " + var2.points.size() + " added at " + var3.getBlockX() + ", " + var3.getBlockY() + ", " + var3.getBlockZ());
            this.preview(var1, var2.points);
        } else {
            var1.sendMessage("Maximum 128 corners, same world only.");
        }
    }

    private void preview(Player var1, List<Location> var2) {
        if (!var2.isEmpty()) {
            List list = var2.stream().map(Location::clone).toList();

            for (byte b0 = 0; b0 < 60; b0 += 10) {
                Bukkit.getScheduler()
                    .runTaskLater(
                        this.core,
                        () -> {
                            for (int i = 0; i < list.size(); i++) {
                                Location location = ((Location)list.get(i)).clone().add(0.5, 1.0, 0.5);
                                Location location1 = ((Location)list.get((i + 1) % list.size())).clone().add(0.5, 1.0, 0.5);
                                if (var1.getWorld().equals(location.getWorld())) {
                                    int j = Math.min(24, Math.max(1, (int)Math.ceil(location.distance(location1))));

                                    for (int k = 0; k <= j; k++) {
                                        var1.spawnParticle(
                                            Particle.END_ROD,
                                            location.clone().add(location1.toVector().subtract(location.toVector()).multiply((double)k / j)),
                                            1,
                                            0.0,
                                            0.0,
                                            0.0,
                                            0.0
                                        );
                                    }
                                }
                            }
                        },
                        b0
                    );
            }
        }
    }

    private void previewSections(Player var1, List<PolygonZones.Section> var2) {
        Color[] acolor = new Color[]{Color.LIME, Color.AQUA, Color.ORANGE, Color.FUCHSIA, Color.YELLOW, Color.WHITE};
        ArrayList arraylist = new ArrayList();
        ArrayList arraylist1 = new ArrayList();
        int i = Math.max(1, Math.min(12, 1800 / Math.max(1, var2.stream().mapToInt(var0 -> var0.points.size() * 3).sum())));

        for (int j = 0; j < var2.size(); j++) {
            PolygonZones.Section polygonzones$section = (PolygonZones.Section)var2.get(j);
            DustOptions dustoptions = new DustOptions(acolor[j % acolor.length], 1.1F);

            for (int k = 0; k < polygonzones$section.points.size(); k++) {
                Location location = polygonzones$section.points.get(k);
                Location location1 = polygonzones$section.points.get((k + 1) % polygonzones$section.points.size());
                if (Objects.equals(location.getWorld(), var1.getWorld())) {
                    for (int l = 0; l <= i && arraylist.size() < 4000; l++) {
                        double d0 = (double)l / i;
                        double d1 = location.getBlockX() + 0.5 + (location1.getBlockX() - location.getBlockX()) * d0;
                        double d2 = location.getBlockZ() + 0.5 + (location1.getBlockZ() - location.getBlockZ()) * d0;

                        for (Location location2 : List.of(
                            new Location(location.getWorld(), d1, polygonzones$section.min, d2),
                            new Location(location.getWorld(), d1, polygonzones$section.max + 1, d2),
                            new Location(
                                location.getWorld(),
                                location.getBlockX() + 0.5,
                                polygonzones$section.min + (polygonzones$section.max + 1 - polygonzones$section.min) * d0,
                                location.getBlockZ() + 0.5
                            )
                        )) {
                            arraylist.add(location2);
                            arraylist1.add(dustoptions);
                        }
                    }
                }
            }
        }

        for (byte b0 = 0; b0 < 60; b0 += 15) {
            Bukkit.getScheduler()
                .runTaskLater(
                    this.core,
                    () -> {
                        if (var1.isOnline()) {
                            for (int i1 = 0; i1 < arraylist.size(); i1++) {
                                if (Objects.equals(var1.getWorld(), ((Location)arraylist.get(i1)).getWorld())
                                    && var1.getLocation().distanceSquared((Location)arraylist.get(i1)) < 16384.0) {
                                    var1.spawnParticle(Particle.DUST, (Location)arraylist.get(i1), 1, 0.0, 0.0, 0.0, 0.0, (DustOptions)arraylist1.get(i1));
                                }
                            }
                        }
                    },
                    b0
                );
        }
    }

    @EventHandler
    public void click(PlayerInteractEvent var1) {
        ItemStack itemstack = var1.getItem();
        if (itemstack != null && itemstack.hasItemMeta()) {
            String s = itemstack.getItemMeta().getPersistentDataContainer().get(this.key, PersistentDataType.STRING);
            if (s != null) {
                var1.setCancelled(true);
                Player player = var1.getPlayer();
                if (var1.getHand() == EquipmentSlot.HAND
                    && !this.core.isRunning()
                    && player.hasPermission("rustfall.admin")
                    && (this.namespace.equals("generators") ? ResourceGenerators.IDS.contains(s) : this.core.getConfig().contains("objectives." + s + ".name"))
                    )
                 {
                    PolygonZones.Draft polygonzones$draft = this.draft(player, s);
                    if (var1.getAction() == Action.LEFT_CLICK_BLOCK) {
                        Block block = var1.getClickedBlock();
                        if (block != null) {
                            this.add(player, polygonzones$draft, block.getLocation());
                        }
                    } else if (var1.getAction() == Action.RIGHT_CLICK_BLOCK || var1.getAction() == Action.RIGHT_CLICK_AIR) {
                        if (!polygonzones$draft.points.isEmpty()) {
                            polygonzones$draft.points.remove(polygonzones$draft.points.size() - 1);
                        }

                        player.sendMessage("Corners remaining: " + polygonzones$draft.points.size());
                        this.preview(player, polygonzones$draft.points);
                    }
                }
            }
        }
    }

    private static int index(String var0, int var1) {
        int i = Integer.parseInt(var0) - 1;
        if (i >= 0 && i < var1) {
            return i;
        } else {
            throw new IllegalArgumentException();
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        String s = var2[1];
        String s1 = var2[2];
        if (!Set.of(
                "wand",
                "addpoint",
                "undo",
                "preview",
                "savezone",
                "miny",
                "maxy",
                "clearzone",
                "addsection",
                "sections",
                "removesection",
                "replacesection",
                "previewall"
            )
            .contains(s1)) {
            return false;
        }

        try {
            var list = this.sections(s);
            switch (s1) {
                case "sections":
                    var1.sendMessage("Saved sections: " + list.size());

                    for (int i1 = 0; i1 < list.size(); i1++) {
                        PolygonZones.Section polygonzones$section1 = (PolygonZones.Section)list.get(i1);
                        var1.sendMessage(
                            "#"
                                + (i1 + 1)
                                + ": "
                                + polygonzones$section1.points.size()
                                + " corners, Y "
                                + polygonzones$section1.min
                                + " to "
                                + polygonzones$section1.max
                        );
                    }

                    return true;
                case "clearzone":
                    if (var2.length == 4 && var2[3].equals("confirm")) {
                        this.remove(s);
                        this.core.getConfig().set(this.namespace + "." + s + ".pos1", null);
                        this.core.getConfig().set(this.namespace + "." + s + ".pos2", null);
                        this.core.saveConfig();
                        var1.sendMessage("All zone sections and legacy corners removed.");
                        return true;
                    }

                    throw new IllegalArgumentException();
                case "removesection":
                    if (var2.length != 4) {
                        throw new IllegalArgumentException();
                    }

                    list.remove(index(var2[3], list.size()));
                    this.save(s, list);
                    var1.sendMessage("Section removed. Remaining: " + list.size());
                    return true;
                case "miny":
                case "maxy":
                    if (var2.length != 4 && var2.length != 5) {
                        throw new IllegalArgumentException();
                    }

                    int l = var2.length == 5 ? index(var2[3], list.size()) : index("1", list.size());
                    if (var2.length == 4 && list.size() != 1) {
                        throw new IllegalArgumentException();
                    }

                    int j1 = Integer.parseInt(var2[var2.length - 1]);
                    PolygonZones.Section polygonzones$section2 = (PolygonZones.Section)list.get(l);
                    World world = polygonzones$section2.points.get(0).getWorld();
                    if (j1 >= world.getMinHeight() && j1 < world.getMaxHeight()) {
                        PolygonZones.Section polygonzones$section3 = new PolygonZones.Section(
                            polygonzones$section2.points,
                            s1.equals("miny") ? j1 : polygonzones$section2.min,
                            s1.equals("maxy") ? j1 : polygonzones$section2.max
                        );
                        if (!polygonzones$section3.valid()) {
                            throw new IllegalArgumentException();
                        }

                        list.set(l, polygonzones$section3);
                        this.save(s, list);
                        var1.sendMessage("Section " + (l + 1) + " height saved: Y " + polygonzones$section3.min + " to " + polygonzones$section3.max);
                        return true;
                    }

                    throw new IllegalArgumentException();
                default:
                    if (!(var1 instanceof Player player)) {
                        throw new IllegalArgumentException();
                    }

                    PolygonZones.Draft polygonzones$draft = this.draft(player, s);
                    switch (s1) {
                        case "wand":
                            ItemStack itemstack = new ItemStack(Material.BLAZE_ROD);
                            ItemMeta itemmeta = itemstack.getItemMeta();
                            itemmeta.setDisplayName("§6Rustfall " + (this.namespace.equals("generators") ? "collector" : "zone") + ": " + s);
                            itemmeta.getPersistentDataContainer().set(this.key, PersistentDataType.STRING, s);
                            itemstack.setItemMeta(itemmeta);
                            if (!player.getInventory().addItem(itemstack).isEmpty()) {
                                player.sendMessage("Free an inventory slot first.");
                                return true;
                            }

                            player.sendMessage("Left click corners in order; right click undo. savezone replaces the zone; addsection appends.");
                            break;
                        case "addpoint":
                            this.add(player, polygonzones$draft, player.getLocation());
                            break;
                        case "undo":
                            if (!polygonzones$draft.points.isEmpty()) {
                                polygonzones$draft.points.remove(polygonzones$draft.points.size() - 1);
                            }

                            player.sendMessage("Corners remaining: " + polygonzones$draft.points.size());
                            break;
                        case "preview":
                            if (polygonzones$draft.points.isEmpty()) {
                                this.previewSections(player, list);
                            } else {
                                this.preview(player, polygonzones$draft.points);
                            }
                            break;
                        case "previewall":
                            this.previewSections(player, list);
                            break;
                        case "savezone":
                        case "addsection":
                        case "replacesection":
                            if (!simple(polygonzones$draft.points)) {
                                player.sendMessage("Need 3–128 unique corners in perimeter order; edges must not cross.");
                                return true;
                            }

                            int i = polygonzones$draft.points.stream().mapToInt(Location::getBlockY).min().orElseThrow();
                            int j = polygonzones$draft.points.stream().mapToInt(Location::getBlockY).max().orElseThrow();
                            PolygonZones.Section polygonzones$section = new PolygonZones.Section(new ArrayList<>(polygonzones$draft.points), i, j);
                            int k;
                            if (s1.equals("savezone")) {
                                list.clear();
                                k = 0;
                                list.add(polygonzones$section);
                            } else if (s1.equals("addsection")) {
                                if (list.size() >= 64) {
                                    throw new IllegalArgumentException();
                                }

                                k = list.size();
                                list.add(polygonzones$section);
                            } else {
                                if (var2.length != 4) {
                                    throw new IllegalArgumentException();
                                }

                                k = index(var2[3], list.size());
                                list.set(k, polygonzones$section);
                            }

                            if (list.stream().anyMatch(var1x -> !Objects.equals(var1x.points.get(0).getWorld(), polygonzones$section.points.get(0).getWorld()))
                                )
                             {
                                player.sendMessage("All sections must be in the same world.");
                                return true;
                            }

                            this.save(s, list);
                            this.drafts.remove(player.getUniqueId());
                            player.sendMessage(
                                "Section "
                                    + (k + 1)
                                    + " saved: Y "
                                    + i
                                    + " to "
                                    + j
                                    + "; total sections: "
                                    + list.size()
                                    + (i == j ? " (one block high; adjust miny/maxy if needed)" : "")
                            );
                    }
            }
        } catch (RuntimeException runtimeexception) {
            var1.sendMessage(
                "Invalid zone setting. Use sections, wand, addpoint, savezone, addsection, replacesection <number>, removesection <number>, previewall, miny/maxy [section] <Y>, clearzone confirm."
            );
        }

        return true;
    }

    private record Draft(String id, List<Location> points) {
    }

    private record Prepared(PolygonZones.Section section, int minX, int maxX, int minZ, int maxZ) {
        static PolygonZones.Prepared of(PolygonZones.Section var0) {
            return new PolygonZones.Prepared(
                var0,
                var0.points.stream().mapToInt(Location::getBlockX).min().orElse(0),
                var0.points.stream().mapToInt(Location::getBlockX).max().orElse(0),
                var0.points.stream().mapToInt(Location::getBlockZ).min().orElse(0),
                var0.points.stream().mapToInt(Location::getBlockZ).max().orElse(0)
            );
        }

        boolean contains(Location var1) {
            int i = var1.getBlockX();
            int j = var1.getBlockZ();
            return i >= this.minX && i <= this.maxX && j >= this.minZ && j <= this.maxZ && this.section.contains(var1);
        }
    }

    record Section(List<Location> points, int min, int max) {
        boolean valid() {
            return PolygonZones.simple(this.points) && this.min <= this.max;
        }

        boolean contains(Location var1) {
            return this.points.size() >= 3
                && Objects.equals(this.points.get(0).getWorld(), var1.getWorld())
                && var1.getBlockY() >= this.min
                && var1.getBlockY() <= this.max
                && PolygonZones.inside(this.points, var1.getBlockX(), var1.getBlockZ());
        }
    }
}
