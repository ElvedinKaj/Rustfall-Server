package rustfall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.BiFunction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.Display.Brightness;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

final class GeneratorLabels {
    static final List<String> ACTIONS = List.of(
        "name", "scale", "height", "color", "background", "shadow", "distance", "offset", "resetstyle", "columns", "stock", "showdistance", "mode"
    );
    static final List<String> COLORS = List.of(
        "black",
        "dark_blue",
        "dark_green",
        "dark_aqua",
        "dark_red",
        "dark_purple",
        "gold",
        "gray",
        "dark_gray",
        "blue",
        "green",
        "aqua",
        "red",
        "light_purple",
        "yellow",
        "white"
    );
    private final RustfallCore core;
    private final NamespacedKey marker;
    private final String token = "generator-label-" + UUID.randomUUID();
    private final Map<GeneratorLabels.Key, TextDisplay> displays = new HashMap<>();

    GeneratorLabels(RustfallCore var1, NamespacedKey var2) {
        this.core = var1;
        this.marker = var2;
    }

    static String path(String var0) {
        return ResourceGenerators.base(var0) + ".style.";
    }

    static TextColor color(String var0) {
        if (var0 == null) {
            return null;
        } else {
            return var0.startsWith("#")
                ? (var0.matches("#[0-9a-fA-F]{6}") ? TextColor.fromHexString(var0) : null)
                : (TextColor)NamedTextColor.NAMES.value(var0.toLowerCase(Locale.ROOT));
        }
    }

    static double bound(double var0, double var2, double var4, double var6) {
        return Double.isFinite(var0) ? Math.max(var2, Math.min(var4, var0)) : var6;
    }

    static GeneratorLabels.Style read(ConfigurationSection var0, String var1) {
        String s = path(var1);
        TextColor textcolor = color(var0.getString(s + "color"));
        String s1 = var0.getString(s + "mode", "dynamic");
        if (!List.of("dynamic", "static", "off").contains(s1)) {
            s1 = "dynamic";
        }

        return new GeneratorLabels.Style(
            var0.getString(s + "name", ResourceGenerators.name(var1)),
            (TextColor)(textcolor == null ? (var1.equals("ingots") ? NamedTextColor.GOLD : NamedTextColor.GREEN) : textcolor),
            (float)bound(var0.getDouble(s + "scale", 3.0), 0.25, 20.0, 3.0),
            bound(var0.getDouble(s + "height", 2.0), -32.0, 64.0, 2.0),
            bound(var0.getDouble(s + "offset-x", 0.0), -64.0, 64.0, 0.0),
            bound(var0.getDouble(s + "offset-z", 0.0), -64.0, 64.0, 0.0),
            bound(var0.getDouble(s + "distance", 750.0), 1.0, 4096.0, 750.0),
            var0.getBoolean(s + "background", false),
            var0.getBoolean(s + "shadow", true),
            Math.max(1, Math.min(3, var0.getInt(s + "columns", 2))),
            var0.getBoolean(s + "stock", true),
            var0.getBoolean(s + "showdistance", true),
            s1
        );
    }

    static double number(String var0, double var1, double var3) {
        double d0 = Double.parseDouble(var0);
        if (Double.isFinite(d0) && !(d0 < var1) && !(d0 > var3)) {
            return d0;
        } else {
            throw new IllegalArgumentException("Value must be " + var1 + " to " + var3);
        }
    }

    static boolean toggle(String var0) {
        if (!List.of("on", "off").contains(var0)) {
            throw new IllegalArgumentException("Use on or off");
        } else {
            return var0.equals("on");
        }
    }

    static void arity(String[] var0, int var1) {
        if (var0.length != var1) {
            throw new IllegalArgumentException("Wrong number of arguments; use /rustfall generator help");
        }
    }

