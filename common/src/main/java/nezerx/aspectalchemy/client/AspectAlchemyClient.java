package nezerx.aspectalchemy.client;

import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.event.events.client.ClientTooltipEvent;
import dev.architectury.platform.Platform;
import dev.architectury.registry.client.rendering.ColorHandlerRegistry;
import dev.architectury.registry.client.rendering.RenderTypeRegistry;
import dev.architectury.registry.item.ItemPropertiesRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
import nezerx.aspectalchemy.block.entity.SpilledPotionBlockEntity;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.init.ModBlocks;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.util.RomanNumerals;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class AspectAlchemyClient {
    private AspectAlchemyClient() {}

    public static void init() {
        RenderTypeRegistry.register(RenderType.translucent(), ModBlocks.ASPECT_CAULDRON.get());
        RenderTypeRegistry.register(RenderType.translucent(), ModBlocks.SPILLED_POTION.get());
        if ((Platform.isFabric() || !Platform.isModLoaded("amendments"))
                && (AlchemyConfig.get().overrideAmendments || !Platform.isModLoaded("amendments"))) {
            RenderTypeRegistry.register(RenderType.translucent(), Blocks.WATER_CAULDRON);
        }

        if (Platform.isFabric()) {
            ColorHandlerRegistry.registerBlockColors(AspectAlchemyClient::getWaterCauldronColor, Blocks.WATER_CAULDRON);
            ColorHandlerRegistry.registerBlockColors(AspectAlchemyClient::getAspectCauldronColor, ModBlocks.ASPECT_CAULDRON);
            ColorHandlerRegistry.registerBlockColors(AspectAlchemyClient::getSpilledPotionColor, ModBlocks.SPILLED_POTION);
            ColorHandlerRegistry.registerItemColors(
                    AspectAlchemyClient::getPotionItemColor,
                    ModItems.POTION_SMALL, ModItems.POTION_MEDIUM, ModItems.POTION_LARGE
            );
            ColorHandlerRegistry.registerItemColors(
                    AspectAlchemyClient::getFluidBottleItemColor,
                    ModItems.WATER_BOTTLE_SMALL, ModItems.WATER_BOTTLE_MEDIUM, ModItems.WATER_BOTTLE_LARGE,
                    ModItems.HONEY_BOTTLE_SMALL, ModItems.HONEY_BOTTLE_MEDIUM, ModItems.HONEY_BOTTLE_LARGE,
                    ModItems.MILK_BOTTLE_SMALL, ModItems.MILK_BOTTLE_MEDIUM, ModItems.MILK_BOTTLE_LARGE,
                    ModItems.LAVA_BOTTLE_LARGE
            );
        }

        registerItemProperties();

        ClientCauldronCache.setGameTimeSupplier(dimension -> {
            var mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.dimension().location().equals(dimension)) {
                return mc.level.getGameTime();
            }
            return -1L;
        });

        ClientCauldronCache.setDirtyListener((dimension, positions) -> {
            var mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.dimension().location().equals(dimension)) {
                for (BlockPos pos : positions) {
                    BlockState state = mc.level.getBlockState(pos);
                    mc.level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
                }
            }
        });

        ClientTickEvent.CLIENT_LEVEL_POST.register(level ->
                ClientCauldronCache.tickDyeTransitions(level.dimension().location(), level.getGameTime()));

        ClientDiscoveryCache.setNewDiscoveryListener(AspectDiscoveryToast::showAll);

        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> {
            ClientDiscoveryCache.clear();
            ClientCauldronCache.clear();
            ClientEnchantmentPreviewCache.clear();
        });

        ClientTooltipEvent.ITEM.register((stack, lines, tooltipFlag) -> {
            if (stack.is(Items.BREWING_STAND)) {
                lines.add(Component.translatable("tooltip.aspectalchemy.brewing_stand_alias")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            if (PotionStackAdapter.isInfusibleArmor(stack)) {
                List<MobEffectInstance> infused = PotionStackAdapter.getInfusedEffects(stack);
                if (!infused.isEmpty()) {
                    lines.add(Component.empty());
                    lines.add(Component.translatable("tooltip.aspectalchemy.infused_effects")
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
                    for (MobEffectInstance eff : infused) {
                        var mobEffect = eff.getEffect();
                        ChatFormatting color = mobEffect.isBeneficial() ? ChatFormatting.AQUA : ChatFormatting.RED;
                        MutableComponent line = Component.literal("  • ")
                                .withStyle(ChatFormatting.GRAY)
                                .append(mobEffect.getDisplayName().copy().withStyle(color));
                        if (eff.getAmplifier() > 0) {
                            line.append(Component.literal(" " + RomanNumerals.format(eff.getAmplifier() + 1))
                                    .withStyle(ChatFormatting.GRAY));
                        }
                        lines.add(line);
                    }
                }
            }

            var player = Minecraft.getInstance().player;
            if (player == null || !player.isCreative()) return;

            List<AspectAlchemyData.AspectEntry> entries = AspectAlchemyData.getGroupedAspects(stack.getItem());
            if (entries.isEmpty()) return;

            lines.add(Component.empty());
            lines.add(Component.translatable("item.aspectalchemy.tooltip.aspects")
                    .withStyle(ChatFormatting.DARK_AQUA));

            for (AspectAlchemyData.AspectEntry entry : entries) {
                var mobEffect = entry.effect();
                ChatFormatting color = mobEffect.isBeneficial() ? ChatFormatting.AQUA : ChatFormatting.RED;
                String power = entry.power() > 1 ? " (" + RomanNumerals.format(entry.power()) + ")" : "";
                lines.add(Component.literal("  • ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable(mobEffect.getDescriptionId()).withStyle(color))
                        .append(Component.literal(power).withStyle(ChatFormatting.GRAY))
                );
            }
        });
    }

    public static int getWaterCauldronColor(BlockState state, @Nullable BlockAndTintGetter world, @Nullable BlockPos pos, int tintIndex) {
        var mc = Minecraft.getInstance();
        int biomeColor = world != null && pos != null ? BiomeColors.getAverageWaterColor(world, pos) : -1;
        if (mc.level != null && pos != null) {
            ResourceLocation dim = mc.level.dimension().location();
            CauldronVisualState visual = ClientCauldronCache.get(dim, pos);
            if (visual != null && visual.hasCustomColor()) {
                int fallback = biomeColor >= 0 ? biomeColor : AlchemyConstants.DEFAULT_WATER_COLOR;
                if (visual.hasLoadedDye()) {
                    return ClientCauldronCache.resolveDyeColor(dim, pos, visual.waterColor(), fallback, mc.level.getGameTime());
                }
                return visual.resolveWaterColor(fallback);
            }
        }
        return biomeColor;
    }

    public static int getSpilledPotionColor(BlockState state, @Nullable BlockAndTintGetter world, @Nullable BlockPos pos, int tintIndex) {
        if (world != null && pos != null) {
            var be = world.getBlockEntity(pos);
            if (be instanceof SpilledPotionBlockEntity spill) {
                return 0xFF000000 | (spill.getColor() & 0x00FFFFFF);
            }
        }
        return 0xFF000000 | AlchemyConstants.DEFAULT_WATER_COLOR;
    }

    public static int getAspectCauldronColor(BlockState state, @Nullable BlockAndTintGetter world, @Nullable BlockPos pos, int tintIndex) {
        if (world != null && pos != null) {
            var be = world.getBlockEntity(pos);
            if (be instanceof AspectCauldronBlockEntity cauldron) {
                return cauldron.getWaterColor();
            }
        }
        return AlchemyConstants.DEFAULT_WATER_COLOR;
    }

    public static int getPotionItemColor(ItemStack stack, int tintIndex) {
        if (tintIndex == 0) {
            return PotionStackAdapter.getPotionColor(stack);
        }
        return -1;
    }

    public static int getFluidBottleItemColor(ItemStack stack, int tintIndex) {
        if (tintIndex == 0 && stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
            return fluidBottle.getFluidKind().getTintColor();
        }
        return -1;
    }

    private static void registerItemProperties() {
        ResourceLocation sipsUsedId = new ResourceLocation(AspectAlchemyMod.MOD_ID, "sips_used");
        registerSipProperty(ModItems.POTION_SMALL.get(), sipsUsedId);
        registerSipProperty(ModItems.POTION_MEDIUM.get(), sipsUsedId);
        registerSipProperty(ModItems.POTION_LARGE.get(), sipsUsedId);
        registerSipProperty(ModItems.WATER_BOTTLE_SMALL.get(), sipsUsedId);
        registerSipProperty(ModItems.WATER_BOTTLE_MEDIUM.get(), sipsUsedId);
        registerSipProperty(ModItems.WATER_BOTTLE_LARGE.get(), sipsUsedId);
        registerSipProperty(ModItems.HONEY_BOTTLE_SMALL.get(), sipsUsedId);
        registerSipProperty(ModItems.HONEY_BOTTLE_MEDIUM.get(), sipsUsedId);
        registerSipProperty(ModItems.HONEY_BOTTLE_LARGE.get(), sipsUsedId);
        registerSipProperty(ModItems.LAVA_BOTTLE_LARGE.get(), sipsUsedId);
        registerSipProperty(ModItems.MILK_BOTTLE_SMALL.get(), sipsUsedId);
        registerSipProperty(ModItems.MILK_BOTTLE_MEDIUM.get(), sipsUsedId);
        registerSipProperty(ModItems.MILK_BOTTLE_LARGE.get(), sipsUsedId);
    }

    private static void registerSipProperty(Item item, ResourceLocation id) {
        if (item instanceof MultiUsePotionItem multi) {
            ItemPropertiesRegistry.register(item, id, (stack, level, entity, seed) -> {
                int max = multi.getMaxSips(stack);
                return (float) (max - multi.getSipsLeft(stack)) / Math.max(1, max);
            });
        } else if (item instanceof MultiUseFluidBottleItem fluid) {
            ItemPropertiesRegistry.register(item, id, (stack, level, entity, seed) -> {
                int max = fluid.getMaxSips(stack);
                return (float) (max - fluid.getSipsLeft(stack)) / Math.max(1, max);
            });
        }
    }
}
