package nezerx.aspectalchemy.data;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;

/**
 * Grants silent, hidden advancements used for progressive guidebook unlocking (1.20.1).
 * Contains zero Modonomicon references.
 */
public final class GuideAdvancements {
    public static final ResourceLocation PICKED_INGREDIENT =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "guide/picked_ingredient");
    public static final ResourceLocation BREWED_POTION =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "guide/brewed_potion");
    public static final ResourceLocation FOUND_NEUTRALIZER =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "guide/found_neutralizer");

    private GuideAdvancements() {}

    public static void grantPickedIngredient(ServerPlayer player) {
        grant(player, PICKED_INGREDIENT, "picked");
    }

    public static void grantBrewedPotion(ServerPlayer player) {
        grant(player, BREWED_POTION, "brewed");
    }

    public static void grantFoundNeutralizer(ServerPlayer player) {
        grant(player, FOUND_NEUTRALIZER, "has_brewing_stand");
    }

    public static boolean hasPickedIngredient(ServerPlayer player) {
        return isDone(player, PICKED_INGREDIENT);
    }

    public static boolean hasAnyIngredientInInventory(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && AspectAlchemyData.hasAspects(stack.getItem())) {
                return true;
            }
        }
        return false;
    }

    public static boolean isDone(ServerPlayer player, ResourceLocation advancementId) {
        if (player.server == null) {
            return false;
        }
        Advancement advancement = player.server.getAdvancements().getAdvancement(advancementId);
        if (advancement == null) {
            return false;
        }
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void grant(ServerPlayer player, ResourceLocation advancementId, String criterion) {
        if (player.server == null) {
            return;
        }
        Advancement advancement = player.server.getAdvancements().getAdvancement(advancementId);
        if (advancement == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(advancement);
        if (progress.isDone()) {
            return;
        }
        player.getAdvancements().award(advancement, criterion);
    }
}
