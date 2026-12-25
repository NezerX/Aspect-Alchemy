package nezerx.aspectalchemy.neoforge.client;

import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.client.render.Bottle3DModelHelper;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;
import nezerx.aspectalchemy.config.AlchemyConfig;

@EventBusSubscriber(modid = AspectAlchemyMod.MOD_ID, value = Dist.CLIENT)
public final class AspectAlchemyNeoForgeClient {

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (ResourceLocation id : Bottle3DModelHelper.ALL_MODEL_IDS) {
            event.register(ModelResourceLocation.standalone(id));
        }
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            Bottle3DModelHelper.setModelLookup(id -> {
                var manager = Minecraft.getInstance().getModelManager();
                BakedModel model = manager.getModel(ModelResourceLocation.standalone(id));
                return (model != null && model != manager.getMissingModel()) ? model : null;
            });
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