package nezerx.aspectalchemy.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.AspectReloadListener;

public final class AspectAlchemyFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        AspectAlchemyMod.init();

        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                AspectReloadListener.onTagsBoundAndReloaded(server);
            }
        });
    }
}
