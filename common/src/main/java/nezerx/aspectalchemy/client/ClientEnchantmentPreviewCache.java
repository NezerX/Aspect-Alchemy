package nezerx.aspectalchemy.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.network.EnchantmentPreviewPayload.SlotEnchantment;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ClientEnchantmentPreviewCache {
    public record SlotPartition(
            @Nullable SlotEnchantment clueEntry,
            @Nullable Holder<Enchantment> vanillaClueHolder,
            int vanillaClueLevel,
            List<SlotEnchantment> extras
    ) {}

    private static final FontDescription.Resource ALT_FONT =
            new FontDescription.Resource(Identifier.withDefaultNamespace("alt"));
    private static final Style GALACTIC_STYLE = Style.EMPTY.withFont(ALT_FONT).withColor(0x9A8CB8);
    private static final Style INSIGHT_STYLE = Style.EMPTY.withItalic(true).withColor(0x7AD7F0);
    private static final String[] HIDDEN_RUNES = {
            "vexen korth", "mira talos", "orim velar", "selin drak", "thalen mor", "zera kith"
    };

    private static int cachedContainerId = -1;
    private static List<List<SlotEnchantment>> cachedSlots = List.of();

    private ClientEnchantmentPreviewCache() {}

    public static void update(int containerId, List<List<SlotEnchantment>> slots) {
        cachedContainerId = containerId;
        cachedSlots = slots != null ? List.copyOf(slots) : List.of();
    }

    public static List<SlotEnchantment> getSlot(int containerId, int slotIndex) {
        if (containerId != cachedContainerId || slotIndex < 0 || slotIndex >= cachedSlots.size()) {
            return List.of();
        }
        return cachedSlots.get(slotIndex);
    }

    public static boolean matches(int containerId) {
        return containerId == cachedContainerId;
    }

    public static void clear() {
        cachedContainerId = -1;
        cachedSlots = List.of();
    }

    public static boolean hasInsightPreview(Minecraft mc, EnchantmentMenu menu) {
        return mc.player != null
                && mc.level != null
                && ModEffects.getInsightLevel(mc.player) > 0
                && matches(menu.containerId);
    }

    public static @Nullable FormattedText formatButtonLabel(Minecraft mc, EnchantmentMenu menu, int slot, Font font, int maxWidth) {
        if (!hasInsightPreview(mc, menu) || slot < 0 || slot >= 3) {
            return null;
        }
        List<SlotEnchantment> entries = getSlot(menu.containerId, slot);
        if (entries.isEmpty()) {
            return null;
        }
        int insightLevel = ModEffects.getInsightLevel(mc.player);
        SlotPartition partition = partitionSlot(mc, menu, slot, entries);
        Component fullName = resolvePrimaryName(mc, partition, entries);
        if (fullName == null) {
            return null;
        }
        int totalExtras = partition.extras().size();
        int revealedExtras = Math.min(insightLevel, totalExtras);
        String suffix;
        if (totalExtras == 0) {
            suffix = "";
        } else if (revealedExtras >= totalExtras) {
            suffix = " (+" + totalExtras + ")";
        } else {
            suffix = " (+" + revealedExtras + "/" + totalExtras + ")";
        }

        String label = fullName.getString();
        String combined = label + suffix;
        if (font.width(combined) > maxWidth) {
            int available = Math.max(0, maxWidth - font.width(suffix) - font.width("…"));
            String trimmed = font.plainSubstrByWidth(label, available);
            combined = trimmed + "…" + suffix;
        }
        return Component.literal(combined).withStyle(Style.EMPTY.withFont(FontDescription.DEFAULT));
    }

    public static @Nullable Tooltip buildInsightTooltip(Minecraft mc, EnchantmentMenu menu, int slot) {
        if (!hasInsightPreview(mc, menu) || slot < 0 || slot >= 3) {
            return null;
        }
        List<SlotEnchantment> entries = getSlot(menu.containerId, slot);
        if (entries.isEmpty()) {
            return null;
        }
        int insightLevel = ModEffects.getInsightLevel(mc.player);
        SlotPartition partition = partitionSlot(mc, menu, slot, entries);

        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("tooltip.aspectalchemy.enchant_insight_header")
                .withStyle(ChatFormatting.AQUA));

        // Always show vanilla's clue first (not counted against insightLevel)
        Component clueName = resolvePrimaryName(mc, partition, entries);
        if (clueName != null) {
            lines.add(Component.literal("  • ").withStyle(ChatFormatting.DARK_AQUA)
                    .append(clueName.copy().withStyle(ChatFormatting.WHITE)));
        }

        // Reveal up to insightLevel additional rolled enchantments; keep the rest obfuscated in minecraft:alt
        List<SlotEnchantment> extras = partition.extras();
        int revealedExtras = Math.min(insightLevel, extras.size());
        for (int i = 0; i < extras.size(); i++) {
            if (i < revealedExtras) {
                Component name = resolveEnchantmentName(mc, extras.get(i));
                if (name != null) {
                    lines.add(Component.literal("  • ").withStyle(ChatFormatting.DARK_AQUA)
                            .append(name.copy().withStyle(INSIGHT_STYLE)));
                }
            } else {
                String rune = HIDDEN_RUNES[Math.floorMod(slot * 7 + i * 3 + menu.costs[slot], HIDDEN_RUNES.length)];
                lines.add(Component.literal("  • ").withStyle(ChatFormatting.DARK_GRAY)
                        .append(Component.literal(rune).withStyle(GALACTIC_STYLE)));
            }
        }

        if (mc.player != null && !mc.player.hasInfiniteMaterials()) {
            int lapisCount = menu.getGoldCount();
            int lapisCost = slot + 1;
            int levelCost = menu.costs[slot];
            List<Component> reqLines = new ArrayList<>();
            if (mc.player.experienceLevel < levelCost) {
                reqLines.add(Component.translatable("container.enchant.level.requirement", levelCost)
                        .withStyle(ChatFormatting.RED));
            } else {
                Component lapisText = lapisCost == 1
                        ? Component.translatable("container.enchant.lapis.one")
                        : Component.translatable("container.enchant.lapis.many", lapisCost);
                reqLines.add(lapisText.copy().withStyle(lapisCount >= lapisCost ? ChatFormatting.GRAY : ChatFormatting.RED));
                Component levelText = lapisCost == 1
                        ? Component.translatable("container.enchant.level.one")
                        : Component.translatable("container.enchant.level.many", lapisCost);
                reqLines.add(levelText.copy().withStyle(ChatFormatting.GRAY));
            }
            lines.add(CommonComponents.EMPTY);
            lines.addAll(reqLines);
            Component full = CommonComponents.joinLines(lines);
            Component narration = CommonComponents.joinLines(reqLines);
            return Tooltip.create(full, narration);
        }

        return Tooltip.create(CommonComponents.joinLines(lines), null);
    }

    private static SlotPartition partitionSlot(Minecraft mc, EnchantmentMenu menu, int slot, List<SlotEnchantment> entries) {
        Holder<Enchantment> clueHolder = null;
        Identifier clueId = null;
        int clueLevel = -1;
        if (mc.level != null && slot >= 0 && slot < 3) {
            var registry = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            Optional<Holder.Reference<Enchantment>> holderOpt = registry.get(menu.enchantClue[slot]);
            if (holderOpt.isPresent()) {
                clueHolder = holderOpt.get();
                clueId = holderOpt.get().key().identifier();
                clueLevel = menu.levelClue[slot];
            }
        }

        SlotEnchantment matchedClue = null;
        List<SlotEnchantment> extras = new ArrayList<>(Math.max(0, entries.size() - 1));
        for (SlotEnchantment entry : entries) {
            if (matchedClue == null && clueId != null && entry.id().equals(clueId) && entry.level() == clueLevel) {
                matchedClue = entry;
            } else {
                extras.add(entry);
            }
        }

        if (matchedClue == null && clueHolder == null && !extras.isEmpty()) {
            matchedClue = extras.remove(0);
        }
        return new SlotPartition(matchedClue, clueHolder, clueLevel, extras);
    }

    private static @Nullable Component resolvePrimaryName(Minecraft mc, SlotPartition partition, List<SlotEnchantment> entries) {
        if (partition.clueEntry() != null) {
            Component name = resolveEnchantmentName(mc, partition.clueEntry());
            if (name != null) {
                return name;
            }
        }
        if (partition.vanillaClueHolder() != null && partition.vanillaClueLevel() > 0) {
            return Enchantment.getFullname(partition.vanillaClueHolder(), partition.vanillaClueLevel());
        }
        return !entries.isEmpty() ? resolveEnchantmentName(mc, entries.get(0)) : null;
    }

    private static @Nullable Component resolveEnchantmentName(Minecraft mc, SlotEnchantment entry) {
        if (mc.level == null) {
            return null;
        }
        var registry = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Optional<Holder.Reference<Enchantment>> holder = registry.get(entry.id());
        return holder.map(ref -> Enchantment.getFullname(ref, entry.level())).orElse(null);
    }
}
