package nezerx.aspectalchemy.client.render;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseEmptyBottleItem;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

/**
 * Loader-neutral registry and selector for the 19 extra-baked {@code bottle3d} item models.
 * Swapped in strictly during hand rendering (1st/3rd person, main &amp; offhand) so inventory/GUI,
 * item frames, ground drops, Modonomicon, and recipe viewers keep the crisp 2D sprites.
 */
public final class Bottle3DModelHelper {
    public static final ResourceLocation SMALL_EMPTY = id("bottle_small_empty");
    public static final ResourceLocation SMALL_FILL_1 = id("bottle_small_fill_1");
    public static final ResourceLocation SMALL_FILL_2 = id("bottle_small_fill_2");
    public static final ResourceLocation SMALL_FILL_3 = id("bottle_small_fill_3");
    public static final ResourceLocation SMALL_FILL_4 = id("bottle_small_fill_4");

    public static final ResourceLocation MEDIUM_EMPTY = id("bottle_medium_empty");
    public static final ResourceLocation MEDIUM_FILL_1 = id("bottle_medium_fill_1");
    public static final ResourceLocation MEDIUM_FILL_2 = id("bottle_medium_fill_2");
    public static final ResourceLocation MEDIUM_FILL_3 = id("bottle_medium_fill_3");
    public static final ResourceLocation MEDIUM_FILL_4 = id("bottle_medium_fill_4");

    public static final ResourceLocation LARGE_EMPTY = id("bottle_large_empty");
    public static final ResourceLocation LARGE_FILL_1 = id("bottle_large_fill_1");
    public static final ResourceLocation LARGE_FILL_2 = id("bottle_large_fill_2");
    public static final ResourceLocation LARGE_FILL_3 = id("bottle_large_fill_3");
    public static final ResourceLocation LARGE_FILL_4 = id("bottle_large_fill_4");

    public static final ResourceLocation LARGE_LAVA_FILL_1 = id("bottle_large_lava_fill_1");
    public static final ResourceLocation LARGE_LAVA_FILL_2 = id("bottle_large_lava_fill_2");
    public static final ResourceLocation LARGE_LAVA_FILL_3 = id("bottle_large_lava_fill_3");
    public static final ResourceLocation LARGE_LAVA_FILL_4 = id("bottle_large_lava_fill_4");

    public static final List<ResourceLocation> ALL_MODEL_IDS = List.of(
            SMALL_EMPTY, SMALL_FILL_1, SMALL_FILL_2, SMALL_FILL_3, SMALL_FILL_4,
            MEDIUM_EMPTY, MEDIUM_FILL_1, MEDIUM_FILL_2, MEDIUM_FILL_3, MEDIUM_FILL_4,
            LARGE_EMPTY, LARGE_FILL_1, LARGE_FILL_2, LARGE_FILL_3, LARGE_FILL_4,
            LARGE_LAVA_FILL_1, LARGE_LAVA_FILL_2, LARGE_LAVA_FILL_3, LARGE_LAVA_FILL_4
    );

    private static @Nullable Function<ResourceLocation, BakedModel> modelLookup;

    private Bottle3DModelHelper() {}

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "item/bottle3d/" + name);
    }

    public static void setModelLookup(Function<ResourceLocation, BakedModel> lookup) {
        modelLookup = lookup;
    }

    public static boolean isHandContext(ItemDisplayContext context) {
        return context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
    }

    public static @Nullable BakedModel resolveHandModel(ItemStack stack) {
        Function<ResourceLocation, BakedModel> lookup = modelLookup;
        if (lookup == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation targetId = selectModelId(stack);
        if (targetId == null) {
            return null;
        }
        return lookup.apply(targetId);
    }

    public static @Nullable ResourceLocation selectModelId(ItemStack stack) {
        var item = stack.getItem();

        if (item instanceof MultiUseEmptyBottleItem) {
            if (item == ModItems.GLASS_BOTTLE_SMALL.get()) return SMALL_EMPTY;
            if (item == ModItems.GLASS_BOTTLE_MEDIUM.get()) return MEDIUM_EMPTY;
            if (item == ModItems.GLASS_BOTTLE_LARGE.get()) return LARGE_EMPTY;
            return null;
        }

        if (item instanceof MultiUsePotionItem potion) {
            if (PotionStackAdapter.isEmptyPotion(stack) || potion.getSipsLeft(stack) <= 0) {
                if (item == ModItems.POTION_SMALL.get()) return SMALL_EMPTY;
                if (item == ModItems.POTION_MEDIUM.get()) return MEDIUM_EMPTY;
                if (item == ModItems.POTION_LARGE.get()) return LARGE_EMPTY;
                return null;
            }
            int max = Math.max(1, potion.getMaxSips(stack));
            float sipsUsed = (float) (max - potion.getSipsLeft(stack)) / max;
            if (item == ModItems.POTION_SMALL.get()) return pickFill("small", sipsUsed, false);
            if (item == ModItems.POTION_MEDIUM.get()) return pickFill("medium", sipsUsed, false);
            if (item == ModItems.POTION_LARGE.get()) return pickFill("large", sipsUsed, false);
            return null;
        }

        if (item instanceof MultiUseFluidBottleItem fluid) {
            int sips = fluid.getSipsLeft(stack);
            boolean lava = fluid.getFluidKind() == MultiUseFluidBottleItem.FluidKind.LAVA;
            int baseMax = fluid.getMaxSips();
            if (sips <= 0) {
                return switch (baseMax) {
                    case 2 -> SMALL_EMPTY;
                    case 3 -> MEDIUM_EMPTY;
                    default -> LARGE_EMPTY;
                };
            }
            int max = Math.max(1, fluid.getMaxSips(stack));
            float sipsUsed = (float) (max - sips) / max;
            String size = switch (baseMax) {
                case 2 -> "small";
                case 3 -> "medium";
                default -> "large";
            };
            return pickFill(size, sipsUsed, lava);
        }

        return null;
    }

    private static ResourceLocation pickFill(String size, float sipsUsed, boolean lava) {
        if (lava) {
            if (sipsUsed >= 0.75f) return LARGE_LAVA_FILL_1;
            if (sipsUsed >= 0.50f) return LARGE_LAVA_FILL_2;
            if (sipsUsed >= 0.25f) return LARGE_LAVA_FILL_3;
            return LARGE_LAVA_FILL_4;
        }
        return switch (size) {
            case "small" -> {
                if (sipsUsed >= 0.75f) yield SMALL_FILL_1;
                if (sipsUsed >= 0.50f) yield SMALL_FILL_2;
                if (sipsUsed >= 0.25f) yield SMALL_FILL_3;
                yield SMALL_FILL_4;
            }
            case "medium" -> {
                if (sipsUsed >= 0.75f) yield MEDIUM_FILL_1;
                if (sipsUsed >= 0.50f) yield MEDIUM_FILL_2;
                if (sipsUsed >= 0.25f) yield MEDIUM_FILL_3;
                yield MEDIUM_FILL_4;
            }
            default -> {
                if (sipsUsed >= 0.75f) yield LARGE_FILL_1;
                if (sipsUsed >= 0.50f) yield LARGE_FILL_2;
                if (sipsUsed >= 0.25f) yield LARGE_FILL_3;
                yield LARGE_FILL_4;
            }
        };
    }
}
