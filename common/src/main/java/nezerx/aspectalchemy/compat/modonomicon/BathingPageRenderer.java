package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Client-side renderer for {@link BathingPage}.
 * Displays 3 compact visual rows for player bathing, mob bathing, and instant-effect pulses.
 */
public class BathingPageRenderer extends BookPageRenderer<BathingPage> {
    private static final String KEY_PLAYER = "book.aspectalchemy.alchemists_guide.guide.bathing_dyeing.bathing.player";
    private static final String KEY_MOB = "book.aspectalchemy.alchemists_guide.guide.bathing_dyeing.bathing.mob";
    private static final String KEY_INSTANT = "book.aspectalchemy.alchemists_guide.guide.bathing_dyeing.bathing.instant";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.bathing_dyeing.bathing.footer";

    private static final ItemStack PLAYER_STACK = new ItemStack(Items.PLAYER_HEAD);
    private static final ItemStack MOB_STACK = new ItemStack(Items.COW_SPAWN_EGG);
    private static final ItemStack CAULDRON_STACK = new ItemStack(Items.CAULDRON);
    private static final int BREW_COLOR = 0x3FA7D6;

    public BathingPageRenderer(BathingPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        renderEntityBathRow(graphics, 17, KEY_PLAYER, PLAYER_STACK, MobEffects.MOVEMENT_SPEED, mouseX, mouseY);
        renderEntityBathRow(graphics, 57, KEY_MOB, MOB_STACK, MobEffects.REGENERATION, mouseX, mouseY);
        renderInstantRow(graphics, 97, KEY_INSTANT, mouseX, mouseY);

        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void renderEntityBathRow(
            GuiGraphics graphics,
            int cardY,
            String labelKey,
            ItemStack entityIcon,
            Holder<MobEffect> effect,
            int mouseX,
            int mouseY
    ) {
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 35;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(labelKey),
                cardX + 5, cardY + 3, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int slot = 16;
        int totalW = slot * 3 + 5 + 7 + 3 * 4;
        int x = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int y = cardY + 13;

        boolean hovEntity = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, hovEntity, false);
        GuidePageRenderUtils.drawScaledItem(graphics, entityIcon, x, y, slot, 0.85f);
        if (hovEntity) {
            this.parentScreen.setTooltipStack(entityIcon);
        }
        x += slot + 3;

        GuidePageRenderUtils.drawPlus(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 5 + 3;

        boolean hovCaul = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, hovCaul, false);
        GuidePageRenderUtils.drawTintedCauldron3D(graphics, x + slot / 2, y + slot / 2, slot, 0xEB000000 | BREW_COLOR, 40.0f, -28.0f, false);
        if (hovCaul) {
            this.parentScreen.setTooltipStack(CAULDRON_STACK);
        }
        x += slot + 3;

        GuidePageRenderUtils.drawArrow(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 3;

        boolean hovEff = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, hovEff, true);
        GuidePageRenderUtils.drawMobEffectIcon(graphics, effect, x + 2, y + 2, 12, false);
        if (hovEff) {
            this.parentScreen.setTooltip(List.of(effect.value().getDisplayName()));
        }
    }

    private void renderInstantRow(GuiGraphics graphics, int cardY, String labelKey, int mouseX, int mouseY) {
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 35;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(labelKey),
                cardX + 5, cardY + 3, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int slot = 16;
        int totalW = slot * 3 + 7 + 3 * 2 + 4;
        int x = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int y = cardY + 13;

        boolean hovCaul = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, hovCaul, false);
        GuidePageRenderUtils.drawTintedCauldron3D(graphics, x + slot / 2, y + slot / 2, slot, 0xEBD9485C, 40.0f, -28.0f, false);
        if (hovCaul) {
            this.parentScreen.setTooltipStack(CAULDRON_STACK);
        }
        x += slot + 3;

        GuidePageRenderUtils.drawArrow(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 3;

        boolean hovHeal = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, hovHeal, true);
        GuidePageRenderUtils.drawMobEffectIcon(graphics, MobEffects.HEAL, x + 2, y + 2, 12, false);
        if (hovHeal) {
            this.parentScreen.setTooltip(List.of(MobEffects.HEAL.value().getDisplayName()));
        }
        x += slot + 4;

        boolean hovHarm = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, hovHarm, true);
        GuidePageRenderUtils.drawMobEffectIcon(graphics, MobEffects.HARM, x + 2, y + 2, 12, false);
        if (hovHarm) {
            this.parentScreen.setTooltip(List.of(MobEffects.HARM.value().getDisplayName()));
        }
    }
}
