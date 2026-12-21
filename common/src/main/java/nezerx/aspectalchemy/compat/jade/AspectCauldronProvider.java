package nezerx.aspectalchemy.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.util.RomanNumerals;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public enum AspectCauldronProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        IElementHelper helper = IElementHelper.get();

        // Compact tinted fluid bar replacing Jade's suppressed "Water 1B" line on active cauldrons
        boolean hasFluidBar = data.contains("FluidBarColor", Tag.TAG_INT) && data.contains("FluidBarLevel", Tag.TAG_INT);
        if (hasFluidBar) {
            int barColor = data.getInt("FluidBarColor") & 0x00FFFFFF;
            int barLevel = Math.clamp(data.getInt("FluidBarLevel"), 1, 3);
            int mB = barLevel * 250;
            Component label;
            if (data.contains("FluidBarNameJson", Tag.TAG_STRING)) {
                Component parsed = Component.Serializer.fromJson(
                        data.getString("FluidBarNameJson"),
                        accessor.getLevel().registryAccess()
                );
                label = parsed != null ? Component.literal(parsed.getString()) : Component.translatable("block.minecraft.water");
            } else {
                label = Component.translatable("block.minecraft.water");
            }
            Component barText = Component.empty()
                    .append(label.copy().withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" · " + mB + " mB").withStyle(ChatFormatting.GRAY));
            tooltip.add(JadeClientElements.potionFluidBar(
                    barLevel / 3.0F,
                    barText,
                    barColor,
                    accessor.getLevel(),
                    accessor.getPosition()
            ));
        }

        // Compact boiling/heating status indicator with countdown timer when actively brewing
        if (data.getBoolean("CauldronBoiling")) {
            int remainingSeconds = data.contains("RemainingBoilSeconds", Tag.TAG_INT)
                    ? data.getInt("RemainingBoilSeconds")
                    : 0;
            if (remainingSeconds > 0 && !data.getBoolean("NeedsFullCauldron")) {
                tooltip.add(Component.translatable("jade.aspectalchemy.boiling_timer", remainingSeconds)
                        .withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(Component.translatable("jade.aspectalchemy.boiling").withStyle(ChatFormatting.GOLD));
            }
        }
        if (data.getBoolean("NeedsFullCauldron")) {
            tooltip.add(Component.translatable("jade.aspectalchemy.needs_full_cauldron").withStyle(ChatFormatting.YELLOW));
        }

        // Loaded dye with inline icon and blended hex tint indicator (skip when fluid bar already shows dye)
        if (!hasFluidBar && data.contains("JadeDye", Tag.TAG_COMPOUND)) {
            CompoundTag dyeTag = data.getCompound("JadeDye");
            ResourceLocation id = ResourceLocation.tryParse(dyeTag.getString("id"));
            int count = dyeTag.getInt("count");
            if (id != null) {
                Item dye = BuiltInRegistries.ITEM.get(id);
                if (dye != Items.AIR) {
                    ItemStack dyeStack = new ItemStack(dye, count);
                    tooltip.add(helper.text(Component.translatable("jade.aspectalchemy.dye").withStyle(ChatFormatting.GRAY)));
                    tooltip.append(helper.item(dyeStack, 0.75f));
                    if (dyeTag.contains("color", Tag.TAG_INT)) {
                        int color = dyeTag.getInt("color") & 0x00FFFFFF;
                        tooltip.append(Component.literal("■ ").withStyle(s -> s.withColor(color)));
                        tooltip.append(dyeStack.getHoverName());
                    } else {
                        tooltip.append(dyeStack.getHoverName());
                    }
                }
            }
        }

        // Single compact horizontal row: ingredients | effects (no "Effects:" label)
        List<IElement> ingredientIcons = new ArrayList<>();
        if (data.contains("CauldronContents", Tag.TAG_LIST)) {
            ListTag items = data.getList("CauldronContents", Tag.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                CompoundTag itemTag = items.getCompound(i);
                ResourceLocation id = ResourceLocation.tryParse(itemTag.getString("id"));
                int count = itemTag.getInt("count");
                if (id != null) {
                    Item item = BuiltInRegistries.ITEM.get(id);
                    if (item != Items.AIR) {
                        ingredientIcons.add(helper.item(new ItemStack(item, count)));
                    }
                }
            }
        }

        ListTag effects = data.contains("CauldronEffects", Tag.TAG_LIST)
                ? data.getList("CauldronEffects", Tag.TAG_COMPOUND)
                : new ListTag();

        if (!ingredientIcons.isEmpty() || !effects.isEmpty()) {
            boolean rowStarted = false;
            if (!ingredientIcons.isEmpty()) {
                tooltip.add(ingredientIcons);
                rowStarted = true;
            }
            if (!effects.isEmpty()) {
                if (rowStarted) {
                    tooltip.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY));
                }
                for (int i = 0; i < effects.size(); i++) {
                    CompoundTag eff = effects.getCompound(i);
                    ResourceLocation effectId = ResourceLocation.tryParse(eff.getString("id"));
                    boolean beneficial = eff.getBoolean("beneficial");
                    int color = eff.getInt("color");
                    int amplifier = eff.getInt("amplifier");

                    Optional<Holder.Reference<MobEffect>> holder = effectId != null
                            ? BuiltInRegistries.MOB_EFFECT.getHolder(effectId)
                            : Optional.empty();
                    IElement iconElement = holder.isPresent()
                            ? JadeClientElements.mobEffect(holder.get(), 10)
                            : helper.item(PotionStackAdapter.createColoredIconStack(color), 0.6f);

                    if (!rowStarted) {
                        tooltip.add(iconElement);
                        rowStarted = true;
                    } else {
                        tooltip.append(iconElement);
                    }

                    if (amplifier > 0) {
                        tooltip.append(helper.spacer(1, 0));
                        tooltip.append(Component.literal(RomanNumerals.format(amplifier + 1))
                                .withStyle(beneficial ? ChatFormatting.AQUA : ChatFormatting.RED));
                    }
                    if (i + 1 < effects.size()) {
                        tooltip.append(helper.spacer(4, 0));
                    }
                }
            }
        }
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!accessor.getBlockState().is(Blocks.WATER_CAULDRON)) {
            return;
        }
        if (!(accessor.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        CauldronState cauldron = CauldronWorldSavedData.get(serverLevel).getValid(serverLevel, accessor.getPosition());
        int heatMultiplier = CauldronManager.getHeatMultiplier(serverLevel, accessor.getPosition());
        boolean heatedBelow = heatMultiplier > 0;
        if (cauldron == null) {
            if (heatedBelow) {
                data.putBoolean("CauldronBoiling", true);
            }
            return;
        }

        int fillLevel = accessor.getBlockState().getValue(LayeredCauldronBlock.LEVEL);
        boolean hasEffects = !cauldron.getActiveEffects().isEmpty();
        boolean hasDye = cauldron.hasLoadedDye();
        if (hasEffects || hasDye || cauldron.getIngredientCount() > 0 || cauldron.hasCustomWaterColor()) {
            data.putInt("FluidBarColor", cauldron.getWaterColor() & 0x00FFFFFF);
            data.putInt("FluidBarLevel", fillLevel);
            Component fluidName;
            if (hasEffects) {
                fluidName = cauldron.getBrewResult().buildBrewName(false);
            } else if (hasDye) {
                DyeColor dyeColor = cauldron.getLoadedDyeColor();
                fluidName = dyeColor == null
                        ? Component.translatable("jade.aspectalchemy.dyed_water_plain")
                        : Component.translatable(
                                "jade.aspectalchemy.dyed_water",
                                Component.translatable("color.minecraft." + dyeColor.getName())
                        );
            } else {
                fluidName = Component.translatable("block.minecraft.water");
            }
            data.putString(
                    "FluidBarNameJson",
                    Component.Serializer.toJson(fluidName, serverLevel.registryAccess())
            );
        }

        if (cauldron.isBoiling() || heatedBelow) {
            data.putBoolean("CauldronBoiling", true);
        }
        boolean activelyBrewing = heatedBelow
                && cauldron.getIngredientCount() > 0
                && !cauldron.isBrewCompleted()
                && !cauldron.hasPumpedPotion()
                && !cauldron.hasLoadedDye();
        if (activelyBrewing && fillLevel < 3) {
            data.putBoolean("NeedsFullCauldron", true);
        } else if (activelyBrewing) {
            int remainingTicks = Math.max(0, AlchemyConstants.boilTicks() - cauldron.getHeatTicks());
            double effectiveTicksPerSecond = 20.0 * Math.max(1, heatMultiplier);
            data.putInt("RemainingBoilSeconds", Math.max(1, (int) Math.ceil(remainingTicks / effectiveTicksPerSecond)));
        }

        ListTag list = new ListTag();
        for (ItemStack stack : cauldron.getInventory()) {
            if (!stack.isEmpty()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                CompoundTag tag = new CompoundTag();
                tag.putString("id", id.toString());
                tag.putInt("count", stack.getCount());
                list.add(tag);
            }
        }
        data.put("CauldronContents", list);

        if (cauldron.hasLoadedDye()) {
            ItemStack dye = cauldron.getLoadedDyeStack();
            if (!dye.isEmpty()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(dye.getItem());
                CompoundTag tag = new CompoundTag();
                tag.putString("id", id.toString());
                tag.putInt("count", dye.getCount());
                tag.putInt("color", cauldron.getWaterColor());
                data.put("JadeDye", tag);
            }
        }

        ListTag effectList = new ListTag();
        for (var effect : cauldron.getActiveEffects()) {
            var mobEffect = effect.getEffect().value();
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(mobEffect);
            CompoundTag eff = new CompoundTag();
            if (effectId != null) {
                eff.putString("id", effectId.toString());
            }
            eff.putString("descId", mobEffect.getDescriptionId());
            eff.putBoolean("beneficial", mobEffect.isBeneficial());
            eff.putInt("color", mobEffect.getColor());
            eff.putInt("amplifier", effect.getAmplifier());
            eff.putInt("duration", effect.getDuration());
            effectList.add(eff);
        }
        data.put("CauldronEffects", effectList);
    }

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath("aspectalchemy", "cauldron");
    }
}