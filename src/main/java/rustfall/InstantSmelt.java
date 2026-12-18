package rustfall;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Furnace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.SmokingRecipe;

final class InstantSmelt implements Listener {
    private final RustfallCore core;
    private final Map<Block, CookingRecipe<?>> pending = new HashMap<>();
    private final Set<Block> queued = new HashSet<>();

    InstantSmelt(RustfallCore var1) {
        this.core = var1;
        Bukkit.getPluginManager().registerEvents(this, var1);
    }

    private boolean enabled() {
        return this.core.getConfig().getBoolean("instant-smelt.enabled", true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void start(FurnaceStartSmeltEvent var1) {
        if (this.enabled()) {
            this.queue(var1.getBlock(), var1.getRecipe());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void burn(FurnaceBurnEvent var1) {
        if (this.enabled() && var1.isBurning() && var1.willConsumeFuel()) {
            this.queue(var1.getBlock(), null);
        }
    }

    private void queue(Block var1, CookingRecipe<?> var2) {
        if (var2 != null) {
            this.pending.put(var1, var2);
        }

        if (this.queued.add(var1)) {
            Bukkit.getScheduler().runTask(this.core, () -> {
                this.queued.remove(var1);
                CookingRecipe cookingrecipe = this.pending.remove(var1);
                if (this.enabled() && var1.getWorld().isChunkLoaded(var1.getX() >> 4, var1.getZ() >> 4)) {
                    this.batch(var1, cookingrecipe);
                }
            });
        }
    }

    static boolean empty(ItemStack var0) {
        return var0 == null || var0.getType().isAir() || var0.getAmount() <= 0;
    }

    static int affordable(int var0, int var1, int var2) {
        return Math.max(0, (Math.max(0, var0 - 1) + Math.max(0, var1)) / Math.max(1, var2));
    }

    private static boolean recipeType(Block var0, CookingRecipe<?> var1) {
        return switch (var0.getType()) {
            case FURNACE -> var1 instanceof FurnaceRecipe;
            case BLAST_FURNACE -> var1 instanceof BlastingRecipe;
            case SMOKER -> var1 instanceof SmokingRecipe;
            default -> false;
        };
    }

    private CookingRecipe<?> find(Block var1, ItemStack var2) {
        CookingRecipe cookingrecipe = null;
        Iterator iterator = Bukkit.recipeIterator();

        while (iterator.hasNext()) {
            Recipe recipe = (Recipe)iterator.next();
            if (recipe instanceof CookingRecipe cookingrecipe1 && recipeType(var1, cookingrecipe1) && cookingrecipe1.getInputChoice().test(var2)) {
                if (cookingrecipe != null) {
                    return null;
                }

                cookingrecipe = cookingrecipe1;
            }
        }

        return cookingrecipe;
    }

    private void batch(Block var1, CookingRecipe<?> var2) {
        if (var1.getState() instanceof Furnace furnace) {
            FurnaceInventory furnaceinventory = furnace.getSnapshotInventory();
            ItemStack itemstack = furnaceinventory.getSmelting();
            ItemStack itemstack1 = furnaceinventory.getResult();
            ItemStack itemstack2 = furnaceinventory.getFuel();
            if (!empty(itemstack) && furnace.getBurnTime() > 1) {
                if (itemstack.getType() != Material.WET_SPONGE && !(Math.abs(furnace.getCookSpeedMultiplier() - 1.0) > 1.0E-6)) {
                    if (var2 == null) {
                        var2 = this.find(var1, itemstack);
                    }

                    if (var2 != null && recipeType(var1, var2) && var2.getInputChoice().test(itemstack)) {
                        int i = var2.getCookingTime();
                        if (i > 0 && i <= 32767 && furnace.getCookTimeTotal() == i) {
                            int j = furnace.getBurnTime();
                            int k = Math.clamp(furnace.getCookTime(), 0, i - 1);
                            int l = 0;
                            ItemStack itemstack3 = itemstack.clone();
                            ItemStack itemstack4 = empty(itemstack1) ? null : itemstack1.clone();
                            ItemStack itemstack5 = empty(itemstack2) ? null : itemstack2.clone();
                            int i1 = itemstack.getAmount();
                            ItemStack itemstack6 = empty(itemstack1) ? null : itemstack1.clone();

                            while (i1 > 0 && l < 64 && affordable(j, k, i) > 0) {
                                ItemStack itemstack7 = var2.getResult().clone();
                                if (empty(itemstack7) || !fits(itemstack6, itemstack7, furnaceinventory.getMaxStackSize())) {
                                    break;
                                }

                                ItemStack itemstack8 = itemstack.clone();
                                itemstack8.setAmount(i1);
                                FurnaceSmeltEvent furnacesmeltevent = new FurnaceSmeltEvent(var1, itemstack8, itemstack7, var2);
                                Bukkit.getPluginManager().callEvent(furnacesmeltevent);
                                if (furnacesmeltevent.isCancelled()
                                    || empty(furnacesmeltevent.getResult())
                                    || !fits(itemstack6, furnacesmeltevent.getResult(), furnaceinventory.getMaxStackSize())) {
                                    break;
                                }

                                itemstack7 = furnacesmeltevent.getResult().clone();
                                if (itemstack6 == null) {
                                    itemstack6 = itemstack7;
                                } else {
                                    itemstack6.setAmount(itemstack6.getAmount() + itemstack7.getAmount());
                                }

                                i1--;
                                l++;
                                j -= i - k;
                                k = 0;
                            }

                            if (l != 0) {
                                if (i1 > 0
                                    && affordable(j, k, i) == 0
                                    && j > 1
                                    && !empty(itemstack2)
                                    && furnaceinventory.isFuel(itemstack2)
                                    && fits(itemstack6, var2.getResult(), furnaceinventory.getMaxStackSize())) {
                                    k += j - 1;
                                    j = 1;
                                }

                                if (var1.getState() instanceof Furnace furnace1
                                    && same(furnace1.getInventory().getSmelting(), itemstack3)
                                    && same(furnace1.getInventory().getResult(), itemstack4)
                                    && same(furnace1.getInventory().getFuel(), itemstack5)
                                    && furnace1.getBurnTime() == furnace.getBurnTime()
                                    && furnace1.getCookTime() == furnace.getCookTime()) {
                                    if (i1 == 0) {
                                        furnaceinventory.setSmelting(null);
                                    } else {
                                        ItemStack itemstack9 = itemstack.clone();
                                        itemstack9.setAmount(i1);
                                        furnaceinventory.setSmelting(itemstack9);
                                    }

                                    furnaceinventory.setResult(itemstack6);
                                    furnace.setBurnTime((short)Math.max(1, j));
                                    furnace.setCookTime((short)k);
                                    furnace.setCookTimeTotal(i);
                                    furnace.setRecipeUsedCount(var2, furnace.getRecipeUsedCount(var2.getKey()) + l);
                                    furnace.update(false, false);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    static boolean fits(ItemStack var0, ItemStack var1, int var2) {
        return !empty(var1)
            && (empty(var0) || var0.isSimilar(var1))
            && (empty(var0) ? 0 : var0.getAmount()) + var1.getAmount() <= Math.min(var2, var1.getMaxStackSize());
    }

    private static boolean same(ItemStack var0, ItemStack var1) {
        return empty(var0) ? empty(var1) : !empty(var1) && var0.equals(var1);
    }
}
