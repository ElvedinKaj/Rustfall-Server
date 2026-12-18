package rustfall;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

final class FinalHud {
    private int phase;
    private int announced;
    private int remaining;
    private BossBar notice;

    private void hide() {
        if (this.notice != null) {
            this.notice.removeAll();
            this.notice = null;
        }

        this.remaining = 0;
    }

    void clear() {
        this.hide();
        this.announced = 0;
        this.phase = 0;
    }

    private static RangedSoldier boss(Objectives var0, String var1) {
        if (var0.core.isRunning() && var1 != null && !var1.isBlank() && var0.activated.contains(var1)) {
            String s = var0.bossId(var1);
            if (s != null && var0.enemies.exists(s) && !var0.enemies.completed(s)) {
                for (RangedSoldier rangedsoldier : var0.enemies.instances(s)) {
                    if (rangedsoldier.healthEntity() != null) {
                        return rangedsoldier;
                    }
                }

                return null;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    static double fraction(RangedSoldier var0) {
        if (!var0.guardian()) {
            return var0.healthFraction();
        }

        double d0 = var0.recoveryPhaseMax();
        return d0 > 0.0 && Double.isFinite(d0) ? Math.clamp(var0.displayHealth() / d0, 0.0, 1.0) : Double.NaN;
    }

    static Component label(Component var0, Objectives var1, String var2) {
        if (!var2.equals(var1.finalId())) {
            return var0;
        }

        RangedSoldier rangedsoldier = boss(var1, var2);
        if (rangedsoldier == null) {
            return var0;
        }

        double d0 = fraction(rangedsoldier);
        if (!Double.isFinite(d0)) {
            return var0;
        }

        int i = (int)Math.ceil(d0 * 100.0 - 1.0E-9);
        if (d0 > 0.0 && d0 < 1.0) {
            i = Math.clamp(i, 1, 99);
        }

        int j = (i + 9) / 10;
        NamedTextColor namedtextcolor = d0 <= 0.25 ? NamedTextColor.RED : (d0 <= 0.5 ? NamedTextColor.YELLOW : NamedTextColor.GREEN);
        Component object;
        if (rangedsoldier.guardian()) {
            long k = (long)Math.ceil(rangedsoldier.recoveryPhaseMax());
            long l = Math.clamp((long)Math.ceil(rangedsoldier.displayHealth()), 0L, k);
            object = Component.text(
                    "Guardian • Phase " + (rangedsoldier.guardianPhaseTwo ? "2" : "1") + " of 2",
                    rangedsoldier.guardianPhaseTwo ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.GOLD
                )
                .append(Component.newline())
                .append(Component.text(l + "/" + k + " HP  [", NamedTextColor.WHITE));
        } else {
            object = Component.text("Boss [", NamedTextColor.WHITE);
        }

        return object.append(Component.text("|".repeat(j), namedtextcolor))
            .append(Component.text("|".repeat(10 - j), NamedTextColor.DARK_GRAY))
            .append(Component.text("] ", NamedTextColor.WHITE))
            .append(Component.text(i + (rangedsoldier.guardian() ? "%" : "% HP"), namedtextcolor));
    }

    private void show(String var1, BarColor var2, double var3, String var5) {
        this.hide();
        this.notice = Bukkit.createBossBar(var1, var2, BarStyle.SEGMENTED_10);
        this.notice.setProgress(var3);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (var5 != null) {
                player.sendMessage(var5);
            }

            this.notice.addPlayer(player);
        }

        this.remaining = 8;
    }

    void tick(Objectives var1) {
        if (var1.core.isRunning()) {
            if (this.remaining > 0 && --this.remaining == 0) {
                this.hide();
            }

            if (this.announced != 2 || this.phase == 1 || this.notice != null) {
                RangedSoldier rangedsoldier = boss(var1, var1.finalId());
                if (rangedsoldier != null) {
                    double d0 = fraction(rangedsoldier);
                    if (d0 > 0.0 && d0 <= 1.0) {
                        int i = rangedsoldier.guardian() ? (rangedsoldier.guardianPhaseTwo ? 2 : 1) : 0;
                        if (i >= this.phase) {
                            boolean flag = i > this.phase;
                            if (flag) {
                                this.phase = i;
                                this.announced = 0;
                            }

                            String s = rangedsoldier.guardian() ? "Silo Guardian • Phase " + i : "Final boss";
                            int j = d0 <= 0.25 ? 2 : (d0 <= 0.5 ? 1 : 0);
                            if (j > this.announced) {
                                String s1 = j == 1 ? "50%" : (this.announced == 0 ? "50% and 25%" : "25%");
                                String s2 = j == 2 ? "§c" : "§e";
                                this.announced = j;
                                this.show(s2 + s + " • " + s1 + " HP reached", j == 2 ? BarColor.RED : BarColor.YELLOW, d0, s2 + s + " reached " + s1 + " HP!");
                            } else if (flag) {
                                this.show(
                                    (i == 2 ? "§d" : "§6") + s + " of 2" + (i == 2 ? " • Enraged!" : ""), i == 2 ? BarColor.RED : BarColor.YELLOW, d0, null
                                );
                            } else if (this.notice != null) {
                                this.notice.setProgress(d0);
                            }
                        }
                    }
                }
            }
        } else {
            if (this.phase != 0 || this.announced != 0 || this.notice != null) {
                this.clear();
            }
        }
    }
}
