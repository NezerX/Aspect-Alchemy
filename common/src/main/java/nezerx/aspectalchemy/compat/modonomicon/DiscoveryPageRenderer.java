package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Client-side renderer for {@link DiscoveryPage}.
 * Displays 2 balanced visual cards (Gather and Brew).
 */
public class DiscoveryPageRenderer extends BookPageRenderer<DiscoveryPage> {
    private static final String KEY_GATHER = "book.aspectalchemy.alchemists_guide.guide.discovery.page.gather";
    private static final String KEY_BREW = "book.aspectalchemy.alchemists_guide.guide.discovery.page.brew";

    private static final ResourceLocation ALT_FONT = ResourceLocation.withDefaultNamespace("alt");
    private static final Style ALT_PREVIEW_STYLE = Style.EMPTY.withFont(ALT_FONT);

    private static final ItemStack SUGAR = new ItemStack(Items.SUGAR);
    private static final ItemStack CAULDRON = new ItemStack(Items.CAULDRON);

    private static final int CARD_X = 5;
    private static final int CARD_W = BookEntryScreen.PAGE_WIDTH - 10;
    private static final int CARD_H = 50;
    private static final int SLOT = 20;

    public DiscoveryPageRenderer(DiscoveryPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        renderGatherCard(graphics, 22, mouseX, mouseY);
        renderBrewCard(graphics, 82, mouseX, mouseY);
    }

    private void renderGatherCard(GuiGraphics graphics, int cardY, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawCard(graphics, CARD_X, cardY, CARD_W, CARD_H);
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(KEY_GATHER),
                CARD_X + 6, cardY + 6, 0.78f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int y = cardY + 21;
        int x = CARD_X + 10;

        boolean h1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(graphics, x, y, SLOT, h1, false);
        GuidePageRenderUtils.drawScaledItem(graphics, SUGAR, x, y, SLOT, 0.95f);
        if (h1) this.parentScreen.setTooltipStack(SUGAR);
        x += SLOT + 5;

        GuidePageRenderUtils.drawArrow(graphics, x, y + 7, GuidePageRenderUtils.INK_COLOR);
        x += 12;

        boolean h2 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(graphics, x, y, SLOT, h2, true);
        GuidePageRenderUtils.drawMobEffectIcon(graphics, MobEffects.MOVEMENT_SPEED, x + 3, y + 3, 14, false);
        if (h2) this.parentScreen.setTooltip(List.of(MobEffects.MOVEMENT_SPEED.value().getDisplayName()));
        x += SLOT + 6;

        // Subtle cipher sample showing players how hidden aspects look in the catalog
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.literal("speed").withStyle(ALT_PREVIEW_STYLE),
                x, y + 7, 0.80f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void renderBrewCard(GuiGraphics graphics, int cardY, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawCard(graphics, CARD_X, cardY, CARD_W, CARD_H);
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(KEY_BREW),
                CARD_X + 6, cardY + 6, 0.78f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int totalW = SLOT * 3 + 7 + 16;
        int x = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int y = cardY + 21;

        boolean h1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(graphics, x, y, SLOT, h1, false);
        GuidePageRenderUtils.drawTintedCauldron3D(graphics, x + SLOT / 2, y + SLOT / 2, SLOT, 0xEBD97834, 40.0f, -28.0f, false);
        if (h1) this.parentScreen.setTooltipStack(CAULDRON);
        x += SLOT + 5;

        GuidePageRenderUtils.drawArrow(graphics, x, y + 7, GuidePageRenderUtils.INK_COLOR);
        x += 12;

        boolean h2 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(graphics, x, y, SLOT, h2, true);
        GuidePageRenderUtils.drawMobEffectIcon(graphics, MobEffects.DAMAGE_BOOST, x + 3, y + 3, 14, false);
        if (h2) this.parentScreen.setTooltip(List.of(MobEffects.DAMAGE_BOOST.value().getDisplayName()));
        x += SLOT + 5;

        boolean h3 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(graphics, x, y, SLOT, h3, false);
        GuidePageRenderUtils.drawMobEffectIcon(graphics, MobEffects.MOVEMENT_SPEED, x + 3, y + 3, 14, false);
        if (h3) this.parentScreen.setTooltip(List.of(MobEffects.MOVEMENT_SPEED.value().getDisplayName()));
    }
}
