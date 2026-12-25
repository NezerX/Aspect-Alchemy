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
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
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
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.neoforge.compat.CreateNeoForgeCompat;

import java.util.List;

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

        modEventBus.addListener(AspectAlchemyNeoForge::onBuildCreativeTabContents);
    }

    private static void onBuildCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        var visibility = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        if (event.getTabKey().equals(CreativeModeTabs.INGREDIENTS)) {
            insertChainAfter(
                    event,
                    new ItemStack(Items.GLASS_BOTTLE),
                    new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get()),
                    new ItemStack(ModItems.GLASS_BOTTLE_MEDIUM.get()),
                    new ItemStack(ModItems.GLASS_BOTTLE_LARGE.get())
            );
        } else if (event.getTabKey().equals(CreativeModeTabs.FOOD_AND_DRINKS)) {
            // Hide unobtainable vanilla splash, lingering, extended (long_*), filler, and turtle master potions
            removeHiddenCreativePotions(event);

            insertChainAfter(
                    event,
                    new ItemStack(Items.MILK_BUCKET),
                    new ItemStack(ModItems.MILK_BOTTLE_SMALL.get()),
                    new ItemStack(ModItems.MILK_BOTTLE_MEDIUM.get()),
                    new ItemStack(ModItems.MILK_BOTTLE_LARGE.get())
            );
            insertChainAfter(
                    event,
                    new ItemStack(Items.HONEY_BOTTLE),
                    new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get()),
                    new ItemStack(ModItems.HONEY_BOTTLE_MEDIUM.get()),
                    new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get())
            );

            ItemStack waterAnchor = ItemStack.EMPTY;
            ItemStack lastPotion = ItemStack.EMPTY;
            for (ItemStack existing : event.getParentEntries()) {
                if (existing.is(Items.POTION)) {
                    if (waterAnchor.isEmpty() && PotionStackAdapter.isWaterBottle(existing)) {
                        waterAnchor = existing;
                    }
                    lastPotion = existing;
                }
            }
            if (!waterAnchor.isEmpty()) {
                insertChainAfter(
                        event,
                        waterAnchor,
                        new ItemStack(ModItems.WATER_BOTTLE_SMALL.get()),
                        new ItemStack(ModItems.WATER_BOTTLE_MEDIUM.get()),
                        new ItemStack(ModItems.WATER_BOTTLE_LARGE.get())
                );
            } else {
                event.accept(new ItemStack(ModItems.WATER_BOTTLE_SMALL.get()), visibility);
                event.accept(new ItemStack(ModItems.WATER_BOTTLE_MEDIUM.get()), visibility);
                event.accept(new ItemStack(ModItems.WATER_BOTTLE_LARGE.get()), visibility);
            }

            ItemStack insightPotion = ModItems.createInsightPotionStack();
            if (!insightPotion.isEmpty()) {
                if (!lastPotion.isEmpty()) {
                    event.insertAfter(lastPotion, insightPotion, visibility);
                } else {
                    event.accept(insightPotion, visibility);
                }
            }
        } else if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.insertAfter(new ItemStack(Items.LAVA_BUCKET), new ItemStack(ModItems.LAVA_BOTTLE_LARGE.get()), visibility);
        } else if (event.getTabKey().equals(CreativeModeTabs.COMBAT)) {
            removeHiddenCreativePotions(event);
        } else if (event.getTabKey().equals(CreativeModeTabs.SEARCH)) {
            removeHiddenCreativePotions(event);
        }
    }

    private static void removeHiddenCreativePotions(BuildCreativeModeTabContentsEvent event) {
        var visibility = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        for (ItemStack stack : List.copyOf(event.getParentEntries())) {
            if (CreativePotionFilter.shouldHideFromCreative(stack)) {
                event.remove(stack, visibility);
            }
        }
        for (ItemStack stack : List.copyOf(event.getSearchEntries())) {
            if (CreativePotionFilter.shouldHideFromCreative(stack)) {
                event.remove(stack, visibility);
            }
        }
    }

    private static void insertChainAfter(BuildCreativeModeTabContentsEvent event, ItemStack anchor, ItemStack... items) {
        var visibility = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        ItemStack prev = anchor;
        for (ItemStack next : items) {
            event.insertAfter(prev, next, visibility);
            prev = next;
        }
    }
}