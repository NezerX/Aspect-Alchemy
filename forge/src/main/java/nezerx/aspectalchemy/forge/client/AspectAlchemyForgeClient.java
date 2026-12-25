package nezerx.aspectalchemy.forge.client;

import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.client.render.Bottle3DModelHelper;
import nezerx.aspectalchemy.client.render.CauldronFloatingSignsRenderer;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.init.ModBlocks;
import nezerx.aspectalchemy.init.ModItems;

@Mod.EventBusSubscriber(modid = AspectAlchemyMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AspectAlchemyForgeClient {

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (ResourceLocation id : Bottle3DModelHelper.ALL_MODEL_IDS) {
            event.register(id);
        }
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            Bottle3DModelHelper.setModelLookup(id -> {
                var manager = Minecraft.getInstance().getModelManager();
                BakedModel model = manager.getModel(id);
                return (model != null && model != manager.getMissingModel()) ? model : null;
            });
            AspectAlchemyClient.init();
            if (Platform.isModLoaded("modonomicon")) {
                ModonomiconClientCompat.registerPageRenderers();
            }
            if (Platform.isModLoaded("amendments") && AlchemyConfig.get().overrideAmendments) {
                ChunkRenderTypeSet existing = ItemBlockRenderTypes.getRenderLayers(Blocks.WATER_CAULDRON.defaultBlockState());
                ItemBlockRenderTypes.setRenderLayer(
                        Blocks.WATER_CAULDRON,
                        ChunkRenderTypeSet.union(existing, ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent()))
                );
            }
            MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
                if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                    CauldronFloatingSignsRenderer.render(
                            e.getCamera(),
                            e.getPoseStack().last().pose(),
                            e.getPartialTick()
                    );
                }
            });
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickBlock e) -> {
                if (e.getLevel().isClientSide && AspectAlchemyClient.tryInterceptBottlePlacement(
                        e.getEntity(), e.getHand(), e.getPos(), e.getFace(), e.getHitVec())) {
                    e.setCanceled(true);
                    e.setCancellationResult(InteractionResult.SUCCESS);
                }
            });
        });
    }

    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register(AspectAlchemyClient::getWaterCauldronColor, Blocks.WATER_CAULDRON);
        event.register(AspectAlchemyClient::getAspectCauldronColor, ModBlocks.ASPECT_CAULDRON.get());
        event.register(AspectAlchemyClient::getSpilledPotionColor, ModBlocks.SPILLED_POTION.get());
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(
                AspectAlchemyClient::getPotionItemColor,
                ModItems.POTION_SMALL.get(),
                ModItems.POTION_MEDIUM.get(),
                ModItems.POTION_LARGE.get()
        );
        event.register(
                AspectAlchemyClient::getFluidBottleItemColor,
                ModItems.WATER_BOTTLE_SMALL.get(),
                ModItems.WATER_BOTTLE_MEDIUM.get(),
                ModItems.WATER_BOTTLE_LARGE.get(),
                ModItems.HONEY_BOTTLE_SMALL.get(),
                ModItems.HONEY_BOTTLE_MEDIUM.get(),
                ModItems.HONEY_BOTTLE_LARGE.get(),
                ModItems.MILK_BOTTLE_SMALL.get(),
                ModItems.MILK_BOTTLE_MEDIUM.get(),
                ModItems.MILK_BOTTLE_LARGE.get(),
                ModItems.LAVA_BOTTLE_LARGE.get()
        );
    }
}
