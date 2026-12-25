package nezerx.aspectalchemy.fabric.client;

import dev.architectury.platform.Platform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;

public final class AspectAlchemyFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        AspectAlchemyClient.init();
        if (Platform.isModLoaded("modonomicon")) {
            ModonomiconClientCompat.registerPageRenderers();
        }
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (AspectAlchemyClient.tryInterceptBottlePlacement(
                    player, hand, hitResult.getBlockPos(), hitResult.getDirection(), hitResult)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }
}