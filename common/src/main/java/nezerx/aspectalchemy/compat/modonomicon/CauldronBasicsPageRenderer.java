package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.api.multiblock.Multiblock;
import com.klikli_dev.modonomicon.client.ClientTicks;
import com.klikli_dev.modonomicon.client.gui.BookGuiManager;
import com.klikli_dev.modonomicon.client.gui.book.button.VisualizeButton;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.MultiblockPreviewRenderer;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.klikli_dev.modonomicon.data.MultiblockDataManager;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import nezerx.aspectalchemy.AspectAlchemyMod;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Client-side renderer for {@link CauldronBasicsPage} on Minecraft 26.4 / Modonomicon 2.29.0.
 */
public class CauldronBasicsPageRenderer extends BookPageRenderer<CauldronBasicsPage> {
    private static final Identifier BOILING_CAULDRON_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "boiling_cauldron");

    private static final String KEY_HEAT = "book.aspectalchemy.alchemists_guide.guide.intro.basics.heat";
    private static final String KEY_HEAT_FIRE = "book.aspectalchemy.alchemists_guide.guide.intro.basics.heat_fire";
    private static final String KEY_HEAT_SOUL = "book.aspectalchemy.alchemists_guide.guide.intro.basics.heat_soul";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.intro.basics.footer";

    private static final int CARD_W = 88;
    private static final int CARD_H = 76;
    private static final int CARD_X = (BookEntryScreen.PAGE_WIDTH - CARD_W) / 2;
    private static final int CARD_Y = 14;

    private record HeatEntry(ItemStack stack, String badge, int badgeColor, String customTooltipKey, boolean lavaCauldron3D) {}

    private static final List<HeatEntry> HEAT_ENTRIES = List.of(
            new HeatEntry(new ItemStack(Items.CAMPFIRE), "1\u00D7", 0xFF5A4632, KEY_HEAT_FIRE, false),
            new HeatEntry(new ItemStack(Items.MAGMA_BLOCK), "1\u00D7", 0xFF5A4632, null, false),
            new HeatEntry(new ItemStack(Items.SOUL_CAMPFIRE), "2\u00D7", 0xFF287C88, KEY_HEAT_SOUL, false),
            new HeatEntry(new ItemStack(Items.LAVA_BUCKET), "3\u00D7", 0xFFB84C14, null, false),
            new HeatEntry(ItemStack.EMPTY, "3\u00D7", 0xFFB84C14, "block.minecraft.lava_cauldron", true)
    );

    private final Map<BlockPos, BlockEntity> blockEntityCache = new HashMap<>();
    private final Set<BlockEntity> erroredBlockEntities = new HashSet<>();
    private Multiblock multiblock;
    private Pair<BlockPos, Collection<Multiblock.SimulateResult>> multiblockSimulation;
    private VisualizeButton visualizeButton;

    public CauldronBasicsPageRenderer(CauldronBasicsPage page) {
        super(page);
    }

    @Override
    public void onBeginDisplayPage(BookEntryScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        this.blockEntityCache.clear();
        this.erroredBlockEntities.clear();
        this.multiblock = MultiblockDataManager.get().getMultiblock(BOILING_CAULDRON_ID);
        if (this.multiblock != null) {
            this.multiblockSimulation = this.multiblock.simulate(null, BlockPos.ZERO, Rotation.NONE, true, true);
            this.visualizeButton = new VisualizeButton(
                    this.parentScreen,
                    CARD_X + 3,
                    CARD_Y + CARD_H - VisualizeButton.HEIGHT - 3,
                    button -> handleButtonVisualize()
            );
            this.addButton(this.visualizeButton);
        } else {
            this.multiblockSimulation = null;
            this.visualizeButton = null;
        }
    }

    private void handleButtonVisualize() {
        if (this.multiblock == null) {
            return;
        }
        Component label = this.page.hasTitle() && this.page.getTitle().hasComponent()
                ? this.page.getTitle().getComponent()
                : Component.empty();
        MultiblockPreviewRenderer.setMultiblock(this.multiblock, label, true);
        BookGuiManager.get().closeScreenStack(this.parentScreen);
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }

        // 1. Framed 3D multiblock preview card
        GuidePageRenderUtils.drawCard(extractor, CARD_X, CARD_Y, CARD_W, CARD_H);
        if (this.multiblock != null && this.multiblockSimulation != null) {
            Vec3i size = this.multiblock.getSize();
            float diag = (float) Math.sqrt(size.getX() * size.getX() + size.getZ() * size.getZ());
            float scale = Math.min(72.0f / Math.max(1.0f, diag), 54.0f / Math.max(1.0f, size.getY()));
            float rotTime = (this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0) * 0.5f + ClientTicks.partialTicks;
            GuidePageRenderUtils.drawMultiblock3D(
                    extractor, this.parentScreen, this.left, this.top,
                    this.multiblock, this.multiblockSimulation.getSecond(),
                    this.blockEntityCache, this.erroredBlockEntities,
                    CARD_X + 2, CARD_Y + 2, CARD_X + CARD_W - 2, CARD_Y + CARD_H - 2,
                    scale, rotTime
            );
        }

        // 2. Heat sources row with 1x / 2x / 3x badges
        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_HEAT),
                BookEntryScreen.PAGE_WIDTH / 2, 95, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int heatSlot = 18;
        int heatStep = 21;
        int heatTotalW = (HEAT_ENTRIES.size() - 1) * heatStep + heatSlot;
        int heatStartX = (BookEntryScreen.PAGE_WIDTH - heatTotalW) / 2;
        int heatY = 104;
        for (int i = 0; i < HEAT_ENTRIES.size(); i++) {
            HeatEntry entry = HEAT_ENTRIES.get(i);
            int sx = heatStartX + i * heatStep;
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, heatY, heatSlot, heatSlot);
            GuidePageRenderUtils.drawSlot(extractor, sx, heatY, heatSlot, hov, false);
            if (entry.lavaCauldron3D()) {
                GuidePageRenderUtils.drawLavaCauldron3D(
                        extractor, this.parentScreen, this.left, this.top,
                        sx + heatSlot / 2, heatY + heatSlot / 2, heatSlot
                );
            } else {
                GuidePageRenderUtils.drawScaledItem(extractor, entry.stack(), sx, heatY, heatSlot, 0.85f);
            }
            GuidePageRenderUtils.drawScaledCenteredText(
                    extractor, this.font, Component.literal(entry.badge()),
                    sx + heatSlot / 2, heatY + heatSlot + 2, 0.72f, entry.badgeColor()
            );
            if (hov) {
                if (entry.customTooltipKey() != null) {
                    this.parentScreen.setTooltip(List.of(Component.translatable(entry.customTooltipKey())));
                } else {
                    this.parentScreen.setTooltipStack(entry.stack());
                }
            }
        }

        // 3. Concise centered footer
        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 140, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }
}
