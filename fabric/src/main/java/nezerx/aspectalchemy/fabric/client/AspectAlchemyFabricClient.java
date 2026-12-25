package nezerx.aspectalchemy.fabric.client;

import dev.architectury.platform.Platform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;

public final class AspectAlchemyFabricClient implements ClientModInitializer {
    private static final Identifier EARLY_PLACE_BOTTLE_PHASE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "early_place_bottle");
    private static final Identifier EARLY_DYE_PHASE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "early_dye");

    @Override
    public void onInitializeClient() {
        AspectAlchemyClient.registerClientRegistries();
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
