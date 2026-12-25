package nezerx.aspectalchemy.mixin;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import nezerx.aspectalchemy.client.ClientEnchantmentPreviewCache;
import nezerx.aspectalchemy.client.ClientEnchantmentPreviewCache.SlotPartition;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.network.EnchantmentPreviewPayload.SlotEnchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin extends AbstractContainerScreen<EnchantmentMenu> {

    @Unique
    private static final ResourceLocation ASPECTALCHEMY$ALT_FONT = ResourceLocation.withDefaultNamespace("alt");
    @Unique
    private static final Style ASPECTALCHEMY$GALACTIC_STYLE = Style.EMPTY.withFont(ASPECTALCHEMY$ALT_FONT).withColor(0x9A8CB8);
    @Unique
    private static final Style ASPECTALCHEMY$INSIGHT_STYLE = Style.EMPTY.withItalic(true).withColor(0x7AD7F0);
    @Unique
    private static final String[] ASPECTALCHEMY$HIDDEN_RUNES = {
            "vexen korth", "mira talos", "orim velar", "selin drak", "thalen mor", "zera kith"
    };

    @Unique
    private int aspectalchemy$nextSlot = 0;

    protected EnchantmentScreenMixin(EnchantmentMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(
            method = "renderBg",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/EnchantmentScreen;renderBook(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"
            )
    )
    private void aspectalchemy$resetSlotCounter(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        this.aspectalchemy$nextSlot = 0;
    }

    @Redirect(
            method = "renderBg",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/EnchantmentNames;getRandomName(Lnet/minecraft/client/gui/Font;I)Lnet/minecraft/network/chat/FormattedText;"
            )
    )
    private FormattedText aspectalchemy$replaceWithInsightPreview(EnchantmentNames instance, Font font, int maxWidth) {
        int slot = this.aspectalchemy$nextSlot;
        while (slot < 3 && this.menu.costs[slot] == 0) {
            slot++;
        }
        this.aspectalchemy$nextSlot = slot + 1;

        if (!aspectalchemy$hasInsightPreview() || slot >= 3) {
            return instance.getRandomName(font, maxWidth);
        }

        List<SlotEnchantment> entries = ClientEnchantmentPreviewCache.getSlot(this.menu.containerId, slot);
        if (entries.isEmpty()) {
            return instance.getRandomName(font, maxWidth);
        }

        int insightLevel = aspectalchemy$getInsightLevel();
        SlotPartition partition = aspectalchemy$partitionSlot(slot, entries);
        Component fullName = aspectalchemy$resolvePrimaryName(partition, entries);
        if (fullName == null) {
            return instance.getRandomName(font, maxWidth);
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
        return Component.literal(combined).withStyle(Style.EMPTY.withFont(Minecraft.DEFAULT_FONT));
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;renderComponentTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;II)V"
            )
    )
    private void aspectalchemy$enhanceTooltipWithInsight(GuiGraphics graphics, Font font, List<Component> lines, int mouseX, int mouseY) {
        if (aspectalchemy$hasInsightPreview()) {
            int hoveredSlot = aspectalchemy$findHoveredSlot(mouseX, mouseY);
            if (hoveredSlot >= 0) {
                List<SlotEnchantment> entries = ClientEnchantmentPreviewCache.getSlot(this.menu.containerId, hoveredSlot);
                if (!entries.isEmpty()) {
                    int insightLevel = aspectalchemy$getInsightLevel();
                    SlotPartition partition = aspectalchemy$partitionSlot(hoveredSlot, entries);
                    List<Component> updated = new ArrayList<>();
                    updated.add(Component.translatable("tooltip.aspectalchemy.enchant_insight_header")
                            .withStyle(ChatFormatting.AQUA));

                    // Always show vanilla's clue first (not counted against insightLevel)
                    Component clueName = aspectalchemy$resolvePrimaryName(partition, entries);
                    if (clueName != null) {
                        updated.add(Component.literal("  • ").withStyle(ChatFormatting.DARK_AQUA)
                                .append(clueName.copy().withStyle(ChatFormatting.WHITE)));
                    }

                    // Reveal up to insightLevel additional rolled enchantments; keep the rest obfuscated in minecraft:alt
                    List<SlotEnchantment> extras = partition.extras();
                    int revealedExtras = Math.min(insightLevel, extras.size());
                    for (int i = 0; i < extras.size(); i++) {
                        if (i < revealedExtras) {
                            Component name = aspectalchemy$resolveEnchantmentName(extras.get(i));
                            if (name != null) {
                                updated.add(Component.literal("  • ").withStyle(ChatFormatting.DARK_AQUA)
                                        .append(name.copy().withStyle(ASPECTALCHEMY$INSIGHT_STYLE)));
                            }
                        } else {
                            String rune = ASPECTALCHEMY$HIDDEN_RUNES[Math.floorMod(hoveredSlot * 7 + i * 3 + this.menu.costs[hoveredSlot], ASPECTALCHEMY$HIDDEN_RUNES.length)];
                            updated.add(Component.literal("  • ").withStyle(ChatFormatting.DARK_GRAY)
                                    .append(Component.literal(rune).withStyle(ASPECTALCHEMY$GALACTIC_STYLE)));
                        }
                    }

                    // Preserve vanilla lapis / level requirement lines after the first empty separator
                    int sepIdx = lines.indexOf(CommonComponents.EMPTY);
                    if (sepIdx >= 0) {
                        for (int i = sepIdx; i < lines.size(); i++) {
                            updated.add(lines.get(i));
                        }
                    }
                    graphics.renderComponentTooltip(font, updated, mouseX, mouseY);
                    return;
                }
            }
        }
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Unique
    private SlotPartition aspectalchemy$partitionSlot(int slot, List<SlotEnchantment> entries) {
        Holder<Enchantment> clueHolder = null;
        ResourceLocation clueId = null;
        int clueLevel = -1;
        if (this.minecraft != null && this.minecraft.level != null && slot >= 0 && slot < 3) {
            var registry = this.minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            Optional<Holder.Reference<Enchantment>> holderOpt = registry.getHolder(this.menu.enchantClue[slot]);
            if (holderOpt.isPresent()) {
                clueHolder = holderOpt.get();
                clueId = holderOpt.get().key().location();
                clueLevel = this.menu.levelClue[slot];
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

        // If vanilla clue wasn't present in the list for any reason, treat the first entry as the clue
        if (matchedClue == null && clueHolder == null && !extras.isEmpty()) {
            matchedClue = extras.remove(0);
        }
        return new SlotPartition(matchedClue, clueHolder, clueLevel, extras);
    }

    @Unique
    private Component aspectalchemy$resolvePrimaryName(SlotPartition partition, List<SlotEnchantment> entries) {
        if (partition.clueEntry() != null) {
            Component name = aspectalchemy$resolveEnchantmentName(partition.clueEntry());
            if (name != null) {
                return name;
            }
        }
        if (partition.vanillaClueHolder() != null && partition.vanillaClueLevel() > 0) {
            return Enchantment.getFullname(partition.vanillaClueHolder(), partition.vanillaClueLevel());
        }
        return !entries.isEmpty() ? aspectalchemy$resolveEnchantmentName(entries.get(0)) : null;
    }

    @Unique
    private int aspectalchemy$getInsightLevel() {
        return this.minecraft != null ? ModEffects.getInsightLevel(this.minecraft.player) : 0;
    }

    @Unique
    private boolean aspectalchemy$hasInsightPreview() {
        return this.minecraft != null
                && this.minecraft.player != null
                && this.minecraft.level != null
                && aspectalchemy$getInsightLevel() > 0
                && ClientEnchantmentPreviewCache.matches(this.menu.containerId);
    }

    @Unique
    private int aspectalchemy$findHoveredSlot(int mouseX, int mouseY) {
        for (int i = 0; i < 3; i++) {
            if (this.menu.costs[i] > 0 && this.isHovering(60, 14 + 19 * i, 108, 17, mouseX, mouseY)) {
                return i;
            }
        }
        return -1;
    }

    @Unique
    private Component aspectalchemy$resolveEnchantmentName(SlotEnchantment entry) {
        if (this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        var registry = this.minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Optional<Holder.Reference<Enchantment>> holder = registry.getHolder(entry.id());
        return holder.map(ref -> Enchantment.getFullname(ref, entry.level())).orElse(null);
    }
}
