package nezerx.aspectalchemy.alchemy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class CauldronState {
    public record HeatUpdate(boolean boilingChanged, boolean dirty) {}

    public static final Codec<CauldronState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("Items", List.of()).forGetter(s -> List.copyOf(s.inventory)),
            DyeColor.CODEC.listOf().optionalFieldOf("LoadedDyes", List.of()).forGetter(s -> List.copyOf(s.loadedDyes)),
            Codec.INT.optionalFieldOf("TippedArrowsUsed", 0).forGetter(s -> s.tippedArrowsUsed),
            Codec.INT.optionalFieldOf("HeatTicks", 0).forGetter(s -> s.heatTicks),
            Codec.BOOL.optionalFieldOf("PendingLevelDecrease", false).forGetter(s -> s.pendingLevelDecrease)
    ).apply(instance, CauldronState::fromCodec));

    private static CauldronState fromCodec(
            List<ItemStack> items,
            List<DyeColor> dyes,
            int tippedArrowsUsed,
            int heatTicks,
            boolean pendingLevelDecrease
    ) {
        CauldronState state = new CauldronState();
        int count = Math.min(items.size(), state.inventory.size());
        for (int i = 0; i < count; i++) {
            state.inventory.set(i, items.get(i).copy());
        }
        state.loadedDyes.addAll(dyes);
        state.tippedArrowsUsed = tippedArrowsUsed;
        state.heatTicks = heatTicks;
        state.pendingLevelDecrease = pendingLevelDecrease;
        return state;
    }

    public CauldronState copy() {
        return fromCodec(inventory, loadedDyes, tippedArrowsUsed, heatTicks, pendingLevelDecrease);
    }

    private final List<ItemStack> inventory;
    private final List<DyeColor> loadedDyes = new ArrayList<>();
    private int tippedArrowsUsed = 0;
    private int heatTicks = 0;
    private boolean pendingLevelDecrease = false;

    private @Nullable AlchemyEngine.BrewResult cachedBrew = null;
    private @Nullable Integer cachedWaterColor = null;
    private int cachedGeneration = -1;

    public CauldronState() {
        this.inventory = new ArrayList<>(AlchemyConstants.MAX_INGREDIENTS);
        for (int i = 0; i < AlchemyConstants.MAX_INGREDIENTS; i++) {
            this.inventory.add(ItemStack.EMPTY);
        }
    }

    public HeatUpdate tickHeat(boolean hasHeatBelow) {
        int boilTicks = AlchemyConstants.boilTicks();
        if (hasHeatBelow) {
            if (heatTicks < boilTicks) {
                heatTicks = Math.min(boilTicks, heatTicks + AlchemyConstants.HEAT_CHECK_INTERVAL);
                return new HeatUpdate(heatTicks == boilTicks, true);
            }
        } else {
            if (heatTicks > 0) {
                heatTicks = 0;
                return new HeatUpdate(true, true);
            }
        }
        return new HeatUpdate(false, false);
    }

    public boolean isBoiling() {
        return heatTicks >= AlchemyConstants.boilTicks();
    }

    public void markBoiling() {
        this.heatTicks = AlchemyConstants.boilTicks();
    }

    public boolean canAddIngredient() {
        return getIngredientCount() < AlchemyConstants.MAX_INGREDIENTS;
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
        for (int i = 0; i < inventory.size(); i++) {
            if (inventory.get(i).isEmpty()) {
                inventory.set(i, stack.copyWithCount(1));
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
        invalidateCache();
    }

    public boolean loadDye(ItemStack stack) {
        if (getIngredientCount() > 0 || !(stack.getItem() instanceof DyeItem)) return false;
        DyeColor color = stack.get(DataComponents.DYE);
        if (color == null) return false;
        loadedDyes.add(color);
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
        if (color == null) return ItemStack.EMPTY;
        Item dyeItem = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(color.getName() + "_dye"));
        return dyeItem != Items.AIR ? new ItemStack(dyeItem) : ItemStack.EMPTY;
    }

    public void clearLoadedDye() {
        if (!loadedDyes.isEmpty()) {
            loadedDyes.clear();
            invalidateCache();
        }
    }

    public void clearAll() {
        for (int i = 0; i < inventory.size(); i++) {
            inventory.set(i, ItemStack.EMPTY);
        }
        loadedDyes.clear();
        invalidateCache();
    }

    public List<ItemStack> getInventory() {
        return inventory;
    }

    public void invalidateCache() {
        cachedBrew = null;
        cachedWaterColor = null;
        cachedGeneration = -1;
    }

    public AlchemyEngine.BrewResult getBrewResult() {
        int currentGen = AspectAlchemyData.getGeneration();
        if (cachedBrew == null || cachedGeneration != currentGen) {
            cachedBrew = AlchemyEngine.brew(inventory);
            cachedWaterColor = null;
            cachedGeneration = currentGen;
        }
        return cachedBrew;
    }

    public List<MobEffectInstance> getActiveEffects() {
        return getBrewResult().activeEffects();
    }

    public int getWaterColor() {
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

    public void loadFromValueInput(ValueInput input) {
        tippedArrowsUsed = input.getIntOr("TippedArrowsUsed", 0);
        for (int i = 0; i < inventory.size(); i++) {
            inventory.set(i, ItemStack.EMPTY);
        }
        input.read("Items", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(items -> {
            int count = Math.min(items.size(), inventory.size());
            for (int i = 0; i < count; i++) {
                inventory.set(i, items.get(i).copy());
            }
        });
        loadedDyes.clear();
        input.read("LoadedDyes", DyeColor.CODEC.listOf()).ifPresent(loadedDyes::addAll);
        heatTicks = input.getIntOr("HeatTicks", 0);
        pendingLevelDecrease = input.getBooleanOr("PendingLevelDecrease", false);
        invalidateCache();
    }

    public void saveToValueOutput(ValueOutput output) {
        output.putInt("TippedArrowsUsed", tippedArrowsUsed);
        output.putInt("HeatTicks", heatTicks);
        output.putBoolean("PendingLevelDecrease", pendingLevelDecrease);
        output.store("Items", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(inventory));
        if (!loadedDyes.isEmpty()) {
            output.store("LoadedDyes", DyeColor.CODEC.listOf(), List.copyOf(loadedDyes));
        }
    }
}
