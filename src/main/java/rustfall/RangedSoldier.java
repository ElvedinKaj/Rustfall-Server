package rustfall;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Difficulty;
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
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

final class RangedSoldier {
    private final RustfallCore core;
    private Husk boss;
    private Object tracker;
    private ClassLoader modelLoader;
    private List<Player> tickPlayers = List.of();
    private final Map<UUID, Boolean> nativeSight = new HashMap<>();
    private final Map<UUID, Boolean> awarenessSight = new HashMap<>();
    private final Map<UUID, Boolean> shotSight = new HashMap<>();
    private boolean dormant;
    private int idleRoutePhase;
    private Location home;
    private int ticks;
    private int nextShot;
    private int rounds;
    private int reloadUntil;
    private int shotsFired;
    private int reloadCount;
    private int lastFireTick;
    private int aimMisses;
    private int damagingHits;
    private String lastShot = "none";
    private String lastEffect = "none";
    private EntityDamageEvent shotEvent;
    private Player shotTarget;
    private boolean effectWarned;
    private boolean active;
    private boolean scriptedDamage;
    private boolean animationWarned;
    private int sapperAimUntil;
    private int sapperCoverUntil;
    private int pushAt;
    private int pushUntil;
    private int pushCooldown;
    private int escapeUntil;
    private UUID pushTarget;
    private double sapperRawDamage = -1.0;
    private Vector sapperAim;
    private Location sapperCover;
    private Location sapperLockedMuzzle;
    private ItemDisplay sapperRocket;
    private Vector sapperVelocity;
    private Location sapperRocketPos;
    private int sapperRocketLife;
    private int grenadeReady;
    private int grenadeWarningUntil;
    private int grenadeFlight;
    private Location grenadeTarget;
    private Location grenadeStart;
    private Location grenadePrevious;
    private ItemDisplay grenadeDisplay;
    private int praetorianNextRocket;
    private int praetorianVolleyUntil;
    private int praetorianNextKick;
    private Location praetorianVolleyCenter;
    boolean guardianPhaseTwo;
    private double guardianReserve;
    private double guardianPhaseMax;
    private int guardianTransitionUntil;
    private int guardianSummonUntil;
    private int guardianNextSupport;
    private int guardianNextMelee;
    private int guardianNextGrenade;
    private int guardianThrowUntil;
    private Location guardianGrenadeCenter;
    private final List<RangedSoldier.GuardianFrag> guardianFrags = new ArrayList<>();
    private final List<RangedSoldier.PraetorianRocket> praetorianRockets = new ArrayList<>();
    private final PraetorianVolleyBudget praetorianVolleyBudget = new PraetorianVolleyBudget();
    private Bat drone;
    private Object droneTracker;
    private Location droneDestination;
    private Location droneOrigin;
    private Location dronePrevious;
    private String lastDroneImpact = "none";
    private int droneAttackStart;
    private int droneReady;
    private int deployUntil;
    private UUID droneSearchTarget;
    private UUID dronePendingTarget;
    private int droneSearchProgress;
    private double droneSearchBest;
    private UUID sniperAimTarget;
    private int sniperAimStart;
    private int sniperAimLast = -2;
    private int sniperCoverUntil;
    private Location sniperCover;
    private boolean droneModelWarned;
    private RangedSoldier.Motion motion = RangedSoldier.Motion.HOLD;
    private int motionUntil;
    private int nextPlan;
    private int nextRoll;
    private int rollStart;
    private int rollCount;
    private UUID suppressorMeleeTarget;
    private UUID suppressorAttacker;
    private int suppressorRetaliateUntil;
    private int suppressorReturnAfter;
    private int suppressorStrikeAt;
    private int suppressorRecoveryUntil;
    private int suppressorNextMelee;
    private int suppressorStepUntil;
    private UUID threatId;
    private Location threatPosition;
    private Location threatEye;
    private Location reactionGoal;
    private int alertUntil;
    private int reactAt;
    private int nextShare;
    private int nextReactionPlan;
    private int reactionProgress;
    private Location reactionSample;
    private boolean reacting;
    private int controllerCoverUntil;
    private UUID trackedTarget;
    private Location lastSeen;
    private Location navSample;
    private int lastSeenTick;
    private int nextRoute;
    private int lastProgress;
    private Vector rollDirection;
    private float rollYaw;
    private String movementInfo = "idle";
    private final Random random = new Random();
    private final EnemyDefinition definition;
    private final boolean supportInstance;
    private final String BASE;
    private boolean defeated;

    boolean dormant() {
        return this.active && this.dormant;
    }

    LivingEntity healthEntity() {
        return this.active && this.boss != null && this.boss.isValid() && !this.boss.isDead() ? this.boss : null;
    }

    World activeWorld() {
        return this.boss == null ? null : this.boss.getWorld();
    }

    static boolean idleEligible(boolean var0, boolean var1, boolean var2, boolean var3, boolean var4, boolean var5) {
        return var0 && var1 && var2 && !var3 && !var4 && !var5;
    }

    RangedSoldier(RustfallCore var1, EnemyDefinition var2) {
        this(var1, var2, false);
    }

    RangedSoldier(RustfallCore var1, EnemyDefinition var2, boolean var3) {
        this.core = var1;
        this.definition = var2;
        this.supportInstance = var3;
        this.BASE = var2.path() + ".";
    }

    boolean defeated() {
        return this.defeated;
    }

    EnemyDefinition definition() {
        return this.definition;
    }

    String id() {
        return this.definition.id();
    }

    String name() {
        return this.definition.displayName();
    }

    String path() {
        return this.definition.path();
    }

    String currentModelId() {
        return this.modelId();
    }

    boolean ready() {
        Location location = this.core.point(this.BASE + "spawn");
        return location != null && location.getWorld().getDifficulty() != Difficulty.PEACEFUL;
    }

    boolean isActive() {
        return this.active;
    }

    void resetEncounter() {
        this.clear();
        this.core.getConfig().set(this.BASE + "completed", false);
    }

    private String modelId() {
        return this.core.getConfig().getString(this.BASE + "model-id", this.definition.modelId());
    }

    private String commandPrefix() {
        return this.definition.legacy() ? "/rustfall prospektor" : "/rustfall enemy " + this.id();
    }

    double number(String var1, double var2) {
        return this.core.getConfig().getDouble(this.BASE + var1, var2);
    }

    private void say(String var1) {
        if (this.home != null) {
            for (Player player : this.home.getWorld().getPlayers()) {
                if (player.getLocation().distanceSquared(this.home) < 2304.0) {
                    player.sendMessage("§6[" + this.definition.encounterName() + "] §f" + var1);
                }
            }
        }
    }

    private void attr(LivingEntity var1, Attribute var2, double var3) {
        AttributeInstance attributeinstance = var1.getAttribute(var2);
        if (attributeinstance != null) {
            attributeinstance.setBaseValue(var3);
        }
    }

    private static Object invoke(Object var0, String var1, Object... var2) throws ReflectiveOperationException {
        Class oclass = var0 instanceof Class oclass1 ? oclass1 : var0.getClass();

        for (Method method : oclass.getMethods()) {
            if (method.getName().equals(var1)
                && method.getParameterCount() == var2.length
                && (!(var0 instanceof Class) || Modifier.isStatic(method.getModifiers()))) {
                boolean flag = true;

                for (int i = 0; i < var2.length; i++) {
                    if (var2[i] != null
                        && !method.getParameterTypes()[i].isInstance(var2[i])
                        && (method.getParameterTypes()[i] != int.class || !(var2[i] instanceof Integer))
                        && (method.getParameterTypes()[i] != float.class || !(var2[i] instanceof Float))) {
                        flag = false;
                    }
                }

                if (flag) {
                    if (!method.canAccess(var0 instanceof Class ? null : var0)) {
                        method.trySetAccessible();
                    }

                    return method.invoke(var0 instanceof Class ? null : var0, var2);
                }
            }
        }

        throw new NoSuchMethodException(oclass.getName() + "." + var1);
    }

    private boolean attach() {
        try {
            Plugin plugin = Bukkit.getPluginManager().getPlugin("BetterModel");
            if (plugin != null && plugin.isEnabled()) {
                this.modelLoader = plugin.getClass().getClassLoader();
                Class oclass = Class.forName("kr.toxicity.model.api.BetterModel", true, this.modelLoader);
                Object object = ((Optional<?>)invoke(oclass, "model", this.modelId()))
                    .orElseThrow(() -> new IllegalStateException("Model not loaded: " + this.modelId()));
                Class oclass1 = Class.forName("kr.toxicity.model.api.bukkit.platform.BukkitAdapter", true, this.modelLoader);
                Object object1 = invoke(oclass1, "adapt", this.boss);
                this.tracker = invoke(object, "getOrCreate", object1);
                if (this.tracker == null) {
                    throw new IllegalStateException("Tracker creation failed");
                } else {
                    return true;
                }
            } else {
                throw new IllegalStateException("BetterModel not enabled");
            }
        } catch (Exception | LinkageError exception) {
            this.core.getLogger().warning(this.id() + " model unavailable: " + exception);
            return false;
        }
    }

    private boolean animate(String var1) {
        if (this.tracker == null) {
            return false;
        }

        try {
            Object object = Class.forName("kr.toxicity.model.api.animation.AnimationModifier", true, this.modelLoader)
                .getField("DEFAULT_WITH_PLAY_ONCE")
                .get(null);

            try {
                Object object1 = invoke(object, "toBuilder");
                invoke(object1, "start", 2);
                invoke(object1, "end", 2);
                if (var1.startsWith("roll_") || var1.equals("push")) {
                    invoke(object1, "priority", 20);
                    invoke(object1, "override", Boolean.TRUE);
                } else if (var1.equals("grenade_aim")
                    || var1.equals("grenade_fire")
                    || var1.equals("rocket_aim")
                    || var1.equals("rocket_fire")
                    || var1.equals("deploy")
                    || var1.equals("summon")
                    || var1.equals("enrage")) {
                    invoke(object1, "priority", 15);
                    invoke(object1, "override", Boolean.TRUE);
                } else if (var1.equals("reload")) {
                    invoke(object1, "priority", 10);
                    invoke(object1, "speed", (float)((this.sapper() ? 160.0 : 29.0) / Math.max(10.0, this.number("reload", 30.0))));
                } else if (var1.equals("fire")) {
                    invoke(object1, "speed", (float)Math.max(1.0, 6.0 / Math.max(2.0, this.number("interval", 14.0))));
                }

                object = invoke(object1, "build");
            } catch (ReflectiveOperationException reflectiveoperationexception) {
            }

            return !(invoke(this.tracker, "animate", var1, object) instanceof Boolean obool && !obool);
        } catch (Exception | LinkageError exception) {
            if (!this.animationWarned) {
                this.core.getLogger().warning(this.id() + " animation bridge: " + exception);
                this.animationWarned = true;
            }

            return false;
        }
    }

    private void closeModel() {
        if (this.tracker != null) {
            try {
                invoke(this.tracker, "close");
            } catch (Exception | LinkageError exception) {
                this.core.getLogger().warning("Model cleanup: " + exception);
            } finally {
                this.tracker = null;
            }
        }
    }

    boolean command(CommandSender var1, String[] var2) {
        String s = var2.length > 1 ? var2[1].toLowerCase(Locale.ROOT) : "help";
        if (s.equals("reaction")) {
            if (var2.length == 3 && List.of("auto", "advance", "rush", "cover", "hold", "off").contains(var2[2])) {
                this.core.getConfig().set(this.BASE + s, var2[2]);
                this.core.saveConfig();
                var1.sendMessage("Reaction mode: " + var2[2]);
                return true;
            } else {
                var1.sendMessage(this.commandPrefix() + " reaction auto|advance|rush|cover|hold|off");
                return true;
            }
        } else if (List.of("reactionrange", "alertradius", "alertduration").contains(s)) {
            try {
                int k = Integer.parseInt(var2[2]);
                int l = s.equals("alertradius") ? 0 : 1;
                int j1 = s.equals("reactionrange") ? 128 : (s.equals("alertradius") ? 64 : 120);
                if (k < l || k > j1) {
                    throw new IllegalArgumentException();
                }

                this.core.getConfig().set(this.BASE + s, k);
                this.core.saveConfig();
                var1.sendMessage("Saved " + s + ": " + k);
            } catch (Exception exception) {
                var1.sendMessage("reactionrange 1–128 blocks; alertradius 0–64 blocks; alertduration 1–120 seconds");
            }

            return true;
        } else if (s.equals("damagemode")) {
            if (var2.length == 3 && List.of("native", "projectile").contains(var2[2])) {
                this.core.getConfig().set(this.BASE + "damage-mode", var2[2]);
                this.core.saveConfig();
                var1.sendMessage("Damage mode: " + this.damageMode() + " (immediate)");
                return true;
            } else {
                var1.sendMessage(this.commandPrefix() + " damagemode projectile|native");
                return true;
            }
        } else if (s.equals("setspawn")) {
            if (var1 instanceof Player player) {
                this.core.store(this.BASE + "spawn", player.getLocation());
                var1.sendMessage(this.name() + " spawn saved.");
                return true;
            } else {
                var1.sendMessage("Players only.");
                return true;
            }
        } else {
            if (s.equals("defaults")) {
                this.clear();
                EnemyHealthBalance.restoreDefault(this.core.getConfig(), this.id());
                this.core.getConfig().set(this.BASE + "completed", false);
                this.core.saveConfig();
                var1.sendMessage("Combat defaults restored. Spawn location and model preference preserved; use spawn to start.");
                return true;
            }

            if (s.equals("respawn")) {
                Location location1 = this.core.point(this.BASE + "spawn");
                if (location1 != null && location1.getWorld().getDifficulty() != Difficulty.PEACEFUL) {
                    this.clear();
                    return this.command(var1, new String[]{this.id(), "spawn"});
                } else {
                    var1.sendMessage("Set a valid spawn in a non-peaceful world first.");
                    return true;
                }
            } else {
                if (s.equals("reset")) {
                    this.clear();
                    this.core.getConfig().set(this.BASE + "completed", false);
                    this.core.saveConfig();
                    var1.sendMessage("Encounter reset.");
                    return true;
                }

                if (List.of("accuracy", "knockback").contains(s)) {
                    try {
                        double d3 = Double.parseDouble(var2[2]);
                        double d5 = s.equals("accuracy") ? 100.0 : 1.0;
                        if (!Double.isFinite(d3) || d3 < 0.0 || d3 > d5) {
                            throw new IllegalArgumentException();
                        }

                        this.core.getConfig().set(this.BASE + s, d3);
                        this.core.saveConfig();
                        var1.sendMessage("Saved " + s + ": " + d3 + " (immediate)");
                    } catch (Exception exception1) {
                        var1.sendMessage("Accuracy: 0–100 percent; knockback: 0–1 multiplier.");
                    }

                    return true;
                } else if (s.equals("pursuit")) {
                    if (!this.siloSniper() && !this.suppressor()) {
                        if (var2.length == 3 && List.of("on", "off").contains(var2[2])) {
                            this.core.getConfig().set(this.BASE + "pursuit", var2[2].equals("on"));
                            this.core.saveConfig();
                            var1.sendMessage("Pursuit: " + var2[2]);
                            return true;
                        } else {
                            var1.sendMessage(this.commandPrefix() + " pursuit on|off");
                            return true;
                        }
                    } else {
                        var1.sendMessage(this.name() + " holds its assigned post; pursuit is disabled for this enemy.");
                        return true;
                    }
                } else if (List.of("pursuit-radius", "target-memory", "path-interval").contains(s)) {
                    try {
                        int j = Integer.parseInt(var2[2]);
                        int i = s.equals("path-interval") ? 5 : 1;
                        int i1 = s.equals("pursuit-radius") ? 128 : (s.equals("target-memory") ? 120 : 100);
                        if (j < i || j > i1) {
                            throw new IllegalArgumentException();
                        }

                        this.core.getConfig().set(this.BASE + s, j);
                        this.core.saveConfig();
                        var1.sendMessage("Saved " + s + ": " + j);
                    } catch (Exception exception2) {
                        var1.sendMessage("pursuit-radius 1–128 blocks; target-memory 1–120 seconds; path-interval 5–100 ticks");
                    }

                    return true;
                } else if (s.equals("status")) {
                    var1.sendMessage(
                        "Reactive AI: "
                            + this.reactionMode()
                            + " | "
                            + (this.alertActive() ? "ALERTED" : "no damage alert")
                            + " | awareness "
                            + this.reactionRange()
                            + " | ally radius "
                            + this.alertRadius()
                            + " | memory "
                            + this.alertDuration() / 20
                            + "s"
                    );
                    if (this.suppressor()) {
                        var1.sendMessage(
                            "Stationary machine gun | melee at 3.5 blocks | 4-block step back | 6-block post leash | return fire: "
                                + Math.max(0, this.suppressorRetaliateUntil - this.ticks) / 20.0
                                + "s remaining | returns to spawn after close threat clears"
                        );
                    }

                    if (this.guardian()) {
                        var1.sendMessage(
                            "Phase: "
                                + (this.guardianPhaseTwo ? "2 ENRAGED" : "1 SUPPORT")
                                + " | next guards: "
                                + Math.max(0, this.guardianNextSupport - this.ticks) / 20.0
                                + "s | next grenades: "
                                + Math.max(0, this.guardianNextGrenade - this.ticks) / 20.0
                                + "s | active frags: "
                                + this.guardianFrags.size()
                        );
                    }

                    if (this.praetorian()) {
                        var1.sendMessage(
                            "Rocket pod: "
                                + (this.praetorianVolleyUntil > 0 ? "arming" : "ready in " + Math.max(0, this.praetorianNextRocket - this.ticks) / 20.0 + "s")
                                + " | active rockets: "
                                + this.praetorianRockets.size()
                                + " | kick cooldown: "
                                + Math.max(0, this.praetorianNextKick - this.ticks) / 20.0
                                + "s"
                        );
                    }

                    var1.sendMessage(
                        this.siloSniper()
                            ? "Stationary firing post | reload cover radius: 4 blocks | pursuit disabled"
                            : "Pursuit: "
                                + this.pursuitEnabled()
                                + " | leash: "
                                + this.pursuitRadius()
                                + " blocks | memory: "
                                + this.memoryTicks() / 20
                                + " s | path interval: "
                                + this.routeTicks()
                                + " ticks"
                    );
                    var1.sendMessage("Enemy ID: " + this.id() + " | model: " + this.modelId());
                    var1.sendMessage(
                        "Accuracy: "
                            + this.number("accuracy", 70.0)
                            + "% | knockback: "
                            + this.number("knockback", 0.35)
                            + "x | aim misses: "
                            + this.aimMisses
                            + " | damaging hits: "
                            + this.damagingHits
                    );
                    var1.sendMessage(
                        this.name()
                            + ": "
                            + (this.active && this.boss != null ? Math.round(this.displayHealth()) + " HP" : "INACTIVE")
                            + " | BetterModel: "
                            + (this.tracker != null)
                            + " | completed: "
                            + this.core.getConfig().getBoolean(this.BASE + "completed")
                    );
                    var1.sendMessage(
                        "Ammo: "
                            + this.rounds
                            + "/"
                            + this.magazine()
                            + " | reloading: "
                            + (this.reloadUntil > 0)
                            + " | shots: "
                            + this.shotsFired
                            + " | reloads: "
                            + this.reloadCount
                    );
                    var1.sendMessage(
                        "Interval: "
                            + (
                                this.guardian()
                                    ? String.format(Locale.ROOT, "%.2f", this.number("interval", 13.333333333333334))
                                    : Integer.toString((int)this.number("interval", 14.0))
                            )
                            + " ticks | damage: "
                            + (this.guardian() ? this.guardianDamage() : this.number("damage", 10.0))
                            + " | reload: "
                            + (int)this.number("reload", 30.0)
                            + " ticks"
                    );
                    var1.sendMessage(
                        "Last shot: "
                            + this.lastShot
                            + " | visual effects: "
                            + this.lastEffect
                            + " | mode: "
                            + (this.sapper() ? "rocket explosion" : this.damageMode())
                    );
                    if (this.controller()) {
                        var1.sendMessage(
                            "Drone: "
                                + (
                                    this.deployUntil > 0
                                        ? "deploying"
                                        : (
                                            this.droneDestination != null
                                                ? "committed"
                                                : (
                                                    this.droneSearchTarget != null
                                                        ? "search and destroy"
                                                        : (this.drone != null ? "hovering" : "replacement pending")
                                                )
                                        )
                                )
                        );
                        var1.sendMessage("Drone balance: 7.25 HP | 18.0 HP max blast | 3.0-block radius");
                        var1.sendMessage("Last drone impact: " + this.lastDroneImpact);
                    }

                    if (this.grenadier()) {
                        var1.sendMessage(
                            "Grenade: "
                                + (
                                    this.grenadeWarningUntil > 0
                                        ? "warning"
                                        : (this.grenadeDisplay != null ? "in flight" : Math.max(0, this.grenadeReady - this.ticks) / 20.0 + " s until ready")
                                )
                                + " | 20-block range | 12 HP max | 3-block blast"
                        );
                    }

                    var1.sendMessage(
                        "Movement: "
                            + this.motion
                            + " | rolls: "
                            + this.rollCount
                            + " | "
                            + this.movementInfo
                            + " | pace: "
                            + this.number("pace", 1.0)
                            + " | retreat/preferred: "
                            + this.number("retreat", 6.0)
                            + "/"
                            + this.number("preferred", 10.0)
                    );
                    return true;
                } else if (List.of("health", "damage", "radius", "range", "interval", "magazine", "reload").contains(s)) {
                    try {
                        double d2 = Double.parseDouble(var2[2]);

                        double d4 = switch (s) {
                            case "health" -> 5000.0;
                            case "damage" -> 40.0;
                            case "radius", "range" -> 64.0;
                            case "magazine" -> {
                                if (!this.suppressor() && !this.praetorian()) {
                                    yield 30.0;
                                }

                                yield 300.0;
                            }
                            default -> 200.0;
                        };
                        double d7 = s.equals("interval") ? 2.0 : (s.equals("reload") ? 10.0 : 1.0);
                        if (!Double.isFinite(d2) || d2 < d7 || d2 > d4) {
                            throw new IllegalArgumentException();
                        }

                        if (List.of("interval", "magazine", "reload").contains(s) && d2 != Math.rint(d2)) {
                            throw new IllegalArgumentException();
                        }

                        this.core.getConfig().set(this.BASE + s, d2);
                        this.core.saveConfig();
                        if (s.equals("interval") && this.active && this.reloadUntil == 0) {
                            this.nextShot = Math.max(this.ticks, this.lastFireTick + (int)d2);
                        }
                        var1.sendMessage("Saved " + s + ": " + d2 + switch (s) {
                            case "health" -> " (next spawn)";
                            case "magazine" -> " (next reload or spawn)";
                            case "reload" -> " (next reload)";
                            default -> " (immediate)";
                        });
                    } catch (Exception exception3) {
                        var1.sendMessage("Invalid number for " + s);
                    }

                    return true;
                } else if (List.of("retreat", "preferred", "rollcooldown", "rolls", "pace").contains(s)) {
                    try {
                        double d1 = Double.parseDouble(var2[2]);

                        double d0 = switch (s) {
                            case "rolls" -> 0.0;
                            case "pace" -> 0.5;
                            case "rollcooldown" -> 80.0;
                            default -> 3.0;
                        };

                        double d6 = switch (s) {
                            case "rolls" -> 1.0;
                            case "pace" -> 1.3;
                            case "rollcooldown" -> 600.0;
                            default -> 20.0;
                        };
                        if (!Double.isFinite(d1) || d1 < d0 || d1 > d6 || List.of("rolls", "rollcooldown").contains(s) && d1 != Math.rint(d1)) {
                            throw new IllegalArgumentException();
                        }

                        if (s.equals("retreat") && d1 >= this.number("preferred", 10.0) || s.equals("preferred") && d1 <= this.number("retreat", 6.0)) {
                            throw new IllegalArgumentException();
                        }

                        this.core.getConfig().set(this.BASE + s, d1);
                        this.core.saveConfig();
                        var1.sendMessage("Saved " + s + ": " + d1);
                    } catch (Exception exception4) {
                        var1.sendMessage("Invalid value; preferred must exceed retreat; pace 0.5–1.3, rolls 0/1, rollcooldown 80–600 ticks.");
                    }

                    return true;
                } else if (s.equals("modelid")) {
                    if (this.active) {
                        var1.sendMessage("Reset the encounter before changing the model ID.");
                        return true;
                    } else if (var2.length == 3 && EnemyDefinition.validModelId(var2[2])) {
                        this.core.getConfig().set(this.BASE + "model-id", var2[2]);
                        this.core.saveConfig();
                        var1.sendMessage("Model ID saved: " + var2[2]);
                        return true;
                    } else {
                        var1.sendMessage(this.commandPrefix() + " modelid <lowercase model basename>");
                        return true;
                    }
                } else if (s.equals("model")) {
                    if (var2.length == 3 && List.of("on", "off").contains(var2[2])) {
                        this.core.getConfig().set(this.BASE + "custom-model", var2[2].equals("on"));
                        this.core.saveConfig();
                        var1.sendMessage("Model setting saved for next spawn.");
                        return true;
                    } else {
                        var1.sendMessage(this.commandPrefix() + " model on|off");
                        return true;
                    }
                } else if (s.equals("spawn")) {
                    if (this.active) {
                        var1.sendMessage("Encounter already active; reset first.");
                        return true;
                    } else {
                        Location location = this.core.point(this.BASE + "spawn");
                        if (location == null) {
                            var1.sendMessage("Set spawn first.");
                            return true;
                        } else if (location.getWorld().getDifficulty() == Difficulty.PEACEFUL) {
                            var1.sendMessage("Set world difficulty above peaceful first.");
                            return true;
                        } else {
                            this.spawn(location);
                            var1.sendMessage(
                                this.tracker != null
                                    ? "Encounter started with BetterModel."
                                    : "Encounter started with vanilla fallback. Check BetterModel and model import if needed."
                            );
                            return true;
                        }
                    }
                } else {
                    var1.sendMessage(
                        this.commandPrefix()
                            + " setspawn | spawn | reset | respawn | defaults | status | health | damage | radius | range | interval | magazine | reload | retreat | preferred | pace | rolls | rollcooldown | accuracy 0-100 | knockback 0-1 | damagemode projectile|native | model on|off | modelid <id> | pursuit on|off | pursuit-radius | target-memory | path-interval | reaction | reactionrange | alertradius | alertduration"
                    );
                    return true;
                }
            }
        }
    }

