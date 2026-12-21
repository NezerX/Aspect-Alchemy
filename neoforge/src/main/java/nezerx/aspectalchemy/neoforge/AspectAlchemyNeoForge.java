package nezerx.aspectalchemy.neoforge;

import dev.architectury.platform.Platform;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;
import nezerx.aspectalchemy.data.AspectReloadListener;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.neoforge.compat.CreateNeoForgeCompat;

@Mod(AspectAlchemyMod.MOD_ID)
public final class AspectAlchemyNeoForge {
    public AspectAlchemyNeoForge(IEventBus modEventBus) {
        AspectAlchemyMod.init();

        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.RightClickBlock event) -> {
            InteractionResult result = CauldronManager.tryRightClickDye(
                    event.getLevel(),
                    event.getPos(),
                    event.getLevel().getBlockState(event.getPos()),
                    event.getEntity(),
                    event.getHand(),
                    event.getItemStack()
            );
            if (result == null) {
                result = MultiUseFluidBottleItem.tryEarlyCauldronInteraction(
                        event.getLevel(),
                        event.getPos(),
                        event.getLevel().getBlockState(event.getPos()),
                        event.getEntity(),
                        event.getHand(),
                        event.getItemStack()
                );
            }
            if (result != null) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
        });

        if (Platform.isModLoaded("create")) {
            modEventBus.addListener(CreateNeoForgeCompat::registerCapabilities);
        }
        if (Platform.isModLoaded("modonomicon")) {
            modEventBus.addListener((FMLCommonSetupEvent event) ->
                    event.enqueueWork(ModonomiconCompat::registerLoaders));
        }

        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                AspectReloadListener.onTagsBoundAndReloaded(event.getPlayerList().getServer());
            }
        });
    }
}