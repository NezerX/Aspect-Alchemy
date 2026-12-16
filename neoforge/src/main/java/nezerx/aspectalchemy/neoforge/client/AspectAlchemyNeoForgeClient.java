package nezerx.aspectalchemy.neoforge.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.AspectAlchemyClient;

@EventBusSubscriber(modid = AspectAlchemyMod.MOD_ID, value = Dist.CLIENT)
public final class AspectAlchemyNeoForgeClient {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(AspectAlchemyClient::init);
    }
}