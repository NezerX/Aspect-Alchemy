package nezerx.aspectalchemy.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.util.RomanNumerals;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.JadeUI;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public enum AspectCauldronProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();

        // Compact boiling/heating status indicator
        if (data.getBooleanOr("CauldronBoiling", false)) {
            tooltip.add(Component.translatable("jade.aspectalchemy.boiling").withStyle(ChatFormatting.GOLD));
        }
        if (data.getBooleanOr("NeedsFullCauldron", false)) {
            tooltip.add(Component.translatable("jade.aspectalchemy.needs_full_cauldron").withStyle(ChatFormatting.YELLOW));
        }

        // Loaded ingredients as a compact horizontal icon row
        if (data.contains("CauldronContents")) {
            ListTag items = data.getListOrEmpty("CauldronContents");
            List<Element> icons = new ArrayList<>(items.size());
            for (int i = 0; i < items.size(); i++) {
                CompoundTag itemTag = items.getCompoundOrEmpty(i);
                Identifier id = Identifier.tryParse(itemTag.getStringOr("id", ""));
                int count = itemTag.getIntOr("count", 1);
                if (id != null) {
                    Item item = BuiltInRegistries.ITEM.getValue(id);
                    if (item != Items.AIR) {
                        icons.add(JadeUI.item(new ItemStack(item, count)));
                    }
                }
            }
            if (!icons.isEmpty()) {
                tooltip.add(icons);
            }
        }

        // Loaded dye with inline icon and blended hex tint indicator
        if (data.contains("JadeDye")) {
            CompoundTag dyeTag = data.getCompoundOrEmpty("JadeDye");
            Identifier id = Identifier.tryParse(dyeTag.getStringOr("id", ""));
            int count = dyeTag.getIntOr("count", 1);
            if (id != null) {
                Item dye = BuiltInRegistries.ITEM.getValue(id);
                if (dye != Items.AIR) {
                    ItemStack dyeStack = new ItemStack(dye, count);
                    tooltip.add(JadeUI.text(Component.translatable("jade.aspectalchemy.dye").withStyle(ChatFormatting.GRAY)));
                    tooltip.append(JadeUI.item(dyeStack, 0.75f));
                    if (dyeTag.contains("color")) {
                        int color = dyeTag.getIntOr("color", 0) & 0x00FFFFFF;
                        tooltip.append(Component.literal("■ ").withStyle(s -> s.withColor(color)));
                        tooltip.append(dyeStack.getHoverName());
                    } else {
                        tooltip.append(dyeStack.getHoverName());
                    }
                }
            }
        }

        // Active effects in one compact horizontal row of MobEffect icons + Roman numerals
        if (data.contains("CauldronEffects")) {
            ListTag effects = data.getListOrEmpty("CauldronEffects");
            if (!effects.isEmpty()) {
                tooltip.add(Component.translatable("jade.aspectalchemy.effects").withStyle(ChatFormatting.GOLD));
                tooltip.append(JadeUI.spacer(4, 0));
                for (int i = 0; i < effects.size(); i++) {
                    CompoundTag eff = effects.getCompoundOrEmpty(i);
                    Identifier effectId = Identifier.tryParse(eff.getStringOr("id", ""));
                    boolean beneficial = eff.getBooleanOr("beneficial", true);
                    int color = eff.getIntOr("color", 0xFFFFFF);
                    int amplifier = eff.getIntOr("amplifier", 0);

                    Optional<Holder.Reference<MobEffect>> holder = effectId != null
                            ? BuiltInRegistries.MOB_EFFECT.get(effectId)
                            : Optional.empty();
                    if (holder.isPresent()) {
                        tooltip.append(JadeClientElements.mobEffect(holder.get(), 10));
                    } else {
                        tooltip.append(JadeUI.item(PotionStackAdapter.createColoredIconStack(color), 0.6f));
                    }

                    if (amplifier > 0) {
                        tooltip.append(JadeUI.spacer(1, 0));
                        tooltip.append(Component.literal(RomanNumerals.format(amplifier + 1))
                                .withStyle(beneficial ? ChatFormatting.AQUA : ChatFormatting.RED));
                    }
                    if (i + 1 < effects.size()) {
                        tooltip.append(JadeUI.spacer(4, 0));
                    }
                }
            }
        }
    }

    @Override
    public Identifier getUid() {
        return AspectCauldronDataProvider.UID;
    }
}
