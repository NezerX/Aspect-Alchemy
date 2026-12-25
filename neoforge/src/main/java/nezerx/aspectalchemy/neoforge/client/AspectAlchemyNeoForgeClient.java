package nezerx.aspectalchemy.neoforge.client;

import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.client.render.PlacedBottlesBlockEntityRenderer;
import nezerx.aspectalchemy.client.render.SpilledPotionBlockEntityRenderer;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;

@EventBusSubscriber(modid = AspectAlchemyMod.MOD_ID, value = Dist.CLIENT)
public final class AspectAlchemyNeoForgeClient {

    @SubscribeEvent
    public static void onRegisterClient(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, helper -> {
            BlockEntityRendererProvider<?, ?> placedBottlesProvider =
                    (BlockEntityRendererProvider) PlacedBottlesBlockEntityRenderer::new;
            BlockEntityRendererProvider<?, ?> spilledPotionProvider =
                    (BlockEntityRendererProvider) SpilledPotionBlockEntityRenderer::new;
            helper.register(
                    Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "placed_bottles"),
                    placedBottlesProvider
            );
            helper.register(
                    Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "spilled_potion"),
                    spilledPotionProvider
            );
        });
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(AspectAlchemyClient.PLACE_BOTTLE_KEY);
    }

    @SubscribeEvent
    public static void onAddClientReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(
                AspectAlchemyClient.GUIDE_SPREAD_CACHE_RELOAD_ID,
                (ResourceManagerReloadListener) resourceManager ->
                        Minecraft.getInstance().execute(ClientGuideState::clearBakedSpreads)
        );
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            AspectAlchemyClient.init();
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickBlock e) -> {
                if (AspectAlchemyClient.tryInterceptBottlePlacement(
                        e.getEntity(), e.getHand(), e.getPos(), e.getFace(), e.getHitVec())) {
                    e.setCancellationResult(InteractionResult.SUCCESS);
                    e.setCanceled(true);
                }
            });
            if (Platform.isModLoaded("modonomicon")) {
                ModonomiconClientCompat.registerPageRenderers();
            }
        });
    }
}
