package nezerx.aspectalchemy.fabric.client;

import dev.architectury.platform.Platform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.client.render.Bottle3DModelHelper;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;

public final class AspectAlchemyFabricClient implements ClientModInitializer {
    private static final ResourceLocation EARLY_PLACE_BOTTLE_PHASE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "early_place_bottle");
    private static final ResourceLocation EARLY_DYE_PHASE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "early_dye");

    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(ctx -> ctx.addModels(Bottle3DModelHelper.ALL_MODEL_IDS));
        Bottle3DModelHelper.setModelLookup(id -> {
            var manager = Minecraft.getInstance().getModelManager();
            BakedModel model = manager.getModel(id);
            return (model != null && model != manager.getMissingModel()) ? model : null;
        });

        AspectAlchemyClient.init();
        if (Platform.isModLoaded("modonomicon")) {
            ModonomiconClientCompat.registerPageRenderers();
        }
        UseBlockCallback.EVENT.addPhaseOrdering(EARLY_PLACE_BOTTLE_PHASE, EARLY_DYE_PHASE);
        UseBlockCallback.EVENT.register(EARLY_PLACE_BOTTLE_PHASE, (player, world, hand, hitResult) -> {
            if (AspectAlchemyClient.tryInterceptBottlePlacement(
                    player, hand, hitResult.getBlockPos(), hitResult.getDirection(), hitResult)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }
}