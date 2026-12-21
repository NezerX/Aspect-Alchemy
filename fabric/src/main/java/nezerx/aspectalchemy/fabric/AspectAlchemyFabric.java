package nezerx.aspectalchemy.fabric;

import dev.architectury.platform.Platform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;
import nezerx.aspectalchemy.data.AspectReloadListener;
import nezerx.aspectalchemy.fabric.compat.CreateFabricCompat;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

public final class AspectAlchemyFabric implements ModInitializer {
    private static final ResourceLocation EARLY_DYE_PHASE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "early_dye");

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
