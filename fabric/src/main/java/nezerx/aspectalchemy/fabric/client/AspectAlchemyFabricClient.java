package nezerx.aspectalchemy.fabric.client;

import dev.architectury.platform.Platform;
import net.fabricmc.api.ClientModInitializer;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;

public final class AspectAlchemyFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        AspectAlchemyClient.init();
        if (Platform.isModLoaded("modonomicon")) {
            ModonomiconClientCompat.registerPageRenderers();
        }
    }
}