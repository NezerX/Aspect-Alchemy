package nezerx.aspectalchemy.fabric.client;

import net.fabricmc.api.ClientModInitializer;
import nezerx.aspectalchemy.client.AspectAlchemyClient;

public final class AspectAlchemyFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        AspectAlchemyClient.init();
    }
}