    static void edit(ConfigurationSection var0, String var1, String[] var2) {
        String s = path(var1);
        String s1 = var2[1];
        switch (s1) {
            case "resetstyle":
                arity(var2, 3);
                var0.set(ResourceGenerators.base(var1) + ".style", null);
                break;
            case "name":
                if (var2.length < 4) {
                    throw new IllegalArgumentException("Provide a label name");
                }

                String s2 = String.join(" ", Arrays.copyOfRange(var2, 3, var2.length)).trim();
                if (s2.isEmpty() || s2.length() > 64 || s2.chars().anyMatch(Character::isISOControl)) {
                    throw new IllegalArgumentException("Name must contain 1–64 printable characters");
                }

                var0.set(s + "name", s2);
                break;
            case "scale":
                arity(var2, 4);
                var0.set(s + s1, number(var2[3], 0.25, 20.0));
                break;
            case "height":
                arity(var2, 4);
                var0.set(s + s1, number(var2[3], -32.0, 64.0));
                break;
            case "distance":
                arity(var2, 4);
                var0.set(s + s1, number(var2[3], 1.0, 4096.0));
                break;
            case "offset":
                arity(var2, 5);
                double d1 = number(var2[3], -64.0, 64.0);
                double d0 = number(var2[4], -64.0, 64.0);
                var0.set(s + "offset-x", d1);
                var0.set(s + "offset-z", d0);
                break;
            case "color":
                arity(var2, 4);
                if (color(var2[3]) == null) {
                    throw new IllegalArgumentException("Use a Minecraft color name or #RRGGBB");
                }

                var0.set(s + s1, var2[3].toLowerCase(Locale.ROOT));
                break;
            case "background":
            case "shadow":
            case "stock":
            case "showdistance":
                arity(var2, 4);
                var0.set(s + s1, toggle(var2[3]));
                break;
            case "columns":
                arity(var2, 4);
                int i = Integer.parseInt(var2[3]);
                if (i < 1 || i > 3) {
                    throw new IllegalArgumentException("Columns must be 1–3");
                }

                var0.set(s + s1, i);
                break;
            case "mode":
                arity(var2, 4);
                if (!List.of("dynamic", "static", "off").contains(var2[3])) {
                    throw new IllegalArgumentException("Use dynamic, static or off");
                }

                var0.set(s + s1, var2[3]);
                break;
            default:
                throw new IllegalArgumentException("Unknown style setting");
        }
    }

    static String materialName(Material var0) {
        return switch (var0) {
            case IRON_INGOT -> "Iron";
            case GOLD_INGOT -> "Gold";
            case EMERALD -> "Emeralds";
            default -> {
                StringJoiner stringjoiner = new StringJoiner(" ");

                for (String s : var0.name().toLowerCase(Locale.ROOT).split("_")) {
                    stringjoiner.add(Character.toUpperCase(s.charAt(0)) + s.substring(1));
                }

                yield stringjoiner.toString();
            }
        };
    }

    static Component heading(GeneratorLabels.Style var0, int var1, Map<Material, Long> var2) {
        Component component = ((TextComponent)((TextComponent)Component.text(var0.name(), var0.color()).decorate(TextDecoration.BOLD))
                .append(Component.newline()))
            .append(Component.text("Production: " + var1 + "x", var1 == 2 ? NamedTextColor.GREEN : NamedTextColor.WHITE).decoration(TextDecoration.BOLD, false));
        if (!var0.stock()) {
            return component;
        }

        int i = 0;

        for (Entry entry : var2.entrySet()) {
            component = component.append(i % var0.columns() == 0 ? Component.newline() : Component.text("  •  ", NamedTextColor.DARK_GRAY))
                .append(Component.text(materialName((Material)entry.getKey()) + ": ", NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false))
                .append(Component.text(Long.toString((Long)entry.getValue()), NamedTextColor.WHITE).decoration(TextDecoration.BOLD, false));
            i++;
        }

        return component;
    }

    static boolean eligible(double var0, GeneratorLabels.Style var2) {
        return !var2.mode().equals("off") && var0 <= var2.range();
    }

    static Vector projection(Vector var0, Vector var1, GeneratorLabels.Style var2) {
        return var2.mode().equals("static") ? var1.clone() : ObjectiveWaypoints.project(var0, var1);
    }

    private static boolean loaded(Location var0) {
        return var0.getWorld().isChunkLoaded(var0.getBlockX() >> 4, var0.getBlockZ() >> 4);
    }

    private Location target(Location var1, Location var2, GeneratorLabels.Style var3) {
        Location location = projection(var1.toVector(), var2.toVector(), var3).toLocation(var1.getWorld());
        if (loaded(location)) {
            return location;
        }

        if (!var3.mode().equals("dynamic")) {
            return null;
        }

        Vector vector = location.toVector().subtract(var1.toVector());

        for (int i = 0; i < 6; i++) {
            vector.multiply(0.5);
            location = var1.clone().add(vector);
            if (loaded(location)) {
                return location;
            }
        }

        return null;
    }

