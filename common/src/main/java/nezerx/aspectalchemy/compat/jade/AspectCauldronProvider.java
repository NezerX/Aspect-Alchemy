package nezerx.aspectalchemy.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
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
        boolean heatedBelow = CauldronManager.hasHeatSourceBelow(accessor.getLevel(), accessor.getPosition());

        // Compact boiling/heating status indicator
        if ((visual != null && visual.boiling()) || heatedBelow) {
            tooltip.add(Component.translatable("jade.aspectalchemy.boiling").withStyle(ChatFormatting.GOLD));
        }
        if (heatedBelow
                && visual != null
                && visual.ingredientCount() > 0
                && !visual.hasBrewedEffects()
                && !visual.hasLoadedDye()
                && accessor.getBlockState().getValue(LayeredCauldronBlock.LEVEL) < 3) {
            tooltip.add(Component.translatable("jade.aspectalchemy.needs_full_cauldron").withStyle(ChatFormatting.YELLOW));
        }

        if (visual == null) {
            return;
        }

        // Loaded ingredients as a compact horizontal icon row
        if (!visual.ingredients().isEmpty()) {
            List<IElement> icons = new ArrayList<>(visual.ingredients().size());
            for (ResourceLocation id : visual.ingredients()) {
                Item item = BuiltInRegistries.ITEM.get(id);
                if (item != Items.AIR) {
                    icons.add(helper.item(new ItemStack(item)));
                }
            }
            if (!icons.isEmpty()) {
                tooltip.add(icons);
            }
        }

        // Loaded dye with inline icon and blended hex tint indicator
        if (visual.hasLoadedDye() && visual.loadedDyeId() != null) {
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

        // Active effects in one compact horizontal row of MobEffect icons + Roman numerals
        List<CauldronVisualState.EffectSummary> effects = visual.effects();
        if (!effects.isEmpty()) {
            tooltip.add(Component.translatable("jade.aspectalchemy.effects").withStyle(ChatFormatting.GOLD));
            tooltip.append(helper.spacer(4, 0));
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

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation("aspectalchemy", "cauldron");
    }
}
