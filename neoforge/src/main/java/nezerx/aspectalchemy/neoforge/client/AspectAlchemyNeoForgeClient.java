package nezerx.aspectalchemy.neoforge.client;

import dev.architectury.platform.Platform;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;
import nezerx.aspectalchemy.config.AlchemyConfig;

@EventBusSubscriber(modid = AspectAlchemyMod.MOD_ID, value = Dist.CLIENT)
public final class AspectAlchemyNeoForgeClient {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            AspectAlchemyClient.init();
            if (Platform.isModLoaded("modonomicon")) {
                ModonomiconClientCompat.registerPageRenderers();
            }
            if (Platform.isModLoaded("amendments") && AlchemyConfig.get().overrideAmendments) {
                // Keep both cutout (cauldron walls) and translucent (water) passes on NeoForge
                ChunkRenderTypeSet required = ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent());
                ChunkRenderTypeSet existing = ItemBlockRenderTypes.getRenderLayers(Blocks.WATER_CAULDRON.defaultBlockState());
                ChunkRenderTypeSet merged = existing != null ? ChunkRenderTypeSet.union(existing, required) : required;
                ItemBlockRenderTypes.setRenderLayer(Blocks.WATER_CAULDRON, merged);
            }
        });
    }
}