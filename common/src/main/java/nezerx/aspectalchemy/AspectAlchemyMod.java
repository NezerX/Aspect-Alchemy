package nezerx.aspectalchemy;

import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.registry.ReloadListenerRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.EnchantmentPreviewMenuAccess;
import nezerx.aspectalchemy.block.PlacedBottleLayout;
import nezerx.aspectalchemy.command.AspectAlchemyCommands;
import nezerx.aspectalchemy.compat.supplementaries.SupplementariesCompat;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.AspectReloadListener;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.data.DiscoverySavedData;
import nezerx.aspectalchemy.data.GuideAdvancements;
import nezerx.aspectalchemy.init.ModBlockEntities;
import nezerx.aspectalchemy.init.ModBlocks;
import nezerx.aspectalchemy.init.ModDataComponents;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.init.ModPotions;
import nezerx.aspectalchemy.init.ModRecipes;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.network.AspectAlchemyNetworking;
import nezerx.aspectalchemy.network.UpdateGuideBookmarkPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

// УБРАЛИ implements ModInitializer
public class AspectAlchemyMod {
    public static final String MOD_ID = "aspectalchemy";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final Set<Item> DYEABLE_ITEMS = new HashSet<>();

    // Переименовали в init и сделали static
    public static void init() {
        LOGGER.info("Initializing Aspect Alchemy!");
        AlchemyConfig.load();
        AspectAlchemyNetworking.register();
        ModDataComponents.register();
        ModEffects.register();
        ModPotions.register();
        ModBlocks.register();
        ModBlockEntities.register();
        ModItems.register();
        ModRecipes.register();
        initDyeableItems();
        InteractionEvent.RIGHT_CLICK_ITEM.register(MultiUseFluidBottleItem::onRightClickItem);
        InteractionEvent.RIGHT_CLICK_BLOCK.register(SupplementariesCompat::onRightClickBlock);
        InteractionEvent.RIGHT_CLICK_BLOCK.register(MultiUseFluidBottleItem::onRightClickBlock);
        InteractionEvent.INTERACT_ENTITY.register(MultiUseFluidBottleItem::onInteractEntity);
        ReloadListenerRegistry.register(
                PackType.SERVER_DATA,
                new AspectReloadListener(),
                Identifier.fromNamespaceAndPath(MOD_ID, "aspects")
        );
        LifecycleEvent.SERVER_STARTED.register(AspectReloadListener::onTagsBoundAndReloaded);
        TickEvent.SERVER_LEVEL_POST.register(CauldronManager::tickServerLevel);
        AspectAlchemyCommands.register();
        PlayerEvent.PLAYER_JOIN.register(player -> {
            AspectAlchemyNetworking.sendToPlayer(player);
            DiscoverySavedData data = DiscoverySavedData.get(player.level().getServer());
            data.migrateLegacyAdvancements(player);
            data.unlockFirstForInventory(player);
            if (!GuideAdvancements.hasPickedIngredient(player) && GuideAdvancements.hasAnyIngredientInInventory(player)) {
                GuideAdvancements.grantPickedIngredient(player);
            }
            AspectAlchemyNetworking.sendFullDiscoverySync(player);
            CauldronWorldSavedData.get(player.level()).sendAllToPlayer(player, player.level());
        });
        PlayerEvent.CHANGE_DIMENSION.register((player, oldLevel, newLevel) -> {
            ServerLevel target = player.level().getServer().getLevel(newLevel);
            if (target != null) {
                CauldronWorldSavedData.get(target).sendAllToPlayer(player, target);
            }
        });
        PlayerEvent.PLAYER_RESPAWN.register((player, conqueredEnd, removalReason) ->
                CauldronWorldSavedData.get(player.level()).sendAllToPlayer(player, player.level()));
        PlayerEvent.PLAYER_QUIT.register(player -> {
            PlacedBottleLayout.clearServerCooldown(player.getUUID());
            UpdateGuideBookmarkPayload.clearThrottle(player.getUUID());
        });
        PlayerEvent.PICKUP_ITEM_POST.register((player, entity, stack) -> {
            if (player instanceof ServerPlayer serverPlayer && !stack.isEmpty() && AspectAlchemyData.hasAspects(stack.getItem())) {
                GuideAdvancements.grantPickedIngredient(serverPlayer);
                DiscoverySavedData.get(serverPlayer.level().getServer())
                        .unlockFirst(serverPlayer, stack.getItem())
                        .ifPresent(key -> AspectAlchemyNetworking.sendIncrementalDiscoverySync(serverPlayer, List.of(key)));
            }
        });
        registerPlayerTick();
    }

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
    };

    private static void registerPlayerTick() {
        TickEvent.PLAYER_POST.register(player -> {
            if (player.level().isClientSide()) return;

            if (player.containerMenu instanceof EnchantmentPreviewMenuAccess previewMenu) {
                previewMenu.aspectalchemy$syncEnchantmentPreviewIfChanged();
            }

            if (player.tickCount % 20 == 0 && player instanceof ServerPlayer serverPlayer) {
                if (!GuideAdvancements.hasPickedIngredient(serverPlayer)
                        && GuideAdvancements.hasAnyIngredientInInventory(serverPlayer)) {
                    GuideAdvancements.grantPickedIngredient(serverPlayer);
                }
                List<DiscoverySavedData.DiscoveryKey> newlyUnlocked =
                        DiscoverySavedData.get(serverPlayer.level().getServer()).unlockFirstForInventory(serverPlayer);
                if (!newlyUnlocked.isEmpty()) {
                    AspectAlchemyNetworking.sendIncrementalDiscoverySync(serverPlayer, newlyUnlocked);
                }
            }

            if (!AlchemyConfig.get().enableArmorInfusion) return;
            if (player.tickCount % 40 != 0) return;

            for (EquipmentSlot slot : ARMOR_SLOTS) {
                applyInfusedArmorEffects(player, player.getItemBySlot(slot));
            }
        });
    }

    public static void applyInfusedArmorEffects(LivingEntity entity, ItemStack armorStack) {
        if (armorStack.isEmpty() || !PotionStackAdapter.isInfusibleArmor(armorStack)) {
            return;
        }
        List<MobEffectInstance> infused = PotionStackAdapter.getInfusedEffects(armorStack);
        if (infused.isEmpty()) {
            return;
        }
        for (MobEffectInstance effect : infused) {
            entity.addEffect(new MobEffectInstance(
                    effect.getEffect(),
                    100,
                    effect.getAmplifier(),
                    true,
                    false,
                    true
            ));
        }
    }

    public static void initDyeableItems() {
        for (DyeColor color : DyeColor.values()) {
            String colorName = color.getName();
            safeAdd("minecraft", colorName + "_wool");
            safeAdd("minecraft", colorName + "_terracotta");
            safeAdd("minecraft", colorName + "_carpet");
            safeAdd("minecraft", colorName + "_banner");
            safeAdd("minecraft", colorName + "_candle");
            safeAdd("minecraft", colorName + "_shulker_box");
        }
        safeAdd("minecraft", "candle");
        safeAdd("minecraft", "terracotta");
        safeAdd("minecraft", "shulker_box");
    }

    private static void safeAdd(String namespace, String path) {
        Identifier id = Identifier.fromNamespaceAndPath(namespace, path);
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item != Items.AIR) {
            DYEABLE_ITEMS.add(item);
        }
    }
}