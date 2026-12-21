package nezerx.aspectalchemy.data;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;

/**
 * Grants silent, hidden advancements used for progressive guidebook unlocking.
 * Contains zero Modonomicon references.
 */
public final class GuideAdvancements {
    public static final Identifier PICKED_INGREDIENT =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide/picked_ingredient");
    public static final Identifier BREWED_POTION =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide/brewed_potion");
    public static final Identifier FOUND_NEUTRALIZER =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide/found_neutralizer");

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

    public static boolean isDone(ServerPlayer player, Identifier advancementId) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        AdvancementHolder holder = server.getAdvancements().get(advancementId);
        if (holder == null) {
            return false;
        }
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void grant(ServerPlayer player, Identifier advancementId, String criterion) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        AdvancementHolder holder = server.getAdvancements().get(advancementId);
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
