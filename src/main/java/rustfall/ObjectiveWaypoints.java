package rustfall;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.Display.Brightness;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

final class ObjectiveWaypoints {
    static final double PROJECTION_DISTANCE = 48.0;
    private final Map<ObjectiveWaypoints.Key, TextDisplay> displays = new HashMap<>();
    private final RustfallCore core;
    private final Objectives objectives;

    ObjectiveWaypoints(RustfallCore var1, Objectives var2) {
        this.core = var1;
        this.objectives = var2;
    }

    static Vector project(Vector var0, Vector var1) {
        Vector vector = var1.clone().subtract(var0);
        double d0 = vector.length();
        return d0 <= 48.0 ? var1.clone() : var0.clone().add(vector.multiply(48.0 / d0));
    }

    static boolean eligible(double var0, double var2, double var4, double var6, double var8) {
        return var0 <= var6 && var2 >= var4 - var8;
    }

    void clear() {
        this.displays.values().forEach(Entity::remove);
        this.displays.clear();
    }

    void tick() {
        HashSet hashset = new HashSet();

        for (String s : this.objectives.enabledIds()) {
            String s1 = "objectives." + s + ".";
            FileConfiguration fileconfiguration = this.core.getConfig();
            Location location = this.core.point(s1 + "label");
            String s2 = fileconfiguration.getString(s1 + "label-mode", "dynamic");
            if (location != null && !s2.equals("off")) {
                double d0 = fileconfiguration.getDouble(s1 + "label-range", 150.0);
                double d1 = fileconfiguration.getDouble(s1 + "label-below", 24.0);
                float f = (float)fileconfiguration.getDouble(s1 + "label-scale", 5.0);
                if (!Float.isFinite(f)) {
                    f = 5.0F;
                }

                f = Math.max(0.25F, Math.min(20.0F, f));
                int i = Math.max(0, Math.min(15, fileconfiguration.getInt(s1 + "label-brightness", 15)));
                boolean flag = fileconfiguration.getBoolean(s1 + "label-background", false);
                NamedTextColor namedtextcolor = (NamedTextColor)NamedTextColor.NAMES.value(fileconfiguration.getString(s1 + "label-color", "gold"));
                Component component = Component.text(
                        fileconfiguration.getString(s1 + "label-text", this.objectives.name(s)), namedtextcolor == null ? NamedTextColor.GOLD : namedtextcolor
                    )
                    .decoration(TextDecoration.BOLD, fileconfiguration.getBoolean(s1 + "label-bold", true));
                Component component1 = this.objectives.occupation(s);
                Component component2 = this.objectives.bossStatus(s);

                for (Player player : Bukkit.getOnlinePlayers()) {
                    Location location1 = player.getLocation();
                    if (!player.isDead()
                        && location1.getWorld().equals(location.getWorld())
                        && eligible(location1.distance(location), location1.getY(), location.getY(), d0, d1)) {
                        Location location2 = player.getEyeLocation();
                        Vector vector = s2.equals("static") ? location.toVector() : project(location2.toVector(), location.toVector());
                        Location location3 = vector.toLocation(location1.getWorld());
                        if (location3.getWorld().isChunkLoaded(location3.getBlockX() >> 4, location3.getBlockZ() >> 4)) {
                            ObjectiveWaypoints.Key objectivewaypoints$key = new ObjectiveWaypoints.Key(player.getUniqueId(), s);
                            TextDisplay textdisplay = this.displays.get(objectivewaypoints$key);
                            if (textdisplay != null && (!textdisplay.isValid() || !textdisplay.getWorld().equals(location3.getWorld()))) {
                                textdisplay.remove();
                                this.displays.remove(objectivewaypoints$key);
                                textdisplay = null;
                            }

                            if (textdisplay == null) {
                                textdisplay = location3.getWorld().spawn(location3, TextDisplay.class, var0 -> {
                                    var0.setPersistent(false);
                                    var0.setVisibleByDefault(false);
                                    var0.setBillboard(Billboard.CENTER);
                                    var0.setSeeThrough(true);
                                    var0.setShadowed(true);
                                    var0.setViewRange(8.0F);
                                    var0.setTeleportDuration(4);
                                    var0.setLineWidth(1000);
                                });
                                this.displays.put(objectivewaypoints$key, textdisplay);
                                player.showEntity(this.core, textdisplay);
                            } else if (textdisplay.getLocation().distanceSquared(location3) > 0.0025 && !textdisplay.teleport(location3)) {
                                textdisplay.remove();
                                this.displays.remove(objectivewaypoints$key);
                                continue;
                            }

                            hashset.add(objectivewaypoints$key);
                            Component component3 = component;
                            if (fileconfiguration.getBoolean(s1 + "label-distance", true)) {
                                component3 = component3.append(Component.newline())
                                    .append(
                                        Component.text(Math.round(location1.distance(location)) + "m", NamedTextColor.WHITE)
                                            .decoration(TextDecoration.BOLD, false)
                                    );
                            }

                            if (fileconfiguration.getBoolean(s1 + "label-occupation", true)) {
                                component3 = component3.append(Component.newline()).append(component1);
                            }

                            if (fileconfiguration.getBoolean(s1 + "label-boss", true) && component2 != null) {
                                component3 = component3.append(Component.newline()).append(component2);
                            }

                            if (!component3.equals(textdisplay.text())) {
                                textdisplay.text(component3);
                            }

                            Transformation transformation = textdisplay.getTransformation();
                            if (!transformation.getScale().equals(new Vector3f(f))) {
                                transformation.getScale().set(f);
                                textdisplay.setTransformation(transformation);
                            }

                            if (textdisplay.isDefaultBackground() != flag) {
                                textdisplay.setDefaultBackground(flag);
                            }

                            Color color = flag ? Color.fromARGB(1073741824) : Color.fromARGB(0);
                            if (!color.equals(textdisplay.getBackgroundColor())) {
                                textdisplay.setBackgroundColor(color);
                            }

                            Brightness brightness = new Brightness(i, i);
                            if (!brightness.equals(textdisplay.getBrightness())) {
                                textdisplay.setBrightness(brightness);
                            }
                        }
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

    private record Key(UUID viewer, String objective) {
    }
}
