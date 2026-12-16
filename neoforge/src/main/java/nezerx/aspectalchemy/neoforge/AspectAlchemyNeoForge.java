package nezerx.aspectalchemy.neoforge;

import dev.architectury.platform.Platform;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.AspectReloadListener;
import nezerx.aspectalchemy.neoforge.compat.CreateNeoForgeCompat;

@Mod(AspectAlchemyMod.MOD_ID)
public final class AspectAlchemyNeoForge {
    public AspectAlchemyNeoForge(IEventBus modEventBus) {
        AspectAlchemyMod.init();

        if (Platform.isModLoaded("create")) {
            modEventBus.addListener(CreateNeoForgeCompat::registerCapabilities);
        }

        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                AspectReloadListener.onTagsBoundAndReloaded(event.getPlayerList().getServer());
            }
        });
    }
}