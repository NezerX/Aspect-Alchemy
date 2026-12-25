package nezerx.aspectalchemy.fabric;

import dev.architectury.platform.Platform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;
import nezerx.aspectalchemy.data.AspectReloadListener;
import nezerx.aspectalchemy.fabric.compat.CreateFabricCompat;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.CreativePotionFilter;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

public final class AspectAlchemyFabric implements ModInitializer {
    private static final Identifier EARLY_DYE_PHASE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "early_dye");

    @Override
    public void onInitialize() {
        AspectAlchemyMod.init();

        UseBlockCallback.EVENT.addPhaseOrdering(EARLY_DYE_PHASE, Event.DEFAULT_PHASE);
        UseBlockCallback.EVENT.register(EARLY_DYE_PHASE, (player, world, hand, hitResult) -> {
            InteractionResult result = CauldronManager.tryRightClickDye(
                    world,
                    hitResult.getBlockPos(),
                    world.getBlockState(hitResult.getBlockPos()),
                    player,
                    hand,
                    player.getItemInHand(hand)
            );
            if (result == null) {
                result = MultiUseFluidBottleItem.tryEarlyCauldronInteraction(
                        world,
                        hitResult.getBlockPos(),
                        world.getBlockState(hitResult.getBlockPos()),
                        player,
                        hand,
                        player.getItemInHand(hand)
                );
            }
            return result != null ? result : InteractionResult.PASS;
        });

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
            entries.getDisplayStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
            entries.getSearchTabStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
            ItemStack insightPotion = ModItems.createInsightPotionStack();
            if (!insightPotion.isEmpty()) {
                ItemStack lastPotion = ItemStack.EMPTY;
                for (ItemStack existing : entries.getDisplayStacks()) {
                    if (existing.is(Items.POTION)) {
                        lastPotion = existing;
                    }
                }
                if (!lastPotion.isEmpty()) {
                    entries.insertAfter(lastPotion, insightPotion);
                } else {
                    entries.accept(insightPotion);
                }
            }
        });

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(entries -> {
            entries.getDisplayStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
            entries.getSearchTabStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
        });

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SEARCH).register(entries -> {
            entries.getDisplayStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
            entries.getSearchTabStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
        });

        if (Platform.isModLoaded("create")) {
            CreateFabricCompat.register();
        }
        if (Platform.isModLoaded("modonomicon")) {
            ModonomiconCompat.registerLoaders();
        }

        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                AspectReloadListener.onTagsBoundAndReloaded(server);
            }
        });
    }
}
