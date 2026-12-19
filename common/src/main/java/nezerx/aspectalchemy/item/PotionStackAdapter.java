package nezerx.aspectalchemy.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.HorseArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.init.ModItems;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Isolates all Minecraft 1.20.1 NBT ({@link CompoundTag}) and {@link PotionUtils} reads and writes
 * behind a single adapter so item serialization stays cleanly decoupled from game logic.
 */
public final class PotionStackAdapter {
    public static final String TAG_SIPS = "AspectSips";
    public static final String TAG_MAX_SIPS = "AspectMaxSips";
    public static final String TAG_INFUSED_EFFECTS = "AspectInfusedEffects";
    public static final String TAG_CUSTOM_POTION_COLOR = "CustomPotionColor";
    public static final TagKey<Item> INFUSIBLE_ANIMAL_ARMOR_TAG = TagKey.create(
            Registries.ITEM,
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "infusible_animal_armor")
    );

    private PotionStackAdapter() {}

    public static ItemStack createPotionStack(Item targetPotionItem, AlchemyEngine.BrewResult brew) {
        ItemStack bottle = new ItemStack(targetPotionItem);
        if (brew.isEmpty()) return bottle;

        if (targetPotionItem instanceof MultiUsePotionItem multiPotion) {
            setSipsLeft(bottle, 1, multiPotion.getMaxSips());
        }

        PotionUtils.setCustomEffects(bottle, brew.getBottleEffects());
        bottle.getOrCreateTag().putInt(TAG_CUSTOM_POTION_COLOR, brew.waterColor());
        bottle.setHoverName(brew.buildBrewName(false));
        return bottle;
    }

    public static ItemStack createTippedArrowStack(int count, AlchemyEngine.BrewResult brew) {
        ItemStack arrow = new ItemStack(Items.TIPPED_ARROW, count);
        if (brew.isEmpty()) return arrow;

        PotionUtils.setCustomEffects(arrow, brew.activeEffects());
        arrow.getOrCreateTag().putInt(TAG_CUSTOM_POTION_COLOR, brew.waterColor());
        arrow.setHoverName(brew.buildBrewName(true));
        return arrow;
    }

    public static ItemStack createColoredIconStack(int color) {
        ItemStack stack = new ItemStack(Items.POTION);
        stack.getOrCreateTag().putInt(TAG_CUSTOM_POTION_COLOR, color);
        return stack;
    }

    public static boolean isEmptyPotion(ItemStack stack) {
        return PotionUtils.getPotion(stack) == Potions.EMPTY
                && PotionUtils.getCustomEffects(stack).isEmpty();
    }

    public static boolean isWaterBottle(ItemStack stack) {
        return PotionUtils.getPotion(stack) == Potions.WATER;
    }

    public static int getPotionColor(ItemStack stack) {
        return PotionUtils.getColor(stack);
    }

    public static boolean isPotionMatching(ItemStack stack, List<MobEffectInstance> activeEffects) {
        List<MobEffectInstance> stackEffects = PotionUtils.getCustomEffects(stack);
        if (stackEffects.size() != activeEffects.size()) return false;
        for (MobEffectInstance effect : activeEffects) {
            boolean found = false;
            for (MobEffectInstance sEffect : stackEffects) {
                if (sEffect.getEffect() == effect.getEffect() && sEffect.getAmplifier() == effect.getAmplifier()) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    public static int getSipsLeft(ItemStack stack, int maxSips) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_SIPS, Tag.TAG_INT)) {
            return Math.max(0, Math.min(maxSips, tag.getInt(TAG_SIPS)));
        }
        return maxSips;
    }

    public static void setSipsLeft(ItemStack stack, int sips, int maxSips) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(TAG_SIPS, Math.max(0, Math.min(maxSips, sips)));
        tag.putInt(TAG_MAX_SIPS, maxSips);
    }

    public static Iterable<MobEffectInstance> getAllEffects(ItemStack stack) {
        return PotionUtils.getMobEffects(stack);
    }

    public static boolean isEmptyMultiUseBottle(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item == ModItems.GLASS_BOTTLE_SMALL.get()
                || item == ModItems.GLASS_BOTTLE_MEDIUM.get()
                || item == ModItems.GLASS_BOTTLE_LARGE.get();
    }

    public static boolean isFilledNeutralizationPotion(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof MultiUsePotionItem multiUse) {
            if (multiUse.getSipsLeft(stack) <= 0) {
                return false;
            }
            return !PotionUtils.getMobEffects(stack).isEmpty();
        }
        return stack.is(Items.POTION) && !PotionUtils.getMobEffects(stack).isEmpty();
    }

    public static boolean isBrewingStandPotionItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.getItem() instanceof MultiUsePotionItem || isEmptyMultiUseBottle(stack);
    }

    public static void applyNeutralizationResult(ItemStack stack, List<MobEffectInstance> remainingEffects) {
        if (remainingEffects.isEmpty()) {
            CompoundTag tag = stack.getTag();
            if (tag != null) {
                tag.remove(PotionUtils.TAG_CUSTOM_POTION_EFFECTS);
                tag.remove(TAG_CUSTOM_POTION_COLOR);
                if (stack.getItem() instanceof MultiUsePotionItem) {
                    tag.remove(PotionUtils.TAG_POTION);
                } else {
                    PotionUtils.setPotion(stack, Potions.WATER);
                }
            } else if (!(stack.getItem() instanceof MultiUsePotionItem)) {
                PotionUtils.setPotion(stack, Potions.WATER);
            }
            stack.resetHoverName();
            return;
        }

        CompoundTag tag = stack.getOrCreateTag();
        // Clear base vanilla potion so old base effects don't combine with custom neutralized effects.
        tag.remove(PotionUtils.TAG_POTION);
        tag.remove(PotionUtils.TAG_CUSTOM_POTION_EFFECTS);
        AlchemyEngine.BrewResult brew = AlchemyEngine.buildBrewResult(remainingEffects, null);
        PotionUtils.setCustomEffects(stack, remainingEffects);
        tag.putInt(TAG_CUSTOM_POTION_COLOR, brew.waterColor());
        stack.setHoverName(brew.buildBrewName(false));
    }

    public static boolean isDyeableArmor(ItemStack stack) {
        return stack.getItem() instanceof DyeableLeatherItem;
    }

    public static @Nullable Integer getDyedArmorColor(ItemStack stack) {
        if (stack.getItem() instanceof DyeableLeatherItem dyeable && dyeable.hasCustomColor(stack)) {
            return dyeable.getColor(stack) & 0x00FFFFFF;
        }
        return null;
    }

    public static ItemStack applyArmorDye(ItemStack input, int rgb) {
        ItemStack result = input.copyWithCount(1);
        if (result.getItem() instanceof DyeableLeatherItem dyeable) {
            dyeable.setColor(result, rgb & 0x00FFFFFF);
        }
        return result;
    }

    public static boolean isLeatherArmor(ItemStack stack) {
        return stack.is(Items.LEATHER_HELMET)
                || stack.is(Items.LEATHER_CHESTPLATE)
                || stack.is(Items.LEATHER_LEGGINGS)
                || stack.is(Items.LEATHER_BOOTS);
    }

    public static boolean isInfusibleArmor(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (isLeatherArmor(stack) || stack.is(Items.LEATHER_HORSE_ARMOR)) {
            return true;
        }
        if (stack.is(INFUSIBLE_ANIMAL_ARMOR_TAG)) {
            return true;
        }
        return stack.getItem() instanceof HorseArmorItem
                && (stack.getItem() instanceof DyeableLeatherItem || getDyedArmorColor(stack) != null);
    }

    public static List<MobEffectInstance> getInfusedEffects(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_INFUSED_EFFECTS, Tag.TAG_LIST)) {
            return List.of();
        }
        ListTag list = tag.getList(TAG_INFUSED_EFFECTS, Tag.TAG_COMPOUND);
        if (list.isEmpty()) {
            return List.of();
        }
        List<MobEffectInstance> effects = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            MobEffectInstance effect = MobEffectInstance.load(list.getCompound(i));
            if (effect != null) {
                effects.add(effect);
            }
        }
        return effects;
    }

    public static boolean hasMatchingInfusion(ItemStack stack, List<MobEffectInstance> targetEffects, int targetColor) {
        Integer existingColor = getDyedArmorColor(stack);
        if (existingColor == null || existingColor != (targetColor & 0x00FFFFFF)) {
            return false;
        }
        List<MobEffectInstance> existing = getInfusedEffects(stack);
        if (existing.size() != targetEffects.size()) {
            return false;
        }
        for (MobEffectInstance target : targetEffects) {
            boolean found = false;
            for (MobEffectInstance cur : existing) {
                if (cur.getEffect() == target.getEffect() && cur.getAmplifier() == target.getAmplifier()) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    public static ItemStack infuseArmor(ItemStack input, List<MobEffectInstance> infusedEffects, int waterColor) {
        ItemStack result = input.copyWithCount(1);
        ListTag list = new ListTag();
        for (MobEffectInstance effect : infusedEffects) {
            list.add(effect.save(new CompoundTag()));
        }
        result.getOrCreateTag().put(TAG_INFUSED_EFFECTS, list);
        if (result.getItem() instanceof DyeableLeatherItem dyeable) {
            dyeable.setColor(result, waterColor & 0x00FFFFFF);
        }
        return result;
    }

    public static ItemStack createDyedBlockStack(ItemStack input, Item dyedItem, int count) {
        ItemStack result = new ItemStack(dyedItem, count);
        if (input.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock) {
            CompoundTag inputTag = input.getTag();
            if (inputTag != null && inputTag.contains("BlockEntityTag", Tag.TAG_COMPOUND)) {
                result.getOrCreateTag().put("BlockEntityTag", inputTag.getCompound("BlockEntityTag").copy());
            }
            if (input.hasCustomHoverName()) {
                result.setHoverName(input.getHoverName());
            }
        }
        return result;
    }
}
