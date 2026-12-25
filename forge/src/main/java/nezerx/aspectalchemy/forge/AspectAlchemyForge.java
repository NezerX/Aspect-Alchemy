package nezerx.aspectalchemy.forge;

import dev.architectury.platform.Platform;
import dev.architectury.platform.forge.EventBuses;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.MutableHashedLinkedMap;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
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
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.CreativePotionFilter;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Mod(AspectAlchemyMod.MOD_ID)
public final class AspectAlchemyForge {
    public AspectAlchemyForge() {
        var modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        EventBuses.registerModEventBus(AspectAlchemyMod.MOD_ID, modEventBus);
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
            modEventBus.addListener((FMLCommonSetupEvent event) ->
                    event.enqueueWork(ModonomiconCompat::registerLoaders));
        }

        MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                AspectReloadListener.onTagsBoundAndReloaded(event.getPlayerList().getServer());
            }
        });

        modEventBus.addListener(AspectAlchemyForge::onBuildCreativeTabContents);
    }

    private static void onBuildCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        CreativeModeTab.TabVisibility visibility = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        MutableHashedLinkedMap<ItemStack, CreativeModeTab.TabVisibility> entries = event.getEntries();

        if (event.getTabKey().equals(CreativeModeTabs.INGREDIENTS)) {
            insertChainAfter(
                    entries,
                    new ItemStack(Items.GLASS_BOTTLE),
                    visibility,
                    new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get()),
                    new ItemStack(ModItems.GLASS_BOTTLE_MEDIUM.get()),
                    new ItemStack(ModItems.GLASS_BOTTLE_LARGE.get())
            );
        } else if (event.getTabKey().equals(CreativeModeTabs.FOOD_AND_DRINKS)) {
            removeHiddenCreativePotions(entries);

            insertChainAfter(
                    entries,
                    new ItemStack(Items.MILK_BUCKET),
                    visibility,
                    new ItemStack(ModItems.MILK_BOTTLE_SMALL.get()),
                    new ItemStack(ModItems.MILK_BOTTLE_MEDIUM.get()),
                    new ItemStack(ModItems.MILK_BOTTLE_LARGE.get())
            );
            insertChainAfter(
                    entries,
                    new ItemStack(Items.HONEY_BOTTLE),
                    visibility,
                    new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get()),
                    new ItemStack(ModItems.HONEY_BOTTLE_MEDIUM.get()),
                    new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get())
            );

            ItemStack waterAnchor = ItemStack.EMPTY;
            ItemStack lastPotion = ItemStack.EMPTY;
            for (Map.Entry<ItemStack, CreativeModeTab.TabVisibility> entry : entries) {
                ItemStack existing = entry.getKey();
                if (existing.is(Items.POTION)) {
                    if (waterAnchor.isEmpty() && PotionStackAdapter.isWaterBottle(existing)) {
                        waterAnchor = existing;
                    }
                    lastPotion = existing;
                }
            }
            if (!waterAnchor.isEmpty()) {
                insertChainAfter(
                        entries,
                        waterAnchor,
                        visibility,
                        new ItemStack(ModItems.WATER_BOTTLE_SMALL.get()),
                        new ItemStack(ModItems.WATER_BOTTLE_MEDIUM.get()),
                        new ItemStack(ModItems.WATER_BOTTLE_LARGE.get())
                );
            } else {
                entries.put(new ItemStack(ModItems.WATER_BOTTLE_SMALL.get()), visibility);
                entries.put(new ItemStack(ModItems.WATER_BOTTLE_MEDIUM.get()), visibility);
                entries.put(new ItemStack(ModItems.WATER_BOTTLE_LARGE.get()), visibility);
            }

            ItemStack insightPotion = ModItems.createInsightPotionStack();
            if (!insightPotion.isEmpty()) {
                if (!lastPotion.isEmpty()) {
                    entries.putAfter(lastPotion, insightPotion, visibility);
                } else {
                    entries.put(insightPotion, visibility);
                }
            }
        } else if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            entries.putAfter(new ItemStack(Items.LAVA_BUCKET), new ItemStack(ModItems.LAVA_BOTTLE_LARGE.get()), visibility);
        } else if (event.getTabKey().equals(CreativeModeTabs.COMBAT) || event.getTabKey().equals(CreativeModeTabs.SEARCH)) {
            removeHiddenCreativePotions(entries);
        }
    }

    private static void removeHiddenCreativePotions(MutableHashedLinkedMap<ItemStack, CreativeModeTab.TabVisibility> entries) {
        List<ItemStack> toRemove = new ArrayList<>();
        for (Map.Entry<ItemStack, CreativeModeTab.TabVisibility> entry : entries) {
            if (CreativePotionFilter.shouldHideFromCreative(entry.getKey())) {
                toRemove.add(entry.getKey());
            }
        }
        for (ItemStack stack : toRemove) {
            entries.remove(stack);
        }
    }

    private static void insertChainAfter(
            MutableHashedLinkedMap<ItemStack, CreativeModeTab.TabVisibility> entries,
            ItemStack anchor,
            CreativeModeTab.TabVisibility visibility,
            ItemStack... items
    ) {
        ItemStack prev = anchor;
        for (ItemStack next : items) {
            entries.putAfter(prev, next, visibility);
            prev = next;
        }
    }
}
