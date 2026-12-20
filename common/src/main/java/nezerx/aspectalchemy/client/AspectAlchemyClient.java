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
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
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

import java.util.List;

public final class AspectAlchemyClient {
    public static final BlockColor WATER_CAULDRON_COLOR = (state, world, pos, tintIndex) -> {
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
    };

    private AspectAlchemyClient() {}

    public static void init() {
        RenderTypeRegistry.register(RenderType.translucent(), ModBlocks.ASPECT_CAULDRON.get());
        RenderTypeRegistry.register(RenderType.translucent(), ModBlocks.SPILLED_POTION.get());
        if ((Platform.isFabric() || !Platform.isModLoaded("amendments"))
                && (AlchemyConfig.get().overrideAmendments || !Platform.isModLoaded("amendments"))) {
            RenderTypeRegistry.register(RenderType.translucent(), Blocks.WATER_CAULDRON);
        }

        ColorHandlerRegistry.registerBlockColors(WATER_CAULDRON_COLOR, Blocks.WATER_CAULDRON);

        ColorHandlerRegistry.registerBlockColors((state, world, pos, tintIndex) -> {
            if (world != null && pos != null) {
                var be = world.getBlockEntity(pos);
                if (be instanceof SpilledPotionBlockEntity spill) {
                    return 0xFF000000 | (spill.getColor() & 0x00FFFFFF);
                }
            }
            return 0xFF000000 | AlchemyConstants.DEFAULT_WATER_COLOR;
        }, ModBlocks.SPILLED_POTION);

        ColorHandlerRegistry.registerBlockColors((state, world, pos, tintIndex) -> {
            if (world != null && pos != null) {
                var be = world.getBlockEntity(pos);
                if (be instanceof AspectCauldronBlockEntity cauldron) {
                    return cauldron.getWaterColor();
                }
            }
            return AlchemyConstants.DEFAULT_WATER_COLOR;
        }, ModBlocks.ASPECT_CAULDRON);

        ColorHandlerRegistry.registerItemColors((stack, tintIndex) -> {
            if (tintIndex == 0) {
                return PotionStackAdapter.getPotionColor(stack) | 0xDD000000;
            }
            return -1;
        }, ModItems.POTION_SMALL, ModItems.POTION_MEDIUM, ModItems.POTION_LARGE);

        ColorHandlerRegistry.registerItemColors((stack, tintIndex) -> {
            if (tintIndex == 0 && stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
                return fluidBottle.getFluidKind().getTintColor();
            }
            return -1;
        },
                ModItems.WATER_BOTTLE_SMALL, ModItems.WATER_BOTTLE_MEDIUM, ModItems.WATER_BOTTLE_LARGE,
                ModItems.HONEY_BOTTLE_SMALL, ModItems.HONEY_BOTTLE_MEDIUM, ModItems.HONEY_BOTTLE_LARGE,
                ModItems.LAVA_BOTTLE_LARGE,
                ModItems.MILK_BOTTLE_SMALL, ModItems.MILK_BOTTLE_MEDIUM, ModItems.MILK_BOTTLE_LARGE);

        registerItemProperties();

        ClientCauldronCache.setDirtyListener((dimension, positions) -> {
            var mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.dimension().location().equals(dimension)) {
                for (BlockPos pos : positions) {
                    BlockState state = mc.level.getBlockState(pos);
                    mc.level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
                }
            }
        });
        ClientCauldronCache.setGameTimeSupplier(dimension -> {
            var mc = Minecraft.getInstance();
            return mc.level != null && mc.level.dimension().location().equals(dimension)
                    ? mc.level.getGameTime()
                    : -1L;
        });

        ClientDiscoveryCache.setNewDiscoveryListener(AspectDiscoveryToast::showAll);

        ClientTickEvent.CLIENT_POST.register(client -> {
            if (client.level == null) {
                return;
            }
            long now = client.level.getGameTime();
            if (now % 2L != 0L) {
                return;
            }
            ResourceLocation dim = client.level.dimension().location();
            List<BlockPos> active = ClientCauldronCache.getActiveTransitionPositions(dim, now);
            for (BlockPos pos : active) {
                BlockState state = client.level.getBlockState(pos);
                client.level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
            }
        });

        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> {
            ClientDiscoveryCache.clear();
            ClientCauldronCache.clear();
        });

        ClientTooltipEvent.ITEM.register((stack, lines, tooltipContext, tooltipFlag) -> {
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
                        var mobEffect = eff.getEffect().value();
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
                var mobEffect = entry.effect().value();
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

    private static void registerItemProperties() {
        ResourceLocation sipsUsedId = ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "sips_used");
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
            ItemPropertiesRegistry.register(item, id, (stack, level, entity, seed) ->
                    (float) (multi.getMaxSips() - multi.getSipsLeft(stack)) / multi.getMaxSips());
        } else if (item instanceof MultiUseFluidBottleItem fluid) {
            ItemPropertiesRegistry.register(item, id, (stack, level, entity, seed) ->
                    (float) (fluid.getMaxSips() - fluid.getSipsLeft(stack)) / fluid.getMaxSips());
        }
    }
}
