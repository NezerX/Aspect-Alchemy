package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.BookContentScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;

import java.util.List;

/**
 * Client-side renderer for {@link OpposingPairsPage}.
 * Displays all verified Neutralizer opposing effect pairs strictly as icons in a symmetric 2-column grid.
 */
public class OpposingPairsPageRenderer extends BookPageRenderer<OpposingPairsPage> {
    private static final int ICON_SIZE = 16;
    private static final int CELL_W = 53;
    private static final int CELL_H = 22;
    private static final int GAP_X = 6;
    private static final int GAP_Y = 3;
    private static final int START_Y = 20;

    public OpposingPairsPageRenderer(OpposingPairsPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookContentScreen.PAGE_WIDTH / 2, 0);
        }

        List<AlchemyEngine.OpposingPair> pairs = AlchemyEngine.getOpposingPairs();
        int count = pairs.size();
        int gridW = CELL_W * 2 + GAP_X;
        int col0X = (BookContentScreen.PAGE_WIDTH - gridW) / 2;
        int col1X = col0X + CELL_W + GAP_X;

        for (int i = 0; i < count; i++) {
            int row = i / 2;
            boolean isSoloLast = (count % 2 == 1) && (i == count - 1);
            int cellX = isSoloLast ? (BookContentScreen.PAGE_WIDTH - CELL_W) / 2 : (i % 2 == 0 ? col0X : col1X);
            int cellY = START_Y + row * (CELL_H + GAP_Y);

            GuidePageRenderUtils.drawCard(graphics, cellX, cellY, CELL_W, CELL_H);

            AlchemyEngine.OpposingPair pair = pairs.get(i);
            int leftX = cellX + 4;
            int rightX = cellX + CELL_W - 4 - ICON_SIZE;
            int iconY = cellY + (CELL_H - ICON_SIZE) / 2;

            renderEffectCell(graphics, pair.first(), leftX, iconY, mouseX, mouseY);
            GuidePageRenderUtils.drawDoubleArrow(graphics, cellX + 22, cellY + (CELL_H - 5) / 2, GuidePageRenderUtils.INK_COLOR);
            renderEffectCell(graphics, pair.second(), rightX, iconY, mouseX, mouseY);
        }
    }

    private void renderEffectCell(
            GuiGraphics graphics,
            ResourceLocation effectId,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {
        MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(effectId);
        if (effect == null) {
            return;
        }
        GuidePageRenderUtils.drawMobEffectIcon(graphics, effect, x, y, ICON_SIZE, false);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, x - 1, y - 1, ICON_SIZE + 2, ICON_SIZE + 2)) {
            this.parentScreen.setTooltip(List.of(effect.getDisplayName()));
        }
    }
}
