package nezerx.aspectalchemy.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.event.events.client.ClientTooltipEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import dev.architectury.registry.client.rendering.BlockEntityRendererRegistry;
import dev.architectury.registry.client.rendering.ColorHandlerRegistry;
import dev.architectury.registry.client.rendering.RenderTypeRegistry;
import dev.architectury.registry.item.ItemPropertiesRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.alchemy.CoatedOilData;
import nezerx.aspectalchemy.block.PlacedBottleLayout;
import nezerx.aspectalchemy.block.PlacedBottlesBlock;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
import nezerx.aspectalchemy.client.render.PlacedBottlesBlockEntityRenderer;
import nezerx.aspectalchemy.client.render.SpilledPotionBlockEntityRenderer;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.init.ModBlockEntities;
import nezerx.aspectalchemy.init.ModBlocks;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.mixin.KeyMappingAccessor;
import nezerx.aspectalchemy.network.PlaceBottlePayload;
import nezerx.aspectalchemy.util.RomanNumerals;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class AspectAlchemyClient {
    public static final KeyMapping PLACE_BOTTLE_KEY = new KeyMapping(
            "key.aspectalchemy.place_bottle",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT,
            "key.categories.aspectalchemy"
    );

    private static long clientBottleCooldownUntilTick = 0L;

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
        KeyMappingRegistry.register(PLACE_BOTTLE_KEY);
        BlockEntityRendererRegistry.register(ModBlockEntities.PLACED_BOTTLES.get(), PlacedBottlesBlockEntityRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.SPILLED_POTION.get(), SpilledPotionBlockEntityRenderer::new);
        RenderTypeRegistry.register(RenderType.translucent(), ModBlocks.ASPECT_CAULDRON.get());
        RenderTypeRegistry.register(RenderType.translucent(), ModBlocks.PLACED_BOTTLES.get());
        if ((Platform.isFabric() || !Platform.isModLoaded("amendments"))
                && (AlchemyConfig.get().overrideAmendments || !Platform.isModLoaded("amendments"))) {
            RenderTypeRegistry.register(RenderType.translucent(), Blocks.WATER_CAULDRON);
        }

        ColorHandlerRegistry.registerBlockColors(WATER_CAULDRON_COLOR, Blocks.WATER_CAULDRON);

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
                if (fluidBottle.getFluidKind() == MultiUseFluidBottleItem.FluidKind.LAVA) {
                    return -1; // lava_overlay.png carries its own fiery vanilla-sampled palette
                }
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

        ReloadListenerRegistry.register(
                PackType.CLIENT_RESOURCES,
                (ResourceManagerReloadListener) manager ->
                        Minecraft.getInstance().execute(ClientGuideState::clearBakedSpreads),
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide_spread_bakery")
        );

        ClientTickEvent.CLIENT_POST.register(client -> {
            if (client.level == null) {
                return;
            }
            ClientGuideState.tick(client);
            long now = client.level.getGameTime();
            // Subtle blade particles on held battle-oiled weapons (~every 10 ticks)
            if (client.player != null && now % 10L == 0L) {
                spawnHeldOilParticles(client.player, client.player.getMainHandItem(), 1.0);
                spawnHeldOilParticles(client.player, client.player.getOffhandItem(), -1.0);
            }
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
            ClientEnchantmentPreviewCache.clear();
            ClientGuideState.clear();
            CatalogHoverState.clearAll();
            AlchemyEngine.resetOpposingPairsToDefault();
            clientBottleCooldownUntilTick = 0L;
        });

        ClientTooltipEvent.ITEM.register((stack, lines, tooltipContext, tooltipFlag) -> {
            if (stack.is(Items.BREWING_STAND)) {
                lines.add(Component.translatable("tooltip.aspectalchemy.brewing_stand_alias")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }

            CoatedOilData oil = BattleOilHelper.getOil(stack);
            if (oil != null) {
                lines.add(Component.empty());
                lines.add(Component.translatable("tooltip.aspectalchemy.coated_oil", oil.charges(), oil.maxCharges())
                        .withStyle(ChatFormatting.GOLD));
                for (MobEffectInstance eff : oil.effects()) {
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
            ItemPropertiesRegistry.register(item, id, (stack, level, entity, seed) -> {
                int max = Math.max(1, multi.getMaxSips(stack));
                return (float) (max - multi.getSipsLeft(stack)) / max;
            });
        } else if (item instanceof MultiUseFluidBottleItem fluid) {
            ItemPropertiesRegistry.register(item, id, (stack, level, entity, seed) -> {
                int max = Math.max(1, fluid.getMaxSips(stack));
                return (float) (max - fluid.getSipsLeft(stack)) / max;
            });
        }
    }

    public static boolean isPlaceBottleKeyDown() {
        if (PLACE_BOTTLE_KEY.isUnbound()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        InputConstants.Key key = ((KeyMappingAccessor) PLACE_BOTTLE_KEY).aspectalchemy$getKey();
        if (key.getType() == InputConstants.Type.KEYSYM && mc.getWindow() != null) {
            // Query live GLFW state so Left Alt never stays latched after Alt+Tab
            return InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue());
        }
        return PLACE_BOTTLE_KEY.isDown();
    }

    public static boolean tryInterceptBottlePlacement(
            Player player,
            InteractionHand hand,
            BlockPos pos,
            Direction face,
            BlockHitResult hitResult
    ) {
        if (!player.level().isClientSide || player.isSpectator()) {
            return false;
        }
        long now = player.level().getGameTime();
        boolean targetingPlaced = player.level().getBlockState(pos).is(ModBlocks.PLACED_BOTTLES.get());
        boolean altDown = isPlaceBottleKeyDown();

        if (!altDown) {
            // Plain RMB on placed_bottles: never chain while cooling down, and never let OFF_HAND re-fire
            if (targetingPlaced && now < clientBottleCooldownUntilTick) {
                return true;
            }
            if (targetingPlaced && hand == InteractionHand.MAIN_HAND) {
                clientBottleCooldownUntilTick = now + PlacedBottleLayout.INTERACTION_COOLDOWN_TICKS;
            }
            return false;
        }

        if (!PlacedBottlesBlock.isPlaceableBottle(player.getItemInHand(hand))) {
            // While holding placeBottleKey on a placed_bottles block, never fall through to pickup
            return targetingPlaced;
        }
        if (now < clientBottleCooldownUntilTick) {
            return true;
        }
        // Only place with one hand per click (prevent MAIN_HAND pickup + OFF_HAND place)
        if (hand != InteractionHand.MAIN_HAND && PlacedBottlesBlock.isPlaceableBottle(player.getMainHandItem())) {
            return true;
        }
        float lx = 0.5f;
        float lz = 0.5f;
        if (hitResult != null) {
            lx = Math.clamp((float) (hitResult.getLocation().x - pos.getX()), 0.0f, 1.0f);
            lz = Math.clamp((float) (hitResult.getLocation().z - pos.getZ()), 0.0f, 1.0f);
        }
        clientBottleCooldownUntilTick = now + PlacedBottleLayout.INTERACTION_COOLDOWN_TICKS;
        NetworkManager.sendToServer(new PlaceBottlePayload(pos, face, hand, lx, lz));
        player.swing(hand);
        return true;
    }

    private static void spawnHeldOilParticles(Player player, ItemStack stack, double sideSign) {
        CoatedOilData oil = BattleOilHelper.getOil(stack);
        if (oil == null || player.level() == null) {
            return;
        }
        var random = player.getRandom();
        if (random.nextFloat() > 0.65F) {
            return;
        }
        double yawRad = Math.toRadians(player.yBodyRot);
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        double rightX = Math.cos(yawRad) * sideSign;
        double rightZ = Math.sin(yawRad) * sideSign;
        double px = player.getX() + forwardX * 0.55 + rightX * 0.42 + (random.nextDouble() - 0.5) * 0.18;
        double py = player.getY() + player.getBbHeight() * 0.62 + (random.nextDouble() - 0.5) * 0.25;
        double pz = player.getZ() + forwardZ * 0.55 + rightZ * 0.42 + (random.nextDouble() - 0.5) * 0.18;
        ColorParticleOption particle = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | oil.color());
        player.level().addParticle(particle, px, py, pz, 0.0, 0.015, 0.0);
    }
}
