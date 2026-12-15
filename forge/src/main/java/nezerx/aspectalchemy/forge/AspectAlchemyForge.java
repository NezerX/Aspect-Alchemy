package nezerx.aspectalchemy.forge;

import dev.architectury.platform.forge.EventBuses;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.AspectReloadListener;

@Mod(AspectAlchemyMod.MOD_ID)
public final class AspectAlchemyForge {
    public AspectAlchemyForge() {
        EventBuses.registerModEventBus(AspectAlchemyMod.MOD_ID, FMLJavaModLoadingContext.get().getModEventBus());
        AspectAlchemyMod.init();

        MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                AspectReloadListener.onTagsBoundAndReloaded(event.getPlayerList().getServer());
            }
        });
    }
}
