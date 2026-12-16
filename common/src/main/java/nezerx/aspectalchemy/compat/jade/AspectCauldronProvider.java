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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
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

        // Compact boiling/heating status indicator
        if (data.getBoolean("CauldronBoiling")) {
            tooltip.add(Component.translatable("jade.aspectalchemy.boiling").withStyle(ChatFormatting.GOLD));
        }
        if (data.getBoolean("NeedsFullCauldron")) {
            tooltip.add(Component.translatable("jade.aspectalchemy.needs_full_cauldron").withStyle(ChatFormatting.YELLOW));
        }

        // Loaded ingredients as a compact horizontal icon row
        if (data.contains("CauldronContents", Tag.TAG_LIST)) {
            ListTag items = data.getList("CauldronContents", Tag.TAG_COMPOUND);
            List<IElement> icons = new ArrayList<>(items.size());
            for (int i = 0; i < items.size(); i++) {
                CompoundTag itemTag = items.getCompound(i);
                ResourceLocation id = ResourceLocation.tryParse(itemTag.getString("id"));
                int count = itemTag.getInt("count");
                if (id != null) {
                    Item item = BuiltInRegistries.ITEM.get(id);
                    if (item != Items.AIR) {
                        icons.add(helper.item(new ItemStack(item, count)));
                    }
                }
            }
            if (!icons.isEmpty()) {
                tooltip.add(icons);
            }
        }

        // Loaded dye with inline icon and blended hex tint indicator
        if (data.contains("JadeDye", Tag.TAG_COMPOUND)) {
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

        // Active effects in one compact horizontal row of MobEffect icons + Roman numerals
        if (data.contains("CauldronEffects", Tag.TAG_LIST)) {
            ListTag effects = data.getList("CauldronEffects", Tag.TAG_COMPOUND);
            if (!effects.isEmpty()) {
                tooltip.add(Component.translatable("jade.aspectalchemy.effects").withStyle(ChatFormatting.GOLD));
                tooltip.append(helper.spacer(4, 0));
                for (int i = 0; i < effects.size(); i++) {
                    CompoundTag eff = effects.getCompound(i);
                    ResourceLocation effectId = ResourceLocation.tryParse(eff.getString("id"));
                    boolean beneficial = eff.getBoolean("beneficial");
                    int color = eff.getInt("color");
                    int amplifier = eff.getInt("amplifier");

                    Optional<Holder.Reference<MobEffect>> holder = effectId != null
                            ? BuiltInRegistries.MOB_EFFECT.getHolder(effectId)
                            : Optional.empty();
                    if (holder.isPresent()) {
                        tooltip.append(JadeClientElements.mobEffect(holder.get(), 10));
                    } else {
                        tooltip.append(helper.item(PotionStackAdapter.createColoredIconStack(color), 0.6f));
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
        boolean heatedBelow = CauldronManager.hasHeatSourceBelow(serverLevel, accessor.getPosition());
        if (cauldron == null) {
            if (heatedBelow) {
                data.putBoolean("CauldronBoiling", true);
            }
            return;
        }

        if (cauldron.isBoiling() || heatedBelow) {
            data.putBoolean("CauldronBoiling", true);
        }
        if (heatedBelow
                && cauldron.getIngredientCount() > 0
                && !cauldron.isBrewCompleted()
                && !cauldron.hasPumpedPotion()
                && !cauldron.hasLoadedDye()
                && accessor.getBlockState().getValue(LayeredCauldronBlock.LEVEL) < 3) {
            data.putBoolean("NeedsFullCauldron", true);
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