package nezerx.aspectalchemy.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.event.events.client.ClientTooltipEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import dev.architectury.registry.client.rendering.BlockEntityRendererRegistry;
import dev.architectury.registry.client.rendering.ColorHandlerRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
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
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.init.ModBlockEntities;
import nezerx.aspectalchemy.init.ModBlocks;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.mixin.KeyMappingAccessor;
import nezerx.aspectalchemy.network.PlaceBottlePayload;
import nezerx.aspectalchemy.util.RomanNumerals;

import java.util.List;

public final class AspectAlchemyClient {
    public static final KeyMapping.Category KEY_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "aspectalchemy"));
    public static final Identifier GUIDE_SPREAD_CACHE_RELOAD_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide_spread_cache");
    public static final KeyMapping PLACE_BOTTLE_KEY = new KeyMapping(
            "key.aspectalchemy.place_bottle",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_LALT,
            KEY_CATEGORY
    );

    private static long clientBottleCooldownUntilTick = 0L;

    private AspectAlchemyClient() {}

    /**
     * Registers client-side registries that must run during early client initialization
     * (Fabric {@code ClientModInitializer}; on NeoForge these are registered directly on
     * {@code RegisterEvent}, {@code RegisterKeyMappingsEvent}, and {@code AddClientReloadListenersEvent}
     * before {@code FMLClientSetupEvent} fires).
     */
    public static void registerClientRegistries() {
        KeyMappingRegistry.register(PLACE_BOTTLE_KEY);
        BlockEntityRendererRegistry.register(ModBlockEntities.PLACED_BOTTLES.get(), PlacedBottlesBlockEntityRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.SPILLED_POTION.get(), SpilledPotionBlockEntityRenderer::new);
        ReloadListenerRegistry.register(
                PackType.CLIENT_RESOURCES,
                (ResourceManagerReloadListener) resourceManager ->
                        Minecraft.getInstance().execute(ClientGuideState::clearBakedSpreads),
                GUIDE_SPREAD_CACHE_RELOAD_ID
        );
    }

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

        ClientTickEvent.CLIENT_POST.register(client -> {
            if (client.level == null || client.player == null) {
                return;
            }
            ClientGuideState.tick(client);
            if (client.level.getGameTime() % 10L == 0L) {
                spawnHeldOilParticles(client.player, client.player.getMainHandItem(), 1.0);
                spawnHeldOilParticles(client.player, client.player.getOffhandItem(), -1.0);
            }
        });

        ClientDiscoveryCache.setNewDiscoveryListener(AspectDiscoveryToast::showAll);

        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> {
            ClientDiscoveryCache.clear();
            ClientCauldronCache.clear();
            ClientEnchantmentPreviewCache.clear();
            ClientGuideState.clear();
            CatalogHoverState.clearAll();
            AlchemyEngine.resetOpposingPairsToDefault();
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

    public static boolean isPlaceBottleKeyDown() {
        if (PLACE_BOTTLE_KEY.isUnbound()) {
            return false;
        }
        InputConstants.Key key = ((KeyMappingAccessor) PLACE_BOTTLE_KEY).aspectalchemy$getKey();
        if (key.getType() == InputConstants.Type.KEYBOARD) {
            return InputConstants.isKeyDown(key.getValue());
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
        if (player == null || !player.level().isClientSide() || player.isSpectator() || hitResult == null) {
            return false;
        }
        boolean targetingPlaced = player.level().getBlockState(pos).is(ModBlocks.PLACED_BOTTLES.get());
        long now = player.level().getGameTime();

        if (!isPlaceBottleKeyDown()) {
            if (targetingPlaced && now < clientBottleCooldownUntilTick) {
                return true;
            }
            if (targetingPlaced && hand == InteractionHand.MAIN_HAND) {
                clientBottleCooldownUntilTick = now + PlacedBottleLayout.INTERACTION_COOLDOWN_TICKS;
            }
            return false;
        }

        if (!PlacedBottlesBlock.isPlaceableBottle(player.getItemInHand(hand))) {
            return targetingPlaced;
        }
        if (now < clientBottleCooldownUntilTick) {
            return true;
        }
        if (hand != InteractionHand.MAIN_HAND && PlacedBottlesBlock.isPlaceableBottle(player.getMainHandItem())) {
            return true;
        }
        float lx = (float) (hitResult.getLocation().x - pos.getX());
        float lz = (float) (hitResult.getLocation().z - pos.getZ());
        lx = Float.isFinite(lx) ? Math.clamp(lx, 0.0f, 1.0f) : 0.5f;
        lz = Float.isFinite(lz) ? Math.clamp(lz, 0.0f, 1.0f) : 0.5f;
        clientBottleCooldownUntilTick = now + PlacedBottleLayout.INTERACTION_COOLDOWN_TICKS;
        NetworkManager.sendToServer(new PlaceBottlePayload(pos, face, hand, lx, lz));
        player.swing(hand, SwingAnimation.DEFAULT, false);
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
