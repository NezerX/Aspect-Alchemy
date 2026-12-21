package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CauldronState {
    public record HeatUpdate(boolean boilingChanged, boolean dirty) {}

    private final List<ItemStack> inventory;
    private final List<DyeColor> loadedDyes = new ArrayList<>();
    private @Nullable PotionContents pumpedPotion = null;
    private int tippedArrowsUsed = 0;
    private int heatTicks = 0;
    private boolean brewCompleted = false;
    private boolean pendingLevelDecrease = false;
    private @Nullable Integer previousWaterColor = null;

    private @Nullable AlchemyEngine.BrewResult cachedBrew = null;
    private @Nullable AlchemyEngine.BrewResult cachedTargetBrew = null;
    private @Nullable Integer cachedWaterColor = null;
    private int cachedGeneration = -1;
    private int cachedTargetGeneration = -1;

    public CauldronState() {
        this.inventory = new ArrayList<>(AlchemyConstants.MAX_INGREDIENTS);
        for (int i = 0; i < AlchemyConstants.MAX_INGREDIENTS; i++) {
            this.inventory.add(ItemStack.EMPTY);
        }
    }

    public HeatUpdate tickHeat(boolean hasHeatBelow, int cauldronLevel) {
        return tickHeat(hasHeatBelow ? 1 : 0, cauldronLevel);
    }

    public HeatUpdate tickHeat(int heatMultiplier, int cauldronLevel) {
        int boilTicks = AlchemyConstants.boilTicks();
        if (heatMultiplier > 0) {
            if (hasLoadedDye() || hasPumpedPotion() || getIngredientCount() == 0) {
                if (heatTicks != 0 || previousWaterColor != null) {
                    heatTicks = 0;
                    previousWaterColor = null;
                    invalidateCache();
                    return new HeatUpdate(false, true);
                }
                return new HeatUpdate(false, false);
            }
            if (brewCompleted) {
                return new HeatUpdate(false, false);
            }
            int targetCap = cauldronLevel >= 3 ? boilTicks : Math.max(0, boilTicks - 1);
            if (heatTicks < targetCap) {
                int step = AlchemyConstants.HEAT_CHECK_INTERVAL * heatMultiplier;
                heatTicks = Math.min(targetCap, heatTicks + step);
                if (cauldronLevel >= 3 && heatTicks >= boilTicks) {
                    brewCompleted = true;
                    previousWaterColor = null;
                    invalidateCache();
                    return new HeatUpdate(true, true);
                }
                return new HeatUpdate(false, true);
            }
            if (cauldronLevel >= 3 && heatTicks >= boilTicks && !brewCompleted) {
                brewCompleted = true;
                previousWaterColor = null;
                invalidateCache();
                return new HeatUpdate(true, true);
            }
            return new HeatUpdate(false, false);
        } else {
            if (!brewCompleted && heatTicks > 0) {
                heatTicks = 0;
                return new HeatUpdate(false, true);
            }
            return new HeatUpdate(false, false);
        }
    }

    public int getHeatTicks() {
        return heatTicks;
    }

    public boolean isBrewCompleted() {
        return brewCompleted;
    }

    public void coolHeat(int levelsAdded) {
        if (levelsAdded > 0 && heatTicks > 0 && !brewCompleted) {
            heatTicks = Math.max(0, heatTicks - 60 * levelsAdded);
        }
    }

    public boolean isBoiling() {
        return heatTicks >= AlchemyConstants.boilTicks();
    }

    public void markBoiling() {
        this.heatTicks = AlchemyConstants.boilTicks();
    }

    public boolean canAddIngredient() {
        return !hasPumpedPotion() && getIngredientCount() < AlchemyConstants.MAX_INGREDIENTS;
    }

    public int getIngredientCount() {
        int count = 0;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty()) count++;
        }
        return count;
    }

    public boolean addIngredient(ItemStack stack) {
        if (stack.isEmpty() || !canAddIngredient() || hasLoadedDye()) return false;
        for (ItemStack existing : inventory) {
            if (!existing.isEmpty() && existing.is(stack.getItem())) return false;
        }
        boolean hadCustomColor = !hasLoadedDye() && !hasPumpedPotion() && hasCustomWaterColor();
        int startColor = hadCustomColor ? getWaterColor() : -1;
        for (int i = 0; i < inventory.size(); i++) {
            if (inventory.get(i).isEmpty()) {
                inventory.set(i, stack.copyWithCount(1));
                if (brewCompleted) {
                    brewCompleted = false;
                    heatTicks = 0;
                    previousWaterColor = hadCustomColor ? startColor : null;
                } else if (hadCustomColor) {
                    heatTicks = 0;
                    previousWaterColor = startColor;
                }
                invalidateCache();
                return true;
            }
        }
        return false;
    }

    public void clearInventory() {
        for (int i = 0; i < inventory.size(); i++) {
            inventory.set(i, ItemStack.EMPTY);
        }
        brewCompleted = false;
        heatTicks = 0;
        previousWaterColor = null;
        invalidateCache();
    }

    public boolean loadDye(ItemStack stack) {
        if (!(stack.getItem() instanceof DyeItem dyeItem)) return false;
        return loadDye(dyeItem.getDyeColor());
    }

    public boolean loadDye(DyeColor dyeColor) {
        if (getIngredientCount() > 0 || hasPumpedPotion() || !getActiveEffects().isEmpty()) return false;
        loadedDyes.add(dyeColor);
        previousWaterColor = null;
        invalidateCache();
        return true;
    }

    public boolean hasLoadedDye() {
        return !loadedDyes.isEmpty();
    }

    public boolean isOnlyDye(DyeColor color) {
        return loadedDyes.size() == 1 && loadedDyes.get(0) == color;
    }

    public @Nullable DyeColor getLoadedDyeColor() {
        if (loadedDyes.isEmpty()) return null;
        if (loadedDyes.size() == 1) return loadedDyes.get(0);
        return DyeMixer.findNearestDyeColor(getWaterColor());
    }

    public ItemStack getLoadedDyeStack() {
        DyeColor color = getLoadedDyeColor();
        return color != null ? new ItemStack(DyeItem.byColor(color)) : ItemStack.EMPTY;
    }

    public void clearLoadedDye() {
        if (!loadedDyes.isEmpty()) {
            loadedDyes.clear();
            invalidateCache();
        }
    }

    public boolean hasPumpedPotion() {
        return pumpedPotion != null;
    }

    public @Nullable PotionContents getPumpedPotion() {
        return pumpedPotion;
    }

    public void setPumpedPotion(@Nullable PotionContents contents) {
        if (contents == null) {
            this.pumpedPotion = null;
        } else {
            List<MobEffectInstance> copied = new ArrayList<>();
            for (MobEffectInstance eff : contents.getAllEffects()) {
                copied.add(new MobEffectInstance(eff));
            }
            if (copied.isEmpty()) {
                this.pumpedPotion = null;
            } else {
                this.pumpedPotion = new PotionContents(
                        Optional.of(Potions.MUNDANE),
                        Optional.of(contents.getColor()),
                        List.copyOf(copied)
                );
            }
        }
        previousWaterColor = null;
        invalidateCache();
    }

    public void clearAll() {
        for (int i = 0; i < inventory.size(); i++) {
            inventory.set(i, ItemStack.EMPTY);
        }
        loadedDyes.clear();
        pumpedPotion = null;
        brewCompleted = false;
        heatTicks = 0;
        previousWaterColor = null;
        invalidateCache();
    }

    public CauldronState copy() {
        CauldronState copy = new CauldronState();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.get(i);
            if (!stack.isEmpty()) {
                copy.inventory.set(i, stack.copy());
            }
        }
        copy.loadedDyes.addAll(this.loadedDyes);
        if (this.pumpedPotion != null) {
            copy.setPumpedPotion(this.pumpedPotion);
        }
        copy.tippedArrowsUsed = this.tippedArrowsUsed;
        copy.heatTicks = this.heatTicks;
        copy.brewCompleted = this.brewCompleted;
        copy.pendingLevelDecrease = this.pendingLevelDecrease;
        copy.previousWaterColor = this.previousWaterColor;
        return copy;
    }

    public List<ItemStack> getInventory() {
        return inventory;
    }

    public void invalidateCache() {
        cachedBrew = null;
        cachedTargetBrew = null;
        cachedWaterColor = null;
        cachedGeneration = -1;
        cachedTargetGeneration = -1;
    }

    public AlchemyEngine.BrewResult getBrewResult() {
        int currentGen = AspectAlchemyData.getGeneration();
        if (cachedBrew == null || cachedGeneration != currentGen) {
            if (pumpedPotion != null) {
                cachedBrew = AlchemyEngine.fromPotionContents(pumpedPotion);
            } else if (brewCompleted) {
                cachedBrew = AlchemyEngine.brew(inventory);
            } else {
                cachedBrew = AlchemyEngine.BrewResult.EMPTY;
            }
            cachedWaterColor = null;
            cachedGeneration = currentGen;
        }
        return cachedBrew;
    }

    public AlchemyEngine.BrewResult getTargetBrewResult() {
        int currentGen = AspectAlchemyData.getGeneration();
        if (cachedTargetBrew == null || cachedTargetGeneration != currentGen) {
            if (pumpedPotion != null) {
                cachedTargetBrew = AlchemyEngine.fromPotionContents(pumpedPotion);
            } else {
                cachedTargetBrew = AlchemyEngine.brew(inventory);
            }
            cachedTargetGeneration = currentGen;
        }
        return cachedTargetBrew;
    }

    public @Nullable Integer getPreviousWaterColor() {
        return previousWaterColor;
    }

    public float getBrewProgress() {
        if (brewCompleted) {
            return 1.0f;
        }
        int boilTicks = Math.max(1, AlchemyConstants.boilTicks());
        return Math.clamp((float) heatTicks / boilTicks, 0.0f, 1.0f);
    }

    public boolean hasTransitionColor() {
        return loadedDyes.isEmpty()
                && pumpedPotion == null
                && !brewCompleted
                && (previousWaterColor != null || !getTargetBrewResult().isEmpty());
    }

    public boolean hasCustomWaterColor() {
        if (!loadedDyes.isEmpty() || !getActiveEffects().isEmpty() || previousWaterColor != null) {
            return true;
        }
        return !brewCompleted && heatTicks > 0 && !getTargetBrewResult().isEmpty();
    }

    public int getTargetWaterColor() {
        if (!loadedDyes.isEmpty()) {
            return DyeMixer.blendColors(loadedDyes);
        }
        if (pumpedPotion != null || brewCompleted) {
            return getBrewResult().waterColor();
        }
        AlchemyEngine.BrewResult target = getTargetBrewResult();
        return target.isEmpty() ? -1 : target.waterColor();
    }

    public static int lerpColor(int from, int to, float progress) {
        float t = Math.clamp(progress, 0.0f, 1.0f);
        int r1 = (from >> 16) & 0xFF;
        int g1 = (from >> 8) & 0xFF;
        int b1 = from & 0xFF;
        int r2 = (to >> 16) & 0xFF;
        int g2 = (to >> 8) & 0xFF;
        int b2 = to & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * t);
        int g = Math.round(g1 + (g2 - g1) * t);
        int b = Math.round(b1 + (b2 - b1) * t);
        return (r << 16) | (g << 8) | b;
    }

    public List<MobEffectInstance> getActiveEffects() {
        return getBrewResult().activeEffects();
    }

    public int getWaterColor() {
        if (hasTransitionColor()) {
            int start = previousWaterColor != null ? previousWaterColor : AlchemyConstants.DEFAULT_WATER_COLOR;
            AlchemyEngine.BrewResult target = getTargetBrewResult();
            int end = target.isEmpty() ? AlchemyConstants.DEFAULT_WATER_COLOR : target.waterColor();
            return lerpColor(start, end, getBrewProgress());
        }
        int currentGen = AspectAlchemyData.getGeneration();
        if (cachedWaterColor == null || (loadedDyes.isEmpty() && cachedGeneration != currentGen)) {
            cachedWaterColor = !loadedDyes.isEmpty()
                    ? DyeMixer.blendColors(loadedDyes)
                    : getBrewResult().waterColor();
        }
        return cachedWaterColor;
    }

    public boolean canTipArrows() {
        return !getBrewResult().isEmpty() && tippedArrowsUsed < AlchemyConstants.arrowsPerLevel();
    }

    public int getRemainingArrows() {
        return Math.max(0, AlchemyConstants.arrowsPerLevel() - tippedArrowsUsed);
    }

    public boolean consumePendingLevelDecrease() {
        if (pendingLevelDecrease) {
            pendingLevelDecrease = false;
            return true;
        }
        return false;
    }

    public int tipArrows(int count) {
        int canTip = Math.min(count, getRemainingArrows());
        if (canTip <= 0) return 0;
        tippedArrowsUsed += canTip;
        if (tippedArrowsUsed >= AlchemyConstants.arrowsPerLevel()) {
            tippedArrowsUsed = 0;
            pendingLevelDecrease = true;
        }
        invalidateCache();
        return canTip;
    }

    public void loadFromTag(CompoundTag tag, HolderLookup.Provider registries) {
        tippedArrowsUsed = tag.getInt("TippedArrowsUsed");
        for (int i = 0; i < inventory.size(); i++) {
            inventory.set(i, ItemStack.EMPTY);
        }
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag slot = list.getCompound(i);
            int slotIdx = slot.getByte("Slot");
            if (slotIdx >= 0 && slotIdx < inventory.size()) {
                inventory.set(slotIdx, ItemStack.parseOptional(registries, slot));
            }
        }
        loadedDyes.clear();
        if (tag.contains("LoadedDyes", Tag.TAG_LIST)) {
            ListTag dyeList = tag.getList("LoadedDyes", Tag.TAG_STRING);
            for (int i = 0; i < dyeList.size(); i++) {
                DyeColor color = DyeColor.byName(dyeList.getString(i), null);
                if (color != null) loadedDyes.add(color);
            }
        } else if (tag.contains("LoadedDye", Tag.TAG_COMPOUND)) {
            ItemStack legacyDye = ItemStack.parseOptional(registries, tag.getCompound("LoadedDye"));
            if (legacyDye.getItem() instanceof DyeItem dyeItem) {
                loadedDyes.add(dyeItem.getDyeColor());
            }
        }
        heatTicks = tag.getInt("HeatTicks");
        pendingLevelDecrease = tag.getBoolean("PendingLevelDecrease");
        if (tag.contains("BrewCompleted")) {
            brewCompleted = tag.getBoolean("BrewCompleted");
        } else {
            brewCompleted = tippedArrowsUsed > 0
                    || pendingLevelDecrease
                    || (getIngredientCount() > 0 && (heatTicks >= AlchemyConstants.boilTicks() || heatTicks >= 200));
        }
        pumpedPotion = null;
        if (tag.contains("PumpedPotion")) {
            PotionContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("PumpedPotion"))
                    .result()
                    .ifPresent(this::setPumpedPotion);
        }
        previousWaterColor = tag.contains("PreviousWaterColor", Tag.TAG_INT)
                ? tag.getInt("PreviousWaterColor")
                : null;
        invalidateCache();
    }

    public void saveToTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("TippedArrowsUsed", tippedArrowsUsed);
        tag.putInt("HeatTicks", heatTicks);
        tag.putBoolean("BrewCompleted", brewCompleted);
        tag.putBoolean("PendingLevelDecrease", pendingLevelDecrease);
        if (previousWaterColor != null) {
            tag.putInt("PreviousWaterColor", previousWaterColor);
        }
        ListTag list = new ListTag();
        for (int i = 0; i < inventory.size(); i++) {
            if (!inventory.get(i).isEmpty()) {
                Tag itemTag = inventory.get(i).saveOptional(registries);
                if (itemTag instanceof CompoundTag slot) {
                    slot.putByte("Slot", (byte) i);
                    list.add(slot);
                }
            }
        }
        tag.put("Items", list);
        if (!loadedDyes.isEmpty()) {
            ListTag dyeList = new ListTag();
            for (DyeColor color : loadedDyes) {
                dyeList.add(StringTag.valueOf(color.getName()));
            }
            tag.put("LoadedDyes", dyeList);
        }
        if (pumpedPotion != null) {
            PotionContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), pumpedPotion)
                    .result()
                    .ifPresent(encoded -> tag.put("PumpedPotion", encoded));
        }
    }
}
