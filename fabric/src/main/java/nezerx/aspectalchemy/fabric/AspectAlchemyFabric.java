package nezerx.aspectalchemy.fabric;

import dev.architectury.platform.Platform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;
import nezerx.aspectalchemy.data.AspectReloadListener;
import nezerx.aspectalchemy.fabric.compat.CreateFabricCompat;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.CreativePotionFilter;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;

import java.util.List;

public final class AspectAlchemyFabric implements ModInitializer {
    private static final ResourceLocation EARLY_DYE_PHASE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "early_dye");

    @Override
    public void onInitialize() {
        AspectAlchemyMod.init();

        UseBlockCallback.EVENT.addPhaseOrdering(EARLY_DYE_PHASE, Event.DEFAULT_PHASE);
        UseBlockCallback.EVENT.register(EARLY_DYE_PHASE, (player, world, hand, hitResult) -> {
            InteractionResult result = CauldronManager.tryRightClickDye(
                    world,
                    hitResult.getBlockPos(),
                    world.getBlockState(hitResult.getBlockPos()),
                    player,
                    hand,
                    player.getItemInHand(hand)
            );
            if (result == null) {
                result = MultiUseFluidBottleItem.tryEarlyCauldronInteraction(
                        world,
                        hitResult.getBlockPos(),
                        world.getBlockState(hitResult.getBlockPos()),
                        player,
                        hand,
                        player.getItemInHand(hand)
                );
            }
            return result != null ? result : InteractionResult.PASS;
        });

        if (Platform.isModLoaded("create")) {
            CreateFabricCompat.register();
        }
        if (Platform.isModLoaded("modonomicon")) {
            ModonomiconCompat.registerLoaders();
        }

        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                AspectReloadListener.onTagsBoundAndReloaded(server);
            }
        });

        registerCreativeTabOrdering();
    }

    private static void registerCreativeTabOrdering() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries ->
                entries.addAfter(
                        Items.GLASS_BOTTLE,
                        ModItems.GLASS_BOTTLE_SMALL.get(),
                        ModItems.GLASS_BOTTLE_MEDIUM.get(),
                        ModItems.GLASS_BOTTLE_LARGE.get()
                )
        );

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
            // Hide unobtainable vanilla splash, lingering, extended (long_*), filler, and turtle master potions
            entries.getDisplayStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
            entries.getSearchTabStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);

            entries.addAfter(
                    Items.MILK_BUCKET,
                    ModItems.MILK_BOTTLE_SMALL.get(),
                    ModItems.MILK_BOTTLE_MEDIUM.get(),
                    ModItems.MILK_BOTTLE_LARGE.get()
            );
            entries.addAfter(
                    Items.HONEY_BOTTLE,
                    ModItems.HONEY_BOTTLE_SMALL.get(),
                    ModItems.HONEY_BOTTLE_MEDIUM.get(),
                    ModItems.HONEY_BOTTLE_LARGE.get()
            );

            List<ItemStack> waterBottles = List.of(
                    new ItemStack(ModItems.WATER_BOTTLE_SMALL.get()),
                    new ItemStack(ModItems.WATER_BOTTLE_MEDIUM.get()),
                    new ItemStack(ModItems.WATER_BOTTLE_LARGE.get())
            );
            entries.addAfter(
                    stack -> stack.is(Items.POTION) && PotionStackAdapter.isWaterBottle(stack),
                    waterBottles,
                    CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS
            );

            ItemStack insightPotion = ModItems.createInsightPotionStack();
            if (!insightPotion.isEmpty()) {
                ItemStack lastPotion = ItemStack.EMPTY;
                for (ItemStack existing : entries.getDisplayStacks()) {
                    if (existing.is(Items.POTION)) {
                        lastPotion = existing;
                    }
                }
                if (!lastPotion.isEmpty()) {
                    entries.addAfter(lastPotion, insightPotion);
                } else {
                    entries.accept(insightPotion);
                }
            }
        });

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries ->
                entries.addAfter(Items.LAVA_BUCKET, ModItems.LAVA_BOTTLE_LARGE.get())
        );

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
            entries.getDisplayStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
            entries.getSearchTabStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
        });

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SEARCH).register(entries -> {
            entries.getDisplayStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
            entries.getSearchTabStacks().removeIf(CreativePotionFilter::shouldHideFromCreative);
        });
    }
}
