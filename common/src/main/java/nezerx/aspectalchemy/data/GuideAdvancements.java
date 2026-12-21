package nezerx.aspectalchemy.data;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;

import java.util.List;

/**
 * Grants silent, hidden advancements used for progressive guidebook unlocking.
 * Contains zero Modonomicon references.
 */
public final class GuideAdvancements {
    public static final ResourceLocation PICKED_INGREDIENT =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide/picked_ingredient");
    public static final ResourceLocation BREWED_POTION =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide/brewed_potion");
    public static final ResourceLocation FOUND_NEUTRALIZER =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide/found_neutralizer");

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
        return hasAspectItem(inventory.items)
                || hasAspectItem(inventory.offhand)
                || hasAspectItem(inventory.armor);
    }

    private static boolean hasAspectItem(List<ItemStack> slots) {
        for (ItemStack stack : slots) {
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
        AdvancementHolder holder = player.server.getAdvancements().get(advancementId);
        if (holder == null) {
            return false;
        }
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void grant(ServerPlayer player, ResourceLocation advancementId, String criterion) {
        if (player.server == null) {
            return;
        }
        AdvancementHolder holder = player.server.getAdvancements().get(advancementId);
        if (holder == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
        if (progress.isDone()) {
            return;
        }
        player.getAdvancements().award(holder, criterion);
    }
}