    private double pursuitRadius() {
        return Math.max(this.number("radius", 16.0), Math.clamp(this.number("pursuit-radius", 48.0), 1.0, 128.0));
    }

    private int memoryTicks() {
        return (int)Math.clamp(this.number("target-memory", 15.0), 1.0, 120.0) * 20;
    }

    private int routeTicks() {
        return (int)Math.clamp(this.number("path-interval", 20.0), 5.0, 100.0);
    }

    private boolean pursuitEnabled() {
        return !this.siloSniper() && !this.suppressor() && this.core.getConfig().getBoolean(this.BASE + "pursuit", true);
    }

    static boolean remembers(int var0, int var1, int var2) {
        return var0 - var1 < var2;
    }

    static double leash(double var0, double var2) {
        return Math.max(var0, var2);
    }

    private void forget() {
        this.trackedTarget = null;
        this.lastSeen = null;
        this.sniperAimTarget = null;
        this.sniperAimLast = -2;
    }

    private String damageMode() {
        return "native".equals(this.core.getConfig().getString(this.BASE + "damage-mode", "projectile")) ? "native" : "projectile";
    }

    private int magazine() {
        return Math.max(1, (int)this.number("magazine", 6.0));
    }

    void spawnInternal(Location var1) {
        this.resetReaction();
        this.resetSuppressor();
        this.clearDrone();
        this.lastDroneImpact = "none";
        this.droneReady = 0;
        this.deployUntil = 0;
        this.clearGrenade();
        this.clearGuardianFrags();
        this.clearPraetorianRockets();
        this.praetorianNextRocket = 80;
        this.praetorianVolleyUntil = 0;
        this.praetorianNextKick = 20;
        this.guardianPhaseTwo = false;
        this.guardianReserve = this.guardianPhaseMax = 0.0;
        this.guardianTransitionUntil = 0;
        this.guardianSummonUntil = 0;
        this.guardianNextSupport = 20 + (int)this.number("guard-summon-cooldown", 45.0) * 20;
        this.guardianNextMelee = 40;
        this.guardianNextGrenade = 0;
        this.grenadeReady = 300;
        this.defeated = false;
        this.dormant = false;
        this.sniperAimTarget = null;
        this.sniperAimLast = -2;
        this.sniperCoverUntil = 0;
        this.sniperCover = null;
        this.home = var1.clone();
        this.motion = RangedSoldier.Motion.HOLD;
        this.motionUntil = 20;
        this.nextPlan = 0;
        this.nextRoll = 100;
        this.rollStart = 0;
        this.rollCount = 0;
        this.trackedTarget = null;
        this.lastSeen = null;
        this.navSample = null;
        this.lastSeenTick = 0;
        this.nextRoute = 0;
        this.lastProgress = 0;
        this.rollDirection = null;
        this.movementInfo = "spawned";
        this.ticks = 0;
        this.nextShot = 20;
        this.rounds = this.magazine();
        this.reloadUntil = 0;
        this.shotsFired = 0;
        this.reloadCount = 0;
        this.aimMisses = 0;
        this.damagingHits = 0;
        this.lastFireTick = 0;
        this.lastShot = "none";
        this.lastEffect = "none";
        this.effectWarned = false;
        this.shotEvent = null;
        this.shotTarget = null;
        this.active = true;
        this.animationWarned = false;
        if (!this.supportInstance) {
            this.core.getConfig().set(this.BASE + "completed", false);
            this.core.saveConfig();
        }

        this.boss = var1.getWorld().spawn(var1, Husk.class, var1x -> {
            var1x.getPersistentDataContainer().set(new NamespacedKey(this.core, "custom_enemy"), PersistentDataType.STRING, this.id());
            var1x.setAdult();
            var1x.setCustomName("§6§l" + this.name());
            var1x.setCustomNameVisible(false);
            var1x.setRemoveWhenFarAway(false);
            var1x.setPersistent(false);
            var1x.setCanPickupItems(false);
            var1x.setSilent(true);
            double d0 = this.number("health", 350.0);
            if (this.guardian()) {
                this.guardianPhaseMax = d0;
                this.attr(var1x, Attribute.MAX_HEALTH, Math.min(1000.0, d0));
                GuardianPhaseHealth.Pool guardianphasehealth$pool = GuardianPhaseHealth.split(d0, var1x.getAttribute(Attribute.MAX_HEALTH).getValue());
                this.guardianReserve = guardianphasehealth$pool.reserve();
                var1x.setHealth(guardianphasehealth$pool.nativeHealth());
            } else {
                this.attr(var1x, Attribute.MAX_HEALTH, d0);
                var1x.setHealth(var1x.getAttribute(Attribute.MAX_HEALTH).getValue());
            }

            this.attr(var1x, Attribute.ATTACK_DAMAGE, 0.0);
            this.attr(var1x, Attribute.KNOCKBACK_RESISTANCE, 0.65);
            this.attr(var1x, Attribute.MOVEMENT_SPEED, 0.4);
            this.attr(var1x, Attribute.FOLLOW_RANGE, Math.min(128.0, this.pursuitRadius() + 8.0));
            if (this.guardian()) {
                this.attr(var1x, Attribute.SCALE, 1.55);
            } else if (this.praetorian()) {
                this.attr(var1x, Attribute.SCALE, 1.55);
            }
        });
        this.idleRoutePhase = Math.floorMod(this.boss.getUniqueId().hashCode(), 5);
        Bukkit.getMobGoals().removeAllGoals(this.boss);
        this.boss.setTarget(null);
        if (!this.core.getConfig().getBoolean(this.BASE + "custom-model", true) || !this.attach()) {
            EntityEquipment entityequipment = this.boss.getEquipment();
            entityequipment.setHelmet(new ItemStack(Material.IRON_HELMET));
            entityequipment.setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
            entityequipment.setLeggings(new ItemStack(Material.IRON_LEGGINGS));
            entityequipment.setBoots(new ItemStack(Material.IRON_BOOTS));
            entityequipment.setItemInMainHand(new ItemStack(Material.CROSSBOW));
            this.boss.setCustomNameVisible(true);
        }

        if (this.controller() && !this.spawnDrone()) {
            this.droneReady = this.ticks + 600;
        }

        this.say(this.name() + " deployed.");
    }

    private ReactiveCombat.Mode reactionMode() {
        return ReactiveCombat.mode(this.core.getConfig().getString(this.BASE + "reaction", "auto"));
    }

    boolean reactionEnabled() {
        return this.reactionMode() != ReactiveCombat.Mode.OFF;
    }

    private double reactionRange() {
        return Math.clamp(this.number("reactionrange", 80.0), 1.0, 128.0);
    }

    double alertRadius() {
        return Math.clamp(this.number("alertradius", 15.0), 0.0, 64.0);
    }

    private int alertDuration() {
        return (int)Math.clamp(this.number("alertduration", 20.0), 1.0, 120.0) * 20;
    }

    private boolean alertActive() {
        return this.reactionEnabled() && this.threatId != null && ReactiveCombat.active(this.ticks, this.alertUntil);
    }

    private void resetReaction() {
        this.threatId = null;
        this.threatPosition = this.threatEye = this.reactionGoal = this.reactionSample = null;
        this.alertUntil = this.reactAt = this.nextShare = this.nextReactionPlan = this.reactionProgress = 0;
        this.reacting = false;
        this.controllerCoverUntil = 0;
    }

    boolean alertedForHit(Player var1) {
        if (this.validTarget(var1) && !this.alertActive()) {
            Player player = this.trackedTarget == null ? null : Bukkit.getPlayer(this.trackedTarget);
            if (!this.validTarget(player) || this.lastSeen != null && !remembers(this.ticks, this.lastSeenTick, this.memoryTicks())) {
                double d0 = this.number("radius", 16.0);
                Location location = !this.siloSniper() && !this.suppressor() ? this.home : this.boss.getLocation();

                for (Player player1 : location.getWorld().getPlayers()) {
                    if (this.validTarget(player1) && player1.getLocation().distanceSquared(location) <= d0 * d0) {
                        this.nativeSight.remove(player1.getUniqueId());
                        this.awarenessSight.remove(player1.getUniqueId());
                        if (this.canSee(player1)) {
                            return true;
                        }
                    }
                }

                return false;
            } else {
                return true;
            }
        } else {
            return true;
        }
    }

    private void setThreat(Player var1, boolean var2) {
        boolean flag = !this.alertActive() || !var1.getUniqueId().equals(this.threatId);
        this.threatId = var1.getUniqueId();
        this.threatPosition = var1.getLocation().clone();
        this.threatEye = var1.getEyeLocation().clone();
        this.alertUntil = this.ticks + this.alertDuration();
        this.dormant = false;
        if (flag) {
            this.reactAt = this.ticks + (var2 ? 5 : 0);
            this.nextReactionPlan = this.ticks;
            this.reactionGoal = null;
            this.reactionSample = null;
        } else if (var2 && this.ticks >= this.nextReactionPlan) {
            this.reactionGoal = null;
        }
    }

    boolean recordAttack(Player var1, boolean var2) {
        EnemyChunkTickets.wake(this, this.core);
        if (!this.validTarget(var1)) {
            return false;
        }

        if (this.controller() && this.droneSearchTarget == null && this.droneDestination == null) {
            this.dronePendingTarget = var1.getUniqueId();
        }

        if (!this.reactionEnabled()) {
            return false;
        }

        if (this.suppressor() && var2) {
            this.suppressorAttacker = var1.getUniqueId();
            this.suppressorRetaliateUntil = this.ticks + 100;
        }

        this.setThreat(var1, true);
        if (!(this.alertRadius() <= 0.0) && ReactiveCombat.share(this.ticks, this.nextShare)) {
            this.nextShare = this.ticks + 100;
            return true;
        } else {
            return false;
        }
    }

    void receiveAllyAlert(Player var1) {
        EnemyChunkTickets.wake(this, this.core);
        if (this.reactionEnabled() && this.validTarget(var1)) {
            if (!this.alertActive() || var1.getUniqueId().equals(this.threatId)) {
                if (this.alertActive() || this.trackedTarget == null || this.trackedTarget.equals(var1.getUniqueId())) {
                    this.setThreat(var1, true);
                }
            }
        }
    }

    private boolean reactiveEngagement(Player var1, Location var2) {
        return this.alertActive()
            && this.validTarget(var1)
            && var1.getUniqueId().equals(this.threatId)
            && var2.distanceSquared(var1.getLocation()) <= Math.pow(this.number("range", 22.0), 2.0)
            && this.clearShot(var1);
    }

    private Player reactiveTarget(Location var1) {
        Player player = this.threatId == null ? null : Bukkit.getPlayer(this.threatId);
        return this.reactiveEngagement(player, var1) ? player : null;
    }

    private boolean reactionPoint(Location var1) {
        return var1 != null
                && var1.getWorld().equals(this.home.getWorld())
                && var1.getWorld().isChunkLoaded(var1.getBlockX() >> 4, var1.getBlockZ() >> 4)
                && var1.getWorld().getWorldBorder().isInside(var1)
            ? (this.siloSniper() ? this.sniperPostPoint(var1) : this.inArena(var1)) && this.core.reactionPoint(this.id(), this.home, var1)
            : false;
    }

    private boolean opaqueBetween(Location var1, Location var2) {
        Vector vector = var2.toVector().subtract(var1.toVector());
        double d0 = vector.length();
        if (d0 < 0.01) {
            return false;
        }

        for (double d1 = 0.0; d1 < d0; d1 += 8.0) {
            Location location = var1.clone().add(vector.clone().multiply(d1 / d0));
            if (!location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
                return false;
            }
        }

        RayTraceResult raytraceresult = var1.getWorld().rayTraceBlocks(var1, vector.normalize(), d0, FluidCollisionMode.NEVER, true);
        return raytraceresult != null && raytraceresult.getHitBlock() != null && !windowGlass(raytraceresult.getHitBlock().getType());
    }

    private boolean clearBetween(Location var1, Location var2) {
        Vector vector = var2.toVector().subtract(var1.toVector());
        double d0 = vector.length();
        if (d0 < 0.01) {
            return true;
        }

        for (double d1 = 0.0; d1 < d0; d1 += 8.0) {
            Location location = var1.clone().add(vector.clone().multiply(d1 / d0));
            if (!location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
                return false;
            }
        }

        return var1.getWorld().rayTraceBlocks(var1, vector.normalize(), d0, FluidCollisionMode.NEVER, true) == null;
    }

    private boolean sheltered(Location var1) {
        return this.threatEye != null
            && this.opaqueBetween(this.threatEye, var1.clone().add(0.0, this.boss.getEyeHeight(), 0.0))
            && this.opaqueBetween(this.threatEye, var1.clone().add(0.0, 0.6, 0.0));
    }

