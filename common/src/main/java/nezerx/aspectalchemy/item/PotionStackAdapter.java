package nezerx.aspectalchemy.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.init.ModDataComponents;
import nezerx.aspectalchemy.init.ModItems;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Isolates all Minecraft 1.21.1 {@link DataComponents} reads and writes behind a single adapter
 * so item serialization can be swapped cleanly across Minecraft versions.
 */
public final class PotionStackAdapter {
    public static final TagKey<Item> INFUSIBLE_ANIMAL_ARMOR_TAG = TagKey.create(
            Registries.ITEM,
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "infusible_animal_armor")
    );

    private PotionStackAdapter() {}

    public static ItemStack createPotionStack(Item targetPotionItem, AlchemyEngine.BrewResult brew) {
        return createPotionStack(ItemStack.EMPTY, targetPotionItem, brew);
    }

    public static ItemStack createPotionStack(ItemStack source, Item targetPotionItem, AlchemyEngine.BrewResult brew) {
        ItemStack bottle = new ItemStack(targetPotionItem);
        BottleEnchantmentHelper.copyPreservedComponents(source, bottle);
        if (brew.isEmpty()) return bottle;

        if (targetPotionItem instanceof MultiUsePotionItem multiPotion) {
            setSipsLeft(bottle, 1, multiPotion.getMaxSips(bottle));
        }

        PotionContents contents = new PotionContents(
                Optional.empty(),
                Optional.of(brew.waterColor()),
                brew.getBottleEffects(),
                Optional.empty()
        );
        bottle.set(DataComponents.POTION_CONTENTS, contents);
        bottle.set(DataComponents.CUSTOM_NAME, brew.buildBrewName(false));
        return bottle;
    }

    public static ItemStack createTippedArrowStack(int count, AlchemyEngine.BrewResult brew) {
        ItemStack arrow = new ItemStack(Items.TIPPED_ARROW, count);
        if (brew.isEmpty()) return arrow;

        List<MobEffectInstance> scaledEffects = new ArrayList<>(brew.activeEffects().size());
        for (MobEffectInstance eff : brew.activeEffects()) {
            if (eff.getEffect().value().isInstantaneous()) {
                scaledEffects.add(new MobEffectInstance(eff));
            } else {
                scaledEffects.add(new MobEffectInstance(
                        eff.getEffect(),
                        Math.max(1, eff.mapDuration(d -> d / 8)),
                        eff.getAmplifier(),
                        eff.isAmbient(),
                        eff.isVisible(),
                        eff.showIcon()
                ));
            }
        }

        PotionContents contents = new PotionContents(
                Optional.empty(),
                Optional.of(brew.waterColor()),
                scaledEffects,
                Optional.empty()
        );
        arrow.set(DataComponents.POTION_CONTENTS, contents);
        arrow.set(DataComponents.CUSTOM_NAME, brew.buildBrewName(true));
        return arrow;
    }

    public static ItemStack createColoredIconStack(int color) {
        ItemStack stack = new ItemStack(Items.POTION);
        stack.set(DataComponents.POTION_CONTENTS,
                new PotionContents(Optional.empty(), Optional.of(color), List.of(), Optional.empty()));
        return stack;
    }

    public static boolean isEmptyPotion(ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents == null || (contents.potion().isEmpty() && contents.customEffects().isEmpty());
    }

    public static boolean isWaterBottle(ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.is(Potions.WATER);
    }

    public static int getPotionColor(ItemStack stack) {
        return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getColor();
    }

    public static boolean isPotionMatching(ItemStack stack, List<MobEffectInstance> activeEffects) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null) return false;
        List<MobEffectInstance> stackEffects = contents.customEffects();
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
        Integer sips = stack.get(ModDataComponents.SIPS_LEFT.get());
        return sips != null ? Math.clamp(sips, 0, maxSips) : maxSips;
    }

    public static void setSipsLeft(ItemStack stack, int sips, int maxSips) {
        stack.set(ModDataComponents.SIPS_LEFT.get(), Math.clamp(sips, 0, maxSips));
    }

    public static Iterable<MobEffectInstance> getAllEffects(ItemStack stack) {
        return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects();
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
            return getAllEffects(stack).iterator().hasNext();
        }
        return stack.is(Items.POTION) && getAllEffects(stack).iterator().hasNext();
    }

    public static boolean isBrewingStandPotionItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.getItem() instanceof MultiUsePotionItem || isEmptyMultiUseBottle(stack);
    }

    public static void applyNeutralizationResult(ItemStack stack, List<MobEffectInstance> remainingEffects) {
        if (remainingEffects.isEmpty()) {
            if (stack.getItem() instanceof MultiUsePotionItem) {
                stack.set(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            } else {
                stack.set(
                        DataComponents.POTION_CONTENTS,
                        new PotionContents(Optional.of(Potions.WATER), Optional.empty(), List.of(), Optional.empty())
                );
            }
            stack.remove(DataComponents.CUSTOM_NAME);
        } else {
            AlchemyEngine.BrewResult brew = AlchemyEngine.buildBrewResult(remainingEffects, null);
            stack.set(
                    DataComponents.POTION_CONTENTS,
                    new PotionContents(Optional.empty(), Optional.of(brew.waterColor()), remainingEffects, Optional.empty())
            );
            stack.set(DataComponents.CUSTOM_NAME, brew.buildBrewName(false));
        }
    }

    public static @Nullable Integer getDyedArmorColor(ItemStack stack) {
        DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
        return dyed != null ? (dyed.rgb() & 0x00FFFFFF) : null;
    }

    public static ItemStack applyArmorDye(ItemStack input, int rgb) {
        ItemStack result = input.copyWithCount(1);
        result.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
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
        if (isLeatherArmor(stack) || stack.is(Items.LEATHER_HORSE_ARMOR) || stack.is(Items.WOLF_ARMOR)) {
            return true;
        }
        if (stack.is(INFUSIBLE_ANIMAL_ARMOR_TAG)) {
            return true;
        }
        return stack.has(DataComponents.EQUIPPABLE)
                && (stack.is(ItemTags.CAULDRON_CAN_REMOVE_DYE) || stack.has(DataComponents.DYED_COLOR));
    }

    public static List<MobEffectInstance> getInfusedEffects(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.INFUSED_EFFECTS.get(), List.of());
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
        result.set(ModDataComponents.INFUSED_EFFECTS.get(), List.copyOf(infusedEffects));
        result.set(DataComponents.DYED_COLOR, new DyedItemColor(waterColor));
        return result;
    }

    public static ItemStack createDyedBlockStack(ItemStack input, Item dyedItem, int count) {
        if (input.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock) {
            ItemStack result = new ItemStack(dyedItem, count);
            if (input.has(DataComponents.CONTAINER)) {
                result.set(DataComponents.CONTAINER, input.get(DataComponents.CONTAINER));
            }
            if (input.has(DataComponents.CUSTOM_NAME)) {
                result.set(DataComponents.CUSTOM_NAME, input.get(DataComponents.CUSTOM_NAME));
            }
            return result;
        }
        return new ItemStack(dyedItem, count);
    }
}
