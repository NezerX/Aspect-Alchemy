package nezerx.aspectalchemy.client;

import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.event.events.client.ClientTooltipEvent;
import dev.architectury.registry.client.rendering.ColorHandlerRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
import nezerx.aspectalchemy.block.entity.SpilledPotionBlockEntity;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.init.ModBlocks;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.util.RomanNumerals;

import java.util.List;

public final class AspectAlchemyClient {
    private AspectAlchemyClient() {}

    public static void init() {
        BlockTintSource defaultWaterTint = BlockTintSources.water();
        ColorHandlerRegistry.registerBlockColors(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return defaultWaterTint.color(state);
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter world, BlockPos pos) {
                var mc = Minecraft.getInstance();
                int baseColor = defaultWaterTint.colorInWorld(state, world, pos);
                if (mc.level != null && pos != null) {
                    Identifier dim = mc.level.dimension().identifier();
                    CauldronVisualState visual = ClientCauldronCache.get(dim, pos);
                    if (visual != null && visual.hasCustomColor()) {
                        int fallback = (baseColor & 0x00FFFFFF) != 0 ? (baseColor & 0x00FFFFFF) : AlchemyConstants.DEFAULT_WATER_COLOR;
                        if (visual.hasLoadedDye()) {
                            return 0xFF000000 | (ClientCauldronCache.resolveDyeColor(dim, pos, visual.waterColor(), fallback, mc.level.getGameTime()) & 0x00FFFFFF);
                        }
                        return 0xFF000000 | (visual.resolveWaterColor(fallback) & 0x00FFFFFF);
                    }
                }
                return baseColor;
            }
        }, Blocks.WATER_CAULDRON);

        ColorHandlerRegistry.registerBlockColors(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return 0xFF000000 | (AlchemyConstants.DEFAULT_WATER_COLOR & 0x00FFFFFF);
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter world, BlockPos pos) {
                if (world != null && pos != null) {
                    var be = world.getBlockEntity(pos);
                    if (be instanceof SpilledPotionBlockEntity spill) {
                        return 0xFF000000 | (spill.getColor() & 0x00FFFFFF);
                    }
                }
                return 0xFF000000 | (AlchemyConstants.DEFAULT_WATER_COLOR & 0x00FFFFFF);
            }
        }, ModBlocks.SPILLED_POTION);

        ColorHandlerRegistry.registerBlockColors(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return 0xFF000000 | (AlchemyConstants.DEFAULT_WATER_COLOR & 0x00FFFFFF);
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter world, BlockPos pos) {
                if (world != null && pos != null) {
                    var be = world.getBlockEntity(pos);
                    if (be instanceof AspectCauldronBlockEntity cauldron) {
                        return 0xFF000000 | (cauldron.getWaterColor() & 0x00FFFFFF);
                    }
                }
                return 0xFF000000 | (AlchemyConstants.DEFAULT_WATER_COLOR & 0x00FFFFFF);
            }
        }, ModBlocks.ASPECT_CAULDRON);

        ClientCauldronCache.setGameTimeSupplier(dimension -> {
            var mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.dimension().identifier().equals(dimension)) {
                return mc.level.getGameTime();
            }
            return -1L;
        });

        ClientCauldronCache.setDirtyListener((dimension, positions) -> {
            var mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.dimension().identifier().equals(dimension)) {
                for (BlockPos pos : positions) {
                    BlockState state = mc.level.getBlockState(pos);
                    mc.level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
                }
            }
        });

        ClientTickEvent.CLIENT_LEVEL_POST.register(level ->
                ClientCauldronCache.tickDyeTransitions(level.dimension().identifier(), level.getGameTime()));

        ClientDiscoveryCache.setNewDiscoveryListener(AspectDiscoveryToast::showAll);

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
}