    static Vector separate(Vector var0, Vector var1, Vector var2, double var3, double var5) {
        Vector vector = var1.clone().subtract(var0);
        if (vector.lengthSquared() < 1.0E-8) {
            return var2.clone();
        }

        vector.normalize();
        Vector vector1 = new Vector(0, 1, 0).subtract(vector.clone().multiply(vector.getY()));
        if (vector1.lengthSquared() < 1.0E-6) {
            vector1 = new Vector(0, 0, 1).subtract(vector.clone().multiply(vector.getZ()));
        }

        vector1.normalize();
        Vector vector2 = vector.clone().crossProduct(vector1).normalize();
        Vector vector3 = var2.clone().subtract(var1);
        double d0 = (var3 + var5) / 2.0 + 0.7;
        return !(Math.abs(vector3.dot(vector2)) > Math.max(8.0, d0 * 2.0)) && !(Math.abs(vector3.dot(vector1)) >= d0)
            ? var2.clone().add(vector1.multiply(-d0 - vector3.dot(vector1)))
            : var2.clone();
    }

    static double textHeight(GeneratorLabels.Style var0, int var1) {
        int i = 7 + (var0.stock() ? (var1 + var0.columns() - 1) / var0.columns() : 0) + (var0.showDistance() ? 1 : 0);
        return i * 0.28 * var0.scale();
    }

