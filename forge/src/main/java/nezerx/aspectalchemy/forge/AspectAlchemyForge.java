package nezerx.aspectalchemy.forge;

import dev.architectury.platform.Platform;
import dev.architectury.platform.forge.EventBuses;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;
import nezerx.aspectalchemy.data.AspectReloadListener;
import nezerx.aspectalchemy.forge.compat.CreateForgeCompat;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

@Mod(AspectAlchemyMod.MOD_ID)
public final class AspectAlchemyForge {
    public AspectAlchemyForge() {
        EventBuses.registerModEventBus(AspectAlchemyMod.MOD_ID, FMLJavaModLoadingContext.get().getModEventBus());
        AspectAlchemyMod.init();

        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.RightClickBlock event) -> {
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
            MinecraftForge.EVENT_BUS.addGenericListener(ItemStack.class, CreateForgeCompat::onAttachItemCapabilities);
        }
        if (Platform.isModLoaded("modonomicon")) {
            FMLJavaModLoadingContext.get().getModEventBus().addListener((FMLCommonSetupEvent event) ->
                    event.enqueueWork(ModonomiconCompat::registerLoaders));
        }

        MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                AspectReloadListener.onTagsBoundAndReloaded(event.getPlayerList().getServer());
            }
        });
    }
}
