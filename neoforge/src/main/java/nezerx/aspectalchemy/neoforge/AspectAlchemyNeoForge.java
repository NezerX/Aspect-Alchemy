package nezerx.aspectalchemy.neoforge;

import dev.architectury.platform.Platform;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;
import nezerx.aspectalchemy.data.AspectReloadListener;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.CreativePotionFilter;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.neoforge.compat.CreateNeoForgeCompat;

@Mod(AspectAlchemyMod.MOD_ID)
public final class AspectAlchemyNeoForge {
    public AspectAlchemyNeoForge(IEventBus modEventBus) {
        AspectAlchemyMod.init();

        modEventBus.addListener(AspectAlchemyNeoForge::onBuildCreativeTab);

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
            ModonomiconCompat.registerLoaders();
        }

        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                AspectReloadListener.onTagsBoundAndReloaded(event.getPlayerList().getServer());
            }
        });
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        CreativeModeTab.TabVisibility visibility = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        if (event.getTabKey().equals(CreativeModeTabs.FOOD_AND_DRINKS)) {
            event.removeIf(CreativePotionFilter::shouldHideFromCreative, visibility);
            ItemStack insightPotion = ModItems.createInsightPotionStack();
            if (!insightPotion.isEmpty()) {
                ItemStack lastPotion = ItemStack.EMPTY;
                for (ItemStack existing : event.getParentEntries()) {
                    if (existing.is(Items.POTION)) {
                        lastPotion = existing;
                    }
                }
                if (!lastPotion.isEmpty()) {
                    event.insertAfter(lastPotion, insightPotion, visibility);
                } else {
                    event.accept(insightPotion, visibility);
                }
            }
        } else if (event.getTabKey().equals(CreativeModeTabs.COMBAT)
                || event.getTabKey().equals(CreativeModeTabs.SEARCH)) {
            event.removeIf(CreativePotionFilter::shouldHideFromCreative, visibility);
        }
    }
}
