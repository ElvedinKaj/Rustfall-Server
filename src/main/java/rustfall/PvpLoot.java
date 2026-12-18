package rustfall;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

final class PvpLoot implements Listener {
    static final List<String> COMMANDS = List.of("enable", "disable", "iron", "emerald", "cooldown", "status");
    private static final String KEY = "pvp-loot.";
    private final RustfallCore core;
    private final PvpLoot.Cooldowns cooldowns = new PvpLoot.Cooldowns();

    static boolean validRange(int var0, int var1) {
        return var0 >= 0 && var0 <= var1 && var1 <= 64;
    }

    static PvpLoot.Reward roll(PvpLoot.Settings var0, RandomGenerator var1) {
        return new PvpLoot.Reward(
            var1.nextInt(var0.ironMin(), var0.ironMax() + 1), var1.nextInt(100) < var0.chance() ? var1.nextInt(var0.emeraldMin(), var0.emeraldMax() + 1) : 0
        );
    }

    static boolean eligible(boolean var0, boolean var1, boolean var2, boolean var3, boolean var4, boolean var5, boolean var6, String var7, String var8) {
        return var0
            && var1
            && !var2
            && var3
            && var4
            && !var5
            && !var6
            && ("red".equals(var7) && "blue".equals(var8) || "blue".equals(var7) && "red".equals(var8));
    }

    PvpLoot(RustfallCore var1) {
        this.core = var1;
        Bukkit.getPluginManager().registerEvents(this, var1);
    }

    void reset() {
        this.cooldowns.clear();
    }

    private boolean enabled() {
        return this.core.getConfig().getBoolean("pvp-loot.enabled", true);
    }

    private PvpLoot.Settings settings() {
        FileConfiguration fileconfiguration = this.core.getConfig();
        return new PvpLoot.Settings(
            fileconfiguration.getInt("pvp-loot.iron-min", 12),
            fileconfiguration.getInt("pvp-loot.iron-max", 22),
            fileconfiguration.getInt("pvp-loot.emerald-min", 1),
            fileconfiguration.getInt("pvp-loot.emerald-max", 2),
            fileconfiguration.getInt("pvp-loot.emerald-chance", 50),
            fileconfiguration.getInt("pvp-loot.cooldown-seconds", 120)
        );
    }

