package nezerx.aspectalchemy.compat.create;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class CreatePotionHelper {
    public static final ResourceLocation CREATE_POTION_ID = new ResourceLocation("create", "potion");
    public static final int MB_PER_LEVEL = 250;
    public static final int CAULDRON_CAPACITY_MB = 750;

    private CreatePotionHelper() {}

    public static Optional<Fluid> getCreatePotionFluid() {
        return BuiltInRegistries.FLUID.getOptional(CREATE_POTION_ID);
    }

    public static boolean isCreatePotionFluid(Fluid fluid) {
        return CREATE_POTION_ID.equals(BuiltInRegistries.FLUID.getKey(fluid));
    }

    public static List<MobEffectInstance> extractEffects(@Nullable CompoundTag tag) {
        if (tag == null) return List.of();
        List<MobEffectInstance> result = new ArrayList<>();
        for (MobEffectInstance effect : PotionUtils.getAllEffects(tag)) {
            result.add(new MobEffectInstance(effect));
        }
        return List.copyOf(result);
    }

    public static CompoundTag copyPotionTag(@Nullable CompoundTag source, @Nullable Component displayName) {
        CompoundTag out = new CompoundTag();
        List<MobEffectInstance> effects = extractEffects(source);
        if (!effects.isEmpty()) {
            ItemStack temp = new ItemStack(Items.POTION);
            PotionUtils.setCustomEffects(temp, effects);
            if (temp.hasTag()) {
                out.merge(temp.getTag());
            }
            out.putString(PotionUtils.TAG_POTION, "minecraft:mundane");
            int color = (source != null && source.contains(PotionUtils.TAG_CUSTOM_POTION_COLOR, Tag.TAG_ANY_NUMERIC))
                    ? source.getInt(PotionUtils.TAG_CUSTOM_POTION_COLOR)
                    : PotionUtils.getColor(effects);
            out.putInt(PotionUtils.TAG_CUSTOM_POTION_COLOR, color);
        } else if (source != null) {
            if (source.contains(PotionUtils.TAG_POTION, Tag.TAG_STRING)) {
                out.putString(PotionUtils.TAG_POTION, source.getString(PotionUtils.TAG_POTION));
            }
            if (source.contains(PotionUtils.TAG_CUSTOM_POTION_COLOR, Tag.TAG_ANY_NUMERIC)) {
                out.putInt(PotionUtils.TAG_CUSTOM_POTION_COLOR, source.getInt(PotionUtils.TAG_CUSTOM_POTION_COLOR));
            }
        }

        Component resolvedName = displayName != null ? displayName.copy() : readCustomDisplayName(source);
        if (resolvedName != null) {
            writeCustomDisplayName(out, resolvedName);
        }
        return out;
    }

    public static @Nullable CompoundTag createPotionTag(CauldronState cauldron) {
        AlchemyEngine.BrewResult brew = cauldron.getBrewResult();
        if (brew.isEmpty()) {
            return null;
        }
        List<MobEffectInstance> copied = new ArrayList<>();
        for (MobEffectInstance eff : brew.getBottleEffects()) {
            copied.add(new MobEffectInstance(eff));
        }
        ItemStack temp = new ItemStack(Items.POTION);
        PotionUtils.setCustomEffects(temp, copied);
        CompoundTag tag = temp.getOrCreateTag();
        tag.putString(PotionUtils.TAG_POTION, "minecraft:mundane");
        tag.putInt(PotionUtils.TAG_CUSTOM_POTION_COLOR, brew.waterColor());
        writeCustomDisplayName(tag, brew.buildBrewName(false));
        return tag;
    }

    public static void writeCustomDisplayName(CompoundTag tag, Component name) {
        CompoundTag display = tag.contains(ItemStack.TAG_DISPLAY, Tag.TAG_COMPOUND)
                ? tag.getCompound(ItemStack.TAG_DISPLAY)
                : new CompoundTag();
        display.putString(ItemStack.TAG_DISPLAY_NAME, Component.Serializer.toJson(name));
        tag.put(ItemStack.TAG_DISPLAY, display);
    }

    public static @Nullable Component readCustomDisplayName(@Nullable CompoundTag tag) {
        if (tag == null || !tag.contains(ItemStack.TAG_DISPLAY, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag display = tag.getCompound(ItemStack.TAG_DISPLAY);
        if (!display.contains(ItemStack.TAG_DISPLAY_NAME, Tag.TAG_STRING)) {
            return null;
        }
        try {
            return Component.Serializer.fromJson(display.getString(ItemStack.TAG_DISPLAY_NAME));
        } catch (Exception ignored) {
            return null;
        }
    }

    public static @Nullable Component getPotionDisplayName(@Nullable ItemStack stack, @Nullable CompoundTag tag) {
        if (stack != null && stack.hasCustomHoverName()) {
            return stack.getHoverName().copy();
        }
        Component fromTag = readCustomDisplayName(tag);
        if (fromTag != null) {
            return fromTag;
        }
        CompoundTag resolvedTag = tag != null ? tag : (stack != null ? stack.getTag() : null);
        if (resolvedTag != null) {
            AlchemyEngine.BrewResult brew = AlchemyEngine.fromPotionTag(resolvedTag);
            if (!brew.isEmpty()) {
                return brew.buildBrewName(false);
            }
        }
        return null;
    }

    public static @Nullable Component getCauldronDisplayName(CauldronState cauldron) {
        AlchemyEngine.BrewResult brew = cauldron.getBrewResult();
        return brew.isEmpty() ? null : brew.buildBrewName(false);
    }

    public static boolean effectsMatch(@Nullable CompoundTag a, @Nullable CompoundTag b) {
        return effectsMatch(extractEffects(a), extractEffects(b));
    }

    public static boolean effectsMatch(List<MobEffectInstance> a, List<MobEffectInstance> b) {
        if (a.isEmpty() || a.size() != b.size()) return false;
        return containsAllEffects(a, b) && containsAllEffects(b, a);
    }

    private static boolean containsAllEffects(List<MobEffectInstance> source, List<MobEffectInstance> target) {
        for (MobEffectInstance eff : source) {
            boolean found = false;
            for (MobEffectInstance other : target) {
                if (other.getEffect() == eff.getEffect()
                        && other.getAmplifier() == eff.getAmplifier()
                        && other.getDuration() == eff.getDuration()) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    public static Item getEmptyBottleFor(MultiUsePotionItem item) {
        if (item == ModItems.POTION_SMALL.get()) return ModItems.GLASS_BOTTLE_SMALL.get();
        if (item == ModItems.POTION_MEDIUM.get()) return ModItems.GLASS_BOTTLE_MEDIUM.get();
        return ModItems.GLASS_BOTTLE_LARGE.get();
    }

    public static @Nullable MultiUsePotionItem getFilledPotionFor(Item item) {
        if (item == ModItems.GLASS_BOTTLE_SMALL.get() && ModItems.POTION_SMALL.get() instanceof MultiUsePotionItem p) return p;
        if (item == ModItems.GLASS_BOTTLE_MEDIUM.get() && ModItems.POTION_MEDIUM.get() instanceof MultiUsePotionItem p) return p;
        if (item == ModItems.GLASS_BOTTLE_LARGE.get() && ModItems.POTION_LARGE.get() instanceof MultiUsePotionItem p) return p;
        return null;
    }

    public static int getMaxSipsForItem(Item item) {
        if (item instanceof MultiUsePotionItem multi) return multi.getMaxSips();
        MultiUsePotionItem filled = getFilledPotionFor(item);
        return filled != null ? filled.getMaxSips() : 0;
    }

    public static int getMaxSipsForStack(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof MultiUsePotionItem multi) return multi.getMaxSips(stack);
        MultiUsePotionItem filled = getFilledPotionFor(item);
        return filled != null ? BottleEnchantmentHelper.getEffectiveMaxSips(stack, filled.getMaxSips()) : 0;
    }

    private static void applyPotionTagToBottle(ItemStack bottle, List<MobEffectInstance> effects, CompoundTag sourceTag) {
        PotionUtils.setCustomEffects(bottle, effects);
        CompoundTag outTag = bottle.getOrCreateTag();
        outTag.putString(PotionUtils.TAG_POTION, "minecraft:mundane");
        int color = sourceTag.contains(PotionUtils.TAG_CUSTOM_POTION_COLOR, Tag.TAG_ANY_NUMERIC)
                ? sourceTag.getInt(PotionUtils.TAG_CUSTOM_POTION_COLOR)
                : PotionUtils.getColor(effects);
        outTag.putInt(PotionStackAdapter.TAG_CUSTOM_POTION_COLOR, color);
        AlchemyEngine.BrewResult brew = AlchemyEngine.fromPotionTag(outTag);
        if (!brew.isEmpty()) {
            bottle.setHoverName(brew.buildBrewName(false));
        } else {
            Component customName = readCustomDisplayName(sourceTag);
            if (customName != null) {
                bottle.setHoverName(customName);
            }
        }
    }

    public static ItemStack applyFillToBottle(ItemStack container, @Nullable CompoundTag incomingTag) {
        List<MobEffectInstance> incomingEffects = extractEffects(incomingTag);
        if (incomingTag == null || incomingEffects.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Item item = container.getItem();

        MultiUsePotionItem targetPotion = getFilledPotionFor(item);
        if (targetPotion != null) {
            ItemStack result = new ItemStack(targetPotion);
            BottleEnchantmentHelper.copyPreservedNbt(container, result);
            targetPotion.setSipsLeft(result, 1);
            applyPotionTagToBottle(result, incomingEffects, incomingTag);
            return result;
        }

        if (item instanceof MultiUsePotionItem multi) {
            if (PotionStackAdapter.isEmptyPotion(container)) {
                ItemStack result = container.copyWithCount(1);
                multi.setSipsLeft(result, 1);
                applyPotionTagToBottle(result, incomingEffects, incomingTag);
                return result;
            }
            int sips = multi.getSipsLeft(container);
            if (sips >= multi.getMaxSips(container)) {
                return ItemStack.EMPTY;
            }
            if (!effectsMatch(container.getTag(), incomingTag)) {
                return ItemStack.EMPTY;
            }
            ItemStack result = container.copyWithCount(1);
            multi.setSipsLeft(result, sips + 1);
            return result;
        }

        return ItemStack.EMPTY;
    }

    public static ItemStack applyDrainFromBottle(ItemStack container) {
        if (!(container.getItem() instanceof MultiUsePotionItem multi)) {
            return ItemStack.EMPTY;
        }
        if (PotionStackAdapter.isEmptyPotion(container)) {
            return ItemStack.EMPTY;
        }
        int sips = multi.getSipsLeft(container);
        if (sips <= 0) {
            return ItemStack.EMPTY;
        }
        if (sips == 1) {
            return BottleEnchantmentHelper.copyPreservedNbt(container, new ItemStack(getEmptyBottleFor(multi)));
        }
        ItemStack result = container.copyWithCount(1);
        multi.setSipsLeft(result, sips - 1);
        return result;
    }

    public enum CauldronFluidKind {
        EMPTY,
        WATER,
        POTION,
        BLOCKED
    }

    public record CauldronSnapshot(
            int level,
            CauldronFluidKind kind,
            @Nullable CompoundTag potionTag,
            @Nullable Component displayName
    ) {}

    public static CauldronSnapshot inspectCauldron(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.CAULDRON)) {
            return new CauldronSnapshot(0, CauldronFluidKind.EMPTY, null, null);
        }
        if (!state.is(Blocks.WATER_CAULDRON)) {
            return new CauldronSnapshot(0, CauldronFluidKind.BLOCKED, null, null);
        }
        int fillLevel = state.getValue(LayeredCauldronBlock.LEVEL);
        CauldronState cauldron = CauldronWorldSavedData.get(level).getValid(level, pos);
        if (cauldron == null) {
            return new CauldronSnapshot(fillLevel, CauldronFluidKind.WATER, null, null);
        }
        if (cauldron.hasLoadedDye()) {
            return new CauldronSnapshot(fillLevel, CauldronFluidKind.BLOCKED, null, null);
        }
        if (!cauldron.getActiveEffects().isEmpty()) {
            return new CauldronSnapshot(
                    fillLevel,
                    CauldronFluidKind.POTION,
                    createPotionTag(cauldron),
                    getCauldronDisplayName(cauldron)
            );
        }
        if (cauldron.getIngredientCount() > 0) {
            return new CauldronSnapshot(fillLevel, CauldronFluidKind.BLOCKED, null, null);
        }
        return new CauldronSnapshot(fillLevel, CauldronFluidKind.WATER, null, null);
    }

    public static void drainCauldronLevels(ServerLevel level, BlockPos pos, int levelsToDrain) {
        if (levelsToDrain <= 0) return;
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.WATER_CAULDRON)) return;

        int current = state.getValue(LayeredCauldronBlock.LEVEL);
        int next = Math.max(0, current - levelsToDrain);
        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        if (next == 0) {
            level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
            data.remove(level, pos);
        } else {
            level.setBlockAndUpdate(pos, state.setValue(LayeredCauldronBlock.LEVEL, next));
            if (data.get(pos) != null) {
                data.markUpdated(level, pos);
            }
        }
    }

    public static int getFillableCauldronLevels(
            ServerLevel level,
            BlockPos pos,
            Fluid fluid,
            @Nullable CompoundTag incomingTag
    ) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.CAULDRON)) {
            if (fluid == Fluids.WATER) return 3;
            if (isCreatePotionFluid(fluid)
                    && incomingTag != null
                    && !extractEffects(incomingTag).isEmpty()) {
                return 3;
            }
            return 0;
        }
        if (!state.is(Blocks.WATER_CAULDRON)) {
            return 0;
        }
        int fillLevel = state.getValue(LayeredCauldronBlock.LEVEL);
        if (fillLevel >= 3) {
            return 0;
        }

        CauldronState cauldron = CauldronWorldSavedData.get(level).getValid(level, pos);
        if (fluid == Fluids.WATER) {
            if (cauldron != null && (cauldron.hasLoadedDye() || cauldron.isBrewCompleted() || cauldron.hasPumpedPotion())) {
                return 0;
            }
            return 3 - fillLevel;
        }
        if (isCreatePotionFluid(fluid)) {
            return getFillablePotionCauldronLevels(level, pos, incomingTag);
        }
        return 0;
    }

    public static int getFillablePotionCauldronLevels(
            ServerLevel level,
            BlockPos pos,
            @Nullable CompoundTag incomingTag
    ) {
        if (incomingTag == null || extractEffects(incomingTag).isEmpty()) {
            return 0;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.CAULDRON)) {
            return 3;
        }
        if (!state.is(Blocks.WATER_CAULDRON)) {
            return 0;
        }
        int fillLevel = state.getValue(LayeredCauldronBlock.LEVEL);
        if (fillLevel >= 3) {
            return 0;
        }
        CauldronState cauldron = CauldronWorldSavedData.get(level).getValid(level, pos);
        if (cauldron != null && !cauldron.hasLoadedDye() && !cauldron.getActiveEffects().isEmpty()) {
            return effectsMatch(createPotionTag(cauldron), incomingTag) ? (3 - fillLevel) : 0;
        }
        return 0;
    }

    public static void fillCauldronLevels(
            ServerLevel level,
            BlockPos pos,
            Fluid fluid,
            @Nullable CompoundTag incomingTag,
            int levelsToAdd
    ) {
        if (levelsToAdd <= 0) return;
        if (isCreatePotionFluid(fluid) && incomingTag != null) {
            fillPotionCauldronLevels(level, pos, incomingTag, levelsToAdd);
            return;
        }
        BlockState state = level.getBlockState(pos);
        int current = state.is(Blocks.WATER_CAULDRON) ? state.getValue(LayeredCauldronBlock.LEVEL) : 0;
        int next = Math.min(3, current + levelsToAdd);
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, next));

        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        CauldronState cauldron = data.get(pos);
        if (cauldron != null) {
            cauldron.coolHeat(levelsToAdd);
            data.markUpdated(level, pos);
        }
    }

    public static void fillPotionCauldronLevels(
            ServerLevel level,
            BlockPos pos,
            CompoundTag incomingTag,
            int levelsToAdd
    ) {
        if (levelsToAdd <= 0) return;
        BlockState state = level.getBlockState(pos);
        int current = state.is(Blocks.WATER_CAULDRON) ? state.getValue(LayeredCauldronBlock.LEVEL) : 0;
        int next = Math.min(3, current + levelsToAdd);
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, next));

        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        CauldronState cauldron = data.getOrCreate(level, pos);
        if (!cauldron.hasPumpedPotion() && cauldron.getActiveEffects().isEmpty()) {
            cauldron.setPumpedPotion(incomingTag);
        }
        data.markUpdated(level, pos);
    }
}
