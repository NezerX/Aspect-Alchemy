package nezerx.aspectalchemy.neoforge;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.AspectReloadListener;

@Mod(AspectAlchemyMod.MOD_ID)
public final class AspectAlchemyNeoForge {
    public AspectAlchemyNeoForge() {
        AspectAlchemyMod.init();

        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                AspectReloadListener.onTagsBoundAndReloaded(event.getPlayerList().getServer());
            }
        });
    }
}