    private static Player playerSource(Entity var0) {
        if (var0 instanceof Player player1) {
            return player1;
        } else if (var0 instanceof Projectile projectile && projectile.getShooter() instanceof Player player2) {
            return player2;
        } else {
            return var0 instanceof TNTPrimed tntprimed && tntprimed.getSource() instanceof Player player ? player : null;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void death(PlayerDeathEvent var1) {
        if (this.core.isRunning() && this.enabled()) {
            Player player = var1.getEntity();
            DamageSource damagesource = var1.getDamageSource();
            Entity entity = damagesource.getCausingEntity();
            Player player1 = playerSource(entity == null ? damagesource.getDirectEntity() : entity);
            if (player1 != null
                && eligible(
                    this.core.isRunning(),
                    this.enabled(),
                    player1.getUniqueId().equals(player.getUniqueId()),
                    player1.getGameMode() == GameMode.SURVIVAL,
                    player.getGameMode() == GameMode.SURVIVAL,
                    player1.hasMetadata("NPC") || player.hasMetadata("NPC"),
                    this.core.traderSafe(player.getLocation()) || this.core.traderSafe(player1.getLocation()),
                    this.core.matchSide(player1),
                    this.core.matchSide(player)
                )) {
                PvpLoot.Settings pvploot$settings;
                try {
                    pvploot$settings = this.settings();
                } catch (IllegalArgumentException illegalargumentexception) {
                    this.core.getLogger().warning("PvP loot ignored: " + illegalargumentexception.getMessage());
                    return;
                }

                UUID uuid = player.getUniqueId();
                long i = System.nanoTime() / 1000000L;
                if (this.cooldowns.ready(uuid, i, pvploot$settings.cooldown())) {
                    PvpLoot.Reward pvploot$reward = roll(pvploot$settings, ThreadLocalRandom.current());
                    if (pvploot$reward.iron() > 0) {
                        var1.getDrops().add(new ItemStack(Material.IRON_INGOT, pvploot$reward.iron()));
                    }

                    if (pvploot$reward.emerald() > 0) {
                        var1.getDrops().add(new ItemStack(Material.EMERALD, pvploot$reward.emerald()));
                    }

                    if (pvploot$reward.iron() > 0 || pvploot$reward.emerald() > 0) {
                        this.cooldowns.paid(uuid, i);
                    }
                }
            }
        }
    }

    private static int number(String[] var0, int var1) {
        return Integer.parseInt(var0[var1]);
    }

    boolean command(CommandSender var1, String[] var2) {
        if (!var1.hasPermission("rustfall.admin")) {
            var1.sendMessage("You do not have permission.");
            return true;
        }

        FileConfiguration fileconfiguration = this.core.getConfig();
        String s = var2.length < 2 ? "status" : var2[1].toLowerCase(Locale.ROOT);

        try {
            switch (s) {
                case "enable":
                case "disable":
                    if (var2.length != 2) {
                        throw new IllegalArgumentException("Use /rustfall pvploot " + s);
                    }

                    fileconfiguration.set("pvp-loot.enabled", s.equals("enable"));
                    break;
                case "iron":
                    if (var2.length != 4) {
                        throw new IllegalArgumentException("Use /rustfall pvploot iron <min> <max>");
                    }

                    int i1 = number(var2, 2);
                    int j1 = number(var2, 3);
                    if (!validRange(i1, j1)) {
                        throw new IllegalArgumentException("Iron: 0–64, min <= max.");
                    }

                    fileconfiguration.set("pvp-loot.iron-min", i1);
                    fileconfiguration.set("pvp-loot.iron-max", j1);
                    break;
                case "emerald":
                    if (var2.length != 5) {
                        throw new IllegalArgumentException("Use /rustfall pvploot emerald <min> <max> <chance-percent>");
                    }

                    int l = number(var2, 2);
                    int i = number(var2, 3);
                    int j = number(var2, 4);
                    if (validRange(l, i) && j >= 0 && j <= 100) {
                        fileconfiguration.set("pvp-loot.emerald-min", l);
                        fileconfiguration.set("pvp-loot.emerald-max", i);
                        fileconfiguration.set("pvp-loot.emerald-chance", j);
                        break;
                    }

                    throw new IllegalArgumentException("Emeralds: 0–64, min <= max; chance: 0–100.");
                case "cooldown":
                    if (var2.length != 3) {
                        throw new IllegalArgumentException("Use /rustfall pvploot cooldown <seconds>");
                    }

                    int k = number(var2, 2);
                    if (k >= 0 && k <= 3600) {
                        fileconfiguration.set("pvp-loot.cooldown-seconds", k);
                        break;
                    }

                    throw new IllegalArgumentException("Cooldown: 0–3600 seconds.");
                case "status":
                    PvpLoot.Settings pvploot$settings = this.settings();
                    var1.sendMessage(
                        "PvP loot: "
                            + (this.enabled() ? "ON" : "OFF")
                            + " | iron: "
                            + pvploot$settings.ironMin()
                            + "–"
                            + pvploot$settings.ironMax()
                            + " | emeralds: "
                            + pvploot$settings.emeraldMin()
                            + "–"
                            + pvploot$settings.emeraldMax()
                            + " ("
                            + pvploot$settings.chance()
                            + "%) | victim cooldown: "
                            + pvploot$settings.cooldown()
                            + "s | active match only"
                    );
                    return true;
                default:
                    throw new IllegalArgumentException("/rustfall pvploot " + String.join(" | ", COMMANDS));
            }
        } catch (IllegalArgumentException illegalargumentexception) {
            var1.sendMessage(illegalargumentexception.getMessage());
            return true;
        }

        this.core.saveConfig();
        var1.sendMessage("PvP loot " + s + " saved.");
        return true;
    }

    static final class Cooldowns {
        private final Map<UUID, Long> last = new HashMap<>();

        boolean ready(UUID var1, long var2, int var4) {
            Long olong = this.last.get(var1);
            return olong == null || var2 - olong >= var4 * 1000L;
        }

        void paid(UUID var1, long var2) {
            this.last.put(var1, var2);
        }

        void clear() {
            this.last.clear();
        }
    }

    record Reward(int iron, int emerald) {
    }

    record Settings(int ironMin, int ironMax, int emeraldMin, int emeraldMax, int chance, int cooldown) {
        Settings(int ironMin, int ironMax, int emeraldMin, int emeraldMax, int chance, int cooldown) {
            if (PvpLoot.validRange(ironMin, ironMax)
                && PvpLoot.validRange(emeraldMin, emeraldMax)
                && chance >= 0
                && chance <= 100
                && cooldown >= 0
                && cooldown <= 3600) {
                this.ironMin = ironMin;
                this.ironMax = ironMax;
                this.emeraldMin = emeraldMin;
                this.emeraldMax = emeraldMax;
                this.chance = chance;
                this.cooldown = cooldown;
            } else {
                throw new IllegalArgumentException("Amounts: 0–64, min <= max; chance: 0–100; cooldown: 0–3600 seconds.");
            }
        }
    }
}