    private boolean reactionPath(Location var1, boolean var2, boolean var3) {
        if (this.reactionPoint(var1) && !(var1.distanceSquared(this.boss.getLocation()) < 1.0)) {
            PathResult pathresult = this.boss.getPathfinder().findPath(var1);
            if (pathresult != null
                && pathresult.canReachFinalPoint()
                && pathresult.getFinalPoint() != null
                && pathresult.getPoints().stream().allMatch(this::reactionPoint)) {
                Location location = pathresult.getFinalPoint();
                if (!this.reactionPoint(location) || location.distanceSquared(var1) > 2.25) {
                    return false;
                }

                if (var2 && !this.sheltered(location)) {
                    return false;
                }

                if (!var3
                    || !(location.distanceSquared(this.threatPosition) > Math.pow(this.number("range", 22.0), 2.0))
                        && this.clearBetween(this.threatEye, location.clone().add(0.0, this.boss.getEyeHeight(), 0.0))) {
                    if (!this.boss.getPathfinder().moveTo(pathresult, this.number("pace", 1.0))) {
                        return false;
                    }

                    this.reactionGoal = location.clone();
                    this.reactionSample = this.boss.getLocation();
                    this.reactionProgress = this.ticks;
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private boolean planApproach(Location var1) {
        double d0 = this.number("range", 22.0);
        Vector vector = this.horizontalAway(var1, this.threatPosition);
        Vector vector1 = new Vector(-vector.getZ(), 0.0, vector.getX());
        double d1 = !this.slugger() && this.reactionMode() != ReactiveCombat.Mode.RUSH
            ? Math.min(d0 * 0.8, Math.max(3.0, this.number("preferred", 10.0)))
            : Math.min(d0 * 0.7, 4.0);

        for (double d2 : new double[]{Math.max(d1, d0 * 0.85), d1}) {
            for (Vector vector2 : new Vector[]{vector, vector.clone().add(vector1).normalize(), vector.clone().subtract(vector1).normalize()}) {
                Location location = this.threatPosition.clone().add(vector2.clone().multiply(d2));
                if (this.reactionPath(location, false, true)) {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean planCover(Location var1) {
        Location location = this.siloSniper() ? this.home : var1;
        double[] adouble = this.siloSniper() ? new double[]{2.0, 3.5} : new double[]{3.0, 6.0, 10.0};
        Vector vector = this.horizontalAway(var1, this.threatPosition);
        double d0 = Math.atan2(vector.getZ(), vector.getX());
        int i = 0;

        for (double d1 : adouble) {
            for (int j = 0; j < 8; j++) {
                double d2 = d0 + (j % 2 == 0 ? j / 2 : -(j + 1) / 2) * Math.PI / 4.0;

                for (int k : new int[]{0, -1, 1}) {
                    Location location1 = location.clone().add(Math.cos(d2) * d1, k, Math.sin(d2) * d1);
                    if (this.reactionPoint(location1)
                        && !(location1.distanceSquared(var1) < 1.0)
                        && location1.getBlock().isPassable()
                        && location1.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()
                        && location1.clone().add(0.0, -0.2, 0.0).getBlock().getType().isSolid()
                        && this.sheltered(location1)) {
                        if (++i > 6) {
                            return false;
                        }

                        if (this.reactionPath(location1, true, false)) {
                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }

    private boolean retreatFallback(Location var1) {
        if (!this.siloSniper() && this.reactionMode() != ReactiveCombat.Mode.HOLD) {
            Vector vector = this.horizontalAway(var1, this.threatPosition);
            Vector vector1 = new Vector(-vector.getZ(), 0.0, vector.getX());

            for (Vector vector2 : new Vector[]{vector, vector.clone().add(vector1).normalize(), vector.clone().subtract(vector1).normalize()}) {
                if (this.reactionPath(var1.clone().add(vector2.multiply(4)), false, false)) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private boolean tickReaction(Location var1) {
        if (!this.alertActive()) {
            if (this.threatId != null) {
                if (this.threatId.equals(this.trackedTarget)) {
                    this.forget();
                }

                if (this.reacting) {
                    this.stopMotion();
                    this.motion = RangedSoldier.Motion.HOLD;
                    this.motionUntil = this.ticks;
                    this.nextPlan = this.ticks;
                }

                this.resetReaction();
            }

            return false;
        } else {
            Player player = Bukkit.getPlayer(this.threatId);
            if (!this.validTarget(player)) {
                if (this.reacting) {
                    this.stopMotion();
                }

                if (this.threatId.equals(this.trackedTarget)) {
                    this.forget();
                }

                this.resetReaction();
                return false;
            } else if (!this.siloSniper() || this.reloadUntil <= 0 && this.rounds > 0) {
                if ((!this.siloSniper() || this.sniperPostPoint(var1)) && (this.siloSniper() || this.inArena(var1))) {
                    if (this.motion != RangedSoldier.Motion.ROLL && (this.motion != RangedSoldier.Motion.RECOVER || this.ticks >= this.motionUntil)) {
                        boolean flag = var1.distanceSquared(player.getLocation()) <= this.reactionRange() * this.reactionRange() && this.canSee(player);
                        if (flag) {
                            this.threatPosition = player.getLocation().clone();
                            this.threatEye = player.getEyeLocation().clone();
                            this.alertUntil = this.ticks + this.alertDuration();
                        }

                        if (this.ticks < this.reactAt) {
                            this.dormant = false;
                            return true;
                        }

                        boolean flag1 = this.reactiveEngagement(player, var1);
                        if (this.siloSniper()) {
                            flag1 = flag
                                && this.home.distanceSquared(this.threatPosition) <= Math.pow(this.number("range", 45.0), 2.0)
                                && this.clearBetween(this.home.clone().add(0.0, this.boss.getEyeHeight(), 0.0), this.threatEye);
                        }

                        boolean flag2 = this.controller()
                            && ControllerCompanion.coverActive(
                                this.ticks, this.controllerCoverUntil, this.drone == null || this.droneDestination != null || this.droneSearchTarget != null
                            );
                        boolean flag3 = this.pursuitEnabled()
                            && this.home.distanceSquared(this.threatPosition) <= Math.pow(this.pursuitRadius() + this.number("range", 22.0), 2.0)
                            && var1.distanceSquared(this.threatPosition) <= this.reactionRange() * this.reactionRange();
                        ReactiveCombat.Decision reactivecombat$decision = ReactiveCombat.decide(this.reactionMode(), this.siloSniper(), flag2, flag1, flag3);
                        if (reactivecombat$decision == ReactiveCombat.Decision.ENGAGE) {
                            if (this.reacting) {
                                this.stopMotion();
                                this.reacting = false;
                                this.reactionGoal = null;
                                this.motion = RangedSoldier.Motion.HOLD;
                                this.motionUntil = this.ticks;
                                this.nextPlan = this.ticks;
                            }

                            this.trackedTarget = this.threatId;
                            this.lastSeen = this.threatPosition.clone();
                            this.lastSeenTick = this.ticks;
                            return false;
                        } else {
                            this.dormant = false;
                            if (!this.reacting) {
                                this.stopMotion();
                                this.reacting = true;
                                this.reactionGoal = null;
                                this.nextReactionPlan = this.ticks;
                            }

                            if (reactivecombat$decision == ReactiveCombat.Decision.HOLD) {
                                this.stopMotion();
                                this.motion = RangedSoldier.Motion.HOLD;
                                this.movementInfo = "alerted; holding position";
                                return true;
                            }

                            if (this.reactionGoal != null && this.boss.getPathfinder().hasPath() && var1.distanceSquared(this.reactionGoal) > 1.0) {
                                if (this.reactionSample == null || var1.distanceSquared(this.reactionSample) > 0.64) {
                                    this.reactionSample = var1.clone();
                                    this.reactionProgress = this.ticks;
                                }

                                if (this.ticks - this.reactionProgress < 40
                                    && (
                                        reactivecombat$decision == ReactiveCombat.Decision.APPROACH
                                                && this.motion == RangedSoldier.Motion.PURSUE
                                                && this.reactionGoal.distanceSquared(this.threatPosition) <= Math.pow(this.number("range", 22.0), 2.0)
                                            || this.motion == RangedSoldier.Motion.COVER && this.sheltered(this.reactionGoal)
                                    )) {
                                    return true;
                                }
                            }

                            if (reactivecombat$decision == ReactiveCombat.Decision.COVER && this.sheltered(var1)) {
                                this.stopMotion();
                                this.reactionGoal = null;
                                this.motion = RangedSoldier.Motion.COVER;
                                this.movementInfo = flag2 ? "hidden while waiting for drone" : "hidden from distant attacker";
                                return true;
                            } else if (this.ticks < this.nextReactionPlan) {
                                return true;
                            } else {
                                this.nextReactionPlan = this.ticks + Math.max(20, this.routeTicks()) + this.idleRoutePhase;
                                this.reactionGoal = null;
                                this.stopMotion();
                                if (reactivecombat$decision == ReactiveCombat.Decision.APPROACH && this.planApproach(var1)) {
                                    this.motion = RangedSoldier.Motion.PURSUE;
                                    this.movementInfo = "reactive approach to firing position";
                                    return true;
                                } else if (this.sheltered(var1) || this.planCover(var1)) {
                                    this.motion = RangedSoldier.Motion.COVER;
                                    this.movementInfo = flag2 ? "repositioning while drone unavailable" : "seeking line-of-sight cover";
                                    return true;
                                } else if ((!this.controller() || !(var1.distanceSquared(this.threatPosition) <= Math.pow(this.number("range", 22.0), 2.0)))
                                    && this.retreatFallback(var1)) {
                                    this.motion = RangedSoldier.Motion.COVER;
                                    this.movementInfo = "no reachable cover; falling back within leash";
                                    return true;
                                } else {
                                    this.motion = RangedSoldier.Motion.HOLD;
                                    this.movementInfo = "alerted; no safe route or cover";
                                    return true;
                                }
                            }
                        }
                    } else {
                        return false;
                    }
                } else {
                    this.reacting = false;
                    this.reactionGoal = null;
                    return false;
                }
            } else {
                return false;
            }
        }
    }

    private List<Player> targets(Location var1, double var2) {
        ArrayList arraylist = new ArrayList();

        for (Player player : this.tickPlayers) {
            if (!player.isDead()
                && player.getGameMode() == GameMode.SURVIVAL
                && player.getWorld().equals(var1.getWorld())
                && player.getLocation().distanceSquared(var1) <= var2 * var2) {
                arraylist.add(player);
            }
        }

        return arraylist;
    }

    void tick(List<Player> var1) {
        EnemyChunkTickets.navigation(this, this.core, var1);
        if (this.active && this.boss != null && !this.boss.isDead()) {
            if (this.boss.isValid()) {
                this.tickPlayers = var1;
                this.nativeSight.clear();
                this.awarenessSight.clear();
                this.shotSight.clear();
                this.ticks++;
                if (this.reloadUntil > 0 && this.ticks >= this.reloadUntil) {
                    this.rounds = this.magazine();
                    this.reloadUntil = 0;
                    this.nextShot = this.ticks;
                }

                Location location = this.boss.getLocation();
                double d0 = this.number("radius", this.sapper() ? 40.0 : 16.0);
                if (!location.getWorld().equals(this.home.getWorld())) {
                    if (this.grenadier()) {
                        this.clearGrenade();
                    }

                    if (this.praetorian()) {
                        this.clearPraetorianRockets();
                    }

                    if (this.controller()) {
                        this.clearDrone();
                        this.droneReady = this.ticks + 600;
                        this.deployUntil = 0;
                    }

                    this.dormant = false;
                    this.stopMotion();
                    this.forget();
                    this.resetReaction();
                    this.resetSuppressor();
                    this.boss.teleport(this.home);
                } else if (this.siloSniper()) {
                    if (!this.tickReaction(location)) {
                        this.tickSiloPost(location, d0);
                    }
                } else if (this.suppressor()) {
                    this.tickSuppressor(location, d0);
                } else {
                    if (this.guardian()) {
                        if (this.ticks < this.guardianTransitionUntil) {
                            this.stopMotion();
                            return;
                        }

                        this.tickGuardianFrags();
                        if (this.guardianSummonUntil > 0) {
                            this.tickGuardianSummon(location);
                            return;
                        }

                        if (this.guardianThrowUntil > 0) {
                            this.tickGuardianThrow(location);
                            return;
                        }
                    }

                    if (this.praetorian()) {
                        this.tickPraetorianRockets();
                        if (this.praetorianVolleyUntil > 0) {
                            this.tickPraetorianVolley(location);
                            return;
                        }
                    }

                    if (this.grenadier()) {
                        this.dormant = false;
                        this.tickGrenadeFlight();
                        if (!this.active || this.boss == null) {
                            return;
                        }

                        if (this.grenadeWarningUntil > 0) {
                            this.tickGrenadeWarning(location);
                            return;
                        }
                    }

                    if (this.controller()) {
                        Player player = this.controllerCloseTarget(location);
                        if (this.tickDrone(location, player != null)) {
                            this.dormant = false;
                            return;
                        }

                        if (player != null) {
                            this.controllerFightClose(player, location);
                            return;
                        }
                    }

                    if (this.sapper() || !this.tickReaction(location)) {
                        boolean flag2 = this.alertActive()
                            || this.reloadUntil > 0
                            || this.rounds <= 0
                            || this.sapperRocket != null
                            || this.sapperAim != null
                            || this.pushUntil > 0
                            || this.ticks < this.escapeUntil
                            || this.sapperCoverUntil > 0
                            || this.grenadeDisplay != null
                            || this.grenadeWarningUntil > 0
                            || this.praetorianVolleyUntil > 0
                            || !this.praetorianRockets.isEmpty()
                            || this.deployUntil > 0
                            || this.droneDestination != null
                            || this.droneSearchTarget != null;
                        this.dormant = false;
                        if (idleEligible(
                            this.pursuitEnabled(),
                            location.distanceSquared(this.home) <= 2.25,
                            this.motion == RangedSoldier.Motion.HOLD,
                            this.trackedTarget != null,
                            flag2,
                            false
                        )) {
                            boolean flag = false;

                            for (Player player1 : var1) {
                                if (this.validTarget(player1) && player1.getLocation().distanceSquared(this.home) <= d0 * d0) {
                                    flag = true;
                                    break;
                                }
                            }

                            if (!flag && !this.boss.getPathfinder().hasPath()) {
                                this.dormant = true;
                                this.motionUntil = this.ticks;
                                this.navSample = null;
                                this.movementInfo = "idle at spawn";
                                return;
                            }
                        }

                        if (this.sapper()) {
                            this.tickSapper(location);
                        } else {
                            Location location1 = location;
                            Player player2 = null;
                            if (this.pursuitEnabled()) {
                                if (!this.inArena(location)) {
                                    this.forget();
                                    this.returnHome(location);
                                    return;
                                }

                                if (this.trackedTarget != null) {
                                    Player player3 = Bukkit.getPlayer(this.trackedTarget);
                                    if (!this.validTarget(player3) || !this.inArena(player3.getLocation()) && !this.reactiveEngagement(player3, location)) {
                                        this.forget();
                                    } else {
                                        player2 = player3;
                                    }
                                }

                                if (player2 != null && this.canSee(player2)) {
                                    this.lastSeen = player2.getLocation().clone();
                                    this.lastSeenTick = this.ticks;
                                }

                                if (player2 != null && (this.lastSeen == null || !remembers(this.ticks, this.lastSeenTick, this.memoryTicks()))) {
                                    this.forget();
                                    player2 = null;
                                }

                                if (player2 == null) {
                                    player2 = this.targets(this.home, d0)
                                        .stream()
                                        .filter(this::canSee)
                                        .min(Comparator.comparingDouble(var1x -> var1x.getLocation().distanceSquared(location1)))
                                        .orElse(null);
                                    if (player2 != null) {
                                        this.trackedTarget = player2.getUniqueId();
                                        this.lastSeen = player2.getLocation().clone();
                                        this.lastSeenTick = this.ticks;
                                    }
                                }

                                if (player2 == null) {
                                    this.returnHome(location);
                                    return;
                                }

                                double d3 = location.distanceSquared(player2.getLocation());
                                double d1 = this.number("range", 22.0);
                                boolean flag1 = this.clearShot(player2);
                                if (!flag1
                                    || d3 > d1 * d1
                                    || this.slugger()
                                        && !this.reactiveEngagement(player2, location)
                                        && d3 > Math.pow(Math.min(this.number("preferred", 4.0), d1), 2.0)) {
                                    this.routeTo(location, this.lastSeen, RangedSoldier.Motion.PURSUE, "pursuing last visible location");
                                    return;
                                }

                                if (this.motion == RangedSoldier.Motion.PURSUE
                                    || this.motion == RangedSoldier.Motion.RETURN
                                    || this.motion == RangedSoldier.Motion.COVER) {
                                    this.stopMotion();
                                    this.motion = RangedSoldier.Motion.HOLD;
                                    this.motionUntil = this.ticks;
                                    this.nextPlan = this.ticks;
                                    this.navSample = null;
                                }
                            } else {
                                if (location.distanceSquared(this.home) > d0 * d0) {
                                    this.stopMotion();
                                    this.forget();
                                    this.boss.teleport(this.home);
                                    return;
                                }

                                if (this.motion == RangedSoldier.Motion.PURSUE || this.motion == RangedSoldier.Motion.RETURN) {
                                    this.stopMotion();
                                    this.motion = RangedSoldier.Motion.HOLD;
                                    this.motionUntil = this.ticks;
                                }

                                player2 = this.reactiveTarget(location);
                                if (player2 == null) {
                                    player2 = this.targets(this.home, d0)
                                        .stream()
                                        .min(Comparator.comparingDouble(var1x -> var1x.getLocation().distanceSquared(location1)))
                                        .orElse(null);
                                }

                                if (player2 == null) {
                                    this.forget();
                                    this.stopMotion();
                                    this.motion = RangedSoldier.Motion.HOLD;
                                    return;
                                }

                                if (!player2.getUniqueId().equals(this.trackedTarget)) {
                                    this.trackedTarget = player2.getUniqueId();
                                    if (this.motion != RangedSoldier.Motion.ROLL && this.motion != RangedSoldier.Motion.RECOVER) {
                                        this.stopMotion();
                                        this.motion = RangedSoldier.Motion.HOLD;
                                        this.motionUntil = this.ticks + 12;
                                    }
                                }
                            }

                            double d4 = this.number("range", 22.0);
                            boolean flag3 = this.clearShot(player2);
                            double d2 = player2.getLocation().distanceSquared(location);
                            if (this.guardianSupportSummonReady()) {
                                this.beginGuardianSummon(location);
                            } else if (!this.guardianMelee(player2, location, Math.sqrt(d2))) {
                                if (this.guardianGrenadesReady(player2, location, d2, flag3)) {
                                    this.beginGuardianGrenades(player2, location);
                                } else if (!this.praetorianKick(player2, location, Math.sqrt(d2))) {
                                    if (this.praetorianRocketsReady(player2, location, d2, flag3)) {
                                        this.beginPraetorianVolley(player2, location);
                                    } else if (this.grenadier()
                                        && GrenadierAttack.eligible(
                                            this.ticks,
                                            this.grenadeReady,
                                            flag3,
                                            Math.sqrt(d2),
                                            this.reloadUntil > 0 || this.rounds <= 0 || this.motion == RangedSoldier.Motion.ROLL || this.grenadeDisplay != null
                                        )) {
                                        this.beginGrenade(player2, location);
                                    } else if (!this.moveTactically(player2, location, Math.sqrt(d2), flag3, d4)) {
                                        if ((this.motion == RangedSoldier.Motion.HOLD || this.motion == RangedSoldier.Motion.RECOVER)
                                            && (this.rollCount == 0 || this.ticks >= this.rollStart + 20)
                                            && flag3
                                            && d2 <= d4 * d4) {
                                            Vector vector = player2.getLocation().toVector().subtract(location.toVector());
                                            float f = (float)Math.toDegrees(Math.atan2(-vector.getX(), vector.getZ()));
                                            this.boss.setRotation(f, 0.0F);
                                            this.boss.setBodyYaw(f);
                                            this.boss.lookAt(player2);
                                            if (this.reloadUntil == 0 && this.ticks >= this.nextShot) {
                                                if (this.rounds > 0) {
                                                    this.rounds--;
                                                    this.shotsFired++;
                                                    this.lastFireTick = this.ticks;
                                                    this.nextShot = this.ticks
                                                        + (
                                                            this.guardian()
                                                                ? GuardianPhaseHealth.shotDelay(this.number("interval", 13.333333333333334), this.shotsFired)
                                                                : (int)this.number("interval", 14.0)
                                                        );
                                                    this.shoot(player2);
                                                }

                                                if (this.rounds <= 0) {
                                                    this.reloadCount++;
                                                    this.reloadUntil = this.ticks + (int)this.number("reload", 30.0);
                                                    this.animate("reload");

                                                    try {
                                                        location.getWorld().playSound(location, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.9F, 0.8F);
                                                    } catch (RuntimeException | LinkageError runtimeexception) {
                                                        this.effectFailure(runtimeexception);
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    boolean guardian() {
        return this.id().equals("silo_guardian");
    }

    private double guardianDamage() {
        return this.guardianPhaseTwo ? this.number("damage", 2.5) * this.number("phase-two-damage-multiplier", 1.5) : this.number("damage", 2.5);
    }

    private void clearGuardianFrags() {
        for (RangedSoldier.GuardianFrag rangedsoldier$guardianfrag : this.guardianFrags) {
            if (rangedsoldier$guardianfrag.display() != null) {
                rangedsoldier$guardianfrag.display().remove();
            }
        }

        this.guardianFrags.clear();
        this.guardianGrenadeCenter = null;
        this.guardianThrowUntil = 0;
    }

    private boolean guardianSupportSummonReady() {
        return this.guardian() && !this.guardianPhaseTwo && this.guardianSummonUntil == 0 && this.ticks >= this.guardianNextSupport;
    }

    private void beginGuardianSummon(Location var1) {
        this.stopMotion();
        this.motion = RangedSoldier.Motion.AIM;
        this.movementInfo = "summoning support guards";
        this.guardianSummonUntil = this.ticks + 60;
        this.guardianNextSupport = this.ticks + (int)this.number("guard-summon-cooldown", 45.0) * 20;
        this.nextShot = Math.max(this.nextShot, this.guardianSummonUntil);
        this.animate("summon");
        var1.getWorld().playSound(var1, "rustfall:guardian.alarm", SoundCategory.HOSTILE, 1.4F, 1.0F);
    }

    private void tickGuardianSummon(Location var1) {
        this.stopMotion();
        this.motion = RangedSoldier.Motion.AIM;
        this.movementInfo = "summoning support guards";
        int i = 60 - (this.guardianSummonUntil - this.ticks);
        if (guardianSummonShot(i)) {
            this.guardianSummonFire(var1);
        }

        if (this.ticks >= this.guardianSummonUntil) {
            this.guardianSummonUntil = 0;
            this.motion = RangedSoldier.Motion.HOLD;
            this.motionUntil = this.ticks + 8;
            this.nextPlan = this.ticks + 8;
            var list = this.core.getConfig().getStringList(this.BASE + "support-ids");
            int j = Math.max(1, (int)this.number("guard-summon-count", 2.0));
            int k = 0;

            for (int l = 0; l < j; l++) {
                Location location = var1.clone().add((this.random.nextDouble() - 0.5) * 6.0, 0.0, (this.random.nextDouble() - 0.5) * 6.0);
                location.setY(this.home.getY());

                for (String s : list) {
                    if (this.core.spawnSupportEnemy(s, location)) {
                        k++;
                        break;
                    }
                }
            }

            this.say(k > 0 ? "Silo Guardian calls in reinforcements!" : "Silo Guardian calls for reinforcements, but no reinforcement point is available.");
        }
    }

    static boolean guardianSummonShot(int var0) {
        return var0 == 25 || var0 == 41;
    }

    private Location guardianMuzzle(Location var1, boolean var2) {
        AttributeInstance attributeinstance = this.boss.getAttribute(Attribute.SCALE);
        double d0 = attributeinstance == null ? 1.0 : attributeinstance.getValue();
        Location location = var1.clone();
        location.setPitch(0.0F);
        Vector vector = location.getDirection().setY(0).normalize();
        return location.add(vector.multiply((var2 ? 0.72 : 1.5) * d0)).add(0.0, (var2 ? 2.24 : 1.29) * d0, 0.0);
    }

    private void guardianGunSound(Location var1) {
        RifleAudio.play(var1, SoundCategory.HOSTILE, 1.8F);
    }

    private void guardianSummonFire(Location var1) {
        Location location = this.guardianMuzzle(var1, true);
        World world = location.getWorld();
        this.guardianGunSound(location);
        world.spawnParticle(Particle.FLAME, location, 12, 0.1, 0.13, 0.1, 0.025);
        world.spawnParticle(Particle.SMOKE, location, 10, 0.1, 0.18, 0.1, 0.025);
        Location location1 = var1.clone();
        location1.setPitch(0.0F);
        Vector vector = location1.getDirection().multiply(0.38).setY(0.92).normalize();

        for (double d0 = 0.18; d0 <= 1.8; d0 += 0.27) {
            Location location2 = location.clone().add(vector.clone().multiply(d0));
            if (!location2.getBlock().isPassable()) {
                break;
            }

            world.spawnParticle(Particle.FLAME, location2, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private boolean guardianMelee(Player var1, Location var2, double var3) {
        if (this.guardian() && !(var3 > 4.0) && this.ticks >= this.guardianNextMelee && this.clearShot(var1)) {
            this.guardianNextMelee = this.ticks + (this.guardianPhaseTwo ? 40 : 25);
            this.stopMotion();
            this.motion = RangedSoldier.Motion.PUSH;
            this.motionUntil = this.ticks + 10;
            this.nextPlan = this.ticks + 10;
            this.boss.lookAt(var1);
            this.animate("push");
            double d0 = (this.guardianPhaseTwo ? 3.0 : 1.5) * 1.75;
            double d1 = var1.getHealth() + var1.getAbsorptionAmount();
            int i = var1.getNoDamageTicks();
            this.shotTarget = var1;
            this.shotEvent = null;
            this.scriptedDamage = true;

            try {
                var1.setNoDamageTicks(0);
                var1.damage(d0, this.boss);
            } finally {
                this.scriptedDamage = false;
                this.shotTarget = null;
            }

            if (d1 <= var1.getHealth() + var1.getAbsorptionAmount()) {
                var1.setNoDamageTicks(Math.max(i, var1.getNoDamageTicks()));
            } else if (!var1.isDead()) {
                BubbleShields.playerVelocity(
                    var1, this.horizontalAway(var1.getLocation(), var2).multiply(this.guardianPhaseTwo ? 1.05 : 1.35).setY(this.guardianPhaseTwo ? 0.28 : 0.32)
                );
            }

            var2.getWorld().playSound(var2, Sound.ENTITY_ZOGLIN_ATTACK, 1.2F, this.guardianPhaseTwo ? 0.75F : 0.9F);
            this.lastShot = (this.guardianPhaseTwo ? "shield bash: " : "punch: ") + var1.getName();
            return true;
        } else {
            return false;
        }
    }

    private boolean guardianGrenadesReady(Player var1, Location var2, double var3, boolean var5) {
        return this.guardian()
            && this.guardianPhaseTwo
            && this.guardianThrowUntil == 0
            && this.guardianFrags.isEmpty()
            && this.ticks >= this.guardianNextGrenade
            && var5
            && var3 >= 6.0
            && var3 <= Math.pow(this.number("range", 30.0), 2.0);
    }

    private void beginGuardianGrenades(Player var1, Location var2) {
        this.stopMotion();
        this.motion = RangedSoldier.Motion.AIM;
        this.movementInfo = "preparing frag cluster";
        this.guardianGrenadeCenter = var1.getLocation().clone();
        this.guardianThrowUntil = this.ticks + 80;
        this.nextShot = Math.max(this.nextShot, this.guardianThrowUntil);
        this.animate("grenade_aim");
        var2.getWorld().playSound(var2, Sound.ITEM_ARMOR_EQUIP_IRON, 1.2F, 0.7F);
    }

    private void tickGuardianThrow(Location var1) {
        this.stopMotion();
        this.motion = RangedSoldier.Motion.AIM;
        this.movementInfo = "tossing frag grenades";
        this.boss.lookAt(this.guardianGrenadeCenter == null ? var1 : this.guardianGrenadeCenter);
        if (this.ticks >= this.guardianThrowUntil) {
            this.guardianThrowUntil = 0;
            this.motion = RangedSoldier.Motion.HOLD;
            this.motionUntil = this.ticks + 5;
            this.nextPlan = this.ticks + 5;
            this.guardianNextGrenade = this.ticks + (int)this.number("grenade-cooldown", 10.0) * 20;
            int i = Math.max(1, (int)this.number("grenade-count", 3.0));
            int j = (int)this.number("grenade-fuse", 2.0) * 20;
            World world = var1.getWorld();

            for (int k = 0; k < i; k++) {
                double d0 = this.random.nextDouble() * Math.PI * 2.0;
                double d1 = 2.0 + this.random.nextDouble() * 4.0;
                Location location = this.guardianGrenadeCenter.clone().add(Math.cos(d0) * d1, 0.0, Math.sin(d0) * d1);
                location.setY(this.guardianGrenadeCenter.getY());

                while (
                    location.getBlockY() > world.getMinHeight() + 1
                        && location.getBlock().isPassable()
                        && !location.clone().add(0.0, -1.0, 0.0).getBlock().getType().isSolid()
                ) {
                    location.subtract(0.0, 1.0, 0.0);
                }

                while (location.getBlockY() < world.getMaxHeight() - 2 && !location.clone().add(0.0, -1.0, 0.0).getBlock().getType().isSolid()) {
                    location.add(0.0, 1.0, 0.0);
                }

                location = location.getBlock().getLocation().add(0.5, 1.0, 0.5);
                ItemStack itemstack = new ItemStack(Material.PAPER);
                ItemMeta itemmeta = itemstack.getItemMeta();
                itemmeta.setItemModel(new NamespacedKey("rustfall", "projectile/silo_frag"));
                itemstack.setItemMeta(itemmeta);
                ItemDisplay itemdisplay = world.spawn(location, ItemDisplay.class, var1x -> {
                    var1x.setItemStack(itemstack);
                    var1x.setItemDisplayTransform(ItemDisplayTransform.FIXED);
                    var1x.setPersistent(false);
                    var1x.setTeleportDuration(1);
                });
                this.guardianFrags.add(new RangedSoldier.GuardianFrag(itemdisplay, location.clone(), this.ticks + j));
                world.playSound(location, Sound.ENTITY_SNOWBALL_THROW, 0.7F, 0.75F);
            }

            this.animate("grenade_fire");
            world.playSound(var1, Sound.ENTITY_WITHER_SHOOT, 1.4F, 0.55F);
        }
    }

    private void tickGuardianFrags() {
        if (!this.guardianFrags.isEmpty()) {
            Iterator iterator = this.guardianFrags.iterator();

            while (iterator.hasNext()) {
                RangedSoldier.GuardianFrag rangedsoldier$guardianfrag = (RangedSoldier.GuardianFrag)iterator.next();
                if (rangedsoldier$guardianfrag.display() != null && rangedsoldier$guardianfrag.display().isValid()) {
                    if (this.ticks < rangedsoldier$guardianfrag.explodeAt()) {
                        rangedsoldier$guardianfrag.display()
                            .getWorld()
                            .spawnParticle(Particle.SMOKE, rangedsoldier$guardianfrag.at().clone().add(0.0, 0.1, 0.0), 1, 0.02, 0.02, 0.02, 0.0);
                    } else {
                        this.explodeGuardianFrag(rangedsoldier$guardianfrag.at());
                        rangedsoldier$guardianfrag.display().remove();
                        iterator.remove();
                    }
                } else {
                    iterator.remove();
                }
            }
        }
    }

    private void explodeGuardianFrag(Location var1) {
        World world = var1.getWorld();

        for (Entity entity : world.getNearbyEntities(var1, 4.0, 4.0, 4.0)) {
            if (entity instanceof Player player && this.validTarget(player)) {
                Vector vector = player.getBoundingBox().getCenter().subtract(var1.toVector());
                double d0 = vector.length();
                if (!(d0 > 4.0) && (!(d0 > 0.01) || world.rayTraceBlocks(var1, vector.normalize(), d0, FluidCollisionMode.NEVER, true) == null)) {
                    double d1 = Math.max(0.0, 6.0 - d0 * 1.2) * 1.75;
                    if (!(d1 <= 0.0)) {
                        int i = player.getNoDamageTicks();
                        double d2 = player.getHealth() + player.getAbsorptionAmount();
                        this.shotTarget = player;
                        this.scriptedDamage = true;
                        this.shotEvent = null;

                        try {
                            player.setNoDamageTicks(0);
                            player.damage(d1, DamageSource.builder(DamageType.EXPLOSION).withDirectEntity(this.boss).withCausingEntity(this.boss).build());
                        } finally {
                            this.scriptedDamage = false;
                            this.shotTarget = null;
                        }

                        if (d2 <= player.getHealth() + player.getAbsorptionAmount()) {
                            player.setNoDamageTicks(Math.max(i, player.getNoDamageTicks()));
                        }
                    }
                }
            }
        }

        world.spawnParticle(Particle.EXPLOSION_EMITTER, var1, 1);
        world.spawnParticle(Particle.SMOKE, var1, 30, 0.45, 0.2, 0.45, 0.02);
        world.playSound(var1, Sound.ENTITY_GENERIC_EXPLODE, 2.2F, 1.05F);
        this.lastShot = "frag grenade detonation";
    }

    double displayHealth() {
        return this.boss == null ? 0.0 : this.boss.getHealth() + (this.guardian() ? this.guardianReserve : 0.0);
    }

    double healthFraction() {
        if (this.boss == null) {
            return 0.0;
        }

        AttributeInstance attributeinstance = this.boss.getAttribute(Attribute.MAX_HEALTH);
        double d0 = this.guardian() ? this.guardianPhaseMax : (attributeinstance == null ? 0.0 : attributeinstance.getValue());
        return d0 <= 0.0 ? 0.0 : Math.clamp(this.displayHealth() / d0, 0.0, 1.0);
    }

    String healthBarName() {
        return this.guardian()
            ? this.name() + " — Phase " + (this.guardianPhaseTwo ? "2" : "1") + " | " + Math.round(this.displayHealth()) + " HP"
            : this.name();
    }

    private double beginGuardianPhaseTwo() {
        this.guardianPhaseTwo = true;
        this.guardianSummonUntil = 0;
        this.clearGuardianFrags();
        this.stopMotion();
        this.motion = RangedSoldier.Motion.HOLD;
        this.guardianTransitionUntil = this.motionUntil = this.ticks + 50;
        this.nextShot = Math.max(this.nextShot, this.guardianTransitionUntil);
        this.trackedTarget = null;
        this.lastSeen = null;
        this.reloadUntil = 0;
        this.rounds = this.magazine();
        this.guardianPhaseMax = Math.max(1.0, this.number("phase-two-health", 2000.0));
        this.attr(this.boss, Attribute.MAX_HEALTH, Math.min(1000.0, this.guardianPhaseMax));
        GuardianPhaseHealth.Pool guardianphasehealth$pool = GuardianPhaseHealth.split(
            this.guardianPhaseMax, this.boss.getAttribute(Attribute.MAX_HEALTH).getValue()
        );
        this.guardianReserve = guardianphasehealth$pool.reserve();
        this.guardianNextGrenade = this.ticks + 80;
        this.guardianNextMelee = this.ticks + 50;
        return guardianphasehealth$pool.nativeHealth();
    }

    private void announceGuardianPhaseTwo() {
        this.animate("enrage");
        this.boss.getWorld().playSound(this.boss.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 2.0F, 0.75F);
        this.say("Silo Guardian enters an enraged second phase!");
    }

    boolean absorbPhaseTransition(EntityDamageEvent var1) {
        if (this.guardian() && this.boss != null && var1.getEntity().equals(this.boss) && !var1.isCancelled()) {
            double d0 = var1.getFinalDamage();
            double d1 = this.boss.getHealth();
            if (d0 <= 0.0) {
                return false;
            }

            if (this.guardianPhaseTwo && this.ticks < this.guardianTransitionUntil) {
                var1.setCancelled(true);
                return true;
            }

            if (!this.guardianPhaseTwo && d0 >= d1 + this.guardianReserve) {
                var1.setCancelled(true);
                double d2 = this.beginGuardianPhaseTwo();
                this.boss.setHealth(d2);
                EnemyChunkTickets.captureHealth(this);
                this.announceGuardianPhaseTwo();
                return true;
            }

            if (GuardianPhaseHealth.intercept(d1, this.guardianReserve, d0)) {
                GuardianPhaseHealth.Pool guardianphasehealth$pool = GuardianPhaseHealth.afterHit(
                    d1, this.guardianReserve, d0, this.boss.getAttribute(Attribute.MAX_HEALTH).getValue()
                );
                var1.setCancelled(true);
                this.guardianReserve = guardianphasehealth$pool.reserve();
                this.boss.setHealth(guardianphasehealth$pool.nativeHealth());
                EnemyChunkTickets.captureHealth(this);
                return true;
            }

            if (this.guardianPhaseTwo && d0 >= d1 + this.guardianReserve) {
                this.guardianReserve = 0.0;
            }

            return false;
        } else {
            return false;
        }
    }

    boolean preventGuardianDeath(EntityDeathEvent var1) {
        if (!this.guardian() || this.boss == null || !var1.getEntity().equals(this.boss) || var1.isCancelled()) {
            return false;
        }

        if (!this.guardianPhaseTwo && this.guardianReserve <= 0.0) {
            double d2 = this.beginGuardianPhaseTwo();
            double d3 = d2;
            var1.setReviveHealth(d3);
            EnemyChunkTickets.captureRevive(this, d3);
            var1.setCancelled(true);
            var1.setShouldPlayDeathSound(false);
            var1.getDrops().clear();
            var1.setDroppedExp(0);
            Bukkit.getScheduler().runTask(this.core, () -> {
                if (this.active && this.boss != null && this.guardianPhaseTwo && !this.boss.isDead()) {
                    this.announceGuardianPhaseTwo();
                }
            });
            return true;
        }

        if (this.ticks >= this.guardianTransitionUntil && !(this.guardianReserve > 0.0)) {
            return false;
        }

        double d0 = this.boss.getAttribute(Attribute.MAX_HEALTH).getValue();
        GuardianPhaseHealth.Pool guardianphasehealth$pool = GuardianPhaseHealth.split(
            this.ticks < this.guardianTransitionUntil ? this.guardianPhaseMax : this.guardianReserve, d0
        );
        this.guardianReserve = guardianphasehealth$pool.reserve();
        double d1 = guardianphasehealth$pool.nativeHealth();
        var1.setReviveHealth(d1);
        EnemyChunkTickets.captureRevive(this, d1);
        var1.setCancelled(true);
        var1.setShouldPlayDeathSound(false);
        var1.getDrops().clear();
        var1.setDroppedExp(0);
        return true;
    }

    private boolean praetorian() {
        return this.id().equals("praetorian");
    }

    private void clearPraetorianRockets() {
        for (RangedSoldier.PraetorianRocket rangedsoldier$praetorianrocket : this.praetorianRockets) {
            if (rangedsoldier$praetorianrocket.display() != null) {
                rangedsoldier$praetorianrocket.display().remove();
            }
        }

        this.praetorianRockets.clear();
        this.praetorianVolleyBudget.reset();
        this.praetorianVolleyCenter = null;
        this.praetorianVolleyUntil = 0;
    }

    private Location praetorianGunMuzzle(Location var1) {
        AttributeInstance attributeinstance = this.boss.getAttribute(Attribute.SCALE);
        double d0 = attributeinstance == null ? 1.0 : attributeinstance.getValue();
        Location location = var1.clone();
        location.setPitch(0.0F);
        Vector vector = location.getDirection().setY(0);
        if (vector.lengthSquared() < 0.001) {
            vector = new Vector(0, 0, 1);
        }

        vector.normalize();
        new Vector(-vector.getZ(), 0.0, vector.getX());
        return location.add(vector.multiply(1.33 * d0)).add(0.0, 1.22 * d0, 0.0);
    }

    private Location praetorianRocketPod(Location var1) {
        AttributeInstance attributeinstance = this.boss.getAttribute(Attribute.SCALE);
        double d0 = attributeinstance == null ? 1.0 : attributeinstance.getValue();
        Location location = var1.clone();
        location.setPitch(0.0F);
        Vector vector = location.getDirection().setY(0);
        if (vector.lengthSquared() < 0.001) {
            vector = new Vector(0, 0, 1);
        }

        vector.normalize();
        Vector vector1 = new Vector(-vector.getZ(), 0.0, vector.getX());
        return location.add(vector1.multiply(-0.4 * d0)).add(vector.multiply(0.28 * d0)).add(0.0, 1.71 * d0, 0.0);
    }

    private boolean praetorianKick(Player var1, Location var2, double var3) {
        if (this.praetorian() && !(var3 > 4.0) && this.ticks >= this.praetorianNextKick && this.clearShot(var1)) {
            this.praetorianNextKick = this.ticks + (int)this.number("kick-cooldown", 2.0) * 20;
            this.stopMotion();
            this.motion = RangedSoldier.Motion.PUSH;
            this.motionUntil = this.ticks + 10;
            this.nextPlan = this.ticks + 10;
            this.boss.lookAt(var1);
            this.animate("push");
            double d0 = 1.5;
            double d1 = var1.getHealth() + var1.getAbsorptionAmount();
            int i = var1.getNoDamageTicks();
            this.shotTarget = var1;
            this.shotEvent = null;
            this.scriptedDamage = true;

            try {
                var1.setNoDamageTicks(0);
                var1.damage(d0, this.boss);
            } finally {
                this.scriptedDamage = false;
                this.shotTarget = null;
            }

            if (d1 <= var1.getHealth() + var1.getAbsorptionAmount()) {
                var1.setNoDamageTicks(Math.max(i, var1.getNoDamageTicks()));
            }

            BubbleShields.playerVelocity(var1, this.horizontalAway(var1.getLocation(), var2).multiply(1.18).setY(0.3));
            var2.getWorld().playSound(var2, Sound.ENTITY_ZOGLIN_ATTACK, 1.15F, 0.75F);
            this.lastShot = "kick: " + var1.getName();
            return true;
        } else {
            return false;
        }
    }

    private boolean praetorianRocketsReady(Player var1, Location var2, double var3, boolean var5) {
        return this.praetorian()
            && this.praetorianVolleyUntil == 0
            && this.praetorianRockets.isEmpty()
            && this.ticks >= this.praetorianNextRocket
            && var5
            && var3 >= 49.0
            && var3 <= Math.pow(this.number("range", 26.0), 2.0);
    }

    private void beginPraetorianVolley(Player var1, Location var2) {
        this.stopMotion();
        this.motion = RangedSoldier.Motion.AIM;
        this.movementInfo = "arming rocket pod";
        this.praetorianVolleyCenter = var1.getLocation().clone();
        this.praetorianVolleyUntil = this.ticks + 20;
        this.nextShot = Math.max(this.nextShot, this.praetorianVolleyUntil + 10);
        this.animate("rocket_aim");
        var2.getWorld().playSound(var2, Sound.ITEM_ARMOR_EQUIP_IRON, 1.0F, 0.65F);
    }

    private Location praetorianImpactPoint(Location var1, double var2, double var4) {
        World world = var1.getWorld();
        Location location = var1.clone().add(Math.cos(var2) * var4, 0.0, Math.sin(var2) * var4);

        while (
            location.getBlockY() > world.getMinHeight() + 1
                && location.getBlock().isPassable()
                && !location.clone().add(0.0, -1.0, 0.0).getBlock().getType().isSolid()
        ) {
            location.subtract(0.0, 1.0, 0.0);
        }

        while (location.getBlockY() < world.getMaxHeight() - 2 && !location.clone().add(0.0, -1.0, 0.0).getBlock().getType().isSolid()) {
            location.add(0.0, 1.0, 0.0);
        }

        return location.getBlock().getLocation().add(0.5, 1.0, 0.5);
    }

    private void tickPraetorianVolley(Location var1) {
        this.stopMotion();
        this.motion = RangedSoldier.Motion.AIM;
        this.movementInfo = "rocket volley";
        this.boss.lookAt(this.praetorianVolleyCenter == null ? var1 : this.praetorianVolleyCenter);
        if (this.ticks >= this.praetorianVolleyUntil) {
            this.praetorianVolleyUntil = 0;
            this.motion = RangedSoldier.Motion.HOLD;
            this.motionUntil = this.ticks + 8;
            this.nextPlan = this.ticks + 8;
            this.praetorianNextRocket = this.ticks + (int)this.number("rocket-cooldown", 25.0) * 20;
            this.praetorianVolleyBudget.reset();
            int i = Math.max(1, (int)this.number("rocket-count", 6.0));
            double d0 = Math.max(0.6, this.number("rocket-speed", 1.35));
            Location location = this.praetorianRocketPod(this.boss.getLocation());
            World world = var1.getWorld();
            ItemStack itemstack = new ItemStack(Material.PAPER);
            ItemMeta itemmeta = itemstack.getItemMeta();
            itemmeta.setItemModel(new NamespacedKey("rustfall", "projectile/rocket"));
            itemstack.setItemMeta(itemmeta);
            double d1 = this.random.nextDouble() * Math.PI * 2.0;

            for (int j = 0; j < i; j++) {
                double d2 = 1.6 + this.random.nextDouble() * 3.2;
                Location location1 = this.praetorianImpactPoint(this.praetorianVolleyCenter, d1 + (Math.PI * 2) * j / i, d2);
                Vector vector = location1.toVector().subtract(location.toVector());
                if (!(vector.lengthSquared() < 0.01)) {
                    vector.normalize().multiply(d0);
                    ItemDisplay itemdisplay = world.spawn(location, ItemDisplay.class, var1x -> {
                        var1x.setItemStack(itemstack);
                        var1x.setItemDisplayTransform(ItemDisplayTransform.FIXED);
                        var1x.setPersistent(false);
                        var1x.setTeleportDuration(1);
                    });
                    this.praetorianRockets.add(new RangedSoldier.PraetorianRocket(itemdisplay, location.clone(), vector, location1, 0));
                    world.playSound(location, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.9F, 0.72F + this.random.nextFloat() * 0.18F);
                }
            }

            this.animate("rocket_fire");
            world.playSound(var1, Sound.ENTITY_WITHER_SHOOT, 1.2F, 0.9F);
        }
    }

    private void tickPraetorianRockets() {
        if (!this.praetorianRockets.isEmpty()) {
            ListIterator listiterator = this.praetorianRockets.listIterator();

            while (listiterator.hasNext()) {
                RangedSoldier.PraetorianRocket rangedsoldier$praetorianrocket = (RangedSoldier.PraetorianRocket)listiterator.next();
                ItemDisplay itemdisplay = rangedsoldier$praetorianrocket.display();
                Location location = rangedsoldier$praetorianrocket.pos();
                if (itemdisplay != null && itemdisplay.isValid()) {
                    World world = location.getWorld();
                    Vector vector = rangedsoldier$praetorianrocket.velocity();
                    Location location1 = location.clone().add(vector);
                    if (rangedsoldier$praetorianrocket.life() <= 60
                        && !(location1.getY() < world.getMinHeight())
                        && !(location1.getY() >= world.getMaxHeight())
                        && world.getWorldBorder().isInside(location1)
                        && world.isChunkLoaded(location1.getBlockX() >> 4, location1.getBlockZ() >> 4)) {
                        RayTraceResult raytraceresult = world.rayTrace(
                            location,
                            vector,
                            vector.length(),
                            FluidCollisionMode.NEVER,
                            true,
                            0.22,
                            var1x -> var1x instanceof Player player && this.validTarget(player)
                        );
                        double d0 = raytraceresult == null ? vector.length() : raytraceresult.getHitPosition().distance(location.toVector());
                        Vector vector1 = vector.clone().normalize();

                        for (double d1 = 0.0; d1 < Math.max(0.01, d0); d1 += 0.45) {
                            Location location2 = location.clone().add(vector1.clone().multiply(d1));
                            world.spawnParticle(Particle.FLAME, location2, 1, 0.01, 0.01, 0.01, 0.002);
                            if (d1 == 0.0) {
                                world.spawnParticle(Particle.SMOKE, location2, 1, 0.01, 0.01, 0.01, 0.0);
                            }
                        }

                        Location location3 = null;
                        if (raytraceresult != null) {
                            location3 = raytraceresult.getHitPosition().toLocation(world);
                        } else if (location1.distanceSquared(rangedsoldier$praetorianrocket.target()) <= Math.max(1.0, vector.length() * vector.length() * 1.4)
                            )
                         {
                            location3 = rangedsoldier$praetorianrocket.target().clone();
                        }

                        if (location3 != null) {
                            itemdisplay.remove();
                            listiterator.remove();
                            this.explodePraetorianRocket(location3);
                        } else {
                            itemdisplay.teleport(location1);
                            listiterator.set(
                                new RangedSoldier.PraetorianRocket(
                                    itemdisplay, location1, vector, rangedsoldier$praetorianrocket.target(), rangedsoldier$praetorianrocket.life() + 1
                                )
                            );
                        }
                    } else {
                        itemdisplay.remove();
                        listiterator.remove();
                    }
                } else {
                    listiterator.remove();
                }
            }
        }
    }

    private void explodePraetorianRocket(Location var1) {
        World world = var1.getWorld();
        double d0 = Math.max(2.0, this.number("rocket-blast-radius", 3.5));
        double d1 = Math.max(0.25, Math.min(d0, this.number("rocket-full-damage-radius", 2.0)));
        double d2 = this.number("rocket-max-damage", 3.0);

        for (Entity entity : world.getNearbyEntities(var1, d0, d0, d0)) {
            if (entity instanceof Player player && this.validTarget(player)) {
                Vector vector = player.getBoundingBox().getCenter().subtract(var1.toVector());
                double d3 = vector.length();
                if (!(d3 > d0) && (!(d3 > 0.01) || world.rayTraceBlocks(var1, vector.clone().normalize(), d3, FluidCollisionMode.NEVER, true) == null)) {
                    double d4 = d3 <= d1 ? d2 : d2 * Math.max(0.0, 1.0 - (d3 - d1) / Math.max(0.001, d0 - d1));
                    d4 = this.praetorianVolleyBudget.take(player.getUniqueId(), d4, this.number("rocket-volley-cap", 20.0));
                    if (!(d4 <= 0.0)) {
                        int i = player.getNoDamageTicks();
                        double d5 = player.getHealth() + player.getAbsorptionAmount();
                        this.shotTarget = player;
                        this.scriptedDamage = true;
                        this.shotEvent = null;

                        try {
                            player.setNoDamageTicks(0);
                            player.damage(d4, DamageSource.builder(DamageType.EXPLOSION).withDirectEntity(this.boss).withCausingEntity(this.boss).build());
                        } finally {
                            this.scriptedDamage = false;
                            this.shotTarget = null;
                        }

                        if (d5 <= player.getHealth() + player.getAbsorptionAmount()) {
                            player.setNoDamageTicks(Math.max(i, player.getNoDamageTicks()));
                        } else if (d3 > 0.01) {
                            BubbleShields.playerVelocity(player, vector.normalize().multiply(0.45 * Math.max(0.25, 1.0 - d3 / Math.max(d0, 1.0))).setY(0.18));
                        }
                    }
                }
            }
        }

        world.spawnParticle(Particle.EXPLOSION_EMITTER, var1, 1);
        world.spawnParticle(Particle.SMOKE, var1, 8, 0.2, 0.15, 0.2, 0.01);
        world.spawnParticle(Particle.FLAME, var1, 20, 0.22, 0.18, 0.22, 0.02);
        world.playSound(var1, Sound.ENTITY_GENERIC_EXPLODE, 1.6F, 1.1F);
        this.lastShot = "rocket impact";
    }

    private void resetSuppressor() {
        this.suppressorMeleeTarget = this.suppressorAttacker = null;
        this.suppressorStrikeAt = this.suppressorRecoveryUntil = this.suppressorNextMelee = this.suppressorStepUntil = this.suppressorRetaliateUntil = this.suppressorReturnAfter = 0;
    }

    private boolean suppressorPostPoint(Location var1) {
        return var1 != null
            && var1.getWorld().equals(this.home.getWorld())
            && SuppressorCombat.withinPost(var1.getX() - this.home.getX(), var1.getY() - this.home.getY(), var1.getZ() - this.home.getZ())
            && this.core.reactionPoint(this.id(), this.home, var1)
            && var1.getWorld().isChunkLoaded(var1.getBlockX() >> 4, var1.getBlockZ() >> 4)
            && var1.getWorld().getWorldBorder().isInside(var1);
    }

    private boolean suppressorStep(Location var1, Player var2) {
        Vector vector = this.horizontalAway(var1, var2.getLocation());
        Vector vector1 = new Vector(-vector.getZ(), 0.0, vector.getX());

        for (double d0 : new double[]{4.0, 3.0, 2.0}) {
            for (Vector vector2 : new Vector[]{vector, vector.clone().add(vector1).normalize(), vector.clone().subtract(vector1).normalize()}) {
                Location location = var1.clone().add(vector2.clone().multiply(d0));
                if (this.suppressorPostPoint(location)
                    && location.getBlock().isPassable()
                    && location.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()
                    && location.clone().add(0.0, -0.2, 0.0).getBlock().getType().isSolid()) {
                    PathResult pathresult = this.boss.getPathfinder().findPath(location);
                    if (pathresult != null
                        && pathresult.canReachFinalPoint()
                        && pathresult.getFinalPoint() != null
                        && this.suppressorPostPoint(pathresult.getFinalPoint())
                        && pathresult.getPoints().stream().allMatch(this::suppressorPostPoint)
                        && !(pathresult.getFinalPoint().distanceSquared(location) > 2.25)
                        && !(pathresult.getFinalPoint().distanceSquared(var2.getLocation()) <= var1.distanceSquared(var2.getLocation()))
                        && this.boss.getPathfinder().moveTo(pathresult, this.number("pace", 0.85))) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private void suppressorMelee(Player var1, Location var2) {
        double d0 = var1.getHealth() + var1.getAbsorptionAmount();
        int i = var1.getNoDamageTicks();
        this.shotTarget = var1;
        this.shotEvent = null;
        this.scriptedDamage = true;

        try {
            var1.setNoDamageTicks(0);
            var1.damage(4.0, this.boss);
        } finally {
            this.scriptedDamage = false;
            this.shotTarget = null;
        }

        if (d0 <= var1.getHealth() + var1.getAbsorptionAmount()) {
            var1.setNoDamageTicks(Math.max(i, var1.getNoDamageTicks()));
        } else if (!var1.isDead()) {
            BubbleShields.playerVelocity(var1, this.horizontalAway(var1.getLocation(), var2).multiply(0.65).setY(0.22));
        }

        var2.getWorld().playSound(var2, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.75F);
        this.lastShot = "machine gun butt strike: " + var1.getName();
    }

    private boolean suppressorRetaliation(Player var1, Location var2) {
        return this.reactionEnabled()
            && this.validTarget(var1)
            && var1.getUniqueId().equals(this.suppressorAttacker)
            && SuppressorCombat.retaliate(var2.distance(var1.getLocation()), this.number("range", 40.0), this.ticks, this.suppressorRetaliateUntil);
    }

    private boolean suppressorLongSight(Player var1) {
        if (!this.validTarget(var1)) {
            return false;
        }

        Location location = this.boss.getEyeLocation();
        Location location1 = var1.getEyeLocation();
        Vector vector = location1.toVector().subtract(location.toVector());
        double d0 = vector.length();
        if (d0 < 0.01) {
            return true;
        }

        Location location2 = location;

        for (double d1 = 8.0; d1 < d0; d1 += 8.0) {
            Location location3 = location.clone().add(vector.clone().multiply(d1 / d0));
            if (!Arsenal.loadedSegment(location.getWorld(), location2, location3)) {
                return false;
            }

            location2 = location3;
        }

        return Arsenal.loadedSegment(location.getWorld(), location2, location1)
            && location.getWorld().rayTraceBlocks(location, vector.normalize(), d0, FluidCollisionMode.NEVER, true) == null;
    }

    private void suppressorReturn(Location var1) {
        if (this.motion != RangedSoldier.Motion.RETURN) {
            this.stopMotion();
            this.motion = RangedSoldier.Motion.RETURN;
            this.nextRoute = this.ticks;
        }

        if (this.ticks >= this.nextRoute) {
            this.nextRoute = this.ticks + this.routeTicks();
            if (this.suppressorPostPoint(this.home) && this.home.getBlock().isPassable() && this.home.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()) {
                PathResult pathresult = this.boss.getPathfinder().findPath(this.home);
                double d0 = Math.max(6.0, Math.hypot(var1.getX() - this.home.getX(), var1.getZ() - this.home.getZ()) + 0.75);
                double d1 = Math.max(1.5, Math.abs(var1.getY() - this.home.getY()) + 0.75);
                if (pathresult != null
                    && pathresult.canReachFinalPoint()
                    && pathresult.getFinalPoint() != null
                    && SuppressorCombat.atPost(pathresult.getFinalPoint().distanceSquared(this.home))
                    && pathresult.getPoints()
                        .stream()
                        .allMatch(
                            var5x -> var5x.getWorld().equals(this.home.getWorld())
                                && var5x.getWorld().isChunkLoaded(var5x.getBlockX() >> 4, var5x.getBlockZ() >> 4)
                                && var5x.getWorld().getWorldBorder().isInside(var5x)
                                && this.core.reactionPoint(this.id(), this.home, var5x)
                                && Math.hypot(var5x.getX() - this.home.getX(), var5x.getZ() - this.home.getZ()) <= d0
                                && Math.abs(var5x.getY() - this.home.getY()) <= d1
                        )) {
                    if (this.boss.getPathfinder().moveTo(pathresult, this.number("pace", 0.85))) {
                        this.movementInfo = "returning to assigned firing post";
                    } else {
                        this.stopMotion();
                        this.movementInfo = "post route rejected; retrying";
                    }
                } else {
                    this.stopMotion();
                    this.movementInfo = "no safe route to assigned post; retrying";
                }
            } else {
                this.stopMotion();
                this.movementInfo = "assigned post blocked; retrying";
            }
        }
    }

    private void tickSuppressor(Location var1, double var2) {
        this.dormant = false;
        if (!this.alertActive() && this.threatId != null) {
            this.resetReaction();
        }

        Player player = this.threatId == null ? null : Bukkit.getPlayer(this.threatId);
        if (this.validTarget(player)
            && this.alertActive()
            && var1.distanceSquared(player.getLocation()) <= this.reactionRange() * this.reactionRange()
            && this.canSee(player)) {
            this.threatPosition = player.getLocation().clone();
            this.threatEye = player.getEyeLocation().clone();
            this.alertUntil = this.ticks + this.alertDuration();
        }

        if (this.suppressorStrikeAt > 0) {
            this.stopMotion();
            this.motion = RangedSoldier.Motion.PUSH;
            if (this.ticks >= this.suppressorStrikeAt) {
                this.suppressorStrikeAt = 0;
                Player player5 = Bukkit.getPlayer(this.suppressorMeleeTarget);
                if (this.validTarget(player5) && var1.distanceSquared(player5.getLocation()) <= 12.25 && this.freshShot(player5)) {
                    this.suppressorMelee(player5, var1);
                }
            }
        } else {
            if (this.suppressorRecoveryUntil > 0) {
                this.stopMotion();
                this.motion = RangedSoldier.Motion.PUSH;
                if (this.ticks < this.suppressorRecoveryUntil) {
                    return;
                }

                this.suppressorRecoveryUntil = 0;
                Player player1 = Bukkit.getPlayer(this.suppressorMeleeTarget);
                this.suppressorMeleeTarget = null;
                if (this.validTarget(player1) && this.suppressorStep(var1, player1)) {
                    this.motion = RangedSoldier.Motion.ESCAPE;
                    this.movementInfo = "short step back after melee";
                    this.suppressorStepUntil = this.ticks + 30;
                    return;
                }
            }

            if (this.suppressorStepUntil > 0) {
                if (this.ticks < this.suppressorStepUntil && this.boss.getPathfinder().hasPath() && this.suppressorPostPoint(var1)) {
                    return;
                }

                this.suppressorStepUntil = 0;
                this.stopMotion();
            }

            boolean flag1 = this.targets(var1, 6.0).stream().anyMatch(this::clearShot);
            if (flag1) {
                this.suppressorReturnAfter = this.ticks + 40;
            }

            Player player2 = this.targets(var1, 3.5)
                .stream()
                .filter(this::clearShot)
                .min(Comparator.comparingDouble(var1x -> var1x.getLocation().distanceSquared(var1)))
                .orElse(null);
            if (player2 != null && SuppressorCombat.canMelee(var1.distance(player2.getLocation()), true, this.ticks, this.suppressorNextMelee)) {
                this.stopMotion();
                this.boss.lookAt(player2);
                this.suppressorMeleeTarget = player2.getUniqueId();
                this.trackedTarget = this.suppressorMeleeTarget;
                this.lastSeen = player2.getLocation().clone();
                this.lastSeenTick = this.ticks;
                this.suppressorStrikeAt = this.ticks + 5;
                this.suppressorRecoveryUntil = this.ticks + 12;
                this.suppressorNextMelee = this.ticks + 60;
                this.motion = RangedSoldier.Motion.PUSH;
                this.movementInfo = "close-range butt strike";
                this.animate("push");
            } else {
                if (this.rounds <= 0 && this.reloadUntil == 0) {
                    this.reloadCount++;
                    this.reloadUntil = this.ticks + (int)this.number("reload", 200.0);
                    this.animate("reload");
                    var1.getWorld().playSound(var1, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1.0F, 0.65F);
                }

                if (this.reloadUntil > 0) {
                    this.stopMotion();
                    this.motion = RangedSoldier.Motion.RELOAD;
                    this.movementInfo = "stationary belt reload";
                } else if (SuppressorCombat.shouldReturn(var1.distanceSquared(this.home), flag1, this.ticks, this.suppressorReturnAfter)) {
                    this.suppressorReturn(var1);
                } else {
                    this.stopMotion();
                    this.motion = RangedSoldier.Motion.HOLD;
                    double d0 = this.number("range", 40.0);
                    Player player3 = this.reactiveTarget(var1);
                    if (!this.alertActive() || this.ticks >= this.reactAt) {
                        if (player3 == null) {
                            player3 = this.targets(var1, Math.min(var2, d0))
                                .stream()
                                .filter(this::clearShot)
                                .min(Comparator.comparingDouble(var1x -> var1x.getLocation().distanceSquared(var1)))
                                .orElse(null);
                        }

                        boolean flag = false;
                        if (player3 == null) {
                            Player player4 = this.suppressorAttacker == null ? null : Bukkit.getPlayer(this.suppressorAttacker);
                            if (this.suppressorRetaliation(player4, var1) && this.suppressorLongSight(player4)) {
                                player3 = player4;
                                flag = true;
                            }
                        }

                        if (player3 == null) {
                            this.forget();
                            this.movementInfo = this.alertActive() ? "alerted; holding assigned corridor" : "holding assigned corridor";
                        } else {
                            this.trackedTarget = player3.getUniqueId();
                            this.lastSeen = player3.getLocation().clone();
                            this.lastSeenTick = this.ticks;
                            this.movementInfo = flag ? "stationary extended return fire" : "stationary sustained fire";
                            Vector vector = player3.getLocation().toVector().subtract(var1.toVector());
                            float f = (float)Math.toDegrees(Math.atan2(-vector.getX(), vector.getZ()));
                            this.boss.setRotation(f, 0.0F);
                            this.boss.setBodyYaw(f);
                            this.boss.lookAt(player3);
                            if (SuppressorCombat.canFire(
                                var1.distance(player3.getLocation()),
                                flag ? 768.0 : d0,
                                flag || this.clearShot(player3),
                                this.rounds,
                                this.reloadUntil,
                                this.ticks,
                                this.nextShot
                            )) {
                                this.rounds--;
                                this.shotsFired++;
                                this.lastFireTick = this.ticks;
                                this.nextShot = this.ticks + (int)this.number("interval", 3.0);
                                this.shoot(player3, flag);
                                if (this.rounds <= 0) {
                                    this.reloadCount++;
                                    this.reloadUntil = this.ticks + (int)this.number("reload", 200.0);
                                    this.animate("reload");
                                    var1.getWorld().playSound(var1, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1.0F, 0.65F);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean controller() {
        return this.id().equals("controller");
    }

    private Player controllerCloseTarget(Location var1) {
        return !this.inArena(var1)
            ? null
            : this.tickPlayers
                .stream()
                .filter(this::validTarget)
                .filter(var2 -> var1.distance(var2.getLocation()) <= Math.min(this.number("range", 25.0), Math.max(4.0, this.number("preferred", 14.0))))
                .filter(
                    var2 -> ControllerCompanion.closeThreat(
                        var1.distance(var2.getLocation()), this.number("range", 25.0), this.number("preferred", 14.0), this.clearShot(var2)
                    )
                )
                .min(Comparator.comparingDouble(var1x -> var1x.getLocation().distanceSquared(var1)))
                .orElse(null);
    }

    private void controllerFightClose(Player var1, Location var2) {
        this.dormant = false;
        this.controllerCoverUntil = 0;
        this.reactionGoal = null;
        this.reacting = false;
        if (this.reactionEnabled()) {
            this.setThreat(var1, false);
        }

        this.trackedTarget = var1.getUniqueId();
        this.lastSeen = var1.getLocation().clone();
        this.lastSeenTick = this.ticks;
        if (this.motion != RangedSoldier.Motion.HOLD || this.boss.getPathfinder().hasPath()) {
            this.stopMotion();
        }

        this.motion = RangedSoldier.Motion.HOLD;
        this.motionUntil = this.ticks;
        this.nextPlan = this.ticks;
        this.movementInfo = "close threat: holding and firing";
        Vector vector = var1.getLocation().toVector().subtract(var2.toVector());
        float f = (float)Math.toDegrees(Math.atan2(-vector.getX(), vector.getZ()));
        this.boss.setRotation(f, 0.0F);
        this.boss.setBodyYaw(f);
        this.boss.lookAt(var1);
        if (this.reloadUntil == 0 && this.ticks >= this.nextShot) {
            if (this.rounds > 0) {
                this.rounds--;
                this.shotsFired++;
                this.lastFireTick = this.ticks;
                this.nextShot = this.ticks + (int)this.number("interval", 12.0);
                this.shoot(var1);
            }

            if (this.rounds <= 0) {
                this.reloadCount++;
                this.reloadUntil = this.ticks + (int)this.number("reload", 90.0);
                this.animate("reload");

                try {
                    var2.getWorld().playSound(var2, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.9F, 0.8F);
                } catch (RuntimeException | LinkageError runtimeexception) {
                    this.effectFailure(runtimeexception);
                }
            }
        }
    }

    private void clearDrone() {
        if (this.droneTracker != null) {
            try {
                invoke(this.droneTracker, "close");
            } catch (Exception | LinkageError exception) {
            }

            this.droneTracker = null;
        }

        if (this.drone != null) {
            this.drone.remove();
            this.drone = null;
        }

        this.droneDestination = this.droneOrigin = this.dronePrevious = null;
        this.droneAttackStart = 0;
        this.droneSearchTarget = this.dronePendingTarget = null;
        this.droneSearchProgress = 0;
        this.droneSearchBest = Double.POSITIVE_INFINITY;
    }

    private boolean usableDroneSpot(Location var1) {
        World world = var1.getWorld();
        return var1.getY() > world.getMinHeight()
            && var1.getY() < world.getMaxHeight() - 1
            && world.getWorldBorder().isInside(var1)
            && world.isChunkLoaded(var1.getBlockX() >> 4, var1.getBlockZ() >> 4)
            && var1.getBlock().isPassable();
    }

    private boolean spawnDrone() {
        Location location = this.boss.getLocation().clone().add(0.0, 2.4, 0.0);
        if (!this.usableDroneSpot(location)) {
            location = this.boss.getEyeLocation();
        }

        if (!this.usableDroneSpot(location)) {
            return false;
        }

        this.drone = location.getWorld().spawn(location, Bat.class, var1x -> {
            var1x.setAI(false);
            var1x.setGravity(false);
            var1x.setSilent(true);
            var1x.setPersistent(false);
            var1x.setRemoveWhenFarAway(false);
            var1x.setAwake(true);
            var1x.setCustomName("Drone");
            var1x.getPersistentDataContainer().set(new NamespacedKey(this.core, "custom_enemy"), PersistentDataType.STRING, "drone");
            this.attr(var1x, Attribute.MAX_HEALTH, 7.25);
            var1x.setHealth(7.25);
        });

        try {
            Plugin plugin = Bukkit.getPluginManager().getPlugin("BetterModel");
            if (plugin == null || !plugin.isEnabled()) {
                throw new IllegalStateException("BetterModel unavailable");
            }

            ClassLoader classloader = plugin.getClass().getClassLoader();
            Class oclass = Class.forName("kr.toxicity.model.api.BetterModel", true, classloader);
            Class oclass1 = Class.forName("kr.toxicity.model.api.bukkit.platform.BukkitAdapter", true, classloader);
            Object object = ((Optional<?>)invoke(oclass, "model", "drone")).orElseThrow();
            this.droneTracker = invoke(object, "getOrCreate", invoke(oclass1, "adapt", this.drone));
            if (this.droneTracker == null) {
                throw new IllegalStateException("No drone tracker");
            }
        } catch (Exception | LinkageError exception) {
            if (!this.droneModelWarned) {
                this.core.getLogger().warning("Drone model unavailable; using visible bat fallback: " + exception);
                this.droneModelWarned = true;
            }
        }

        this.droneReady = 0;
        this.controllerCoverUntil = 0;
        return true;
    }

    private void loseDrone() {
        boolean flag = this.droneDestination != null || this.droneSearchTarget != null;
        this.clearDrone();
        this.droneReady = this.ticks + 600;
        if (!flag) {
            this.controllerCoverUntil = this.ticks + 100;
        }
    }

    private boolean droneSight(Location var1, Player var2) {
        Vector vector = var2.getBoundingBox().getCenter().subtract(var1.toVector());
        double d0 = vector.length();
        return d0 < 0.01 || var1.getWorld().rayTraceBlocks(var1, vector.normalize(), d0, FluidCollisionMode.NEVER, true) == null;
    }

    private void startDroneSearch(Player var1, Location var2) {
        this.droneSearchTarget = var1.getUniqueId();
        this.dronePendingTarget = null;
        this.droneSearchBest = var2.distance(var1.getBoundingBox().getCenter().toLocation(var2.getWorld()));
        this.droneSearchProgress = this.ticks;
        if (this.reactionEnabled()) {
            this.setThreat(var1, false);
            this.controllerCoverUntil = this.ticks + 100;
        }

        var2.getWorld().playSound(var2, Sound.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, 1.0F, 0.7F);
    }

    private void lockDrone(Player var1, Location var2) {
        this.droneSearchTarget = null;
        this.droneOrigin = var2.clone();
        this.dronePrevious = var2.clone();
        this.droneDestination = var1.getBoundingBox().getCenter().toLocation(var2.getWorld());
        this.droneAttackStart = this.ticks;
        var2.getWorld().playSound(var2, Sound.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, 1.0F, 1.4F);
    }

    private boolean droneSearchStep(Location var1, Location var2) {
        Vector vector = var2.toVector().subtract(var1.toVector());
        double d0 = vector.length();
        if (d0 < 0.01) {
            return false;
        }

        Vector vector1 = vector.clone().normalize();
        Vector vector2 = new Vector(-vector1.getZ(), 0.0, vector1.getX());
        if (vector2.lengthSquared() < 0.001) {
            vector2 = new Vector(1, 0, 0);
        } else {
            vector2.normalize();
        }

        Vector vector3 = new Vector(0, 1, 0);
        Vector[] avector = new Vector[]{
            vector1,
            vector1.clone().add(vector3),
            vector1.clone().add(vector2),
            vector1.clone().subtract(vector2),
            vector1.clone().subtract(vector3),
            vector3,
            vector2,
            vector2.clone().multiply(-1),
            vector3.clone().multiply(-1)
        };

        for (Vector vector4 : avector) {
            if (!(vector4.lengthSquared() < 0.001)) {
                Vector vector5 = vector4.clone().normalize().multiply(ControllerCompanion.searchStep(d0));
                Location location = var1.clone().add(vector5);
                if (this.usableDroneSpot(location) && this.clearBetween(var1, location)) {
                    location.setDirection(vector5);
                    if (this.drone.teleport(location)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private void tickDroneSearch(Location var1) {
        Player player = Bukkit.getPlayer(this.droneSearchTarget);
        if (this.validTarget(player) && var1.getWorld().getWorldBorder().isInside(player.getLocation())) {
            Location location = player.getBoundingBox().getCenter().toLocation(var1.getWorld());
            double d0 = var1.distance(location);
            if (ControllerCompanion.mayLock(d0, d0 <= 4.0 && this.clearBetween(var1, location))) {
                this.lockDrone(player, var1);
            } else {
                if (d0 < this.droneSearchBest - 0.5) {
                    this.droneSearchBest = d0;
                    this.droneSearchProgress = this.ticks;
                }

                if (ControllerCompanion.searchStalled(this.ticks, this.droneSearchProgress)) {
                    this.lastDroneImpact = "search ended: no reachable progress";
                    this.loseDrone();
                } else {
                    if (this.droneSearchStep(var1, location) && this.drone.getLocation().distance(location) < d0 - 0.15) {
                        this.droneSearchProgress = this.ticks;
                    }
                }
            }
        } else {
            this.lastDroneImpact = "search ended: target unavailable";
            this.loseDrone();
        }
    }

    private boolean tickDrone(Location var1, boolean var2) {
        if (this.drone != null && (!this.drone.isValid() || this.drone.isDead() || !this.drone.getWorld().equals(var1.getWorld()))) {
            this.loseDrone();
        }

        if (this.drone == null) {
            if (var2) {
                if (this.deployUntil > 0) {
                    this.deployUntil = 0;
                    this.motion = RangedSoldier.Motion.HOLD;
                    this.motionUntil = this.ticks;
                    this.animate("idle");
                }

                return false;
            } else if (this.deployUntil > 0) {
                this.stopMotion();
                this.motion = RangedSoldier.Motion.RELOAD;
                this.movementInfo = "deploying drone";
                if (this.ticks < this.deployUntil) {
                    return true;
                }

                this.deployUntil = 0;
                this.motion = RangedSoldier.Motion.HOLD;
                this.motionUntil = this.ticks;
                this.nextPlan = this.ticks;
                if (!this.spawnDrone()) {
                    this.droneReady = this.ticks + 20;
                }

                return true;
            } else if (ControllerCompanion.readyToDeploy(this.ticks, this.droneReady, this.reloadUntil > 0 || this.motion == RangedSoldier.Motion.ROLL)) {
                this.stopMotion();
                this.deployUntil = this.ticks + 100;
                this.motion = RangedSoldier.Motion.RELOAD;
                this.animate("deploy");
                return true;
            } else {
                return false;
            }
        } else {
            Location location = this.drone.getLocation();
            if (this.droneDestination != null) {
                double d8 = ControllerCompanion.progress(this.ticks, this.droneAttackStart);
                Location location2 = this.droneOrigin.clone().add(this.droneDestination.toVector().subtract(this.droneOrigin.toVector()).multiply(d8));
                if (location2.getWorld().isChunkLoaded(location2.getBlockX() >> 4, location2.getBlockZ() >> 4)
                    && location2.getWorld().getWorldBorder().isInside(location2)
                    && !(location2.getY() < location2.getWorld().getMinHeight())
                    && !(location2.getY() >= location2.getWorld().getMaxHeight())) {
                    Location location3 = this.dronePrevious;
                    Vector vector1 = location2.toVector().subtract(location3.toVector());
                    double d1 = vector1.length();

                    for (double d3 = 0.0; d3 < d1; d3 += 0.5) {
                        Location location5 = location3.clone().add(vector1.clone().multiply(d3 / d1));
                        if (!var1.getWorld().isChunkLoaded(location5.getBlockX() >> 4, location5.getBlockZ() >> 4)
                            || !var1.getWorld().getWorldBorder().isInside(location5)) {
                            this.lastDroneImpact = "attack aborted: unloaded or out-of-bounds flight path";
                            this.loseDrone();
                            return false;
                        }
                    }

                    RayTraceResult raytraceresult = d1 < 0.01
                        ? null
                        : var1.getWorld()
                            .rayTrace(
                                location3,
                                vector1.clone().normalize(),
                                d1,
                                FluidCollisionMode.NEVER,
                                true,
                                0.15,
                                var1x -> var1x instanceof Player player6 && this.validTarget(player6)
                            );
                    if (raytraceresult == null && !(d8 >= 1.0)) {
                        if (d1 > 0.01) {
                            location2.setDirection(vector1);
                        }

                        if (!this.drone.teleport(location2)) {
                            this.lastDroneImpact = "attack aborted: carrier teleport rejected";
                            this.loseDrone();
                            return false;
                        } else {
                            this.dronePrevious = location2.clone();
                            return false;
                        }
                    } else {
                        Location location4 = raytraceresult == null ? location2 : raytraceresult.getHitPosition().toLocation(var1.getWorld());
                        Location location6 = location4.clone();
                        if (raytraceresult != null && raytraceresult.getHitBlock() != null && d1 > 0.01) {
                            location6.subtract(vector1.clone().normalize().multiply(0.05));
                        }

                        Player player4 = raytraceresult != null && raytraceresult.getHitEntity() instanceof Player player2 ? player2 : null;
                        if (raytraceresult == null) {
                            for (Player player5 : this.tickPlayers) {
                                if (this.validTarget(player5) && player5.getBoundingBox().contains(location4.toVector())) {
                                    player4 = player5;
                                    break;
                                }
                            }
                        }

                        this.loseDrone();
                        this.explodeDrone(location4, location6, player4);
                        return false;
                    }
                } else {
                    this.lastDroneImpact = "attack aborted: invalid or unloaded destination";
                    this.loseDrone();
                    return false;
                }
            } else {
                if (this.droneSearchTarget != null) {
                    this.tickDroneSearch(location);
                    return false;
                }

                if (this.dronePendingTarget != null) {
                    Player player = Bukkit.getPlayer(this.dronePendingTarget);
                    if (this.validTarget(player) && location.getWorld().getWorldBorder().isInside(player.getLocation())) {
                        this.startDroneSearch(player, location);
                        this.tickDroneSearch(location);
                        return false;
                    }

                    this.dronePendingTarget = null;
                }

                double d7 = this.ticks * 0.055;
                Location location1 = var1.clone().add(Math.cos(d7) * 1.8, 2.4 + Math.sin(d7 * 2.0) * 0.2, Math.sin(d7) * 1.8);
                if (this.ticks % 2 == 0 && this.usableDroneSpot(location1)) {
                    Vector vector = location1.toVector().subtract(location.toVector());
                    double d0 = vector.length();
                    if (d0 < 0.01
                        || d0 > 8.0
                        || var1.getWorld().rayTraceBlocks(location, vector.clone().normalize(), d0, FluidCollisionMode.NEVER, true) == null) {
                        if (d0 > 0.01) {
                            location1.setDirection(vector);
                        }

                        this.drone.teleport(location1);
                        location = location1;
                    }
                }

                if (this.ticks % 5 != 0) {
                    return false;
                }

                Player player3 = null;
                double d9 = Double.MAX_VALUE;
                double d2 = this.number("radius", 25.0);

                for (Player player1 : this.tickPlayers) {
                    if (this.validTarget(player1) && (this.inArena(player1.getLocation()) || player1.getUniqueId().equals(this.threatId))) {
                        double d4 = location.distanceSquared(player1.getLocation());
                        double d5 = player1.getLocation().distanceSquared(var1);
                        double d6 = Math.min(d4, d5);
                        if (!(d6 > d2 * d2)
                            && !(d6 >= d9)
                            && (d4 <= d2 * d2 && this.droneSight(location, player1) || !this.reactionEnabled() && d5 <= d2 * d2 && this.canSee(player1))) {
                            d9 = d6;
                            player3 = player1;
                        }
                    }
                }

                if (player3 != null) {
                    this.trackedTarget = player3.getUniqueId();
                    this.lastSeen = player3.getLocation().clone();
                    this.lastSeenTick = this.ticks;
                    this.startDroneSearch(player3, location);
                    this.tickDroneSearch(location);
                }

                return false;
            }
        }
    }

    private void explodeDrone(Location var1, Location var2, Player var3) {
        World world = var1.getWorld();
        LinkedHashSet<Player> linkedhashset = new LinkedHashSet<>();
        if (this.validTarget(var3)) {
            linkedhashset.add(var3);
        }

        for (Player player : this.tickPlayers) {
            if (this.validTarget(player)
                && player.getWorld().equals(world)
                && ControllerCompanion.closestPoint(player.getBoundingBox(), var1.toVector()).distanceSquared(var1.toVector()) < 9.0) {
                linkedhashset.add(player);
            }
        }

        ArrayList arraylist = new ArrayList();

        for (Player player1 : linkedhashset) {
            if (!this.active || this.boss == null) {
                break;
            }

            boolean flag = player1 == var3;
            BoundingBox boundingbox = player1.getBoundingBox();
            Vector vector = ControllerCompanion.closestPoint(boundingbox, var1.toVector());
            double d0 = vector.distance(var1.toVector());
            if (!flag) {
                if (d0 >= 3.0) {
                    continue;
                }

                Vector vector1 = boundingbox.getCenter();
                Vector vector2 = vector.clone().add(vector1.clone().subtract(vector).multiply(0.02));
                if (!this.droneBlastVisible(world, var2, vector2) && !this.droneBlastVisible(world, var2, vector1)) {
                    arraylist.add(player1.getName() + " blocked by cover");
                    continue;
                }
            }

            double d3 = ControllerCompanion.damage(flag ? 0.0 : d0);
            if (!(d3 <= 0.0)) {
                double d1 = player1.getHealth() + player1.getAbsorptionAmount();
                int i = player1.getNoDamageTicks();
                this.shotTarget = player1;
                this.scriptedDamage = true;
                this.shotEvent = null;

                try {
                    player1.setNoDamageTicks(0);
                    player1.damage(d3, DamageSource.builder(DamageType.EXPLOSION).withDirectEntity(this.boss).withCausingEntity(this.boss).build());
                } finally {
                    this.scriptedDamage = false;
                    this.shotTarget = null;
                }

                double d2 = Math.max(0.0, d1 - player1.getHealth() - player1.getAbsorptionAmount());
                if (d2 <= 0.0) {
                    player1.setNoDamageTicks(Math.max(i, player1.getNoDamageTicks()));
                }

                arraylist.add(
                    String.format(
                        Locale.ROOT,
                        "%s %s: %.2f HP lost (base %.2f; %s)",
                        player1.getName(),
                        flag ? "DIRECT" : "SPLASH",
                        d2,
                        d3,
                        this.shotEvent == null
                            ? "no damage event"
                            : (this.shotEvent.isCancelled() ? "event CANCELLED" : "final=" + this.shotEvent.getFinalDamage())
                    )
                );
            }
        }

        this.lastDroneImpact = arraylist.isEmpty() ? "no exposed players in blast" : String.join("; ", arraylist);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, var1, 1);
        world.spawnParticle(Particle.CLOUD, var1, 20, 0.35, 0.35, 0.35, 0.02);
        world.playSound(var1, Sound.ENTITY_GENERIC_EXPLODE, 2.5F, 1.1F);
    }

    private boolean droneBlastVisible(World var1, Location var2, Vector var3) {
        Vector vector = var3.clone().subtract(var2.toVector());
        double d0 = vector.length();
        return d0 < 0.01 || var1.rayTraceBlocks(var2, vector.normalize(), d0, FluidCollisionMode.NEVER, true) == null;
    }

    private boolean grenadier() {
        return this.id().equals("grenadier");
    }

    private void clearGrenade() {
        if (this.grenadeDisplay != null) {
            this.grenadeDisplay.remove();
        }

        this.grenadeDisplay = null;
        this.grenadeTarget = this.grenadeStart = this.grenadePrevious = null;
        this.grenadeWarningUntil = this.grenadeFlight = 0;
    }

    private void beginGrenade(Player var1, Location var2) {
        this.stopMotion();
        this.motion = RangedSoldier.Motion.AIM;
        this.movementInfo = "grenade warning";
        this.grenadeTarget = var1.getLocation().clone().add(0.0, 0.15, 0.0);
        this.grenadeWarningUntil = this.ticks + 20;
        this.faceGrenade(var2);
        this.animate("grenade_aim");
    }

    private void faceGrenade(Location var1) {
        Vector vector = this.grenadeTarget.toVector().subtract(var1.toVector());
        float f = (float)Math.toDegrees(Math.atan2(-vector.getX(), vector.getZ()));
        this.boss.setRotation(f, 0.0F);
        this.boss.setBodyYaw(f);
    }

    private void tickGrenadeWarning(Location var1) {
        this.stopMotion();
        this.faceGrenade(var1);
        World world = var1.getWorld();
        if (this.ticks >= this.grenadeWarningUntil) {
            this.grenadeWarningUntil = 0;
            this.grenadeReady = this.ticks + 300 - 20;
            this.motion = RangedSoldier.Motion.HOLD;
            this.motionUntil = this.ticks + 5;
            this.nextPlan = this.ticks + 5;
            this.nextShot = Math.max(this.nextShot, this.ticks + 5);
            this.grenadeStart = this.boss.getEyeLocation().clone().subtract(0.0, 0.32, 0.0);
            this.grenadePrevious = this.grenadeStart.clone();
            this.grenadeFlight = 0;
            Vector vector = this.grenadeTarget.toVector().subtract(this.grenadeStart.toVector());
            if (vector.length() > 20.0) {
                this.grenadeTarget = this.grenadeStart.clone().add(vector.normalize().multiply(20.0));
            }

            ItemStack itemstack = new ItemStack(Material.PAPER);
            ItemMeta itemmeta = itemstack.getItemMeta();
            itemmeta.setItemModel(new NamespacedKey("rustfall", "projectile/grenadier_shell"));
            itemstack.setItemMeta(itemmeta);
            Vector vector1 = this.grenadeTarget.toVector().subtract(this.grenadeStart.toVector());
            if (vector1.lengthSquared() > 1.0E-5) {
                this.grenadeStart.setDirection(vector1);
            }

            this.grenadeDisplay = world.spawn(this.grenadeStart, ItemDisplay.class, var1x -> {
                var1x.setItemStack(itemstack);
                var1x.setItemDisplayTransform(ItemDisplayTransform.FIXED);
                var1x.setPersistent(false);
                var1x.setTeleportDuration(1);
            });
            this.animate("grenade_fire");
            world.playSound(this.grenadeStart, "rustfall:grenadier.launch", SoundCategory.HOSTILE, 1.6F, 1.0F);
        }
    }

    private void tickGrenadeFlight() {
        if (this.grenadeDisplay != null) {
            World world = this.grenadeStart.getWorld();
            double d0 = (double)(++this.grenadeFlight) / GrenadierAttack.flightTicks(this.grenadeStart.distance(this.grenadeTarget));
            Location location = this.grenadeStart
                .clone()
                .add(this.grenadeTarget.toVector().subtract(this.grenadeStart.toVector()).multiply(Math.min(1.0, d0)))
                .add(0.0, GrenadierAttack.arc(d0), 0.0);
            if (this.grenadeDisplay.isValid()
                && !(location.getY() < world.getMinHeight())
                && !(location.getY() >= world.getMaxHeight())
                && world.getWorldBorder().isInside(location)
                && world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
                Vector vector = location.toVector().subtract(this.grenadePrevious.toVector());
                double d1 = vector.length();

                for (double d2 = 0.0; d2 < d1; d2 += 0.5) {
                    Location location2 = this.grenadePrevious.clone().add(vector.clone().multiply(d2 / d1));
                    if (!world.isChunkLoaded(location2.getBlockX() >> 4, location2.getBlockZ() >> 4)) {
                        this.clearGrenade();
                        return;
                    }
                }

                RayTraceResult raytraceresult = vector.lengthSquared() < 1.0E-5
                    ? null
                    : world.rayTrace(
                        this.grenadePrevious,
                        vector.clone().normalize(),
                        vector.length(),
                        FluidCollisionMode.NEVER,
                        true,
                        0.15,
                        var1x -> var1x instanceof Player player2 && this.validTarget(player2)
                    );
                if (raytraceresult == null && !(d0 >= 1.0)) {
                    if (vector.lengthSquared() > 1.0E-5) {
                        location.setDirection(vector);
                    }

                    this.grenadeDisplay.teleport(location);
                    world.spawnParticle(Particle.CLOUD, location, 1, 0.02, 0.02, 0.02, 0.0);
                    this.grenadePrevious = location;
                } else {
                    Location location1 = raytraceresult == null ? location : raytraceresult.getHitPosition().toLocation(world);
                    Location location3 = location1.clone();
                    if (raytraceresult != null && vector.lengthSquared() > 1.0E-5) {
                        location3.subtract(vector.clone().normalize().multiply(0.05));
                    }

                    Player player = raytraceresult != null && raytraceresult.getHitEntity() instanceof Player player1 ? player1 : null;
                    this.clearGrenade();
                    this.explodeGrenade(location1, location3, player);
                }
            } else {
                this.clearGrenade();
            }
        }
    }

    private void explodeGrenade(Location var1, Location var2, Player var3) {
        World world = var1.getWorld();
        LinkedHashSet<Player> linkedhashset = new LinkedHashSet<>();
        if (this.validTarget(var3)) {
            linkedhashset.add(var3);
        }

        for (Entity entity : world.getNearbyEntities(var1, 3.0, 3.0, 3.0)) {
            if (entity instanceof Player player && this.validTarget(player)) {
                linkedhashset.add(player);
            }
        }

        for (Player player1 : linkedhashset) {
            if (!this.active || this.boss == null) {
                break;
            }

            Vector vector = player1.getBoundingBox().getCenter().subtract(var2.toVector());
            double d0 = vector.length();
            if (player1 == var3
                || !(d0 >= 3.0) && (!(d0 > 0.01) || world.rayTraceBlocks(var2, vector.clone().normalize(), d0, FluidCollisionMode.NEVER, true) == null)) {
                double d1 = GrenadierAttack.damage(player1 == var3 ? 0.0 : d0);
                if (!(d1 <= 0.0)) {
                    int i = player1.getNoDamageTicks();
                    double d2 = player1.getHealth() + player1.getAbsorptionAmount();
                    this.shotTarget = player1;
                    this.scriptedDamage = true;
                    this.shotEvent = null;

                    try {
                        player1.setNoDamageTicks(0);
                        player1.damage(d1, DamageSource.builder(DamageType.EXPLOSION).withDirectEntity(this.boss).withCausingEntity(this.boss).build());
                    } finally {
                        this.scriptedDamage = false;
                        this.shotTarget = null;
                    }

                    if (d2 <= player1.getHealth() + player1.getAbsorptionAmount()) {
                        player1.setNoDamageTicks(Math.max(i, player1.getNoDamageTicks()));
                    }
                }
            }
        }

        world.spawnParticle(Particle.EXPLOSION_EMITTER, var1, 1);
        world.spawnParticle(Particle.CLOUD, var1, 20, 0.35, 0.35, 0.35, 0.02);
        world.playSound(var1, Sound.ENTITY_GENERIC_EXPLODE, 2.5F, 1.1F);
        this.lastShot = "grenade impact";
    }

    private void clearSapper() {
        if (this.sapperRocket != null) {
            this.sapperRocket.remove();
        }

        this.sapperRocket = null;
        this.sapperRocketPos = null;
        this.sapperVelocity = null;
        this.sapperAim = null;
        this.sapperLockedMuzzle = null;
        this.sapperAimUntil = 0;
        this.sapperCover = null;
        this.sapperCoverUntil = 0;
        this.pushAt = this.pushUntil = this.pushCooldown = this.escapeUntil = 0;
        this.pushTarget = null;
        this.sapperRawDamage = -1.0;
    }

    private void tickSapper(Location var1) {
        this.tickSapperRocket();
        if (this.active && this.boss != null) {
            if (this.reloadUntil > 0) {
                this.stopMotion();
                this.motion = RangedSoldier.Motion.RELOAD;
                this.movementInfo = "kneeling reload";
            } else {
                if (this.motion == RangedSoldier.Motion.RELOAD) {
                    this.motion = RangedSoldier.Motion.HOLD;
                    this.motionUntil = this.ticks;
                    this.nextPlan = this.ticks;
                }

                if (this.sapperAim != null) {
                    this.stopMotion();
                    this.motion = RangedSoldier.Motion.AIM;
                    this.movementInfo = "laser warning (locked aim)";
                    this.faceSapper(this.sapperAim);
                    Location location1 = this.sapperLockedMuzzle.clone();
                    this.drawSapperLaser(location1, this.sapperAim, this.number("range", 48.0));
                    if (this.ticks >= this.sapperAimUntil && this.sapperRocket == null) {
                        Vector vector3 = this.sapperAim;
                        this.sapperAim = null;
                        this.rounds--;
                        this.shotsFired++;
                        this.lastFireTick = this.ticks;
                        this.nextShot = this.ticks + (int)this.number("interval", 20.0);
                        this.launchSapperRocket(location1, vector3);
                    }
                } else if (this.pushUntil > 0) {
                    this.tickPush(var1);
                } else if (this.ticks < this.escapeUntil) {
                    this.motion = RangedSoldier.Motion.ESCAPE;
                } else {
                    if (this.motion == RangedSoldier.Motion.ESCAPE) {
                        this.stopMotion();
                        this.motion = RangedSoldier.Motion.HOLD;
                        this.nextPlan = this.ticks;
                    }

                    Player player = this.trackedTarget == null ? null : Bukkit.getPlayer(this.trackedTarget);
                    if (!this.validTarget(player) || !this.inArena(player.getLocation()) && !this.reactiveEngagement(player, var1)) {
                        this.forget();
                        player = null;
                    }

                    if (player != null && this.canSee(player)) {
                        this.lastSeen = player.getLocation().clone();
                        this.lastSeenTick = this.ticks;
                    }

                    if (player != null
                        && (
                            this.lastSeen == null
                                || !remembers(this.ticks, this.lastSeenTick, this.memoryTicks())
                                || !this.pursuitEnabled() && !this.canSee(player)
                        )) {
                        this.forget();
                        player = null;
                    }

                    if (player == null) {
                        player = this.targets(this.home, this.number("radius", 40.0))
                            .stream()
                            .filter(this::canSee)
                            .min(Comparator.comparingDouble(var1x -> var1x.getLocation().distanceSquared(var1)))
                            .orElse(null);
                        if (player != null) {
                            this.trackedTarget = player.getUniqueId();
                            this.lastSeen = player.getLocation().clone();
                            this.lastSeenTick = this.ticks;
                        }
                    }

                    if (player != null
                        && this.inArena(var1)
                        && this.ticks >= this.pushCooldown
                        && var1.distanceSquared(player.getLocation()) <= 10.5625
                        && this.clearShot(player)) {
                        this.stopMotion();
                        Vector vector2 = player.getLocation().toVector().subtract(var1.toVector()).setY(0);
                        if (vector2.lengthSquared() > 0.001) {
                            this.faceSapper(vector2);
                        }

                        this.pushTarget = player.getUniqueId();
                        this.pushAt = this.ticks + 6;
                        this.pushUntil = this.ticks + 14;
                        this.pushCooldown = this.ticks + 60;
                        this.sapperCover = null;
                        this.sapperCoverUntil = 0;
                        this.motion = RangedSoldier.Motion.PUSH;
                        this.movementInfo = "launcher shove";
                        this.animate("push");
                    } else if (this.rounds <= 0) {
                        if (this.sapperCoverUntil == 0) {
                            this.sapperCoverUntil = this.ticks + 40;
                            this.sapperCover = player == null ? null : this.findSapperCover(var1, this.lastSeen == null ? player.getLocation() : this.lastSeen);
                        }

                        if (this.sapperCover != null
                            && this.ticks < this.sapperCoverUntil
                            && var1.distanceSquared(this.sapperCover) > 2.25
                            && this.boss.getPathfinder().hasPath()) {
                            this.motion = RangedSoldier.Motion.COVER;
                            this.movementInfo = "seeking cover before reload";
                        } else {
                            this.sapperCoverUntil = 0;
                            this.sapperCover = null;
                            this.stopMotion();
                            this.motion = RangedSoldier.Motion.RELOAD;
                            this.reloadCount++;
                            this.reloadUntil = this.ticks + (int)this.number("reload", 160.0);
                            this.animate("reload");
                            var1.getWorld().playSound(var1, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1.0F, 0.65F);
                        }
                    } else if (!this.inArena(var1)) {
                        this.sapperAim = null;
                        this.forget();
                        this.returnHome(var1);
                    } else if (!this.tickReaction(var1)) {
                        Player player1 = this.reactiveTarget(var1);
                        if (player1 != null) {
                            player = player1;
                        }

                        if (player == null) {
                            this.sapperAim = null;
                            this.returnHome(var1);
                        } else {
                            double d0 = var1.distance(player.getLocation());
                            double d1 = this.number("range", 48.0);
                            boolean flag = this.clearShot(player);
                            if (flag && !(d0 > d1)) {
                                if (this.motion == RangedSoldier.Motion.PURSUE
                                    || this.motion == RangedSoldier.Motion.RETURN
                                    || this.motion == RangedSoldier.Motion.AIM
                                    || this.motion == RangedSoldier.Motion.COVER) {
                                    this.stopMotion();
                                    this.motion = RangedSoldier.Motion.HOLD;
                                    this.nextPlan = this.ticks;
                                }

                                double d2 = this.number("preferred", 25.0);
                                double d3 = this.number("retreat", 18.0);
                                if (this.ticks >= this.nextPlan) {
                                    this.nextPlan = this.ticks + 12;
                                    Vector vector = this.horizontalAway(var1, player.getLocation());
                                    if (d0 < d3 && this.navigate(var1, vector, Math.min(6.0, Math.max(2.0, d2 - d0)))) {
                                        this.motion = RangedSoldier.Motion.RETREAT;
                                        this.motionUntil = this.ticks + 12;
                                        this.movementInfo = "opening distance";
                                        return;
                                    }

                                    if (d0 > d2 + 6.0 && this.navigate(var1, vector.multiply(-1), Math.min(5.0, d0 - d2))) {
                                        this.motion = RangedSoldier.Motion.ADVANCE;
                                        this.motionUntil = this.ticks + 12;
                                        this.movementInfo = "moving to preferred range";
                                        return;
                                    }

                                    this.stopMotion();
                                    this.motion = RangedSoldier.Motion.HOLD;
                                }

                                if (this.motion != RangedSoldier.Motion.RETREAT && this.motion != RangedSoldier.Motion.ADVANCE
                                    || this.ticks >= this.motionUntil
                                    || !this.boss.getPathfinder().hasPath()) {
                                    if (!SapperBalance.canStartAim(d0)) {
                                        if (!this.boss.getPathfinder().hasPath() || this.motion != RangedSoldier.Motion.RETREAT) {
                                            this.stopMotion();
                                            if (this.navigate(var1, this.horizontalAway(var1, player.getLocation()), 5.0)) {
                                                this.motion = RangedSoldier.Motion.RETREAT;
                                                this.motionUntil = this.ticks + 12;
                                            }

                                            this.movementInfo = "too close for rocket";
                                        }
                                    } else {
                                        if (this.ticks >= this.nextShot && this.sapperRocket == null) {
                                            this.stopMotion();
                                            Vector vector4 = player.getBoundingBox().getCenter().subtract(this.boss.getEyeLocation().toVector()).normalize();
                                            Location location = this.sapperMuzzle(var1, vector4);
                                            Vector vector1 = player.getBoundingBox().getCenter().subtract(location.toVector());
                                            if (vector1.lengthSquared() < 0.01
                                                || var1.getWorld()
                                                        .rayTraceBlocks(location, vector1.clone().normalize(), vector1.length(), FluidCollisionMode.NEVER, true)
                                                    != null) {
                                                this.movementInfo = "launcher muzzle obstructed";
                                                return;
                                            }

                                            this.sapperAim = vector1.normalize();
                                            this.sapperLockedMuzzle = location.clone();
                                            if (this.random.nextDouble(100.0) >= this.number("accuracy", 100.0)) {
                                                this.sapperAim
                                                    .add(new Vector((this.random.nextDouble() - 0.5) * 0.1, 0.0, (this.random.nextDouble() - 0.5) * 0.1))
                                                    .normalize();
                                                this.aimMisses++;
                                            }

                                            this.sapperAimUntil = this.ticks + 20;
                                            this.motion = RangedSoldier.Motion.AIM;
                                            this.faceSapper(this.sapperAim);
                                            this.drawSapperLaser(this.sapperLockedMuzzle, this.sapperAim, d1);
                                        }
                                    }
                                }
                            } else {
                                if (this.pursuitEnabled()) {
                                    this.routeTo(var1, this.lastSeen, RangedSoldier.Motion.PURSUE, "seeking firing position");
                                } else {
                                    this.stopMotion();
                                    this.motion = RangedSoldier.Motion.HOLD;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private Location sapperMuzzle(Location var1, Vector var2) {
        Vector vector = var2.clone().setY(0);
        if (vector.lengthSquared() < 0.001) {
            vector = new Vector(0, 0, 1);
        }

        vector.normalize();
        return var1.clone().add(0.0, 1.72, 0.0).add(new Vector(-vector.getZ(), 0.0, vector.getX()).multiply(0.38)).add(var2.clone().multiply(0.68));
    }

    private void tickPush(Location var1) {
        this.stopMotion();
        this.motion = RangedSoldier.Motion.PUSH;
        Player player = this.pushTarget == null ? null : Bukkit.getPlayer(this.pushTarget);
        if (this.pushAt > 0 && this.ticks >= this.pushAt) {
            this.pushAt = 0;
            if (this.validTarget(player) && var1.distanceSquared(player.getLocation()) <= 10.5625 && this.clearShot(player)) {
                BubbleShields.playerVelocity(player, this.horizontalAway(player.getLocation(), var1).multiply(0.72).setY(0.25));
                var1.getWorld().playSound(var1, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.8F);
                this.lastShot = "launcher shove: " + player.getName();
            }
        }

        if (this.ticks >= this.pushUntil) {
            this.pushUntil = 0;
            this.pushTarget = null;
            this.escapeUntil = this.ticks + 24;
            Vector vector = this.validTarget(player) ? this.horizontalAway(var1, player.getLocation()) : var1.getDirection().setY(0).multiply(-1).normalize();
            Vector vector1 = new Vector(-vector.getZ(), 0.0, vector.getX());

            for (Vector vector2 : new Vector[]{vector, vector.clone().add(vector1).normalize(), vector.clone().subtract(vector1).normalize()}) {
                if (this.navigate(var1, vector2, 6.0)) {
                    break;
                }
            }

            this.motion = RangedSoldier.Motion.ESCAPE;
            this.movementInfo = "retreating after shove";
        }
    }

    private void faceSapper(Vector var1) {
        Location location = this.boss.getLocation().setDirection(var1);
        this.boss.setRotation(location.getYaw(), location.getPitch());
        this.boss.setBodyYaw(location.getYaw());
    }

    private Location findSapperCover(Location var1, Location var2) {
        World world = var1.getWorld();
        Location location = var2.clone().add(0.0, 1.6, 0.0);

        for (int i = 0; i < 12; i++) {
            double d0 = i * Math.PI / 6.0;
            Location location1 = var1.clone().add(Math.cos(d0) * 5.0, 0.0, Math.sin(d0) * 5.0);
            if (this.inArena(location1) && world.isChunkLoaded(location1.getBlockX() >> 4, location1.getBlockZ() >> 4)) {
                PathResult pathresult = this.boss.getPathfinder().findPath(location1);
                if (pathresult != null
                    && pathresult.canReachFinalPoint()
                    && pathresult.getFinalPoint() != null
                    && pathresult.getPoints().stream().allMatch(this::inArena)) {
                    Location location2 = pathresult.getFinalPoint();
                    if (!(location2.distanceSquared(var1) < 2.0) && this.inArena(location2)) {
                        Vector vector = location2.clone().add(0.0, 1.3, 0.0).toVector().subtract(location.toVector());
                        if (!(vector.lengthSquared() < 0.1)
                            && world.rayTraceBlocks(location, vector.clone().normalize(), vector.length(), FluidCollisionMode.NEVER, true) != null
                            && this.boss.getPathfinder().moveTo(pathresult, this.number("pace", 1.3))) {
                            return location2;
                        }
                    }
                }
            }
        }

        return null;
    }

    private void drawSapperLaser(Location var1, Vector var2, double var3) {
        if (this.ticks % 2 == 0) {
            World world = var1.getWorld();
            RayTraceResult raytraceresult = world.rayTraceBlocks(var1, var2, var3, FluidCollisionMode.NEVER, true);
            double d0 = raytraceresult == null ? var3 : raytraceresult.getHitPosition().distance(var1.toVector());
            DustOptions dustoptions = new DustOptions(Color.fromRGB(255, 35, 25), 0.7F);

            for (double d1 = 0.6; d1 < d0; d1 += 0.65) {
                world.spawnParticle(Particle.DUST, var1.clone().add(var2.clone().multiply(d1)), 1, 0.0, 0.0, 0.0, 0.0, dustoptions, true);
            }
        }
    }

    private void launchSapperRocket(Location var1, Vector var2) {
        World world = var1.getWorld();
        this.sapperRocketPos = var1.clone();
        this.sapperRocketPos.setDirection(var2);
        this.sapperVelocity = var2.clone().multiply(2.8);
        this.sapperRocketLife = 0;
        ItemStack itemstack = new ItemStack(Material.PAPER);
        ItemMeta itemmeta = itemstack.getItemMeta();
        itemmeta.setItemModel(new NamespacedKey("rustfall", "projectile/sapper_rocket"));
        itemstack.setItemMeta(itemmeta);
        this.sapperRocket = world.spawn(this.sapperRocketPos, ItemDisplay.class, var1x -> {
            var1x.setItemStack(itemstack);
            var1x.setItemDisplayTransform(ItemDisplayTransform.FIXED);
            var1x.setPersistent(false);
            var1x.setTeleportDuration(1);
        });
        this.animate("fire");
        world.playSound(var1, Sound.ENTITY_GENERIC_EXPLODE, 4.0F, 0.7F);
        world.playSound(var1, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 3.0F, 0.55F);
        world.spawnParticle(Particle.FLAME, var1, 12, 0.15, 0.15, 0.15, 0.04);
        this.lastShot = "rocket launched";
    }

    private void tickSapperRocket() {
        if (this.sapperRocket != null) {
            World world = this.sapperRocketPos.getWorld();
            Location location = this.sapperRocketPos.clone().add(this.sapperVelocity);
            if (this.sapperRocket.isValid()
                && ++this.sapperRocketLife <= 200
                && !(location.getY() < world.getMinHeight())
                && !(location.getY() >= world.getMaxHeight())
                && world.getWorldBorder().isInside(location)
                && world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
                RayTraceResult raytraceresult = world.rayTrace(
                    this.sapperRocketPos,
                    this.sapperVelocity,
                    this.sapperVelocity.length(),
                    FluidCollisionMode.NEVER,
                    true,
                    0.22,
                    var1x -> var1x instanceof Player player3 && this.validTarget(player3)
                );
                double d0 = raytraceresult == null ? this.sapperVelocity.length() : raytraceresult.getHitPosition().distance(this.sapperRocketPos.toVector());
                Vector vector = this.sapperVelocity.clone().normalize();

                for (double d1 = 0.0; d1 < d0; d1 += 0.55) {
                    Location location2 = this.sapperRocketPos.clone().add(vector.clone().multiply(d1));
                    world.spawnParticle(Particle.FLAME, location2, 2, 0.04, 0.04, 0.04, 0.005);
                    world.spawnParticle(Particle.CLOUD, location2, 2, 0.05, 0.05, 0.05, 0.015);
                    world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, location2, 1, 0.02, 0.02, 0.02, 0.0);
                }

                if (raytraceresult == null) {
                    this.sapperRocketPos = location;
                    this.sapperRocket.teleport(location);
                } else {
                    Location location3 = raytraceresult.getHitPosition().toLocation(world);
                    this.sapperRocket.remove();
                    this.sapperRocket = null;
                    Location location1 = location3.clone().subtract(vector.clone().multiply(0.08));
                    LinkedHashSet<Player> linkedhashset = new LinkedHashSet<>();
                    if (raytraceresult.getHitEntity() instanceof Player player && this.validTarget(player)) {
                        linkedhashset.add(player);
                    }

                    for (Entity entity : world.getNearbyEntities(location3, 4.5, 4.5, 4.5)) {
                        if (entity instanceof Player player1 && this.validTarget(player1)) {
                            linkedhashset.add(player1);
                        }
                    }

                    ArrayList arraylist = new ArrayList();

                    for (Player player2 : linkedhashset) {
                        boolean flag = player2.equals(raytraceresult.getHitEntity());
                        Vector vector1 = player2.getBoundingBox().getCenter().subtract(location1.toVector());
                        double d2 = vector1.length();
                        if (flag
                            || !(d2 >= 4.5)
                                && (!(d2 > 0.01) || world.rayTraceBlocks(location1, vector1.clone().normalize(), d2, FluidCollisionMode.NEVER, true) == null)) {
                            double d3 = SapperBalance.impactDamage(this.number("damage", 22.0), d2, flag);
                            if (!(d3 <= 0.0)) {
                                AttributeInstance attributeinstance = player2.getAttribute(Attribute.ARMOR);
                                AttributeInstance attributeinstance1 = player2.getAttribute(Attribute.ARMOR_TOUGHNESS);
                                double d4 = attributeinstance == null ? 0.0 : attributeinstance.getValue();
                                double d5 = attributeinstance1 == null ? 0.0 : attributeinstance1.getValue();
                                double d6 = SapperBalance.calibratedRaw(SapperBalance.desiredDamage(d3, d4), d4, d5);
                                double d7 = player2.getHealth() + player2.getAbsorptionAmount();
                                int i = player2.getNoDamageTicks();
                                this.shotEvent = null;
                                this.shotTarget = player2;
                                this.scriptedDamage = true;
                                this.sapperRawDamage = d6;

                                try {
                                    player2.setNoDamageTicks(0);
                                    player2.damage(
                                        d6, DamageSource.builder(DamageType.EXPLOSION).withDirectEntity(this.boss).withCausingEntity(this.boss).build()
                                    );
                                } finally {
                                    this.scriptedDamage = false;
                                    this.shotTarget = null;
                                    this.sapperRawDamage = -1.0;
                                }

                                double d8 = d7 - player2.getHealth() - player2.getAbsorptionAmount();
                                if (d8 > 0.0) {
                                    this.damagingHits++;
                                } else {
                                    player2.setNoDamageTicks(Math.max(i, player2.getNoDamageTicks()));
                                }

                                arraylist.add(
                                    String.format(
                                        Locale.ROOT,
                                        "%s %s %.2f HP lost (%s)",
                                        player2.getName(),
                                        flag ? "DIRECT" : "SPLASH",
                                        d8,
                                        this.shotEvent == null
                                            ? "no event"
                                            : (this.shotEvent.isCancelled() ? "cancelled" : "final=" + this.shotEvent.getFinalDamage())
                                    )
                                );
                                if (!this.active || this.boss == null) {
                                    break;
                                }
                            }
                        }
                    }

                    world.spawnParticle(Particle.EXPLOSION_EMITTER, location3, 1, 0.0, 0.0, 0.0, 0.0);
                    world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, location3, 45, 0.55, 0.55, 0.55, 0.025);
                    world.spawnParticle(Particle.FLAME, location3, 40, 0.45, 0.45, 0.45, 0.045);
                    world.spawnParticle(Particle.CLOUD, location3, 35, 0.6, 0.6, 0.6, 0.04);
                    world.playSound(location3, Sound.ENTITY_GENERIC_EXPLODE, 4.0F, 0.65F);
                    world.playSound(location3, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 2.0F, 0.8F);
                    this.lastShot = "rocket impact: " + (arraylist.isEmpty() ? "no exposed targets" : String.join("; ", arraylist));
                }
            } else {
                this.sapperRocket.remove();
                this.sapperRocket = null;
            }
        }
    }

    private boolean validTarget(Player var1) {
        return var1 != null
            && var1.isOnline()
            && !var1.isDead()
            && var1.getGameMode() == GameMode.SURVIVAL
            && var1.getWorld().equals(this.home.getWorld())
            && !this.core.traderSafe(var1.getLocation());
    }

    static boolean windowGlass(Material var0) {
        String s = var0.name();
        return s.equals("GLASS") || s.equals("GLASS_PANE") || s.endsWith("_STAINED_GLASS") || s.endsWith("_STAINED_GLASS_PANE");
    }

    private boolean nativeSight(Player var1) {
        return this.nativeSight.computeIfAbsent(var1.getUniqueId(), var2 -> this.boss.hasLineOfSight(var1));
    }

    private boolean canSee(Player var1) {
        return this.awarenessSight.computeIfAbsent(var1.getUniqueId(), var2 -> this.computeAwareness(var1));
    }

    private boolean computeAwareness(Player var1) {
        if (this.nativeSight(var1)) {
            return true;
        }

        Location location = this.boss.getEyeLocation();
        Vector vector = var1.getEyeLocation().toVector().subtract(location.toVector());
        double d0 = vector.length();
        if (d0 < 0.01) {
            return true;
        }

        Vector vector1 = vector.normalize();

        for (int i = 0; i < 16 && d0 > 0.001; i++) {
            RayTraceResult raytraceresult = location.getWorld().rayTraceBlocks(location, vector1, d0, FluidCollisionMode.NEVER, true);
            if (raytraceresult == null) {
                return true;
            }

            Block block = raytraceresult.getHitBlock();
            if (block == null || !windowGlass(block.getType())) {
                return false;
            }

            Vector vector2 = raytraceresult.getHitPosition();
            double d1 = Double.POSITIVE_INFINITY;
            double[] adouble = new double[]{vector2.getX(), vector2.getY(), vector2.getZ()};
            double[] adouble1 = new double[]{vector1.getX(), vector1.getY(), vector1.getZ()};
            int[] aint = new int[]{block.getX(), block.getY(), block.getZ()};

            for (int j = 0; j < 3; j++) {
                if (Math.abs(adouble1[j]) > 1.0E-9) {
                    d1 = Math.min(d1, Math.max(0.0, (aint[j] + (adouble1[j] > 0.0 ? 1 : 0) - adouble[j]) / adouble1[j]));
                }
            }

            if (!Double.isFinite(d1)) {
                return false;
            }

            double d2 = location.toVector().distance(vector2) + d1 + 0.001;
            if (d2 >= d0) {
                return true;
            }

            location.add(vector1.clone().multiply(d2));
            d0 -= d2;
        }

        return false;
    }

    private boolean clearShot(Player var1) {
        return this.shotSight.computeIfAbsent(var1.getUniqueId(), var2 -> this.computeShot(var1));
    }

    private boolean freshShot(Player var1) {
        this.nativeSight.remove(var1.getUniqueId());
        this.shotSight.remove(var1.getUniqueId());
        return this.clearShot(var1);
    }

    private boolean computeShot(Player var1) {
        if (!this.nativeSight(var1)) {
            return false;
        }

        Location location = this.boss.getEyeLocation();
        Vector vector = var1.getEyeLocation().toVector().subtract(location.toVector());
        double d0 = vector.length();
        return d0 < 0.01 || location.getWorld().rayTraceBlocks(location, vector.normalize(), d0, FluidCollisionMode.NEVER, true) == null;
    }

    private void returnHome(Location var1) {
        if (var1.distanceSquared(this.home) <= 2.25) {
            if (this.motion != RangedSoldier.Motion.HOLD) {
                this.stopMotion();
            }

            this.motion = RangedSoldier.Motion.HOLD;
            this.motionUntil = this.ticks;
            this.navSample = null;
            this.movementInfo = "idle at spawn";
        } else {
            this.routeTo(var1, this.home, RangedSoldier.Motion.RETURN, "returning to spawn");
            if (this.ticks - this.lastProgress >= 300
                && this.home.getWorld().isChunkLoaded(this.home.getBlockX() >> 4, this.home.getBlockZ() >> 4)
                && this.home.getBlock().isPassable()
                && this.home.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()) {
                this.stopMotion();
                this.boss.teleport(this.home);
                this.motion = RangedSoldier.Motion.HOLD;
                this.motionUntil = this.ticks + 12;
                this.navSample = null;
                this.movementInfo = "emergency spawn recovery";
            }
        }
    }

    private boolean hasNearbyPursuitPlayer() {
        double d0 = this.pursuitRadius() + 8.0;

        for (Player player : this.tickPlayers) {
            if (this.validTarget(player) && player.getLocation().distanceSquared(this.home) <= d0 * d0) {
                return true;
            }
        }

        return false;
    }

    private void routeTo(Location var1, Location var2, RangedSoldier.Motion var3, String var4) {
        if (this.motion != var3) {
            this.stopMotion();
            this.motion = var3;
            this.nextRoute = this.ticks;
            this.navSample = var1.clone();
            this.lastProgress = this.ticks;
        }

        if (this.navSample == null || var1.distanceSquared(this.navSample) > 0.64) {
            this.navSample = var1.clone();
            this.lastProgress = this.ticks;
        }

        if (var2 != null && !(var1.distanceSquared(var2) <= 1.0)) {
            if (this.ticks >= this.nextRoute) {
                this.nextRoute = this.ticks + this.routeTicks();
                if (var3 == RangedSoldier.Motion.RETURN && this.trackedTarget == null && !this.hasNearbyPursuitPlayer()) {
                    this.nextRoute = this.nextRoute + this.idleRoutePhase;
                }

                if (!var2.getWorld().isChunkLoaded(var2.getBlockX() >> 4, var2.getBlockZ() >> 4)) {
                    this.stopMotion();
                    this.movementInfo = var4 + " (unloaded goal)";
                } else {
                    PathResult pathresult = this.boss.getPathfinder().findPath(var2);
                    if (pathresult == null
                        || pathresult.getFinalPoint() == null
                        || pathresult.getFinalPoint().distanceSquared(var1) < 0.5
                        || !pathresult.getPoints()
                            .stream()
                            .allMatch(
                                var3x -> var3 == RangedSoldier.Motion.RETURN
                                    ? var3x.getWorld().equals(this.home.getWorld())
                                        && var3x.distanceSquared(this.home)
                                            <= Math.max(this.pursuitRadius() * this.pursuitRadius(), var1.distanceSquared(this.home) + 4.0)
                                    : this.inArena(var3x)
                            )) {
                        this.stopMotion();
                        this.movementInfo = var4 + " (no route; retrying)";
                    } else if (!pathresult.canReachFinalPoint() && pathresult.getFinalPoint().distanceSquared(var2) >= var1.distanceSquared(var2)) {
                        this.stopMotion();
                        this.movementInfo = var4 + " (blocked; retrying)";
                    } else {
                        if (this.boss.getPathfinder().moveTo(pathresult, this.number("pace", 1.0))) {
                            this.movementInfo = var4;
                        } else {
                            this.movementInfo = var4 + " (route rejected)";
                        }
                    }
                }
            }
        } else {
            if (this.boss.getPathfinder().hasPath()) {
                this.stopMotion();
            }

            this.movementInfo = var4 + " (searching)";
        }
    }

    private void stopMotion() {
        this.boss.getPathfinder().stopPathfinding();
        Vector vector = this.boss.getVelocity();
        this.boss.setVelocity(new Vector(0.0, vector.getY(), 0.0));
    }

    private Vector horizontalAway(Location var1, Location var2) {
        Vector vector = var1.toVector().subtract(var2.toVector()).setY(0);
        return vector.lengthSquared() < 0.001 ? new Vector(1, 0, 0) : vector.normalize();
    }

    private boolean inArena(Location var1) {
        double d0 = this.pursuitEnabled() ? this.pursuitRadius() : this.number("radius", 16.0);
        return var1.getWorld().equals(this.home.getWorld()) && var1.distanceSquared(this.home) <= d0 * d0;
    }

    private boolean navigate(Location var1, Vector var2, double var3) {
        for (double d0 : new double[]{var3, var3 * 0.6, var3 * 0.35}) {
            Location location = var1.clone().add(var2.clone().multiply(d0));
            if (this.inArena(location) && (!this.alertActive() || this.reactionPoint(location))) {
                PathResult pathresult = this.boss.getPathfinder().findPath(location);
                if (pathresult != null
                    && pathresult.canReachFinalPoint()
                    && pathresult.getFinalPoint() != null
                    && this.inArena(pathresult.getFinalPoint())
                    && !(pathresult.getFinalPoint().distanceSquared(var1) < 1.0)
                    && (!this.alertActive() || pathresult.getPoints().stream().allMatch(this::reactionPoint))
                    && this.boss.getPathfinder().moveTo(pathresult, this.number("pace", 1.0))) {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean clearRoll(Location var1, Vector var2) {
        BoundingBox boundingbox = this.boss.getBoundingBox();

        for (double d0 = 0.25; d0 <= 3.5; d0 += 0.25) {
            Vector vector = var2.clone().multiply(d0);
            Location location = var1.clone().add(vector);
            if (!this.inArena(location)
                || !location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                || this.boss.wouldCollideUsing(boundingbox.clone().shift(vector))) {
                return false;
            }

            for (double d1 : new double[]{-0.28, 0.28}) {
                for (double d2 : new double[]{-0.28, 0.28}) {
                    if (!location.clone().add(d1, -0.2, d2).getBlock().getType().isSolid()) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    private boolean beginRoll(Player var1, Location var2, Vector var3) {
        if (this.number("rolls", 1.0) != 0.0 && this.tracker != null && this.boss.isOnGround() && this.ticks >= this.nextRoll && this.reloadUntil <= 0) {
            Vector vector = new Vector(-var3.getZ(), 0.0, var3.getX());
            int i = this.random.nextBoolean() ? 1 : -1;

            for (int j : new int[]{i, -i}) {
                Vector vector1 = vector.clone().multiply(j);
                if (this.clearRoll(var2, vector1)) {
                    float f = (float)Math.toDegrees(Math.atan2(var3.getX(), -var3.getZ()));
                    this.stopMotion();
                    this.boss.setRotation(f, 0.0F);
                    this.boss.setBodyYaw(f);
                    if (!this.animate(j == 1 ? "roll_left" : "roll_right")) {
                        this.nextRoll = this.ticks + 100;
                        return false;
                    }

                    this.rollDirection = vector1;
                    this.rollYaw = f;
                    this.rollStart = this.ticks;
                    this.motion = RangedSoldier.Motion.ROLL;
                    this.motionUntil = this.ticks + 20;
                    this.nextRoll = this.ticks + (int)this.number("rollcooldown", 140.0) + this.random.nextInt(61);
                    this.rollCount++;
                    this.movementInfo = "side dodge";
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private boolean sapper() {
        return this.id().equals("sapper");
    }

    private boolean suppressor() {
        return this.id().equals("suppressor");
    }

    private boolean siloSniper() {
        return this.id().equals("silo_sniper");
    }

    private boolean sniper() {
        return this.id().equals("grove_watcher") || this.siloSniper();
    }

    private boolean sniperPostPoint(Location var1) {
        return var1 != null
            && var1.getWorld().equals(this.home.getWorld())
            && SiloSniperAim.withinPost(var1.getX() - this.home.getX(), var1.getY() - this.home.getY(), var1.getZ() - this.home.getZ());
    }

    private boolean sniperSafePoint(Location var1) {
        if (!this.sniperPostPoint(var1)) {
            return false;
        }

        World world = var1.getWorld();
        return world.isChunkLoaded(var1.getBlockX() >> 4, var1.getBlockZ() >> 4) && world.getWorldBorder().isInside(var1)
            ? var1.getBlock().isPassable()
                && var1.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()
                && var1.clone().add(0.0, -0.2, 0.0).getBlock().getType().isSolid()
            : false;
    }

    private boolean sniperPath(Location var1) {
        return this.sniperPath(var1, null);
    }

    private boolean sniperPath(Location var1, Location var2) {
        if (!this.sniperSafePoint(var1)) {
            return false;
        } else {
            PathResult pathresult = this.boss.getPathfinder().findPath(var1);
            if (pathresult == null
                || !pathresult.canReachFinalPoint()
                || pathresult.getFinalPoint() == null
                || !this.sniperSafePoint(pathresult.getFinalPoint())
                || pathresult.getFinalPoint().distanceSquared(var1) > 1.0
                || !pathresult.getPoints().stream().allMatch(this::sniperSafePoint)) {
                return false;
            } else {
                return var2 != null && !this.sniperSheltered(pathresult.getFinalPoint(), var2)
                    ? false
                    : this.boss.getPathfinder().moveTo(pathresult, this.number("pace", 0.85));
            }
        }
    }

    private boolean sniperSheltered(Location var1, Location var2) {
        Location location = var1.clone().add(0.0, this.boss.getEyeHeight(), 0.0);
        Vector vector = var2.toVector().subtract(location.toVector());
        double d0 = vector.length();
        return d0 >= 0.01 && location.getWorld().rayTraceBlocks(location, vector.normalize(), d0, FluidCollisionMode.NEVER, true) != null;
    }

    private Location sniperReloadCover(Location var1, Location var2) {
        if (var2 != null && var2.getWorld().equals(var1.getWorld())) {
            for (double d0 : new double[]{2.0, 3.5}) {
                for (int i = 0; i < 8; i++) {
                    double d1 = i * Math.PI / 4.0;
                    Location location = this.home.clone().add(Math.cos(d1) * d0, 0.0, Math.sin(d1) * d0);
                    if (this.sniperSafePoint(location)
                        && !(location.distanceSquared(var1) < 1.0)
                        && this.sniperSheltered(location, var2)
                        && this.sniperPath(location, var2)) {
                        return location;
                    }
                }
            }

            return null;
        } else {
            return null;
        }
    }

    private void stopSniper() {
        if (this.boss.getPathfinder().hasPath() || this.boss.getVelocity().clone().setY(0).lengthSquared() > 0.0025) {
            this.stopMotion();
        }
    }

    private void startSniperReload(Location var1) {
        this.stopSniper();
        this.sniperCoverUntil = 0;
        this.sniperCover = null;
        this.motion = RangedSoldier.Motion.RELOAD;
        this.movementInfo = "reloading at post cover";
        this.reloadCount++;
        this.reloadUntil = this.ticks + (int)this.number("reload", 100.0);
        this.animate("reload");

        try {
            var1.getWorld().playSound(var1, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.9F, 0.8F);
        } catch (RuntimeException | LinkageError runtimeexception) {
            this.effectFailure(runtimeexception);
        }
    }

    private void tickSiloPost(Location var1, double var2) {
        this.dormant = false;
        if (this.reloadUntil > 0) {
            this.stopSniper();
            this.motion = RangedSoldier.Motion.RELOAD;
        } else if (this.rounds <= 0) {
            if (this.sniperCoverUntil == 0) {
                Player player1 = this.trackedTarget == null ? null : Bukkit.getPlayer(this.trackedTarget);
                Location location = this.validTarget(player1) && this.clearShot(player1)
                    ? player1.getEyeLocation()
                    : (this.lastSeen == null ? null : this.lastSeen.clone().add(0.0, 1.6, 0.0));
                this.sniperCover = this.sniperReloadCover(var1, location);
                this.sniperCoverUntil = this.ticks + 40;
                if (this.sniperCover != null) {
                    this.motion = RangedSoldier.Motion.COVER;
                    this.movementInfo = "moving to nearby reload cover";
                }
            }

            if (this.sniperCover == null
                || this.ticks >= this.sniperCoverUntil
                || !(var1.distanceSquared(this.sniperCover) > 0.81)
                || !this.sniperPostPoint(var1)
                || !this.boss.getPathfinder().hasPath()) {
                this.startSniperReload(var1);
            }
        } else if (!SiloSniperAim.atPost(var1.distanceSquared(this.home))) {
            if (this.motion != RangedSoldier.Motion.RETURN) {
                this.stopSniper();
                this.motion = RangedSoldier.Motion.RETURN;
                this.nextRoute = this.ticks;
            }

            if (this.ticks >= this.nextRoute) {
                this.nextRoute = this.ticks + this.routeTicks();
                if (!this.sniperPath(this.home)) {
                    this.stopSniper();
                }
            }

            this.movementInfo = "returning to firing post";
        } else {
            boolean flag = this.boss.getPathfinder().hasPath() || this.boss.getVelocity().lengthSquared() > 0.01 || !this.boss.isOnGround();
            this.stopSniper();
            this.motion = RangedSoldier.Motion.HOLD;
            this.movementInfo = "holding assigned firing post";
            double d0 = Math.min(var2, this.number("range", 45.0));
            if (this.alertActive()) {
                d0 = this.number("range", 45.0);
            }

            Player player = this.trackedTarget == null ? null : Bukkit.getPlayer(this.trackedTarget);
            if (!this.validTarget(player) || player.getLocation().distanceSquared(var1) > d0 * d0 || !this.clearShot(player)) {
                this.forget();
                player = this.targets(var1, d0)
                    .stream()
                    .filter(this::clearShot)
                    .min(Comparator.comparingDouble(var1x -> var1x.getLocation().distanceSquared(var1)))
                    .orElse(null);
            }

            if (player == null) {
                this.dormant = true;
            } else {
                this.trackedTarget = player.getUniqueId();
                this.lastSeen = player.getLocation().clone();
                this.lastSeenTick = this.ticks;
                Vector vector = player.getLocation().toVector().subtract(var1.toVector());
                float f = (float)Math.toDegrees(Math.atan2(-vector.getX(), vector.getZ()));
                this.boss.setRotation(f, 0.0F);
                this.boss.setBodyYaw(f);
                this.boss.lookAt(player);
                boolean flag1 = flag || this.boss.getVelocity().lengthSquared() > 0.01 || !this.boss.isOnGround();
                if (!SiloSniperAim.showAim(flag1, true, this.rounds > 0)) {
                    this.sniperAimTarget = null;
                    this.sniperAimLast = -2;
                } else {
                    this.movementInfo = "sniper aiming from post";
                    this.updateSniperAim(player);
                    if (this.ticks >= this.nextShot && SiloSniperAim.ready(this.ticks, this.sniperAimStart)) {
                        this.rounds--;
                        this.shotsFired++;
                        this.lastFireTick = this.ticks;
                        this.nextShot = this.ticks + (int)this.number("interval", 60.0);
                        this.shoot(player);
                    }
                }
            }
        }
    }

    private void updateSniperAim(Player var1) {
        boolean flag = !var1.getUniqueId().equals(this.sniperAimTarget) || this.sniperAimLast != this.ticks - 1;
        if (flag) {
            this.sniperAimStart = this.ticks;
            this.sniperAimTarget = var1.getUniqueId();
        }

        this.sniperAimLast = this.ticks;

        try {
            if (this.ticks % 2 != 0 && !flag) {
                return;
            }

            Location location = this.boss.getEyeLocation();
            Location location1 = var1.getEyeLocation();
            Vector vector = location1.toVector().subtract(location.toVector());
            double d0 = vector.length();
            if (d0 < 0.01) {
                return;
            }

            Location location2 = location.clone().add(vector.clone().normalize().multiply(0.55)).add(0.0, -0.25, 0.0);
            Vector vector1 = location2.toVector().subtract(location.toVector());
            World world = location.getWorld();
            if (world.rayTraceBlocks(location, vector1.clone().normalize(), vector1.length(), FluidCollisionMode.NEVER, true) != null) {
                location2 = location;
            }

            Vector vector2 = location1.toVector().subtract(location2.toVector());
            double d1 = vector2.length();
            if (d1 < 0.01) {
                return;
            }

            Vector vector3 = vector2.normalize();
            RayTraceResult raytraceresult = world.rayTraceBlocks(location2, vector3, d1, FluidCollisionMode.NEVER, true);
            if (raytraceresult != null) {
                d1 = raytraceresult.getHitPosition().distance(location2.toVector());
            }

            DustOptions dustoptions = new DustOptions(Color.fromRGB(255, 35, 25), 0.7F);

            for (double d2 = 0.4; d2 < d1; d2 += 0.8) {
                world.spawnParticle(Particle.DUST, location2.clone().add(vector3.clone().multiply(d2)), 1, 0.0, 0.0, 0.0, 0.0, dustoptions, true);
            }

            world.spawnParticle(Particle.DUST, location2, 1, 0.0, 0.0, 0.0, 0.0, new DustOptions(Color.fromRGB(255, 255, 235), 0.65F), true);
        } catch (RuntimeException | LinkageError runtimeexception) {
            this.effectFailure(runtimeexception);
        }
    }

    static boolean watcherShotReady(boolean var0, double var1, double var3, int var5, int var6, int var7, int var8, int var9, int var10) {
        return var0 && var1 <= var3 && var5 > 0 && var6 == 0 && var7 >= var8 && (var9 == 0 || var7 >= var10 + 20);
    }

    private boolean slugger() {
        return this.definition.shotgun();
    }

    static double shotgunDamage(double var0, double var2, double var4) {
        return var0 * Math.max(0.45, 1.0 - 0.55 * Math.max(0.0, var2 - 3.0) / Math.max(1.0, var4 - 3.0));
    }

    private boolean moveTactically(Player var1, Location var2, double var3, boolean var5, double var6) {
        if (this.slugger()) {
            double d2 = Math.min(this.number("preferred", 4.0), var6);
            if (var5 && var3 <= d2) {
                if (this.motion != RangedSoldier.Motion.HOLD) {
                    this.stopMotion();
                }

                this.motion = RangedSoldier.Motion.HOLD;
                this.movementInfo = "close-range fire";
                return false;
            } else {
                if (this.ticks >= this.nextPlan) {
                    this.nextPlan = this.ticks + 5;
                    Vector vector1 = this.horizontalAway(var2, var1.getLocation()).multiply(-1);
                    if (this.navigate(var2, vector1, Math.min(5.0, Math.max(2.0, var3 - d2)))) {
                        this.motion = RangedSoldier.Motion.ADVANCE;
                        this.movementInfo = "rush target";
                        return true;
                    }

                    this.stopMotion();
                    this.motion = RangedSoldier.Motion.HOLD;
                }

                if (this.reactiveEngagement(var1, var2) && !this.boss.getPathfinder().hasPath()) {
                    this.motion = RangedSoldier.Motion.HOLD;
                    this.movementInfo = "firing from reachable range";
                    return false;
                } else {
                    return this.motion == RangedSoldier.Motion.ADVANCE;
                }
            }
        } else if (this.motion == RangedSoldier.Motion.ROLL) {
            int i = this.ticks - this.rollStart;
            if (this.ticks < this.motionUntil && this.inArena(var2) && this.rollDirection != null) {
                double d3 = (i + 0.5) / 20.0;
                double d4 = 0.27 * Math.sin(Math.PI * d3);
                Vector vector6 = this.rollDirection.clone().multiply(d4);
                Location location = var2.clone().add(vector6);
                if (this.inArena(location)
                    && !this.boss.wouldCollideUsing(this.boss.getBoundingBox().clone().shift(vector6))
                    && location.clone().add(0.0, -0.2, 0.0).getBlock().getType().isSolid()) {
                    this.boss.setRotation(this.rollYaw, 0.0F);
                    this.boss.setBodyYaw(this.rollYaw);
                    vector6.setY(this.boss.getVelocity().getY());
                    this.boss.setVelocity(vector6);
                    return true;
                } else {
                    this.stopMotion();
                    this.motion = RangedSoldier.Motion.RECOVER;
                    this.motionUntil = Math.max(this.ticks + 24, this.rollStart + 44);
                    this.movementInfo = "dodge interrupted by terrain";
                    return true;
                }
            } else {
                this.stopMotion();
                this.motion = RangedSoldier.Motion.RECOVER;
                this.motionUntil = this.ticks + 24;
                return false;
            }
        } else {
            if (this.ticks < this.motionUntil) {
                return this.motion != RangedSoldier.Motion.HOLD && this.motion != RangedSoldier.Motion.RECOVER;
            }

            if (this.motion != RangedSoldier.Motion.HOLD && this.motion != RangedSoldier.Motion.RECOVER) {
                this.stopMotion();
                this.motion = RangedSoldier.Motion.RECOVER;
                this.motionUntil = this.ticks + 24;
                this.movementInfo = "stationary recovery";
                return false;
            }

            if (this.sniper() && watcherShotReady(var5, var3, var6, this.rounds, this.reloadUntil, this.ticks, this.nextShot, this.rollCount, this.rollStart)) {
                this.motion = RangedSoldier.Motion.HOLD;
                this.motionUntil = this.ticks + 1;
                this.movementInfo = "sniper holds for ready shot";
                return false;
            }

            if (this.ticks < this.nextPlan) {
                return false;
            }

            this.nextPlan = this.ticks + 10;
            Vector vector = this.horizontalAway(var2, var1.getLocation());
            double d0 = Math.min(this.number("retreat", 6.0), var6 * 0.65);
            double d1 = Math.max(d0 + 1.0, Math.min(this.number("preferred", 10.0), var6 * 0.85));
            if (var3 < d0 && var5) {
                if (this.beginRoll(var1, var2, vector)) {
                    return true;
                }

                Vector vector5 = new Vector(-vector.getZ(), 0.0, vector.getX());

                for (Vector vector3 : new Vector[]{vector, vector.clone().add(vector5).normalize(), vector.clone().subtract(vector5).normalize()}) {
                    if (this.navigate(var2, vector3, Math.min(5.0, d1 - var3))) {
                        this.motion = RangedSoldier.Motion.RETREAT;
                        this.motionUntil = this.ticks + 20;
                        this.movementInfo = "retreat then hold";
                        return true;
                    }
                }

                this.movementInfo = "no safe retreat";
            } else if (!var5 || var3 > var6) {
                Vector vector4 = vector.clone().multiply(-1);
                if (this.navigate(var2, vector4, Math.min(5.0, Math.max(2.0, var3 - d1)))) {
                    this.motion = RangedSoldier.Motion.ADVANCE;
                    this.motionUntil = this.ticks + 20;
                    this.movementInfo = "reposition for line of sight";
                    return true;
                }
            } else if (var3 <= d1 + 2.0 && var3 >= d0 && this.reloadUntil == 0 && this.random.nextDouble() < 0.25) {
                if (this.beginRoll(var1, var2, vector)) {
                    return true;
                }

                Vector vector2 = new Vector(-vector.getZ(), 0.0, vector.getX()).multiply(this.random.nextBoolean() ? 1 : -1);
                if (this.navigate(var2, vector2, 2.5)) {
                    this.motion = RangedSoldier.Motion.STRAFE;
                    this.motionUntil = this.ticks + 14;
                    this.movementInfo = "short flank";
                    return true;
                }
            }

            this.motion = RangedSoldier.Motion.HOLD;
            this.motionUntil = this.ticks + 28;
            this.movementInfo = "hold and fire";
            return false;
        }
    }

    private void effectFailure(Throwable var1) {
        this.lastEffect = var1.getClass().getSimpleName() + ": " + var1.getMessage();
        if (!this.effectWarned) {
            this.effectWarned = true;
            this.core.getLogger().log(Level.WARNING, this.id() + " visual effect failed (combat continues)", var1);
        }
    }

    private void shoot(Player var1) {
        this.shoot(var1, false);
    }

    private void shoot(Player var1, boolean var2) {
        this.lastShot = "shot " + this.shotsFired + " pending";
        Location location = this.boss.getEyeLocation();
        Vector vector = var1.getEyeLocation().toVector().subtract(location.toVector());
        double d0 = vector.length();

        try {
            boolean flag = var2 && this.suppressor() && this.suppressorRetaliation(var1, this.boss.getLocation());
            if (var1.isDead() || var1.getGameMode() != GameMode.SURVIVAL || (flag ? !this.suppressorLongSight(var1) : !this.freshShot(var1))) {
                this.lastShot = "target invalid or blocked by cover";
                return;
            }

            double d1 = this.boss.getLocation().distance(var1.getLocation());
            double d2 = this.number("range", 22.0);
            if (!flag && d1 > d2) {
                this.lastShot = "out of range";
                return;
            }

            double d3 = this.number("accuracy", 70.0) * (flag ? SuppressorCombat.accuracyFactor(d1, d2) : 1.0);
            if (!(ThreadLocalRandom.current().nextDouble(100.0) >= d3)) {
                double d8 = this.guardian()
                    ? this.guardianDamage()
                    : (
                        this.slugger()
                            ? shotgunDamage(this.number("damage", 12.0), this.boss.getLocation().distance(var1.getLocation()), this.number("range", 7.0))
                            : this.number("damage", 10.0)
                    );
                double d4 = var1.getHealth() + var1.getAbsorptionAmount();
                int i = var1.getNoDamageTicks();
                this.shotEvent = null;
                this.shotTarget = var1;

                try {
                    this.scriptedDamage = true;
                    var1.setNoDamageTicks(0);
                    if (this.damageMode().equals("native")) {
                        var1.damage(d8, this.boss);
                    } else {
                        var1.damage(d8, DamageSource.builder(DamageType.MOB_PROJECTILE).withDirectEntity(this.boss).withCausingEntity(this.boss).build());
                    }
                } finally {
                    this.scriptedDamage = false;
                    this.shotTarget = null;
                }

                double d5 = d4 - var1.getHealth() - var1.getAbsorptionAmount();
                if (d5 > 0.0) {
                    this.damagingHits++;
                }

                if (d5 <= 0.0) {
                    var1.setNoDamageTicks(Math.max(i, var1.getNoDamageTicks()));
                }

                this.lastShot = String.format(
                    Locale.ROOT,
                    "%s [%s]: %.2f HP lost; %s; invulnerable=%s",
                    var1.getName(),
                    this.damageMode(),
                    d5,
                    this.shotEvent == null
                        ? "no damage event"
                        : (this.shotEvent.isCancelled() ? "event CANCELLED" : "event final=" + this.shotEvent.getFinalDamage()),
                    var1.isInvulnerable()
                );
                return;
            }

            this.aimMisses++;
            this.lastShot = "MISS (aim spread): " + var1.getName();
            Vector vector1 = new Vector(-vector.getZ(), 0.0, vector.getX());
            if (vector1.lengthSquared() < 0.001) {
                vector1 = new Vector(1, 0, 0);
            }

            vector1.normalize();
            ThreadLocalRandom threadlocalrandom = ThreadLocalRandom.current();
            vector.add(vector1.multiply((threadlocalrandom.nextBoolean() ? 1 : -1) * threadlocalrandom.nextDouble(1.1, 2.1)));
            d0 = vector.length();
        } catch (RuntimeException | LinkageError runtimeexception1) {
            this.lastShot = "ERROR " + runtimeexception1.getClass().getSimpleName() + ": " + runtimeexception1.getMessage();
            if (this.shotsFired == 1 || this.shotsFired % 30 == 0) {
                this.core.getLogger().log(Level.WARNING, this.id() + " shot failed", runtimeexception1);
            }

            return;
        } finally {
            try {
                this.animate("fire");
                World world = location.getWorld();
                if (this.guardian()) {
                    this.guardianGunSound(this.guardianMuzzle(this.boss.getLocation(), false));
                } else if (RifleAudio.enemyRifle(this.definition)) {
                    Location location1 = this.praetorian() ? this.praetorianGunMuzzle(this.boss.getLocation()) : location;
                    RifleAudio.play(location1, SoundCategory.HOSTILE, !this.praetorian() && !this.suppressor() ? 1.0F : 0.85F);
                } else {
                    world.playSound(location, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0F, 0.65F);
                    world.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 0.45F, 1.8F);
                }

                if (this.slugger() && d0 > 0.01) {
                    Vector vector3 = vector.clone().normalize();

                    for (int j = 0; j < 6; j++) {
                        Vector vector2 = vector3.clone()
                            .add(
                                new Vector(
                                    (this.random.nextDouble() - 0.5) * 0.12, (this.random.nextDouble() - 0.5) * 0.12, (this.random.nextDouble() - 0.5) * 0.12
                                )
                            )
                            .normalize();

                        for (double d6 = 0.6; d6 < Math.min(d0, 7.0); d6 += 1.1) {
                            world.spawnParticle(Particle.CRIT, location.clone().add(vector2.clone().multiply(d6)), 1, 0.0, 0.0, 0.0, 0.0);
                        }
                    }
                }

                if (d0 > 0.01) {
                    vector.normalize();
                    Location location2 = this.guardian()
                        ? this.guardianMuzzle(this.boss.getLocation(), false)
                        : (this.praetorian() ? this.praetorianGunMuzzle(this.boss.getLocation()) : location.clone().add(vector.clone().multiply(0.8)));
                    int k = this.guardian() ? 10 : (this.praetorian() ? 7 : 3);
                    double d9 = this.guardian() ? 0.08 : (this.praetorian() ? 0.05 : 0.0);
                    world.spawnParticle(Particle.FLAME, location2, k, d9, d9, d9, 0.0);
                    double d7 = 0.5;

                    while (d7 < d0) {
                        world.spawnParticle(Particle.CRIT, location.clone().add(vector.clone().multiply(d7)), 1, 0.0, 0.0, 0.0, 0.0);
                        d7 += var2 ? Math.max(0.65, d0 / 80.0) : 0.65;
                    }
                }

                this.lastEffect = "ok";
            } catch (RuntimeException | LinkageError runtimeexception) {
                this.effectFailure(runtimeexception);
            }
        }
    }

    public void reduceShotKnockback(EntityKnockbackEvent var1) {
        if (this.scriptedDamage && this.shotTarget != null && var1.getEntity().equals(this.shotTarget)) {
            double d0 = Math.max(0.0, Math.min(1.0, this.number("knockback", 0.35)));
            if (d0 == 0.0) {
                var1.setCancelled(true);
            } else if (d0 < 1.0) {
                var1.setKnockback(var1.getKnockback().clone().multiply(d0));
            }
        }
    }

    public void observeShot(EntityDamageEvent var1) {
        if (this.scriptedDamage && this.shotTarget != null && var1.getEntity().equals(this.shotTarget)) {
            this.shotEvent = var1;
        }
    }

    public void melee(EntityDamageByEntityEvent var1) {
        if (this.boss != null && var1.getDamager().equals(this.boss)) {
            if (!this.scriptedDamage) {
                var1.setCancelled(true);
            } else {
                if (this.sapper() && this.sapperRawDamage >= 0.0 && var1.getEntity().equals(this.shotTarget)) {
                    var1.setDamage(this.sapperRawDamage);
                }
            }
        }
    }

    public void death(EntityDeathEvent var1) {
        if (this.drone != null && var1.getEntity().equals(this.drone)) {
            var1.getDrops().clear();
            var1.setDroppedExp(0);
            this.loseDrone();
            EnemyChunkTickets.afterDeath(this, this.active);
        } else {
            if (this.boss != null && var1.getEntity().equals(this.boss)) {
                this.resetReaction();
                var1.getDrops().clear();
                var1.setDroppedExp(0);
                this.core.customEnemyDrops(this.id(), var1.getDrops());
                Object object = this.tracker;
                this.tracker = null;
                this.animateDeath(object);
                this.tickPlayers = List.of();
                this.dormant = false;
                this.boss = null;
                this.active = false;
                this.clearDrone();
                this.deployUntil = this.droneReady = 0;
                this.clearSapper();
                this.clearGrenade();
                this.clearGuardianFrags();
                this.clearPraetorianRockets();
                this.defeated = true;
                if (!this.supportInstance) {
                    this.core.enemyDefeated(this.id(), this.name());
                }
            }

            EnemyChunkTickets.afterDeath(this, this.active);
        }
    }

    private void animateDeath(Object var1) {
        if (var1 != null) {
            ;
        }
    }

    void clearInternal() {
        this.resetReaction();
        this.resetSuppressor();
        this.sniperCoverUntil = 0;
        this.sniperCover = null;
        this.dormant = false;
        this.tickPlayers = List.of();
        this.clearDrone();
        this.deployUntil = this.droneReady = 0;
        this.clearSapper();
        this.clearGrenade();
        this.clearGuardianFrags();
        this.clearPraetorianRockets();
        this.forget();
        this.navSample = null;
        this.active = false;
        this.ticks = 0;
        this.nextShot = 0;
        this.rounds = 0;
        this.reloadUntil = 0;
        this.shotsFired = 0;
        this.reloadCount = 0;
        this.aimMisses = 0;
        this.damagingHits = 0;
        this.lastFireTick = 0;
        this.lastShot = "none";
        this.lastEffect = "none";
        this.shotTarget = null;
        this.shotEvent = null;
        this.closeModel();
        if (this.boss != null) {
            this.boss.remove();
        }

        this.boss = null;
    }

    void spawn(Location var1) {
        EnemyChunkTickets.spawn(this, this.core, var1);
    }

    void clear() {
        EnemyChunkTickets.clear(this);
    }

    void reconcileChunk() {
        EnemyChunkTickets.reconcile(this, this.core, this.boss, this.active);
    }

    void spawnRecoveryBody(Location var1) {
        this.boss = var1.getWorld().spawn(var1, Husk.class, var1x -> {
            var1x.getPersistentDataContainer().set(new NamespacedKey(this.core, "custom_enemy"), PersistentDataType.STRING, this.id());
            var1x.setAdult();
            var1x.setCustomName("§6§l" + this.name());
            var1x.setCustomNameVisible(false);
            var1x.setRemoveWhenFarAway(false);
            var1x.setPersistent(false);
            var1x.setCanPickupItems(false);
            var1x.setSilent(true);
            double d0 = this.number("health", 350.0);
            if (this.guardian()) {
                this.guardianPhaseMax = d0;
                this.attr(var1x, Attribute.MAX_HEALTH, Math.min(1000.0, d0));
                GuardianPhaseHealth.Pool guardianphasehealth$pool = GuardianPhaseHealth.split(d0, var1x.getAttribute(Attribute.MAX_HEALTH).getValue());
                this.guardianReserve = guardianphasehealth$pool.reserve();
                var1x.setHealth(guardianphasehealth$pool.nativeHealth());
            } else {
                this.attr(var1x, Attribute.MAX_HEALTH, d0);
                var1x.setHealth(var1x.getAttribute(Attribute.MAX_HEALTH).getValue());
            }

            this.attr(var1x, Attribute.ATTACK_DAMAGE, 0.0);
            this.attr(var1x, Attribute.KNOCKBACK_RESISTANCE, 0.65);
            this.attr(var1x, Attribute.MOVEMENT_SPEED, 0.4);
            this.attr(var1x, Attribute.FOLLOW_RANGE, Math.min(128.0, this.pursuitRadius() + 8.0));
            if (this.guardian()) {
                this.attr(var1x, Attribute.SCALE, 1.55);
            } else if (this.praetorian()) {
                this.attr(var1x, Attribute.SCALE, 1.55);
            }
        });
        this.idleRoutePhase = Math.floorMod(this.boss.getUniqueId().hashCode(), 5);
        Bukkit.getMobGoals().removeAllGoals(this.boss);
        this.boss.setTarget(null);
        if (!this.core.getConfig().getBoolean(this.BASE + "custom-model", true) || !this.attach()) {
            EntityEquipment entityequipment = this.boss.getEquipment();
            entityequipment.setHelmet(new ItemStack(Material.IRON_HELMET));
            entityequipment.setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
            entityequipment.setLeggings(new ItemStack(Material.IRON_LEGGINGS));
            entityequipment.setBoots(new ItemStack(Material.IRON_BOOTS));
            entityequipment.setItemInMainHand(new ItemStack(Material.CROSSBOW));
            this.boss.setCustomNameVisible(true);
        }
    }

    Husk recoveryBoss() {
        return this.boss;
    }

    Location recoveryHome() {
        return this.home;
    }

    double recoveryPhaseMax() {
        return this.guardianPhaseMax;
    }

    double recoveryReserve() {
        return this.guardianReserve;
    }

    void restoreRecoveryPhase(double var1, double var3) {
        this.guardianPhaseMax = var1;
        this.guardianReserve = var3;
    }

    void removeRecoveryBody() {
        this.closeModel();
        if (this.boss != null) {
            this.boss.remove();
        }

        this.boss = null;
    }

    void resumeRecoveryNavigation() {
        this.nextRoute = 0;
        this.nextPlan = 0;
        this.nextReactionPlan = 0;
    }

    double recoveryRadius() {
        return this.number("radius", 16.0);
    }

    boolean recoveryEngaged() {
        return this.alertActive()
            | Objects.nonNull(this.trackedTarget)
            | Objects.nonNull(this.dronePendingTarget)
            | Objects.nonNull(this.droneSearchTarget)
            | Objects.nonNull(this.droneDestination);
    }

    private record GuardianFrag(ItemDisplay display, Location at, int explodeAt) {
    }

    private enum Motion {
        HOLD,
        RETREAT,
        ADVANCE,
        STRAFE,
        ROLL,
        RECOVER,
        PURSUE,
        RETURN,
        COVER,
        AIM,
        RELOAD,
        PUSH,
        ESCAPE;
    }

    private record PraetorianRocket(ItemDisplay display, Location pos, Vector velocity, Location target, int life) {
    }
}
