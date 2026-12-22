package nezerx.aspectalchemy.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.alchemy.DyeMixer;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.util.RomanNumerals;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

import java.util.ArrayList;
import java.util.List;

public enum AspectCauldronProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!accessor.getBlockState().is(Blocks.WATER_CAULDRON)) {
            return;
        }

        IElementHelper helper = IElementHelper.get();
        CauldronVisualState visual = ClientCauldronCache.get(
                accessor.getLevel().dimension().location(),
                accessor.getPosition()
        );
        int heatMultiplier = CauldronManager.getHeatMultiplier(accessor.getLevel(), accessor.getPosition());
        boolean heatedBelow = heatMultiplier > 0;
        int fillLevel = accessor.getBlockState().getValue(LayeredCauldronBlock.LEVEL);

        // Compact animated tinted fluid bar replacing Jade's suppressed "Water 1B" / "[ Empty 1B ]" line
        boolean hasFluidBar = visual != null
                && (visual.hasBrewedEffects() || visual.hasLoadedDye() || visual.ingredientCount() > 0);
        if (hasFluidBar) {
            int barColor = visual.waterColor() & 0x00FFFFFF;
            int mB = Math.max(1, Math.min(3, fillLevel)) * 250;
            Component label;
            if (!visual.effects().isEmpty()) {
                List<MobEffectInstance> effInstances = new ArrayList<>(visual.effects().size());
                for (CauldronVisualState.EffectSummary sum : visual.effects()) {
                    MobEffect mobEffect = BuiltInRegistries.MOB_EFFECT.get(sum.effectId());
                    if (mobEffect != null) {
                        effInstances.add(new MobEffectInstance(mobEffect, 200, sum.amplifier()));
                    }
                }
                label = !effInstances.isEmpty()
                        ? AlchemyEngine.buildBrewResult(effInstances, null).buildBrewName(false)
                        : Component.translatable("block.minecraft.water");
            } else if (visual.hasLoadedDye()) {
                DyeColor dyeColor = DyeMixer.findNearestDyeColor(barColor);
                label = dyeColor == null
                        ? Component.translatable("jade.aspectalchemy.dyed_water_plain")
                        : Component.translatable(
                                "jade.aspectalchemy.dyed_water",
                                Component.translatable("color.minecraft." + dyeColor.getName())
                        );
            } else {
                label = Component.translatable("block.minecraft.water");
            }
            Component barText = Component.empty()
                    .append(Component.literal(label.getString()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" · " + mB + " mB").withStyle(ChatFormatting.GRAY));
            tooltip.add(JadeClientElements.potionFluidBar(
                    fillLevel / 3.0F,
                    barText,
                    barColor,
                    accessor.getLevel(),
                    accessor.getPosition()
            ));
        }

        // Compact boiling/heating status indicator with countdown timer when actively brewing
        boolean needsFull = heatedBelow
                && visual != null
                && visual.ingredientCount() > 0
                && !visual.hasBrewedEffects()
                && !visual.hasLoadedDye()
                && fillLevel < 3;
        if ((visual != null && visual.boiling()) || heatedBelow) {
            int remainingSeconds = visual != null ? visual.getRemainingBoilSeconds(heatMultiplier) : 0;
            if (remainingSeconds > 0 && !needsFull && heatedBelow) {
                tooltip.add(Component.translatable("jade.aspectalchemy.boiling_timer", remainingSeconds)
                        .withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(Component.translatable("jade.aspectalchemy.boiling").withStyle(ChatFormatting.GOLD));
            }
        }
        if (needsFull) {
            tooltip.add(Component.translatable("jade.aspectalchemy.needs_full_cauldron").withStyle(ChatFormatting.YELLOW));
        }

        if (visual == null) {
            return;
        }

        // Loaded ingredients + active effects in one compact horizontal row
        List<IElement> ingredientIcons = new ArrayList<>(visual.ingredients().size());
        for (ResourceLocation id : visual.ingredients()) {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item != Items.AIR) {
                ingredientIcons.add(helper.item(new ItemStack(item)));
            }
        }

        List<CauldronVisualState.EffectSummary> effects = visual.effects();
        if (!ingredientIcons.isEmpty() || !effects.isEmpty()) {
            boolean started = false;
            if (!ingredientIcons.isEmpty()) {
                tooltip.add(ingredientIcons);
                started = true;
            }
            if (!effects.isEmpty()) {
                if (started) {
                    tooltip.append(helper.spacer(3, 0));
                    tooltip.append(Component.literal("|").withStyle(ChatFormatting.DARK_GRAY));
                    tooltip.append(helper.spacer(3, 0));
                } else {
                    tooltip.add(helper.spacer(0, 0));
                }
                for (int i = 0; i < effects.size(); i++) {
                    CauldronVisualState.EffectSummary eff = effects.get(i);
                    MobEffect mobEffect = BuiltInRegistries.MOB_EFFECT.get(eff.effectId());
                    if (mobEffect != null) {
                        tooltip.append(JadeClientElements.mobEffect(mobEffect, 10));
                        if (eff.amplifier() > 0) {
                            tooltip.append(helper.spacer(1, 0));
                            tooltip.append(Component.literal(RomanNumerals.format(eff.amplifier() + 1))
                                    .withStyle(mobEffect.isBeneficial() ? ChatFormatting.AQUA : ChatFormatting.RED));
                        }
                    } else {
                        tooltip.append(helper.item(PotionStackAdapter.createColoredIconStack(visual.waterColor()), 0.6f));
                    }
                    if (i + 1 < effects.size()) {
                        tooltip.append(helper.spacer(4, 0));
                    }
                }
            }
        }

        // Loaded dye line skipped when fluid bar already shows dye name & color
        if (!hasFluidBar && visual.hasLoadedDye() && visual.loadedDyeId() != null) {
            Item dye = BuiltInRegistries.ITEM.get(visual.loadedDyeId());
            if (dye != Items.AIR) {
                ItemStack dyeStack = new ItemStack(dye);
                int color = visual.waterColor() & 0x00FFFFFF;
                tooltip.add(helper.text(Component.translatable("jade.aspectalchemy.dye").withStyle(ChatFormatting.GRAY)));
                tooltip.append(helper.item(dyeStack, 0.75f));
                tooltip.append(Component.literal("■ ").withStyle(s -> s.withColor(color)));
                tooltip.append(dyeStack.getHoverName());
            }
        }
    }

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation("aspectalchemy", "cauldron");
    }
}
