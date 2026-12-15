package nezerx.aspectalchemy.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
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

public enum AspectCauldronProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        IElementHelper helper = IElementHelper.get();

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

        // Active effects with inline tinted potion icon and Roman numerals
        if (data.contains("CauldronEffects", Tag.TAG_LIST)) {
            ListTag effects = data.getList("CauldronEffects", Tag.TAG_COMPOUND);
            if (!effects.isEmpty()) {
                tooltip.add(Component.translatable("jade.aspectalchemy.effects").withStyle(ChatFormatting.GOLD));
                for (int i = 0; i < effects.size(); i++) {
                    CompoundTag eff = effects.getCompound(i);
                    String descId = eff.getString("descId");
                    boolean beneficial = eff.getBoolean("beneficial");
                    int color = eff.getInt("color");
                    int amplifier = eff.getInt("amplifier");

                    ItemStack iconStack = PotionStackAdapter.createColoredIconStack(color);

                    MutableComponent line = Component.translatable(descId)
                            .withStyle(beneficial ? ChatFormatting.AQUA : ChatFormatting.RED);
                    if (amplifier > 0) {
                        line.append(Component.literal(" " + RomanNumerals.format(amplifier + 1))
                                .withStyle(ChatFormatting.GRAY));
                    }

                    tooltip.add(helper.item(iconStack, 0.55f));
                    tooltip.append(line);
                }
            }
        }
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof AspectCauldronBlockEntity be)) {
            return;
        }

        ListTag list = new ListTag();
        for (ItemStack stack : be.getInventory()) {
            if (!stack.isEmpty()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                CompoundTag tag = new CompoundTag();
                tag.putString("id", id.toString());
                tag.putInt("count", stack.getCount());
                list.add(tag);
            }
        }
        data.put("CauldronContents", list);

        if (be.hasLoadedDye()) {
            ItemStack dye = be.getLoadedDye();
            if (!dye.isEmpty()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(dye.getItem());
                CompoundTag tag = new CompoundTag();
                tag.putString("id", id.toString());
                tag.putInt("count", dye.getCount());
                tag.putInt("color", be.getWaterColor());
                data.put("JadeDye", tag);
            }
        }

        ListTag effectList = new ListTag();
        for (var effect : be.getActiveEffects()) {
            var mobEffect = effect.getEffect().value();
            CompoundTag eff = new CompoundTag();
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