    void refresh(List<GeneratorLabels.View> var1, BiFunction<Player, String, Component> var2) {
        HashSet hashset = new HashSet();
        ArrayList<Prepared> arraylist = new ArrayList<>();

        for (GeneratorLabels.View generatorlabels$view : var1) {
            GeneratorLabels.Style generatorlabels$style = generatorlabels$view.style();
            if (!generatorlabels$style.mode().equals("off")) {
                Location location = generatorlabels$view.anchor()
                    .clone()
                    .add(generatorlabels$style.x(), generatorlabels$style.height(), generatorlabels$style.z());
                arraylist.add(
                    new GeneratorLabels.Prepared(
                        generatorlabels$view, location, heading(generatorlabels$style, generatorlabels$view.multiplier(), generatorlabels$view.stock())
                    )
                );
            }
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.isDead()) {
                Location location2 = player.getLocation();
                Location location3 = player.getEyeLocation();
                ArrayList<Projected> arraylist1 = new ArrayList<>();

                for (GeneratorLabels.Prepared generatorlabels$prepared : arraylist) {
                    if (location2.getWorld().equals(generatorlabels$prepared.anchor().getWorld())) {
                        double d0 = location2.distance(generatorlabels$prepared.anchor());
                        if (eligible(d0, generatorlabels$prepared.view().style())) {
                            Location location1 = this.target(location3, generatorlabels$prepared.anchor(), generatorlabels$prepared.view().style());
                            if (location1 != null) {
                                arraylist1.add(new GeneratorLabels.Projected(generatorlabels$prepared, location1, d0));
                            }
                        }
                    }
                }

                if (arraylist1.size() == 2) {
                    GeneratorLabels.Projected generatorlabels$projected = (GeneratorLabels.Projected)arraylist1.get(0);
                    GeneratorLabels.Projected generatorlabels$projected1 = (GeneratorLabels.Projected)arraylist1.get(1);
                    GeneratorLabels.Style generatorlabels$style2 = generatorlabels$projected.prepared().view().style();
                    GeneratorLabels.Style generatorlabels$style1 = generatorlabels$projected1.prepared().view().style();
                    if (generatorlabels$style2.mode().equals("dynamic")
                        && generatorlabels$style1.mode().equals("dynamic")
                        && generatorlabels$projected.distance() > 48.0
                        && generatorlabels$projected1.distance() > 48.0) {
                        Location location4 = separate(
                                location3.toVector(),
                                generatorlabels$projected.target().toVector(),
                                generatorlabels$projected1.target().toVector(),
                                textHeight(generatorlabels$style2, generatorlabels$projected.prepared().view().stock().size()),
                                textHeight(generatorlabels$style1, generatorlabels$projected1.prepared().view().stock().size())
                            )
                            .toLocation(location3.getWorld());
                        if (loaded(location4)) {
                            arraylist1.set(
                                1, new GeneratorLabels.Projected(generatorlabels$projected1.prepared(), location4, generatorlabels$projected1.distance())
                            );
                        }
                    }
                }

                for (GeneratorLabels.Projected generatorlabels$projected2 : arraylist1) {
                    GeneratorLabels.View generatorlabels$view1 = generatorlabels$projected2.prepared().view();
                    GeneratorLabels.Style generatorlabels$style3 = generatorlabels$view1.style();
                    Location location5 = generatorlabels$projected2.target();
                    GeneratorLabels.Key generatorlabels$key = new GeneratorLabels.Key(player.getUniqueId(), generatorlabels$view1.id());
                    TextDisplay textdisplay = this.displays.get(generatorlabels$key);
                    if (textdisplay != null && (!textdisplay.isValid() || !textdisplay.getWorld().equals(location5.getWorld()))) {
                        textdisplay.remove();
                        this.displays.remove(generatorlabels$key);
                        textdisplay = null;
                    }

                    if (textdisplay == null) {
                        textdisplay = location5.getWorld().spawn(location5, TextDisplay.class, var1x -> {
                            var1x.getPersistentDataContainer().set(this.marker, PersistentDataType.STRING, this.token);
                            var1x.setPersistent(false);
                            var1x.setVisibleByDefault(false);
                            var1x.setInvulnerable(true);
                            var1x.setBillboard(Billboard.CENTER);
                            var1x.setSeeThrough(true);
                            var1x.setViewRange(8.0F);
                            var1x.setTeleportDuration(4);
                            var1x.setLineWidth(1000);
                            var1x.setBrightness(new Brightness(15, 15));
                        });
                        this.displays.put(generatorlabels$key, textdisplay);
                        player.showEntity(this.core, textdisplay);
                    } else if (textdisplay.getLocation().distanceSquared(location5) > 0.0025 && !textdisplay.teleport(location5)) {
                        textdisplay.remove();
                        this.displays.remove(generatorlabels$key);
                        continue;
                    }

                    hashset.add(generatorlabels$key);
                    Component component = generatorlabels$projected2.prepared().heading();
                    Component component1 = (Component)var2.apply(player, generatorlabels$view1.id());
                    if (!component1.equals(Component.empty())) {
                        component = component.append(Component.newline()).append(component1);
                    }

                    if (generatorlabels$style3.showDistance()) {
                        component = component.append(Component.newline())
                            .append(
                                Component.text(Math.round(generatorlabels$projected2.distance()) + "m", NamedTextColor.GRAY)
                                    .decoration(TextDecoration.BOLD, false)
                            );
                    }

                    if (!component.equals(textdisplay.text())) {
                        textdisplay.text(component);
                    }

                    Transformation transformation = textdisplay.getTransformation();
                    if (!transformation.getScale().equals(new Vector3f(generatorlabels$style3.scale()))) {
                        transformation.getScale().set(generatorlabels$style3.scale());
                        textdisplay.setTransformation(transformation);
                    }

                    if (textdisplay.isShadowed() != generatorlabels$style3.shadow()) {
                        textdisplay.setShadowed(generatorlabels$style3.shadow());
                    }

                    if (textdisplay.isDefaultBackground() != generatorlabels$style3.background()) {
                        textdisplay.setDefaultBackground(generatorlabels$style3.background());
                    }

                    Color color = generatorlabels$style3.background() ? Color.fromARGB(1073741824) : Color.fromARGB(0);
                    if (!color.equals(textdisplay.getBackgroundColor())) {
                        textdisplay.setBackgroundColor(color);
                    }
                }
            }
        }

        this.displays.entrySet().removeIf(var1x -> {
            if (hashset.contains(var1x.getKey())) {
                return false;
            }

            var1x.getValue().remove();
            return true;
        });
    }

    boolean owns(Entity var1) {
        return this.token.equals(var1.getPersistentDataContainer().get(this.marker, PersistentDataType.STRING))
            && this.displays.values().stream().anyMatch(var1x -> var1x.getUniqueId().equals(var1.getUniqueId()));
    }

    void clear() {
        this.displays.values().forEach(Entity::remove);
        this.displays.clear();
    }

    private record Key(UUID player, String generator) {
    }

    private record Prepared(GeneratorLabels.View view, Location anchor, Component heading) {
    }

    private record Projected(GeneratorLabels.Prepared prepared, Location target, double distance) {
    }

    record Style(
        String name,
        TextColor color,
        float scale,
        double height,
        double x,
        double z,
        double range,
        boolean background,
        boolean shadow,
        int columns,
        boolean stock,
        boolean showDistance,
        String mode
    ) {
    }

    record View(String id, Location anchor, GeneratorLabels.Style style, int multiplier, Map<Material, Long> stock) {
    }
}
